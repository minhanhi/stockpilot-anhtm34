package com.stockpilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.stockpilot.discount.BulkDiscount;
import com.stockpilot.discount.DiscountPolicy;
import com.stockpilot.discount.NoDiscount;
import com.stockpilot.discount.PercentageDiscount;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.OrderService;
import com.stockpilot.util.DBConnection;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 test suite for OrderService.
 */
public class OrderServiceTest {

    private OrderService orderService;
    private ProductRepository productRepository;
    private CustomerRepository customerRepository;
    private Customer testCustomer;
    private Product testProduct;

    @BeforeEach
    public void setUp() throws Exception {
        // Clear all tables
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("SET REFERENTIAL_INTEGRITY FALSE;");
            stmt.execute("TRUNCATE TABLE order_items;");
            stmt.execute("TRUNCATE TABLE orders;");
            stmt.execute("TRUNCATE TABLE products;");
            stmt.execute("TRUNCATE TABLE customers;");
            stmt.execute("SET REFERENTIAL_INTEGRITY TRUE;");
        }

        productRepository = new ProductRepository();
        customerRepository = new CustomerRepository();
        OrderRepository orderRepository = new OrderRepository();

        orderService = new OrderService(orderRepository, productRepository, customerRepository);

        // Seed basic test data
        testCustomer = new Customer("Jane Doe", "jane@example.com", "+1234567890");
        customerRepository.save(testCustomer);

        testProduct = new Product("PRO-9999", "Premium Laptop", "Computers", BigDecimal.valueOf(1000.00), 5);
        productRepository.save(testProduct);
    }

    @Test
    public void testCheckout_insufficientStock_throwsException() {
        orderService.addToCart("PRO-9999", 3);
        // Add more than available (5 available, 3 already in cart, adding 3 more = 6)
        assertThrows(InsufficientStockException.class, () -> orderService.addToCart("PRO-9999", 3));
    }

    @Test
    public void testCheckout_productNotFound_throwsException() {
        assertThrows(ProductNotFoundException.class, () -> orderService.addToCart("NON-1234", 1));
    }

    @Test
    public void testPercentageDiscount_appliesCorrectly() {
        orderService.addToCart("PRO-9999", 2); // subtotal = $2000.00

        DiscountPolicy pctDiscount = new PercentageDiscount(10.0); // 10% off
        Order order = orderService.checkout(testCustomer.getId(), pctDiscount);

        // Expected: 2000 - 200 = 1800
        assertEquals(0, BigDecimal.valueOf(1800.00).compareTo(order.getTotalAmount()));
    }

    @Test
    public void testBulkDiscount_belowThreshold_noDiscount() {
        orderService.addToCart("PRO-9999", 2); // subtotal = $2000.00, qty = 2

        DiscountPolicy bulkDiscount = new BulkDiscount(5, 15.0); // 15% off if 5+ items
        Order order = orderService.checkout(testCustomer.getId(), bulkDiscount);

        // Qty is 2 < 5, so no discount should be applied
        assertEquals(0, BigDecimal.valueOf(2000.00).compareTo(order.getTotalAmount()));
    }
}
