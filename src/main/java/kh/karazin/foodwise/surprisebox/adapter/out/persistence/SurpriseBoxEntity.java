package kh.karazin.foodwise.surprisebox.adapter.out.persistence;

import jakarta.persistence.*;
import kh.karazin.foodwise.common.money.Money;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA mapping of the {@code surprise_boxes} table with denormalised store data
 * for geo queries. Pure persistence model — behavior lives in the
 * {@code domain.SurpriseBox} aggregate.
 */
@Entity
@Table(name = "surprise_boxes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurpriseBoxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_name")
    private String storeName;

    @Column(name = "store_lat")
    private Double storeLat;

    @Column(name = "store_lng")
    private Double storeLng;

    @Column(nullable = false)
    private String title;

    private String description;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amountMinor", column = @Column(name = "price_amount_minor", nullable = false)),
            @AttributeOverride(name = "currency",    column = @Column(name = "price_currency", length = 3, nullable = false))
    })
    private Money price;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amountMinor", column = @Column(name = "retail_price_amount_minor")),
            @AttributeOverride(name = "currency",    column = @Column(name = "retail_price_currency", length = 3))
    })
    private Money retailPrice;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "pickup_from")
    private LocalTime pickupFrom;

    @Column(name = "pickup_to")
    private LocalTime pickupTo;

    @Column(nullable = false)
    @Builder.Default
    private Integer stock = 0;

    @Column(name = "delivery_available", nullable = false)
    @Builder.Default
    private Boolean deliveryAvailable = false;

    private Double rating;

    @Column(nullable = false)
    @Builder.Default
    private Boolean recommended = false;

    private String category;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    /**
     * Discount percentage based on price vs retail price. Kept on the entity for
     * direct persistence-level assertions; the wire mapping uses the equivalent
     * {@code domain.SurpriseBox#discountPercentage()}.
     */
    @Transient
    public Integer getDiscountPercentage() {
        if (retailPrice == null || retailPrice.amountMinor() == 0 || price == null) {
            return 0;
        }
        return Math.max(0, (int) Math.round(
                (1.0 - (double) price.amountMinor() / retailPrice.amountMinor()) * 100));
    }
}
