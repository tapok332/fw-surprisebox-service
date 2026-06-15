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

    @Test
    void open_hasNoOrderLink() {
        assertThat(open().orderId()).isEmpty();
    }

    @Test
    void openForOrder_startsActive_withOrderLink_andFifteenMinuteWindow() {
        OrderId orderId = new OrderId(UUID.randomUUID());
        Reservation reservation = Reservation.openForOrder(
                new SurpriseBoxId(UUID.randomUUID()), new ProfileId(UUID.randomUUID()), orderId);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(reservation.orderId()).contains(orderId);
        assertThat(reservation.expiresAt())
                .isAfterOrEqualTo(Instant.now().plus(Reservation.RESERVATION_MINUTES, ChronoUnit.MINUTES).minusSeconds(5));
    }

    @Test
    void holdsStock_trueWhileActiveOrCompleted_falseOnceReleased() {
        Reservation active = open();
        assertThat(active.holdsStock()).isTrue();

        Reservation completed = open();
        completed.complete();
        assertThat(completed.holdsStock()).isTrue();

        Reservation expired = open();
        expired.expire();
        assertThat(expired.holdsStock()).isFalse();

        Reservation cancelled = open();
        cancelled.cancel();
        assertThat(cancelled.holdsStock()).isFalse();
    }
}
