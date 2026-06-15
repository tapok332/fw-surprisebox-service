package kh.karazin.foodwise.surprisebox.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of the order an order-linked {@link Reservation} belongs to
 * (ADR 0015). Standalone reservations carry no order id.
 */
public record OrderId(UUID value) {

    public OrderId {
        Objects.requireNonNull(value, "value");
    }
}
