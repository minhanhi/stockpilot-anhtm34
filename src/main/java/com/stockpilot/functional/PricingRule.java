package com.stockpilot.functional;

import com.stockpilot.model.Order;
import java.math.BigDecimal;

/**
 * Functional interface that allows dynamic, lambda-based pricing adjustments
 * after discount policies have been applied.
 */
@FunctionalInterface
public interface PricingRule {

    /**
     * Applies a custom pricing calculation/adjustment.
     *
     * @param baseTotal the total after discount policies are applied
     * @param order the current Order details
     * @return the newly adjusted total amount
     */
    BigDecimal apply(BigDecimal baseTotal, Order order);
}
