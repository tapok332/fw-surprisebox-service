package kh.karazin.foodwise.surprisebox.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of a {@link SurpriseBox} aggregate.
 */
public record SurpriseBoxId(UUID value) {

    public SurpriseBoxId {
        Objects.requireNonNull(value, "value");
    }
}
