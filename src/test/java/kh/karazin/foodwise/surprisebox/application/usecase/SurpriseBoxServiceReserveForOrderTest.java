package kh.karazin.foodwise.surprisebox.application.usecase;

import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.surprisebox.application.port.out.ReservationRepository;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxEventPublisher;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.ReservationId;
import kh.karazin.foodwise.surprisebox.domain.ReservationStatus;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import kh.karazin.foodwise.common.money.Money;

import java.util.Currency;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Use-case tests for the order-driven reserve path ({@link SurpriseBoxService#reserveForOrder},
 * ADR 0015): the reservation is order-linked and the reserve event is published.
 */
@ExtendWith(MockitoExtension.class)
class SurpriseBoxServiceReserveForOrderTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock
    private SurpriseBoxRepository boxRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private SurpriseBoxEventPublisher eventPublisher;
    @InjectMocks
    private SurpriseBoxService service;

    private static SurpriseBox box(UUID boxId, int stock) {
        return SurpriseBox.restore(
                new SurpriseBoxId(boxId), new StoreId(UUID.randomUUID()), "Sweet Bakery",
                50.0, 36.0, "Pastry Surprise", "desc",
                Money.ofMinor(599, UAH), Money.ofMinor(999, UAH), "url",
                null, null, stock, false, 4.5, true, "bakery");
    }

    @Test
    void reserveForOrder_decrementsStock_persistsOrderLinkedReservation_andPublishes() {
        UUID boxId = UUID.randomUUID();
        OrderId orderId = new OrderId(UUID.randomUUID());
        ProfileId profileId = new ProfileId(UUID.randomUUID());
        when(boxRepository.findById(new SurpriseBoxId(boxId))).thenReturn(Optional.of(box(boxId, 5)));
        when(boxRepository.decrementStockIfAvailable(new SurpriseBoxId(boxId))).thenReturn(true);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> {
            Reservation r = inv.getArgument(0);
            return Reservation.restore(new ReservationId(UUID.randomUUID()), r.boxId(), r.profileId(),
                    r.orderId().orElse(null), r.status(), r.expiresAt());
        });

        Reservation result = service.reserveForOrder(new SurpriseBoxId(boxId), profileId, orderId);

        assertThat(result.orderId()).contains(orderId);
        assertThat(result.status()).isEqualTo(ReservationStatus.ACTIVE);

        ArgumentCaptor<Reservation> saved = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(saved.capture());
        assertThat(saved.getValue().orderId()).contains(orderId);
        verify(eventPublisher).boxReserved(any(Reservation.class), any(StoreId.class), eq(5), eq(4));
    }

    @Test
    void reserveForOrder_rejects_whenNoStock_withoutSavingReservation() {
        UUID boxId = UUID.randomUUID();
        when(boxRepository.findById(new SurpriseBoxId(boxId))).thenReturn(Optional.of(box(boxId, 0)));
        when(boxRepository.decrementStockIfAvailable(new SurpriseBoxId(boxId))).thenReturn(false);

        assertThatThrownBy(() -> service.reserveForOrder(
                new SurpriseBoxId(boxId), new ProfileId(UUID.randomUUID()), new OrderId(UUID.randomUUID())))
                .isInstanceOf(FoodWiseException.class);

        verify(reservationRepository, never()).save(any());
        verify(eventPublisher, never()).boxReserved(any(), any(), anyInt(), anyInt());
    }
}
