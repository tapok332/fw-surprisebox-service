package kh.karazin.foodwise.surprisebox.domain;

/**
 * Lifecycle status of a {@link Reservation}. Persisted as the enum
 * {@link #name()} via {@code @Enumerated(STRING)} on the JPA entity.
 */
public enum ReservationStatus {
    ACTIVE,
    COMPLETED,
    EXPIRED,
    CANCELLED
}
