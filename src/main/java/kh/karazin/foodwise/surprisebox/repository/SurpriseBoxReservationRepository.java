package kh.karazin.foodwise.surprisebox.repository;

import kh.karazin.foodwise.surprisebox.entity.ReservationStatus;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for surprise box reservations.
 */
public interface SurpriseBoxReservationRepository extends JpaRepository<SurpriseBoxReservationEntity, UUID> {

    Optional<SurpriseBoxReservationEntity> findByBoxIdAndProfileIdAndStatus(
            UUID boxId, UUID profileId, ReservationStatus status
    );

    List<SurpriseBoxReservationEntity> findByStatusAndExpiresAtBefore(
            ReservationStatus status, Instant before
    );

    @Modifying
    @Query("UPDATE SurpriseBoxReservationEntity r SET r.status = :status WHERE r.id = :id")
    void updateStatus(@Param("id") UUID id, @Param("status") ReservationStatus status);
}
