package kh.karazin.foodwise.surprisebox.application.port.out;

import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;

/**
 * Outbound port for publishing surprise box / reservation events (transactional
 * outbox).
 */
public interface SurpriseBoxEventPublisher {

    /**
     * Emits {@code surprise-box.reserved} and {@code surprise-box.stock-updated}
     * together for a freshly created reservation (both keyed by the reservation).
     */
    void boxReserved(Reservation reservation, StoreId storeId, int previousStock, int newStock);

    /** Emits {@code reservation.expired} for an expired reservation. */
    void reservationExpired(Reservation reservation);
}
