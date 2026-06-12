package kh.karazin.foodwise.surprisebox.service;

import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxCreateRequest;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxEntity;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurpriseBoxServiceCreateTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock
    private SurpriseBoxRepository boxRepository;

    @Mock
    private SurpriseBoxReservationRepository reservationRepository;

    @Mock
    private kh.karazin.foodwise.common.outbox.OutboxPublisher outboxPublisher;

    @InjectMocks
    private SurpriseBoxService service;

    @Test
    void should_persistAndReturnDto_when_validCreateRequest() {
        UUID storeId = UUID.randomUUID();
        UUID generatedId = UUID.randomUUID();
        // 100 ₴ / 250 ₴ — historically whole hryvnia (MAJOR).
        Money price = Money.ofMajor(new BigDecimal("100"), UAH);
        Money retailPrice = Money.ofMajor(new BigDecimal("250"), UAH);
        var request = new SurpriseBoxCreateRequest(
                "Bakery Box",
                "Pastries assortment",
                price,
                retailPrice,
                "https://cdn.example.com/box.jpg",
                storeId,
                "Sweet Bakery",
                50.45,
                30.52,
                LocalTime.of(18, 0),
                LocalTime.of(20, 0),
                5,
                false,
                4.7,
                true,
                "bakery"
        );

        when(boxRepository.save(any(SurpriseBoxEntity.class))).thenAnswer(invocation -> {
            SurpriseBoxEntity entity = invocation.getArgument(0);
            entity.setId(generatedId);
            return entity;
        });

        SurpriseBoxDto result = service.createBox(request);

        assertThat(result.id()).isEqualTo(generatedId);
        assertThat(result.title()).isEqualTo("Bakery Box");
        assertThat(result.price()).isEqualTo(price);
        assertThat(result.price().amountMinor()).isEqualTo(10_000L);
        assertThat(result.price().currency()).isEqualTo(UAH);
        assertThat(result.retailPrice()).isEqualTo(retailPrice);
        assertThat(result.discountPercentage()).isEqualTo(60);
        assertThat(result.stock()).isEqualTo(5);
        assertThat(result.recommended()).isTrue();
        assertThat(result.store().storeId()).isEqualTo(storeId);
        assertThat(result.store().name()).isEqualTo("Sweet Bakery");
        assertThat(result.location().lat()).isEqualTo(50.45);
        assertThat(result.location().lng()).isEqualTo(30.52);
        assertThat(result.pickup().from()).isEqualTo(LocalTime.of(18, 0));
        assertThat(result.pickup().to()).isEqualTo(LocalTime.of(20, 0));
        assertThat(result.category()).isEqualTo("bakery");
    }
}
