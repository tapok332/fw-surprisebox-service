package kh.karazin.foodwise.surprisebox.application.port.in;

import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;

/**
 * Inbound port for reservation lifecycle transitions driven by the scheduler and
 * by inbound order events.
 */
public interface ReservationLifecycleUseCase {

    /** Expires ACTIVE reservations past their deadline and restores their stock. */
    void expireOverdueReservations();

    /** Marks the profile's active reservations COMPLETED (order completed). */
    void completeReservationsForProfile(ProfileId profileId);

    /**
     * Cancels the order's reservations and restores their stock — exactly once
     * per reservation. A reservation that already released its stock (EXPIRED, or
     * a redelivered cancel) is a no-op, so the expiry → order-cancel loop cannot
     * double-restore (ADR 0015).
     */
    void cancelReservationsForOrder(OrderId orderId);
}
