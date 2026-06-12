package kh.karazin.foodwise.surprisebox.service;

import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.BoxReservedPayload;
import kh.karazin.foodwise.common.event.payload.StockUpdatedPayload;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.outbox.OutboxPublisher;
import kh.karazin.foodwise.surprisebox.dto.ReservationResponse;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxCreateRequest;
import kh.karazin.foodwise.common.dto.internal.InternalLocationDto;
import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto;
import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto.StoreRef;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.entity.ReservationStatus;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxEntity;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxReservationEntity;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Core service for surprise box operations including geo-based search and reservation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SurpriseBoxService {

    private final SurpriseBoxRepository boxRepository;
    private final SurpriseBoxReservationRepository reservationRepository;
    private final OutboxPublisher outboxPublisher;

    /**
     * Find nearby surprise boxes with available stock.
     */
    @Transactional(readOnly = true)
    public List<SurpriseBoxDto> getSurpriseBoxes(double lat, double lng, double radiusMeters) {
        return boxRepository.findNearbyBoxesWithAvailableStock(lat, lng, radiusMeters)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Get all surprise boxes for a specific store.
     */
    @Transactional(readOnly = true)
    public List<SurpriseBoxDto> getStoreSurpriseBoxes(UUID storeId) {
        return boxRepository.findByStoreId(storeId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Get a single surprise box by ID.
     */
    @Transactional(readOnly = true)
    public SurpriseBoxDto getSurpriseBox(UUID boxId) {
        var box = boxRepository.findById(boxId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId));
        return toDto(box);
    }

    /**
     * Internal-lane lookup for {@code GET /internal/surprise-boxes/{id}} per
     * ADR 0010. Excludes {@code pickup} window, {@code description},
     * {@code retailPrice}, {@code rating}, {@code category} — fields not
     * consumed by order-service.
     */
    @Transactional(readOnly = true)
    public InternalSurpriseBoxDto getSurpriseBoxForInternal(UUID boxId) {
        var box = boxRepository.findById(boxId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId));
        return toInternalDto(box);
    }

    /**
     * Get recommended surprise boxes for a store.
     */
    @Transactional(readOnly = true)
    public List<SurpriseBoxDto> getRecommended(UUID storeId) {
        return boxRepository.findByStoreIdAndRecommendedTrue(storeId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Reserve a surprise box for a profile.
     * Uses REPEATABLE_READ isolation to prevent double-booking race conditions.
     */
    @Transactional
    public ReservationResponse reserveSurpriseBox(UUID boxId, UUID profileId) {
        var box = boxRepository.findById(boxId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId));

        // Check for existing active reservation
        var existing = reservationRepository.findByBoxIdAndProfileIdAndStatus(
                boxId, profileId, ReservationStatus.ACTIVE);
        if (existing.isPresent()) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.DUPLICATE_REQUEST, "Active reservation already exists for this box");
        }

        // Atomically decrement stock
        int updated = boxRepository.decrementStockForAvailableBox(boxId);
        if (updated == 0) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.RESOURCE_UNAVAILABLE, "No stock available for surprise box: " + boxId);
        }

        // Create reservation (expires in 15 minutes)
        Instant expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES);
        var reservation = SurpriseBoxReservationEntity.builder()
                .box(box)
                .profileId(profileId)
                .status(ReservationStatus.ACTIVE)
                .expiresAt(expiresAt)
                .build();
        reservation = reservationRepository.save(reservation);

        int previousStock = box.getStock();
        int newStock = previousStock - 1;

        // Publish surprise-box.reserved event
        outboxPublisher.saveEvent(
                EventTopics.SURPRISE_BOX_RESERVED,
                boxId.toString(),
                EventTopics.SURPRISE_BOX_RESERVED,
                new BoxReservedPayload(
                        reservation.getId(),
                        boxId,
                        null,
                        profileId,
                        1,
                        expiresAt
                ),
                reservation.getId()
        );

        // Publish surprise-box.stock-updated event
        outboxPublisher.saveEvent(
                EventTopics.SURPRISE_BOX_STOCK_UPDATED,
                boxId.toString(),
                EventTopics.SURPRISE_BOX_STOCK_UPDATED,
                new StockUpdatedPayload(boxId, box.getStoreId(), newStock, previousStock),
                reservation.getId()
        );

        log.info("Reserved surprise box {} for profile {}, reservation {}", boxId, profileId, reservation.getId());

        return new ReservationResponse(
                reservation.getId(),
                boxId,
                profileId,
                reservation.getStatus().name(),
                expiresAt
        );
    }

    /**
     * Get the entity directly (for internal use).
     */
    @Transactional(readOnly = true)
    public SurpriseBoxEntity getEntity(UUID boxId) {
        return boxRepository.findById(boxId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId));
    }

    /**
     * Create a new surprise box (admin/seed endpoint).
     * Store fields (storeName/storeLat/storeLng) are denormalized from the request — no
     * cross-service call to store-service is made here.
     */
    @Transactional
    public SurpriseBoxDto createBox(SurpriseBoxCreateRequest request) {
        var entity = SurpriseBoxEntity.builder()
                .storeId(request.storeId())
                .storeName(request.storeName())
                .storeLat(request.storeLat())
                .storeLng(request.storeLng())
                .title(request.title())
                .description(request.description())
                .price(request.price())
                .retailPrice(request.retailPrice())
                .imageUrl(request.imageUrl())
                .pickupFrom(request.pickupFrom())
                .pickupTo(request.pickupTo())
                .stock(request.stock() != null ? request.stock() : 0)
                .deliveryAvailable(request.deliveryAvailable() != null ? request.deliveryAvailable() : false)
                .rating(request.rating())
                .recommended(request.recommended() != null ? request.recommended() : false)
                .category(request.category())
                .build();

        var saved = boxRepository.save(entity);
        log.info("Created surprise box {} for store {}", saved.getId(), saved.getStoreId());
        return toDto(saved);
    }

    /**
     * Decrement stock (for internal calls from order service).
     */
    @Transactional
    public void decrementStock(UUID boxId) {
        int updated = boxRepository.decrementStockForAvailableBox(boxId);
        if (updated == 0) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.RESOURCE_UNAVAILABLE, "No stock available for surprise box: " + boxId);
        }
    }

    private SurpriseBoxDto toDto(SurpriseBoxEntity box) {
        return new SurpriseBoxDto(
                box.getId(),
                box.getTitle(),
                box.getDescription(),
                box.getPrice(),
                box.getRetailPrice(),
                box.getDiscountPercentage(),
                box.getImageUrl(),
                new SurpriseBoxDto.PickupDto(box.getPickupFrom(), box.getPickupTo()),
                box.getStock(),
                box.getDeliveryAvailable(),
                box.getRating(),
                box.getRecommended(),
                box.getCategory(),
                new SurpriseBoxDto.StoreInfoDto(box.getStoreId(), box.getStoreName()),
                new SurpriseBoxDto.LocationDto(box.getStoreLat(), box.getStoreLng())
        );
    }

    /**
     * Maps to the typed internal wire DTO per ADR 0010.
     */
    private InternalSurpriseBoxDto toInternalDto(SurpriseBoxEntity box) {
        InternalLocationDto location = (box.getStoreLat() != null && box.getStoreLng() != null)
                ? new InternalLocationDto(box.getStoreLat(), box.getStoreLng())
                : null;
        return new InternalSurpriseBoxDto(
                box.getId(),
                box.getTitle(),
                box.getPrice(),
                box.getStock(),
                box.getImageUrl(),
                new StoreRef(box.getStoreId(), box.getStoreName()),
                location
        );
    }
}
