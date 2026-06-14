package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import kh.karazin.foodwise.common.money.Money;

import java.time.LocalTime;
import java.util.UUID;

/**
 * Wire shape for surprise box API responses.
 */
public record SurpriseBoxDto(
        UUID id,
        String title,
        String description,
        Money price,
        Money retailPrice,
        Integer discountPercentage,
        String imageUrl,
        PickupDto pickup,
        Integer stock,
        Boolean deliveryAvailable,
        Double rating,
        Boolean recommended,
        String category,
        StoreInfoDto store,
        LocationDto location
) {

    public record PickupDto(
            LocalTime from,
            LocalTime to
    ) {}

    public record LocationDto(
            Double lat,
            Double lng
    ) {}

    public record StoreInfoDto(
            UUID storeId,
            String name
    ) {}
}
