package com.stockpilot.concurrent;

import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simulator showing concurrent order processing with and without synchronization.
 */
public class FlashSaleSimulator {
    private static final Logger logger = LoggerFactory.getLogger(FlashSaleSimulator.class);
    private final ProductRepository productRepository;
    private final ReentrantLock lock = new ReentrantLock();

    /**
     * Constructs a FlashSaleSimulator.
     *
     * @param productRepository repository used to read/write stock quantities
     */
    public FlashSaleSimulator(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Runs flash sale simulation without synchronization.
     * Demonstrates how race conditions lead to overselling (stock mismatch).
     *
     * @param sku product SKU to purchase
     * @param initialStock stock quantity to set initially
     * @param numThreads number of concurrent threads attempting to buy 1 unit each
     * @return summary report string
     */
    public String runWithoutSync(String sku, int initialStock, int numThreads) {
        logger.info("Starting Flash Sale WITHOUT synchronization. SKU: {}, Stock: {}, Threads: {}", sku, initialStock, numThreads);
        
        // Reset product stock
        resetStock(sku, initialStock);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(numThreads);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < numThreads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // wait for simultaneous start signal
                    
                    // Step 1: Read current stock
                    Product product = productRepository.findBySku(sku).orElse(null);
                    if (product != null && product.getStockQuantity() >= 1) {
                        // Simulate delay to ensure context switching/interleaving
                        Thread.sleep(50);
                        
                        // Step 2: Modify and Write stock
                        product.setStockQuantity(product.getStockQuantity() - 1);
                        productRepository.update(product);
                        
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        // Trigger concurrent execution
        startLatch.countDown();
        
        try {
            endLatch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }

        Product finalProduct = productRepository.findBySku(sku).orElse(null);
        int finalStock = finalProduct != null ? finalProduct.getStockQuantity() : 0;
        
        String report = String.format(
                "--- Without Synchronization (Race Condition Demo) ---\n" +
                "Initial Stock: %d | Concurrent Requests (Threads): %d\n" +
                "Succeeded Orders: %d | Failed Orders: %d\n" +
                "Remaining Stock in DB: %d\n" +
                "Oversold Units (Calculated): %d",
                initialStock, numThreads, successCount.get(), failureCount.get(), finalStock,
                Math.max(0, successCount.get() - initialStock)
        );
        logger.info("Simulation completed:\n{}", report);
        return report;
    }

    /**
     * Runs flash sale simulation with a ReentrantLock.
     * Ensures atomic read-modify-write check to prevent overselling.
     *
     * @param sku product SKU to purchase
     * @param initialStock stock quantity to set initially
     * @param numThreads number of concurrent threads attempting to buy 1 unit each
     * @return summary report string
     */
    public String runWithSync(String sku, int initialStock, int numThreads) {
        logger.info("Starting Flash Sale WITH synchronization. SKU: {}, Stock: {}, Threads: {}", sku, initialStock, numThreads);
        
        // Reset product stock
        resetStock(sku, initialStock);

        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(numThreads);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < numThreads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // wait for simultaneous start signal
                    
                    lock.lock();
                    try {
                        // Critical Section - serialised access
                        Product product = productRepository.findBySku(sku).orElse(null);
                        if (product != null && product.getStockQuantity() >= 1) {
                            Thread.sleep(50); // simulated processing delay
                            
                            product.setStockQuantity(product.getStockQuantity() - 1);
                            productRepository.update(product);
                            
                            successCount.incrementAndGet();
                        } else {
                            failureCount.incrementAndGet();
                            throw new InsufficientStockException("Insufficient stock");
                        }
                    } finally {
                        lock.unlock();
                    }
                } catch (InsufficientStockException e) {
                    // expected failure when stock drops to 0
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        // Trigger concurrent execution
        startLatch.countDown();
        
        try {
            endLatch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }

        Product finalProduct = productRepository.findBySku(sku).orElse(null);
        int finalStock = finalProduct != null ? finalProduct.getStockQuantity() : 0;
        
        String report = String.format(
                "--- With ReentrantLock Synchronization ---\n" +
                "Initial Stock: %d | Concurrent Requests (Threads): %d\n" +
                "Succeeded Orders: %d | Failed Orders: %d\n" +
                "Remaining Stock in DB: %d\n" +
                "Oversold Units (Calculated): %d",
                initialStock, numThreads, successCount.get(), failureCount.get(), finalStock,
                Math.max(0, successCount.get() - initialStock)
        );
        logger.info("Simulation completed:\n{}", report);
        return report;
    }

    private void resetStock(String sku, int stock) {
        Product p = productRepository.findBySku(sku)
                .orElseThrow(() -> new IllegalArgumentException("Product SKU not found: " + sku));
        p.setStockQuantity(stock);
        productRepository.update(p);
    }
}
