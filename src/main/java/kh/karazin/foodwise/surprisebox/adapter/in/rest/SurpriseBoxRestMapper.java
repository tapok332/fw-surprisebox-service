package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import kh.karazin.foodwise.common.dto.internal.InternalLocationDto;
import kh.karazin.foodwise.common.dto.internal.InternalReservationDto;
import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto;
import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto.StoreRef;
import kh.karazin.foodwise.surprisebox.application.port.in.CreateSurpriseBoxCommand;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;

/**
 * Maps domain aggregates to REST wire shapes and the create request to a command.
 * Static, stateless.
 */
final class SurpriseBoxRestMapper {

    private SurpriseBoxRestMapper() {
    }

    static SurpriseBoxDto toDto(SurpriseBox box) {
        return new SurpriseBoxDto(
                box.id().value(),
                box.title(),
                box.description(),
                box.price(),
                box.retailPrice(),
                box.discountPercentage(),
                box.imageUrl(),
                new SurpriseBoxDto.PickupDto(box.pickupFrom(), box.pickupTo()),
                box.stock(),
                box.deliveryAvailable(),
                box.rating(),
                box.recommended(),
                box.category(),
                new SurpriseBoxDto.StoreInfoDto(box.storeId().value(), box.storeName()),
                new SurpriseBoxDto.LocationDto(box.storeLat(), box.storeLng()));
    }

    /**
     * Maps to the typed internal wire DTO per ADR 0010 — excludes pickup window,
     * description, retailPrice, rating and category (fields not consumed by
     * order-service).
     */
    static InternalSurpriseBoxDto toInternalDto(SurpriseBox box) {
        InternalLocationDto location = (box.storeLat() != null && box.storeLng() != null)
                ? new InternalLocationDto(box.storeLat(), box.storeLng())
                : null;
        return new InternalSurpriseBoxDto(
                box.id().value(),
                box.title(),
                box.price(),
                box.stock(),
                box.imageUrl(),
                new StoreRef(box.storeId().value(), box.storeName()),
                location);
    }

    /**
     * Internal wire shape for an order-linked reservation (ADR 0010 / 0015).
     * {@code orderId} is always present here — this maps order-driven reservations.
     */
    static InternalReservationDto toInternalReservationDto(Reservation reservation) {
        return new InternalReservationDto(
                reservation.id().value(),
                reservation.boxId().value(),
                reservation.orderId().map(OrderId::value).orElse(null),
                reservation.expiresAt());
    }

    static ReservationResponse toReservationResponse(Reservation reservation) {
        return new ReservationResponse(
                reservation.id().value(),
                reservation.boxId().value(),
                reservation.profileId().value(),
                reservation.status().name(),
                reservation.expiresAt());
    }

    static CreateSurpriseBoxCommand toCommand(SurpriseBoxCreateRequest request) {
        return new CreateSurpriseBoxCommand(
                new StoreId(request.storeId()),
                request.storeName(),
                request.storeLat(),
                request.storeLng(),
                request.title(),
                request.description(),
                request.price(),
                request.retailPrice(),
                request.imageUrl(),
                request.pickupFrom(),
                request.pickupTo(),
                request.stock(),
                request.deliveryAvailable(),
                request.rating(),
                request.recommended(),
                request.category());
    }
}
