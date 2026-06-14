package kh.karazin.foodwise.surprisebox.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of the store a {@link SurpriseBox} belongs to. Foreign reference
 * owned by store-service; carried here for denormalised reads and events.
 */
public record StoreId(UUID value) {

    public StoreId {
        Objects.requireNonNull(value, "value");
    }
}
