package com.stockpilot.discount;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A discount policy that applies a percentage off the order subtotal.
 */
public class PercentageDiscount extends DiscountPolicy {
    private final double percent;

    /**
     * Constructs a PercentageDiscount.
     *
     * @param percent the discount percentage rate (e.g. 10.0 for 10% off)
     */
    public PercentageDiscount(double percent) {
        this.percent = percent;
    }

    @Override
    public BigDecimal apply(BigDecimal subtotal, int totalQty) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount = subtotal.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal discounted = subtotal.subtract(discount);
        return discounted.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : discounted;
    }

    @Override
    public String describe() {
        return String.format("%.1f%% Discount", percent);
    }
}
