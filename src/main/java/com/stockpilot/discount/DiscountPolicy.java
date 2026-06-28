package com.stockpilot.discount;

import java.math.BigDecimal;

/**
 * Abstract base class for all polymorphic discount policies.
 */
public abstract class DiscountPolicy {
    
    /**
     * Applies the discount policy to the given subtotal.
     *
     * @param subtotal the base price subtotal before discount
     * @param totalQty the total quantity of items in the order
     * @return the discounted total (new subtotal)
     */
    public abstract BigDecimal apply(BigDecimal subtotal, int totalQty);

    /**
     * Provides a text description of the discount policy details.
     *
     * @return description string
     */
    public abstract String describe();
}
