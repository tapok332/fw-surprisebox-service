package kh.karazin.foodwise.surprisebox.application.port.out;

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

    Reservation save(Reservation reservation);
}
