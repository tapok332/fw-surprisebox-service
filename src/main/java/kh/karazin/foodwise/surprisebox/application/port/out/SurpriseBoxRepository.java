package kh.karazin.foodwise.surprisebox.application.port.out;

import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for surprise box persistence.
 */
public interface SurpriseBoxRepository {

    Optional<SurpriseBox> findById(SurpriseBoxId boxId);

    /** Boxes with available stock within {@code radiusMeters} of the coordinates, nearest first. */
    List<SurpriseBox> findNearbyAvailable(double lat, double lng, double radiusMeters);

    List<SurpriseBox> findByStore(StoreId storeId);

    /**
     * Atomically decrements stock for a box that still has stock. Oversell-safe:
     * concurrent callers on the last unit cannot both succeed.
     *
     * @return {@code true} if a unit was decremented, {@code false} if no stock
     */
    boolean decrementStockIfAvailable(SurpriseBoxId boxId);

    SurpriseBox save(SurpriseBox box);
}
