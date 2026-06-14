package kh.karazin.foodwise.surprisebox.adapter.out.persistence;

import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Persistence adapter implementing the {@link SurpriseBoxRepository} outbound
 * port. Maps between the {@link SurpriseBox} aggregate and the JPA model; the
 * domain never sees JPA types.
 *
 * <p>{@link #decrementStockIfAvailable} delegates to a conditional native UPDATE
 * so the oversell guard stays atomic across transactions.
 */
@Component
@RequiredArgsConstructor
class SurpriseBoxPersistenceAdapter implements SurpriseBoxRepository {

    private final SurpriseBoxJpaRepository boxJpaRepository;

    @Override
    public Optional<SurpriseBox> findById(SurpriseBoxId boxId) {
        return boxJpaRepository.findById(boxId.value()).map(SurpriseBoxPersistenceAdapter::toDomain);
    }

    @Override
    public List<SurpriseBox> findNearbyAvailable(double lat, double lng, double radiusMeters) {
        return boxJpaRepository.findNearbyBoxesWithAvailableStock(lat, lng, radiusMeters).stream()
                .map(SurpriseBoxPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public List<SurpriseBox> findByStore(StoreId storeId) {
        return boxJpaRepository.findByStoreId(storeId.value()).stream()
                .map(SurpriseBoxPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public boolean decrementStockIfAvailable(SurpriseBoxId boxId) {
        return boxJpaRepository.decrementStockForAvailableBox(boxId.value()) > 0;
    }

    @Override
    public SurpriseBox save(SurpriseBox box) {
        SurpriseBoxEntity entity = box.id() == null ? newEntity(box) : reconcile(box);
        return toDomain(boxJpaRepository.save(entity));
    }

    private static SurpriseBoxEntity newEntity(SurpriseBox box) {
        return SurpriseBoxEntity.builder()
                .storeId(box.storeId().value())
                .storeName(box.storeName())
                .storeLat(box.storeLat())
                .storeLng(box.storeLng())
                .title(box.title())
                .description(box.description())
                .price(box.price())
                .retailPrice(box.retailPrice())
                .imageUrl(box.imageUrl())
                .pickupFrom(box.pickupFrom())
                .pickupTo(box.pickupTo())
                .stock(box.stock())
                .deliveryAvailable(box.deliveryAvailable())
                .rating(box.rating())
                .recommended(box.recommended())
                .category(box.category())
                .build();
    }

    /**
     * Writes the aggregate's mutable state ({@code stock}) onto the managed entity.
     * All other fields are set once at creation; {@code updatedAt} is managed by
     * Hibernate's {@code @UpdateTimestamp}.
     */
    private SurpriseBoxEntity reconcile(SurpriseBox box) {
        SurpriseBoxEntity entity = boxJpaRepository.findById(box.id().value())
                .orElseThrow(() -> new IllegalStateException(
                        "Surprise box disappeared during transaction: " + box.id().value()));
        entity.setStock(box.stock());
        return entity;
    }

    private static SurpriseBox toDomain(SurpriseBoxEntity entity) {
        return SurpriseBox.restore(
                new SurpriseBoxId(entity.getId()),
                new StoreId(entity.getStoreId()),
                entity.getStoreName(),
                entity.getStoreLat(),
                entity.getStoreLng(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getPrice(),
                entity.getRetailPrice(),
                entity.getImageUrl(),
                entity.getPickupFrom(),
                entity.getPickupTo(),
                entity.getStock() != null ? entity.getStock() : 0,
                Boolean.TRUE.equals(entity.getDeliveryAvailable()),
                entity.getRating(),
                Boolean.TRUE.equals(entity.getRecommended()),
                entity.getCategory());
    }
}
