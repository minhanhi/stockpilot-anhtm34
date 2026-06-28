package com.stockpilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.stockpilot.discount.NoDiscount;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.OrderService;
import com.stockpilot.service.ReportService;
import com.stockpilot.util.DBConnection;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 test suite for ReportService.
 */
public class ReportServiceTest {

    private OrderService orderService;
    private ReportService reportService;
    private ProductRepository productRepository;
    private CustomerRepository customerRepository;

    private Product p1;
    private Product p2;
    private Product p3;
    private Customer customer;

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
        reportService = new ReportService(orderRepository, productRepository);

        // Seed customer
        customer = new Customer("John Doe", "john@example.com", "+111222333");
        customerRepository.save(customer);

        // Seed products
        p1 = new Product("AAA-1111", "Red Pen", "Stationery", BigDecimal.valueOf(1.50), 10);
        p2 = new Product("BBB-2222", "Notebook", "Stationery", BigDecimal.valueOf(5.00), 20);
        p3 = new Product("CCC-3333", "Desk Lamp", "Furniture", BigDecimal.valueOf(45.00), 2); // very low stock
        
        productRepository.save(p1);
        productRepository.save(p2);
        productRepository.save(p3);
    }

    @Test
    public void testTopSellingProducts_returnsCorrectOrder() {
        // Place first order: 3 of p1
        orderService.addToCart(p1.getSku(), 3);
        orderService.checkout(customer.getId(), new NoDiscount());

        // Place second order: 1 of p1, 5 of p2
        orderService.addToCart(p1.getSku(), 1);
        orderService.addToCart(p2.getSku(), 5);
        orderService.checkout(customer.getId(), new NoDiscount());

        // Total Sold: p2 = 5, p1 = 4, p3 = 0
        List<Map.Entry<Product, Integer>> top = reportService.topSellingProducts(2);

        assertEquals(2, top.size());
        assertEquals(p2.getSku(), top.get(0).getKey().getSku()); // top 1
        assertEquals(5, top.get(0).getValue());
        assertEquals(p1.getSku(), top.get(1).getKey().getSku()); // top 2
        assertEquals(4, top.get(1).getValue());
    }

    @Test
    public void testLowStockFilter_returnsOnlyBelowThreshold() {
        // Initial stock balances: p1=10, p2=20, p3=2
        // If threshold is 5, only p3 (stock=2) should return
        List<Product> lowStockList = reportService.lowStockProducts(5);

        assertEquals(1, lowStockList.size());
        assertEquals(p3.getSku(), lowStockList.get(0).getSku());

        // Let's buy 7 items of p1 so its stock drops from 10 to 3
        orderService.addToCart(p1.getSku(), 7);
        orderService.checkout(customer.getId(), new NoDiscount());

        // Now p1 has stock 3, p3 has stock 2. Both should return under threshold 5, sorted by stock ascending
        List<Product> newLowStockList = reportService.lowStockProducts(5);
        assertEquals(2, newLowStockList.size());
        assertEquals(p3.getSku(), newLowStockList.get(0).getSku()); // stock = 2
        assertEquals(p1.getSku(), newLowStockList.get(1).getSku()); // stock = 3
    }
}
