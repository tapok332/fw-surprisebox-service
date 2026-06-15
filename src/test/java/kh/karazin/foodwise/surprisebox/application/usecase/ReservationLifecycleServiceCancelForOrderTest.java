package kh.karazin.foodwise.surprisebox.application.usecase;

import kh.karazin.foodwise.common.money.Money;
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

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Use-case tests for order-scoped cancellation ({@link ReservationLifecycleService#cancelReservationsForOrder},
 * ADR 0015). Stock is restored exactly once: a reservation that already released
 * its unit (EXPIRED) is skipped, so the expiry → order-cancel loop never
 * double-restores.
 */
@ExtendWith(MockitoExtension.class)
class ReservationLifecycleServiceCancelForOrderTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private SurpriseBoxRepository boxRepository;
    @Mock
    private SurpriseBoxEventPublisher eventPublisher;
    @InjectMocks
    private ReservationLifecycleService service;

    private static SurpriseBox box(UUID boxId, int stock) {
        return SurpriseBox.restore(
                new SurpriseBoxId(boxId), new StoreId(UUID.randomUUID()), "Sweet Bakery",
                50.0, 36.0, "Pastry Surprise", "desc",
                Money.ofMinor(599, UAH), Money.ofMinor(999, UAH), "url",
                null, null, stock, false, 4.5, true, "bakery");
    }

    private static Reservation reservation(UUID boxId, OrderId orderId, ReservationStatus status) {
        return Reservation.restore(
                new ReservationId(UUID.randomUUID()), new SurpriseBoxId(boxId),
                new ProfileId(UUID.randomUUID()), orderId, status,
                Instant.now().plusSeconds(600));
    }

    @Test
    void cancelReservationsForOrder_activeReservation_restoresStockOnce_andCancels() {
        UUID boxId = UUID.randomUUID();
        OrderId orderId = new OrderId(UUID.randomUUID());
        when(reservationRepository.findByOrderId(orderId))
                .thenReturn(List.of(reservation(boxId, orderId, ReservationStatus.ACTIVE)));
        when(boxRepository.findById(new SurpriseBoxId(boxId))).thenReturn(Optional.of(box(boxId, 4)));

        service.cancelReservationsForOrder(orderId);

        ArgumentCaptor<SurpriseBox> savedBox = ArgumentCaptor.forClass(SurpriseBox.class);
        verify(boxRepository).save(savedBox.capture());
        assertThat(savedBox.getValue().stock()).isEqualTo(5); // 4 + 1 restored

        ArgumentCaptor<Reservation> savedRes = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(savedRes.capture());
        assertThat(savedRes.getValue().status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void cancelReservationsForOrder_expiredReservation_isNoOp_noDoubleRestore() {
        UUID boxId = UUID.randomUUID();
        OrderId orderId = new OrderId(UUID.randomUUID());
        when(reservationRepository.findByOrderId(orderId))
                .thenReturn(List.of(reservation(boxId, orderId, ReservationStatus.EXPIRED)));

        service.cancelReservationsForOrder(orderId);

        verify(boxRepository, never()).save(org.mockito.ArgumentMatchers.any());
        verify(reservationRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void cancelReservationsForOrder_completedReservation_restoresStock() {
        UUID boxId = UUID.randomUUID();
        OrderId orderId = new OrderId(UUID.randomUUID());
        when(reservationRepository.findByOrderId(orderId))
                .thenReturn(List.of(reservation(boxId, orderId, ReservationStatus.COMPLETED)));
        when(boxRepository.findById(new SurpriseBoxId(boxId))).thenReturn(Optional.of(box(boxId, 2)));

        service.cancelReservationsForOrder(orderId);

        ArgumentCaptor<SurpriseBox> savedBox = ArgumentCaptor.forClass(SurpriseBox.class);
        verify(boxRepository).save(savedBox.capture());
        assertThat(savedBox.getValue().stock()).isEqualTo(3);
    }
}
