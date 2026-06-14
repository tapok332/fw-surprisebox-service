package kh.karazin.foodwise.surprisebox.domain;

import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-domain unit tests for the {@link SurpriseBox} aggregate.
 */
class SurpriseBoxTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    private static SurpriseBox box(Money price, Money retailPrice, int stock) {
        return SurpriseBox.create(
                new StoreId(UUID.randomUUID()), "Store", 50.0, 30.0, "Box", "desc",
                price, retailPrice, null, null, null, stock, false, null, false, null);
    }

    @Test
    void create_appliesDefaults_whenNullsSupplied() {
        SurpriseBox box = SurpriseBox.create(
                new StoreId(UUID.randomUUID()), "Store", null, null, "Box", null,
                Money.ofMinor(1000L, UAH), null, null, null, null,
                null, null, null, null, null);

        assertThat(box.stock()).isZero();
        assertThat(box.deliveryAvailable()).isFalse();
        assertThat(box.recommended()).isFalse();
        assertThat(box.id()).isNull();
    }

    @Test
    void restoreStock_incrementsStock() {
        SurpriseBox box = box(Money.ofMinor(1000L, UAH), null, 2);
        box.restoreStock(3);
        assertThat(box.stock()).isEqualTo(5);
    }

    @Test
    void discountPercentage_zero_whenNoRetailPrice() {
        SurpriseBox box = box(Money.ofMinor(1000L, UAH), null, 1);
        assertThat(box.discountPercentage()).isZero();
    }

    @Test
    void discountPercentage_computesFromPriceVsRetail() {
        SurpriseBox box = box(
                Money.ofMajor(new BigDecimal("100"), UAH),
                Money.ofMajor(new BigDecimal("250"), UAH),
                1);
        // 1 - 10000/25000 = 0.6 → 60%
        assertThat(box.discountPercentage()).isEqualTo(60);
    }
}
