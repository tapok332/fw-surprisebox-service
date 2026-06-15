package kh.karazin.foodwise.surprisebox.application.usecase;

import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.surprisebox.application.port.in.CreateSurpriseBoxCommand;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.application.port.out.ReservationRepository;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxEventPublisher;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Application service for surprise box queries, reservation and admin
 * operations. Oversell safety for {@link #reserve} comes from the atomic
 * conditional decrement on the {@link SurpriseBoxRepository} port, not an
 * in-memory check — preserving the pre-hexagonal concurrency guarantee.
 */
@Slf4j
@Service
@RequiredArgsConstructor
class SurpriseBoxService implements SurpriseBoxUseCase {

    private final SurpriseBoxRepository boxRepository;
    private final ReservationRepository reservationRepository;
    private final SurpriseBoxEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<SurpriseBox> findNearby(double lat, double lng, double radiusMeters) {
        return boxRepository.findNearbyAvailable(lat, lng, radiusMeters);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurpriseBox> findByStore(StoreId storeId) {
        return boxRepository.findByStore(storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public SurpriseBox getById(SurpriseBoxId boxId) {
        return boxRepository.findById(boxId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId.value()));
    }

    @Override
    @Transactional
    public Reservation reserve(SurpriseBoxId boxId, ProfileId profileId) {
        SurpriseBox box = getById(boxId);

        if (reservationRepository.findActiveByBoxAndProfile(boxId, profileId).isPresent()) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.DUPLICATE_REQUEST, "Active reservation already exists for this box");
        }

        return decrementAndReserve(box, Reservation.open(boxId, profileId), profileId);
    }

    @Override
    @Transactional
    public Reservation reserveForOrder(SurpriseBoxId boxId, ProfileId profileId, OrderId orderId) {
        // No profile-scoped duplicate guard: each order holds its own unit, so a
        // profile may legitimately have several order-linked reservations for a box.
        SurpriseBox box = getById(boxId);
        return decrementAndReserve(box, Reservation.openForOrder(boxId, profileId, orderId), profileId);
    }

    /**
     * Shared oversell-safe reserve path: atomic conditional decrement (the real
     * concurrency guard lives in the port's native UPDATE), then persist the
     * reservation and publish {@code surprise-box.reserved} carrying the
     * reservation's order id (or null for standalone).
     */
    private Reservation decrementAndReserve(SurpriseBox box, Reservation reservation, ProfileId profileId) {
        SurpriseBoxId boxId = box.id();
        if (!boxRepository.decrementStockIfAvailable(boxId)) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.RESOURCE_UNAVAILABLE, "No stock available for surprise box: " + boxId.value());
        }

        Reservation saved = reservationRepository.save(reservation);

        int previousStock = box.stock();
        int newStock = previousStock - 1;
        eventPublisher.boxReserved(saved, box.storeId(), previousStock, newStock);

        log.info("Reserved surprise box {} for profile {}, reservation {}{}",
                boxId.value(), profileId.value(), saved.id().value(),
                saved.orderId().map(o -> " (order " + o.value() + ")").orElse(""));
        return saved;
    }

    @Override
    @Transactional
    public SurpriseBox createBox(CreateSurpriseBoxCommand command) {
        SurpriseBox box = SurpriseBox.create(
                command.storeId(),
                command.storeName(),
                command.storeLat(),
                command.storeLng(),
                command.title(),
                command.description(),
                command.price(),
                command.retailPrice(),
                command.imageUrl(),
                command.pickupFrom(),
                command.pickupTo(),
                command.stock(),
                command.deliveryAvailable(),
                command.rating(),
                command.recommended(),
                command.category());
        SurpriseBox saved = boxRepository.save(box);
        log.info("Created surprise box {} for store {}", saved.id().value(), saved.storeId().value());
        return saved;
    }
}
