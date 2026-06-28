package com.stockpilot.service;

import com.stockpilot.discount.DiscountPolicy;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.functional.PricingRule;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.util.Validator;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Service class managing Cart operations and Order Checkout transactions.
 */
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final Map<String, Integer> cart = new HashMap<>();

    /**
     * Constructs an OrderService.
     *
     * @param orderRepository the order database repository
     * @param productRepository the product database repository
     * @param customerRepository the customer database repository
     */
    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        CustomerRepository customerRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
    }

    /**
     * Adds a quantity of product to the active cart.
     *
     * @param sku the SKU of the product
     * @param qty the quantity to add
     */
    public void addToCart(String sku, int qty) {
        Validator.validateSku(sku);
        if (qty <= 0) {
            throw new InvalidInputException("Quantity to add must be greater than zero. Got: " + qty);
        }

        // Validate SKU exists in database
        Product product = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException("Product SKU '" + sku + "' does not exist"));

        int totalRequested = cart.getOrDefault(sku, 0) + qty;
        if (product.getStockQuantity() < totalRequested) {
            throw new InsufficientStockException(
                    String.format("Insufficient stock for '%s' (%s). Available: %d, Requested (Cart + New): %d",
                            product.getName(), sku, product.getStockQuantity(), totalRequested)
            );
        }

        cart.put(sku, cart.getOrDefault(sku, 0) + qty);
    }

    /**
     * Removes a quantity of product from the active cart.
     *
     * @param sku the SKU of the product
     * @param qty the quantity to remove
     */
    public void removeFromCart(String sku, int qty) {
        Validator.validateSku(sku);
        if (qty <= 0) {
            throw new InvalidInputException("Quantity to remove must be greater than zero. Got: " + qty);
        }

        if (!cart.containsKey(sku)) {
            throw new ProductNotFoundException("Product SKU '" + sku + "' is not in the cart");
        }

        int currentQty = cart.get(sku);
        if (qty >= currentQty) {
            cart.remove(sku);
        } else {
            cart.put(sku, currentQty - qty);
        }
    }

    /**
     * Empties the current cart.
     */
    public void clearCart() {
        cart.clear();
    }

    /**
     * Gets an unmodifiable view of the current cart.
     *
     * @return cart map
     */
    public Map<String, Integer> getCart() {
        return Collections.unmodifiableMap(cart);
    }

    /**
     * Performs a transaction checkout using the default pricing rule (no extra adjustments).
     *
     * @param customerId the customer ID placing the order
     * @param policy the discount policy to apply
     * @return the checked out Order entity
     */
    public Order checkout(Long customerId, DiscountPolicy policy) {
        // Default PricingRule does nothing: returns base total unchanged
        return checkout(customerId, policy, (baseTotal, order) -> baseTotal);
    }

    /**
     * Performs a transaction checkout.
     * Checks SKU validity, stock availability, applies discounts and custom lambdas,
     * sorts items by unit price, delegates to Repository, and clears cart on success.
     *
     * @param customerId the customer ID placing the order
     * @param policy the discount policy to apply
     * @param pricingRule a lambda-based pricing rule for extra adjustments
     * @return the checked out Order entity
     */
    public Order checkout(Long customerId, DiscountPolicy policy, PricingRule pricingRule) {
        if (cart.isEmpty()) {
            throw new InvalidInputException("Cannot checkout with an empty cart");
        }

        // Validate Customer exists
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new InvalidInputException("Customer not found for ID: " + customerId));

        Order order = new Order();
        order.setCustomerId(customer.getId());
        order.setOrderDate(LocalDateTime.now());
        order.setStatus("COMPLETED");

        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQty = 0;

        for (Map.Entry<String, Integer> entry : cart.entrySet()) {
            String sku = entry.getKey();
            int qty = entry.getValue();

            // 1. Validate SKU exists in DB
            Product product = productRepository.findBySku(sku)
                    .orElseThrow(() -> new ProductNotFoundException("Product SKU '" + sku + "' not found during checkout."));

            // 2. Validate stock availability
            if (product.getStockQuantity() < qty) {
                throw new InsufficientStockException(
                        String.format("Insufficient stock for product '%s' (%s). Available: %d, Requested: %d",
                                product.getName(), sku, product.getStockQuantity(), qty)
                );
            }

            OrderItem item = new OrderItem(product.getId(), qty, product.getPrice());
            order.addItem(item);

            subtotal = subtotal.add(item.getSubtotal());
            totalQty += qty;
        }

        // 3. Compute subtotal & apply DiscountPolicy polymorphically
        BigDecimal totalAfterDiscount = policy.apply(subtotal, totalQty);

        // 4. Accept a PricingRule lambda for extra adjustments
        BigDecimal finalTotal = pricingRule.apply(totalAfterDiscount, order);
        order.setTotalAmount(finalTotal);

        // 5. Use Comparator lambda to sort OrderItem list by unit price before saving
        order.getItems().sort((item1, item2) -> item1.getUnitPrice().compareTo(item2.getUnitPrice()));

        // 6. Save in DB (OrderRepository implements the atomic transaction)
        Order savedOrder = orderRepository.save(order);

        // 7. Clear cart on success
        clearCart();

        return savedOrder;
    }
}
