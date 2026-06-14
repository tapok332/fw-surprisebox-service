package kh.karazin.foodwise.surprisebox.application.port.in;

import kh.karazin.foodwise.surprisebox.domain.ProfileId;

import java.util.List;

/**
 * Inbound port for reservation lifecycle transitions driven by the scheduler and
 * by inbound order events.
 */
public interface ReservationLifecycleUseCase {

    /** Expires ACTIVE reservations past their deadline and restores their stock. */
    void expireOverdueReservations();

    /** Marks the profile's active reservations COMPLETED (order completed). */
    void completeReservationsForProfile(ProfileId profileId);

    /** Restores stock for cancelled items and cancels the profile's active reservations. */
    void restoreStockAndCancelReservations(List<CancelledBoxItem> items, ProfileId profileId);
}
