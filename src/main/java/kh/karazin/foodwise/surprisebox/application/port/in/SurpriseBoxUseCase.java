package kh.karazin.foodwise.surprisebox.application.port.in;

import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;

import java.util.List;

/**
 * Inbound port for surprise box queries, reservation and admin operations.
 */
public interface SurpriseBoxUseCase {

    List<SurpriseBox> findNearby(double lat, double lng, double radiusMeters);

    List<SurpriseBox> findByStore(StoreId storeId);

    /** A single box, or ENTITY_NOT_FOUND. Used by both the public and internal lanes. */
    SurpriseBox getById(SurpriseBoxId boxId);

    /** Reserves a box for a profile, standalone / profile-scoped (oversell-safe). */
    Reservation reserve(SurpriseBoxId boxId, ProfileId profileId);

    /**
     * Reserves a box for an order awaiting payment (oversell-safe). The
     * reservation is order-linked so its expiry can cancel the order (ADR 0015).
     */
    Reservation reserveForOrder(SurpriseBoxId boxId, ProfileId profileId, OrderId orderId);

    SurpriseBox createBox(CreateSurpriseBoxCommand command);
}
