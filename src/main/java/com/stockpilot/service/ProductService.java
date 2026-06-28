package com.stockpilot.service;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.util.Validator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Service class managing Product operations.
 */
public class ProductService {
    private final ProductRepository productRepository;

    /**
     * Constructs a ProductService.
     *
     * @param productRepository the database repository for products
     */
    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Adds a new product after validating its fields and SKU format.
     *
     * @param product the Product object to save
     * @return the saved Product entity
     * @throws InvalidInputException if validations fail
     */
    public Product addProduct(Product product) {
        if (product == null) {
            throw new InvalidInputException("Product cannot be null");
        }
        Validator.validateSku(product.getSku());
        
        // Check if SKU already exists
        Optional<Product> existing = productRepository.findBySku(product.getSku());
        if (existing.isPresent()) {
            throw new InvalidInputException("Product SKU '" + product.getSku() + "' already exists");
        }
        
        return productRepository.save(product);
    }

    /**
     * Finds a product by its unique SKU.
     *
     * @param sku the SKU format ABC-1234
     * @return the Product found
     * @throws ProductNotFoundException if no product matches the SKU
     */
    public Product findBySku(String sku) {
        Validator.validateSku(sku);
        return productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException("Product not found for SKU: " + sku));
    }

    /**
     * Finds a product by its identifier.
     *
     * @param id the product database ID
     * @return the Product found
     * @throws ProductNotFoundException if no product matches the ID
     */
    public Product findById(Long id) {
        if (id == null) {
            throw new InvalidInputException("Product ID cannot be null");
        }
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found for ID: " + id));
    }

    /**
     * Retrieves all products.
     *
     * @return a List of all products
     */
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    /**
     * Updates an existing product's details after validation.
     *
     * @param product the product entity to update
     * @return the updated product entity
     */
    public Product updateProduct(Product product) {
        if (product == null || product.getId() == null) {
            throw new InvalidInputException("Product and Product ID cannot be null for updates");
        }
        Validator.validateSku(product.getSku());
        
        // Ensure it exists
        findById(product.getId());
        
        // Ensure SKU doesn't clash with another product
        Optional<Product> existing = productRepository.findBySku(product.getSku());
        if (existing.isPresent() && !existing.get().getId().equals(product.getId())) {
            throw new InvalidInputException("Another product already has SKU '" + product.getSku() + "'");
        }
        
        return productRepository.update(product);
    }

    /**
     * Adjusts the stock quantity of an existing product.
     *
     * @param sku the SKU of the product
     * @param quantity the new stock quantity
     * @return the updated Product entity
     * @throws InvalidInputException if quantity is negative
     */
    public Product updateStockQuantity(String sku, int quantity) {
        if (quantity < 0) {
            throw new InvalidInputException("Stock quantity cannot be negative: " + quantity);
        }
        Product product = findBySku(sku);
        product.setStockQuantity(quantity);
        return productRepository.update(product);
    }

    /**
     * Deletes a product from the database by its ID.
     *
     * @param id the product ID
     */
    public void deleteProduct(Long id) {
        // Ensure it exists first to throw correct exception
        findById(id);
        productRepository.deleteById(id);
    }

    /**
     * Searches products by matching name or category against a query string.
     *
     * @param query search term
     * @return list of matching products
     */
    public List<Product> searchProducts(String query) {
        if (query == null || query.isBlank()) {
            return getAllProducts();
        }
        return productRepository.searchByNameOrCategory(query.trim());
    }
}
