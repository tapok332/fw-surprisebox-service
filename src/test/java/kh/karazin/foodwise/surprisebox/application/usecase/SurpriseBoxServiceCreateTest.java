package kh.karazin.foodwise.surprisebox.application.usecase;

import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.surprisebox.application.port.in.CreateSurpriseBoxCommand;
import kh.karazin.foodwise.surprisebox.application.port.out.ReservationRepository;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxEventPublisher;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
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
    private ReservationRepository reservationRepository;

    @Mock
    private SurpriseBoxEventPublisher eventPublisher;

    @InjectMocks
    private SurpriseBoxService service;

    @Test
    void should_persistAndReturnAggregate_when_validCreateCommand() {
        UUID storeId = UUID.randomUUID();
        UUID generatedId = UUID.randomUUID();
        // 100 ₴ / 250 ₴ — historically whole hryvnia (MAJOR).
        Money price = Money.ofMajor(new BigDecimal("100"), UAH);
        Money retailPrice = Money.ofMajor(new BigDecimal("250"), UAH);
        var command = new CreateSurpriseBoxCommand(
                new StoreId(storeId),
                "Sweet Bakery",
                50.45,
                30.52,
                "Bakery Box",
                "Pastries assortment",
                price,
                retailPrice,
                "https://cdn.example.com/box.jpg",
                LocalTime.of(18, 0),
                LocalTime.of(20, 0),
                5,
                false,
                4.7,
                true,
                "bakery"
        );

        when(boxRepository.save(any(SurpriseBox.class))).thenAnswer(inv -> savedWithId(inv.getArgument(0), generatedId));

        SurpriseBox result = service.createBox(command);

        assertThat(result.id().value()).isEqualTo(generatedId);
        assertThat(result.title()).isEqualTo("Bakery Box");
        assertThat(result.price()).isEqualTo(price);
        assertThat(result.price().amountMinor()).isEqualTo(10_000L);
        assertThat(result.price().currency()).isEqualTo(UAH);
        assertThat(result.retailPrice()).isEqualTo(retailPrice);
        assertThat(result.discountPercentage()).isEqualTo(60);
        assertThat(result.stock()).isEqualTo(5);
        assertThat(result.recommended()).isTrue();
        assertThat(result.storeId().value()).isEqualTo(storeId);
        assertThat(result.storeName()).isEqualTo("Sweet Bakery");
        assertThat(result.storeLat()).isEqualTo(50.45);
        assertThat(result.storeLng()).isEqualTo(30.52);
        assertThat(result.pickupFrom()).isEqualTo(LocalTime.of(18, 0));
        assertThat(result.pickupTo()).isEqualTo(LocalTime.of(20, 0));
        assertThat(result.category()).isEqualTo("bakery");
    }

    /** Simulates a persistence save by returning the aggregate with an assigned id. */
    private static SurpriseBox savedWithId(SurpriseBox box, UUID id) {
        return SurpriseBox.restore(
                new SurpriseBoxId(id), box.storeId(), box.storeName(), box.storeLat(), box.storeLng(),
                box.title(), box.description(), box.price(), box.retailPrice(), box.imageUrl(),
                box.pickupFrom(), box.pickupTo(), box.stock(), box.deliveryAvailable(),
                box.rating(), box.recommended(), box.category());
    }
}
