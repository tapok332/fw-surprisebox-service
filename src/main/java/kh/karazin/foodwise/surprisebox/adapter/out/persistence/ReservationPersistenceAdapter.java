package kh.karazin.foodwise.surprisebox.adapter.out.persistence;

import kh.karazin.foodwise.surprisebox.application.port.out.ReservationRepository;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.ReservationId;
import kh.karazin.foodwise.surprisebox.domain.ReservationStatus;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Persistence adapter implementing the {@link ReservationRepository} outbound
 * port. Maps between the {@link Reservation} aggregate and the JPA model; the
 * box association is resolved via a JPA reference so no extra load is needed when
 * creating a reservation.
 */
@Component
@RequiredArgsConstructor
class ReservationPersistenceAdapter implements ReservationRepository {

    private final SurpriseBoxReservationJpaRepository reservationJpaRepository;
    private final SurpriseBoxJpaRepository boxJpaRepository;

    @Override
    public Optional<Reservation> findActiveByBoxAndProfile(SurpriseBoxId boxId, ProfileId profileId) {
        return reservationJpaRepository
                .findByBoxIdAndProfileIdAndStatus(boxId.value(), profileId.value(), ReservationStatus.ACTIVE)
                .map(ReservationPersistenceAdapter::toDomain);
    }

    @Override
    public List<Reservation> findActiveExpiringBefore(Instant before) {
        return reservationJpaRepository
                .findByStatusAndExpiresAtBefore(ReservationStatus.ACTIVE, before).stream()
                .map(ReservationPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public List<Reservation> findByOrderId(OrderId orderId) {
        return reservationJpaRepository.findByOrderId(orderId.value()).stream()
                .map(ReservationPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public Reservation save(Reservation reservation) {
        SurpriseBoxReservationEntity entity =
                reservation.id() == null ? newEntity(reservation) : reconcile(reservation);
        return toDomain(reservationJpaRepository.save(entity));
    }

    private SurpriseBoxReservationEntity newEntity(Reservation reservation) {
        return SurpriseBoxReservationEntity.builder()
                .box(boxJpaRepository.getReferenceById(reservation.boxId().value()))
                .profileId(reservation.profileId().value())
                .orderId(reservation.orderId().map(OrderId::value).orElse(null))
                .status(reservation.status())
                .expiresAt(reservation.expiresAt())
                .build();
    }

    /**
     * Writes the aggregate's mutable state ({@code status}) onto the managed
     * entity; {@code updatedAt} is managed by Hibernate's {@code @UpdateTimestamp}.
     */
    private SurpriseBoxReservationEntity reconcile(Reservation reservation) {
        SurpriseBoxReservationEntity entity = reservationJpaRepository.findById(reservation.id().value())
                .orElseThrow(() -> new IllegalStateException(
                        "Reservation disappeared during transaction: " + reservation.id().value()));
        entity.setStatus(reservation.status());
        return entity;
    }

    private static Reservation toDomain(SurpriseBoxReservationEntity entity) {
        OrderId orderId = entity.getOrderId() == null ? null : new OrderId(entity.getOrderId());
        return Reservation.restore(
                new ReservationId(entity.getId()),
                new SurpriseBoxId(entity.getBox().getId()),
                new ProfileId(entity.getProfileId()),
                orderId,
                entity.getStatus(),
                entity.getExpiresAt());
    }
}
