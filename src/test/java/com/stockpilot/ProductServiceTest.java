package com.stockpilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.ProductService;
import com.stockpilot.util.DBConnection;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 test suite for ProductService.
 */
public class ProductServiceTest {

    private ProductService productService;

    @BeforeEach
    public void setUp() throws Exception {
        // Clear all tables before running each test
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("SET REFERENTIAL_INTEGRITY FALSE;");
            stmt.execute("TRUNCATE TABLE order_items;");
            stmt.execute("TRUNCATE TABLE orders;");
            stmt.execute("TRUNCATE TABLE products;");
            stmt.execute("TRUNCATE TABLE customers;");
            stmt.execute("SET REFERENTIAL_INTEGRITY TRUE;");
        }

        ProductRepository productRepository = new ProductRepository();
        productService = new ProductService(productRepository);
    }

    @Test
    public void testAddProductWithInvalidSku_throwsInvalidInputException() {
        Product p1 = new Product("abc-1234", "Widget A", "Gadget", BigDecimal.TEN, 5); // lowercase SKU
        Product p2 = new Product("ABCD-123", "Widget B", "Gadget", BigDecimal.TEN, 5); // wrong SKU length

        assertThrows(InvalidInputException.class, () -> productService.addProduct(p1));
        assertThrows(InvalidInputException.class, () -> productService.addProduct(p2));
    }

    @Test
    public void testAddProductWithValidSku_savesSuccessfully() {
        Product product = new Product("XYZ-8899", "Premium Mouse", "Electronics", BigDecimal.valueOf(49.99), 10);
        Product saved = productService.addProduct(product);

        assertNotNull(saved.getId());
        assertEquals("XYZ-8899", saved.getSku());
        assertEquals("Premium Mouse", saved.getName());
        assertEquals(10, saved.getStockQuantity());
    }

    @Test
    public void testUpdateStockBelowZero_throwsInvalidInputException() {
        Product product = new Product("AAA-1111", "Laptop Stand", "Office", BigDecimal.valueOf(25.00), 5);
        productService.addProduct(product);

        assertThrows(InvalidInputException.class, () -> productService.updateStockQuantity("AAA-1111", -1));
    }
}
