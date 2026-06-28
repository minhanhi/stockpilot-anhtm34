package com.stockpilot.io;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.util.Validator;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles importing product data from CSV files.
 */
public class CsvImporter {
    private static final Logger logger = LoggerFactory.getLogger(CsvImporter.class);
    private final ProductRepository productRepository;

    /**
     * Constructs a CsvImporter.
     *
     * @param productRepository the product repository to save valid products
     */
    public CsvImporter(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Reads a CSV file, parses and validates each row, and inserts valid products.
     * Skips malformed or duplicate lines with a warning.
     *
     * @param filePath the path to the CSV file
     * @return count of successfully imported products
     */
    public int importProducts(String filePath) {
        int successCount = 0;
        int lineCount = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            // Read and skip the header
            String header = reader.readLine();
            if (header == null) {
                logger.warn("CSV file is empty: {}", filePath);
                return 0;
            }

            while ((line = reader.readLine()) != null) {
                lineCount++;
                if (line.isBlank()) {
                    continue;
                }

                try {
                    // Manual CSV split ignoring commas inside quotes
                    String[] tokens = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
                    if (tokens.length < 5) {
                        throw new InvalidInputException("Insufficient columns in CSV line. Expected 5, got " + tokens.length);
                    }

                    String sku = tokens[0].trim().replace("\"", "");
                    String name = tokens[1].trim().replace("\"", "");
                    String category = tokens[2].trim().replace("\"", "");
                    BigDecimal price = new BigDecimal(tokens[3].trim().replace("\"", ""));
                    int stockQuantity = Integer.parseInt(tokens[4].trim().replace("\"", ""));

                    // Validation
                    Validator.validateSku(sku);
                    if (name.isBlank()) {
                        throw new InvalidInputException("Product name cannot be blank");
                    }
                    if (category.isBlank()) {
                        throw new InvalidInputException("Category cannot be blank");
                    }
                    if (price.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new InvalidInputException("Price must be positive");
                    }
                    if (stockQuantity < 0) {
                        throw new InvalidInputException("Stock quantity cannot be negative");
                    }

                    // Check duplicate SKU
                    Optional<Product> existing = productRepository.findBySku(sku);
                    if (existing.isPresent()) {
                        logger.warn("Line {}: Product with SKU '{}' already exists. Skipping.", lineCount, sku);
                        continue;
                    }

                    Product product = new Product(sku, name, category, price, stockQuantity);
                    productRepository.save(product);
                    successCount++;
                } catch (Exception e) {
                    logger.warn("Line {}: Failed to import. Error: {}. Line content: [{}]", lineCount, e.getMessage(), line);
                }
            }
        } catch (IOException e) {
            logger.error("Failed to read CSV file: {}", filePath, e);
        }

        return successCount;
    }
}
