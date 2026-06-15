package kh.karazin.foodwise.surprisebox.application.port.out;

import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Outbound port for reservation persistence.
 */
public interface ReservationRepository {

    Optional<Reservation> findActiveByBoxAndProfile(SurpriseBoxId boxId, ProfileId profileId);

    /** ACTIVE reservations whose {@code expiresAt} is before the given instant. */
    List<Reservation> findActiveExpiringBefore(Instant before);

    /** All reservations linked to the given order (order-scoped compensation, ADR 0015). */
    List<Reservation> findByOrderId(OrderId orderId);

    Reservation save(Reservation reservation);
}
