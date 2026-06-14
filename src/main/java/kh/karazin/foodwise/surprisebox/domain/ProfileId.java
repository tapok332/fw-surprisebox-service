package kh.karazin.foodwise.surprisebox.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of the profile that holds a {@link Reservation}.
 */
public record ProfileId(UUID value) {

    public ProfileId {
        Objects.requireNonNull(value, "value");
    }
}
