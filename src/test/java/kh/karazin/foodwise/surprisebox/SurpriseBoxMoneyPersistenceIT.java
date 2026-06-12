package kh.karazin.foodwise.surprisebox;

import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxEntity;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Persistence + REST integration test for the {@link Money} migration.
 *
 * <p>Runs real Flyway against a PostGIS container ({@code @ServiceConnection}), proving:
 * <ul>
 *   <li>{@code SurpriseBoxEntity.price}/{@code retailPrice} round-trip through the
 *       {@code *_amount_minor BIGINT} + {@code *_currency VARCHAR(3)} columns;</li>
 *   <li>{@code GET /surprise-boxes/{id}} renders Money in the canonical wire form
 *       {@code {"amount":"...","currency":"UAH"}} — i.e. the Jackson 3 MoneyJacksonModule
 *       is active in this service too.</li>
 * </ul>
 */
@Testcontainers
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "internal.service.secret=test-internal-secret",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
class SurpriseBoxMoneyPersistenceIT {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGIS = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4-alpine")
                    .asCompatibleSubstituteFor("postgres"))
            .withReuse(true);

    @LocalServerPort
    private int port;

    @Autowired
    private SurpriseBoxRepository boxRepository;

    @Autowired
    private JsonMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Test
    void price_roundTrips_throughEmbeddedMoneyColumns() {
        Money price = Money.ofMajor(new BigDecimal("250"), UAH);
        Money retailPrice = Money.ofMajor(new BigDecimal("400"), UAH);

        SurpriseBoxEntity saved = boxRepository.save(SurpriseBoxEntity.builder()
                .storeId(UUID.randomUUID())
                .storeName("Sweet Bakery")
                .storeLat(50.0)
                .storeLng(36.0)
                .title("Bakery Box")
                .price(price)
                .retailPrice(retailPrice)
                .stock(3)
                .build());
        boxRepository.flush();

        SurpriseBoxEntity reloaded = boxRepository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getPrice()).isEqualTo(price);
        assertThat(reloaded.getPrice().amountMinor()).isEqualTo(25_000L);
        assertThat(reloaded.getPrice().currency()).isEqualTo(UAH);
        assertThat(reloaded.getRetailPrice()).isEqualTo(retailPrice);
        assertThat(reloaded.getDiscountPercentage()).isEqualTo(38); // 1 - 25000/40000 ≈ 0.375 → 38
    }

    @Test
    void getSurpriseBox_rendersMoney_asAmountCurrencyWireForm() throws Exception {
        Money price = Money.ofMajor(new BigDecimal("300"), UAH);

        SurpriseBoxEntity saved = boxRepository.save(SurpriseBoxEntity.builder()
                .storeId(UUID.randomUUID())
                .storeName("Green Grocer")
                .title("Veggie Box")
                .price(price)
                .stock(2)
                .build());
        boxRepository.flush();

        HttpRequest req = HttpRequest.newBuilder()
                .GET()
                .uri(URI.create("http://localhost:" + port + "/surprise-boxes/" + saved.getId()))
                .header("X-Internal-Token", "test-internal-secret")
                .timeout(Duration.ofSeconds(10))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());

        assertThat(res.statusCode()).as("body=%s", res.body()).isBetween(200, 299);
        JsonNode body = objectMapper.readTree(res.body());
        JsonNode money = body.path("data").path("price");

        assertThat(money.path("amount").asText()).isEqualTo("300.00");
        assertThat(money.path("currency").asText()).isEqualTo("UAH");
    }
}
