package kh.karazin.foodwise.surprisebox.repository;

import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * Repository for surprise box operations including geo-spatial queries.
 */
public interface SurpriseBoxRepository extends JpaRepository<SurpriseBoxEntity, UUID> {

    /**
     * Find nearby surprise boxes with available stock using earth_distance extension.
     * Returns boxes within the given radius (in meters) from the specified coordinates.
     */
    @Query(value = """
            SELECT * FROM surprise_boxes
            WHERE stock > 0
              AND store_lat IS NOT NULL
              AND store_lng IS NOT NULL
              AND earth_distance(
                    ll_to_earth(store_lat, store_lng),
                    ll_to_earth(:lat, :lng)
                  ) <= :radiusMeters
            ORDER BY earth_distance(
                    ll_to_earth(store_lat, store_lng),
                    ll_to_earth(:lat, :lng)
                  )
            """, nativeQuery = true)
    List<SurpriseBoxEntity> findNearbyBoxesWithAvailableStock(
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radiusMeters") double radiusMeters
    );

    /**
     * Atomically decrement stock for a box that has available stock.
     * Returns 1 if successful, 0 if no stock available.
     */
    @Modifying
    @Query(value = """
            UPDATE surprise_boxes
            SET stock = stock - 1, updated_at = NOW()
            WHERE id = :boxId AND stock > 0
            """, nativeQuery = true)
    int decrementStockForAvailableBox(@Param("boxId") UUID boxId);

    List<SurpriseBoxEntity> findByStoreId(UUID storeId);

    List<SurpriseBoxEntity> findByStoreIdAndRecommendedTrue(UUID storeId);
}
