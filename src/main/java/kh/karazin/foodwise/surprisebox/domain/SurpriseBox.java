package kh.karazin.foodwise.surprisebox.domain;

import kh.karazin.foodwise.common.money.Money;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Surprise box aggregate root with denormalised store data for geo queries.
 *
 * <p>Stock has two mutation paths with deliberately different concurrency
 * semantics, both preserved from the pre-hexagonal service:
 * <ul>
 *   <li><b>Reserve</b> — decrement is oversell-safe and performed atomically at
 *       the persistence boundary (a conditional {@code UPDATE ... WHERE stock > 0}),
 *       not in memory, so two concurrent reservations can never both succeed on the
 *       last unit. The aggregate is therefore <em>not</em> mutated on reserve.</li>
 *   <li><b>Restore</b> — {@link #restoreStock(int)} increments in memory when a
 *       reservation expires or an order is cancelled; the persistence adapter then
 *       writes the new value.</li>
 * </ul>
 *
 * <p>Audit timestamps ({@code created_at}/{@code updated_at}) are persistence
 * metadata never surfaced through any DTO, so they live only on the JPA entity.
 */
public class SurpriseBox {

    /** Null until persisted; assigned by the persistence adapter. */
    private final SurpriseBoxId id;
    private final StoreId storeId;
    private final String storeName;
    private final Double storeLat;
    private final Double storeLng;
    private final String title;
    private final String description;
    private final Money price;
    private final Money retailPrice;
    private final String imageUrl;
    private final LocalTime pickupFrom;
    private final LocalTime pickupTo;
    private final boolean deliveryAvailable;
    private final Double rating;
    private final boolean recommended;
    private final String category;

    private int stock;

    private SurpriseBox(SurpriseBoxId id, StoreId storeId, String storeName, Double storeLat, Double storeLng,
                        String title, String description, Money price, Money retailPrice, String imageUrl,
                        LocalTime pickupFrom, LocalTime pickupTo, int stock, boolean deliveryAvailable,
                        Double rating, boolean recommended, String category) {
        this.id = id;
        this.storeId = Objects.requireNonNull(storeId, "storeId");
        this.storeName = storeName;
        this.storeLat = storeLat;
        this.storeLng = storeLng;
        this.title = Objects.requireNonNull(title, "title");
        this.description = description;
        this.price = Objects.requireNonNull(price, "price");
        this.retailPrice = retailPrice;
        this.imageUrl = imageUrl;
        this.pickupFrom = pickupFrom;
        this.pickupTo = pickupTo;
        this.stock = stock;
        this.deliveryAvailable = deliveryAvailable;
        this.rating = rating;
        this.recommended = recommended;
        this.category = category;
    }

    /**
     * Creates a new surprise box from denormalised store data. {@code stock},
     * {@code deliveryAvailable} and {@code recommended} default to {@code 0}/false
     * when not supplied.
     */
    public static SurpriseBox create(StoreId storeId, String storeName, Double storeLat, Double storeLng,
                                     String title, String description, Money price, Money retailPrice,
                                     String imageUrl, LocalTime pickupFrom, LocalTime pickupTo,
                                     Integer stock, Boolean deliveryAvailable, Double rating,
                                     Boolean recommended, String category) {
        return new SurpriseBox(null, storeId, storeName, storeLat, storeLng, title, description, price,
                retailPrice, imageUrl, pickupFrom, pickupTo,
                stock != null ? stock : 0,
                deliveryAvailable != null && deliveryAvailable,
                rating,
                recommended != null && recommended,
                category);
    }

    /** Restores a persisted surprise box; used by the persistence adapter. */
    public static SurpriseBox restore(SurpriseBoxId id, StoreId storeId, String storeName,
                                      Double storeLat, Double storeLng, String title, String description,
                                      Money price, Money retailPrice, String imageUrl,
                                      LocalTime pickupFrom, LocalTime pickupTo, int stock,
                                      boolean deliveryAvailable, Double rating, boolean recommended,
                                      String category) {
        Objects.requireNonNull(id, "id");
        return new SurpriseBox(id, storeId, storeName, storeLat, storeLng, title, description, price,
                retailPrice, imageUrl, pickupFrom, pickupTo, stock, deliveryAvailable, rating,
                recommended, category);
    }

    // ─── commands ───────────────────────────────────────────────────────────

    /** Returns {@code qty} units to stock (reservation expiry / order cancellation). */
    public void restoreStock(int qty) {
        this.stock += qty;
    }

    // ─── queries ────────────────────────────────────────────────────────────

    /** Discount percentage of price vs retail price (0 when no retail price). */
    public int discountPercentage() {
        if (retailPrice == null || retailPrice.amountMinor() == 0 || price == null) {
            return 0;
        }
        return Math.max(0, (int) Math.round(
                (1.0 - (double) price.amountMinor() / retailPrice.amountMinor()) * 100));
    }

    // ─── accessors ──────────────────────────────────────────────────────────

    public SurpriseBoxId id() {
        return id;
    }

    public StoreId storeId() {
        return storeId;
    }

    public String storeName() {
        return storeName;
    }

    public Double storeLat() {
        return storeLat;
    }

    public Double storeLng() {
        return storeLng;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public Money price() {
        return price;
    }

    public Money retailPrice() {
        return retailPrice;
    }

    public String imageUrl() {
        return imageUrl;
    }

    public LocalTime pickupFrom() {
        return pickupFrom;
    }

    public LocalTime pickupTo() {
        return pickupTo;
    }

    public int stock() {
        return stock;
    }

    public boolean deliveryAvailable() {
        return deliveryAvailable;
    }

    public Double rating() {
        return rating;
    }

    public boolean recommended() {
        return recommended;
    }

    public String category() {
        return category;
    }
}
