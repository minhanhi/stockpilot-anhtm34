package com.stockpilot.discount;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A discount policy that applies a percentage discount if the total quantity of products
 * in the order is equal to or greater than a minimum threshold.
 */
public class BulkDiscount extends DiscountPolicy {
    private final int minQty;
    private final double percent;

    /**
     * Constructs a BulkDiscount.
     *
     * @param minQty the minimum quantity required to activate the discount
     * @param percent the discount percentage rate (e.g. 15.0 for 15% off)
     */
    public BulkDiscount(int minQty, double percent) {
        this.minQty = minQty;
        this.percent = percent;
    }

    @Override
    public BigDecimal apply(BigDecimal subtotal, int totalQty) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (totalQty >= minQty) {
            BigDecimal discount = subtotal.multiply(BigDecimal.valueOf(percent))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal discounted = subtotal.subtract(discount);
            return discounted.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : discounted;
        }
        return subtotal;
    }

    @Override
    public String describe() {
        return String.format("Bulk Discount (%.1f%% off for buying %d or more items)", percent, minQty);
    }
}
