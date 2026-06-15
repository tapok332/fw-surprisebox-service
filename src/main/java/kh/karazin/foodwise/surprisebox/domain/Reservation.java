package kh.karazin.foodwise.surprisebox.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * Reservation aggregate linking a profile to a surprise box, optionally to an
 * order (ADR 0015).
 *
 * <p>The reservation window is a business rule owned here: {@link #open} and
 * {@link #openForOrder} mint a fresh ACTIVE reservation that expires
 * {@value #RESERVATION_MINUTES} minutes out. Status transitions
 * ({@link #expire()}, {@link #complete()}, {@link #cancel()}) move the
 * reservation out of ACTIVE.
 *
 * <p>A reservation <em>holds</em> stock while {@link #holdsStock() ACTIVE or
 * COMPLETED} and releases it exactly once when it transitions to EXPIRED or
 * CANCELLED — the single source of stock restoration (ADR 0015).
 */
public class Reservation {

    /** How long a freshly opened reservation stays valid. */
    public static final int RESERVATION_MINUTES = 15;

    /** Null until persisted; assigned by the persistence adapter. */
    private final ReservationId id;
    private final SurpriseBoxId boxId;
    private final ProfileId profileId;
    /** Null for standalone (profile-scoped) reservations; set for order-linked ones. */
    private final OrderId orderId;
    private final Instant expiresAt;

    private ReservationStatus status;

    private Reservation(ReservationId id, SurpriseBoxId boxId, ProfileId profileId, OrderId orderId,
                        ReservationStatus status, Instant expiresAt) {
        this.id = id;
        this.boxId = Objects.requireNonNull(boxId, "boxId");
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.orderId = orderId;
        this.status = Objects.requireNonNull(status, "status");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    /**
     * Opens a new standalone ACTIVE reservation (no order link) expiring
     * {@value #RESERVATION_MINUTES} minutes from now.
     */
    public static Reservation open(SurpriseBoxId boxId, ProfileId profileId) {
        return new Reservation(null, boxId, profileId, null,
                ReservationStatus.ACTIVE, defaultExpiry());
    }

    /**
     * Opens a new order-linked ACTIVE reservation expiring
     * {@value #RESERVATION_MINUTES} minutes from now. The order owns this hold;
     * expiry cancels the order (ADR 0015).
     */
    public static Reservation openForOrder(SurpriseBoxId boxId, ProfileId profileId, OrderId orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return new Reservation(null, boxId, profileId, orderId,
                ReservationStatus.ACTIVE, defaultExpiry());
    }

    /** Restores a persisted reservation; used by the persistence adapter. */
    public static Reservation restore(ReservationId id, SurpriseBoxId boxId, ProfileId profileId,
                                      OrderId orderId, ReservationStatus status, Instant expiresAt) {
        Objects.requireNonNull(id, "id");
        return new Reservation(id, boxId, profileId, orderId, status, expiresAt);
    }

    private static Instant defaultExpiry() {
        return Instant.now().plus(RESERVATION_MINUTES, ChronoUnit.MINUTES);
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

    /**
     * Whether the reservation currently holds a unit of stock. ACTIVE and
     * COMPLETED hold; EXPIRED and CANCELLED have already released it. Used to
     * keep stock restoration single-sourced (ADR 0015).
     */
    public boolean holdsStock() {
        return status == ReservationStatus.ACTIVE || status == ReservationStatus.COMPLETED;
    }

    // ─── accessors ──────────────────────────────────────────────────────────

    public ReservationId id() {
        return id;
    }

    /** The owning order, or empty for a standalone reservation. */
    public Optional<OrderId> orderId() {
        return Optional.ofNullable(orderId);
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
