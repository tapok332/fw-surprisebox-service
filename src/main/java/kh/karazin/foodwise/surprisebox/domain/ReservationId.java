package kh.karazin.foodwise.surprisebox.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of a {@link Reservation} aggregate.
 */
public record ReservationId(UUID value) {

    public ReservationId {
        Objects.requireNonNull(value, "value");
    }
}
