package kh.karazin.foodwise.surprisebox.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Reservation aggregate linking a profile to a surprise box.
 *
 * <p>The reservation window is a business rule owned here: {@link #open} mints a
 * fresh ACTIVE reservation that expires {@value #RESERVATION_MINUTES} minutes
 * out. Status transitions ({@link #expire()}, {@link #complete()},
 * {@link #cancel()}) move the reservation out of ACTIVE.
 */
public class Reservation {

    /** How long a freshly opened reservation stays valid. */
    public static final int RESERVATION_MINUTES = 15;

    /** Null until persisted; assigned by the persistence adapter. */
    private final ReservationId id;
    private final SurpriseBoxId boxId;
    private final ProfileId profileId;
    private final Instant expiresAt;

    private ReservationStatus status;

    private Reservation(ReservationId id, SurpriseBoxId boxId, ProfileId profileId,
                        ReservationStatus status, Instant expiresAt) {
        this.id = id;
        this.boxId = Objects.requireNonNull(boxId, "boxId");
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.status = Objects.requireNonNull(status, "status");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    /** Opens a new ACTIVE reservation expiring {@value #RESERVATION_MINUTES} minutes from now. */
    public static Reservation open(SurpriseBoxId boxId, ProfileId profileId) {
        Instant expiresAt = Instant.now().plus(RESERVATION_MINUTES, ChronoUnit.MINUTES);
        return new Reservation(null, boxId, profileId, ReservationStatus.ACTIVE, expiresAt);
    }

    /** Restores a persisted reservation; used by the persistence adapter. */
    public static Reservation restore(ReservationId id, SurpriseBoxId boxId, ProfileId profileId,
                                      ReservationStatus status, Instant expiresAt) {
        Objects.requireNonNull(id, "id");
        return new Reservation(id, boxId, profileId, status, expiresAt);
    }

    // ─── commands ───────────────────────────────────────────────────────────

    public void expire() {
        this.status = ReservationStatus.EXPIRED;
    }

    public void complete() {
        this.status = ReservationStatus.COMPLETED;
    }

    public void cancel() {
        this.status = ReservationStatus.CANCELLED;
    }

    // ─── queries ────────────────────────────────────────────────────────────

    public boolean belongsTo(ProfileId caller) {
        return profileId.equals(caller);
    }

    // ─── accessors ──────────────────────────────────────────────────────────

    public ReservationId id() {
        return id;
    }

    public SurpriseBoxId boxId() {
        return boxId;
    }

    public ProfileId profileId() {
        return profileId;
    }

    public ReservationStatus status() {
        return status;
    }

    public Instant expiresAt() {
        return expiresAt;
    }
}
