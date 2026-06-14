package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.common.validation.SafeUrl;

import java.time.LocalTime;
import java.util.UUID;

/**
 * Admin request for creating a surprise box. Caller supplies denormalized store
 * fields (storeName, storeLat, storeLng) explicitly — no cross-service call to
 * store-service is made on the write path. This keeps the seed flow deterministic
 * and dependency-free.
 */
public record SurpriseBoxCreateRequest(
        @NotBlank
        @Size(max = 200)
        String title,

        @Size(max = 2000)
        String description,

        @NotNull
        @Valid
        Money price,

        @Valid
        Money retailPrice,

        @SafeUrl
        @Size(max = 1024)
        String imageUrl,

        @NotNull
        UUID storeId,

        @NotBlank
        @Size(max = 200)
        String storeName,

        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        Double storeLat,

        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        Double storeLng,

        LocalTime pickupFrom,

        LocalTime pickupTo,

        @Min(0)
        @Max(10_000)
        Integer stock,

        Boolean deliveryAvailable,

        @DecimalMin("0.0")
        @DecimalMax("5.0")
        Double rating,

        Boolean recommended,

        @Size(max = 64)
        String category
) {

    /**
     * Cross-field check: price must be strictly positive (Money itself only forbids negatives).
     */
    @AssertTrue(message = "price must be greater than zero")
    public boolean isPricePositive() {
        return price == null || price.amountMinor() > 0;
    }

    /**
     * Cross-field check: retailPrice (when present) must be in the same currency as price and
     * greater than or equal to price.
     */
    @AssertTrue(message = "retailPrice must be in the same currency as price and >= price")
    public boolean isRetailPriceConsistent() {
        if (retailPrice == null || price == null) {
            return true;
        }
        return retailPrice.currency().equals(price.currency())
                && retailPrice.amountMinor() >= price.amountMinor();
    }

    /**
     * Cross-field check: pickup window is either fully absent or fully present with from < to.
     */
    @AssertTrue(message = "pickupFrom and pickupTo must both be set, with pickupFrom strictly before pickupTo")
    public boolean isPickupWindowValid() {
        if (pickupFrom == null && pickupTo == null) {
            return true;
        }
        if (pickupFrom == null || pickupTo == null) {
            return false;
        }
        return pickupFrom.isBefore(pickupTo);
    }
}
