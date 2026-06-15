package kh.karazin.foodwise.surprisebox.adapter.out.persistence;

import kh.karazin.foodwise.surprisebox.domain.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository for {@link SurpriseBoxReservationEntity}.
 */
public interface SurpriseBoxReservationJpaRepository
        extends JpaRepository<SurpriseBoxReservationEntity, UUID> {

    Optional<SurpriseBoxReservationEntity> findByBoxIdAndProfileIdAndStatus(
            UUID boxId, UUID profileId, ReservationStatus status
    );

    List<SurpriseBoxReservationEntity> findByStatusAndExpiresAtBefore(
            ReservationStatus status, Instant before
    );

    List<SurpriseBoxReservationEntity> findByOrderId(UUID orderId);
}
