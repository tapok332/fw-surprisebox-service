package kh.karazin.foodwise.surprisebox.application.port.in;

import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.surprisebox.domain.StoreId;

import java.time.LocalTime;

/**
 * Command to create a surprise box. Store fields are denormalised from the
 * request — no cross-service call is made on the write path.
 */
public record CreateSurpriseBoxCommand(
        StoreId storeId,
        String storeName,
        Double storeLat,
        Double storeLng,
        String title,
        String description,
        Money price,
        Money retailPrice,
        String imageUrl,
        LocalTime pickupFrom,
        LocalTime pickupTo,
        Integer stock,
        Boolean deliveryAvailable,
        Double rating,
        Boolean recommended,
        String category
) {}
