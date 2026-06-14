package kh.karazin.foodwise.surprisebox.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-domain unit tests for the {@link Reservation} aggregate.
 */
class ReservationTest {

    private static Reservation open() {
        return Reservation.open(new SurpriseBoxId(UUID.randomUUID()), new ProfileId(UUID.randomUUID()));
    }

    @Test
    void open_startsActive_withFifteenMinuteWindow() {
        Instant before = Instant.now();
        Reservation reservation = open();

        assertThat(reservation.status()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(reservation.id()).isNull();
        // Expiry is ~15 minutes out (allow a small execution skew).
        assertThat(reservation.expiresAt())
                .isAfterOrEqualTo(before.plus(Reservation.RESERVATION_MINUTES, ChronoUnit.MINUTES).minusSeconds(5))
                .isBeforeOrEqualTo(Instant.now().plus(Reservation.RESERVATION_MINUTES, ChronoUnit.MINUTES).plusSeconds(5));
    }

    @Test
    void expire_movesOutOfActive() {
        Reservation reservation = open();
        reservation.expire();
        assertThat(reservation.status()).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    void complete_movesOutOfActive() {
        Reservation reservation = open();
        reservation.complete();
        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
    }

    @Test
    void cancel_movesOutOfActive() {
        Reservation reservation = open();
        reservation.cancel();
        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void belongsTo_matchesOwningProfile() {
        ProfileId owner = new ProfileId(UUID.randomUUID());
        Reservation reservation = Reservation.open(new SurpriseBoxId(UUID.randomUUID()), owner);

        assertThat(reservation.belongsTo(owner)).isTrue();
        assertThat(reservation.belongsTo(new ProfileId(UUID.randomUUID()))).isFalse();
    }
}
