package com.stockpilot.discount;

import java.math.BigDecimal;

/**
 * A discount policy that leaves the subtotal unchanged.
 */
public class NoDiscount extends DiscountPolicy {
    
    @Override
    public BigDecimal apply(BigDecimal subtotal, int totalQty) {
        if (subtotal == null) {
            return BigDecimal.ZERO;
        }
        return subtotal;
    }

    @Override
    public String describe() {
        return "No Discount";
    }
}
