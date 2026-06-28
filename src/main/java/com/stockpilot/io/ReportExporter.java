package com.stockpilot.io;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles exporting reports and invoices to the file system.
 */
public class ReportExporter {
    private static final Logger logger = LoggerFactory.getLogger(ReportExporter.class);
    private final ProductRepository productRepository;

    /**
     * Constructs a ReportExporter.
     *
     * @param productRepository repository used to fetch product details for invoices
     */
    public ReportExporter(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Exports a formatted invoice for a placed order.
     *
     * @param order the Order entity
     * @param outputDir the directory path (e.g. "output")
     */
    public void exportInvoice(Order order, String outputDir) {
        File directory = new File(outputDir);
        if (!directory.exists()) {
            directory.mkdirs();
        }

        File file = new File(directory, order.getId() + "_invoice.txt");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("====================================================\n");
            writer.write(String.format("                  INVOICE #%d\n", order.getId()));
            writer.write("====================================================\n");
            writer.write(String.format("Date:        %s\n", order.getOrderDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
            writer.write(String.format("Customer ID: %d\n", order.getCustomerId()));
            writer.write(String.format("Status:      %s\n", order.getStatus()));
            writer.write("----------------------------------------------------\n");
            writer.write(String.format("%-15s %-20s %-5s %-10s %-10s\n", "SKU", "Name", "Qty", "Price", "Subtotal"));
            writer.write("----------------------------------------------------\n");

            for (OrderItem item : order.getItems()) {
                Product product = productRepository.findById(item.getProductId()).orElse(null);
                String sku = product != null ? product.getSku() : "N/A";
                String name = product != null ? product.getName() : "Unknown Product";
                if (name.length() > 18) {
                    name = name.substring(0, 15) + "...";
                }
                writer.write(String.format("%-15s %-20s %-5d $%-9.2f $%-9.2f\n",
                        sku, name, item.getQuantity(), item.getUnitPrice(), item.getSubtotal()));
            }

            writer.write("----------------------------------------------------\n");
            writer.write(String.format("TOTAL AMOUNT:                               $%.2f\n", order.getTotalAmount()));
            writer.write("====================================================\n");
            writer.flush();
            logger.info("Invoice successfully exported to: {}", file.getAbsolutePath());
        } catch (IOException e) {
            logger.error("Failed to export invoice for order ID: {}", order.getId(), e);
        }
    }

    /**
     * Exports a summary sales report containing low-stock products and category revenue.
     *
     * @param lowStock list of products under the stock alert threshold
     * @param revenueByCategory mapping of category names to total revenue
     * @param outputDir target output directory path
     */
    public void exportSalesReport(List<Product> lowStock, Map<String, BigDecimal> revenueByCategory, String outputDir) {
        File directory = new File(outputDir);
        if (!directory.exists()) {
            directory.mkdirs();
        }

        File file = new File(directory, "sales_report.txt");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("====================================================\n");
            writer.write("                    SALES REPORT                    \n");
            writer.write("====================================================\n");
            writer.write("\n");
            writer.write("1. REVENUE BY CATEGORY\n");
            writer.write("----------------------------------------------------\n");
            writer.write(String.format("%-30s %-15s\n", "Category", "Total Revenue"));
            writer.write("----------------------------------------------------\n");
            
            revenueByCategory.forEach((category, revenue) -> {
                try {
                    writer.write(String.format("%-30s $%-14.2f\n", category, revenue));
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });

            writer.write("----------------------------------------------------\n");
            writer.write("\n");
            writer.write("2. LOW STOCK ALERT\n");
            writer.write("----------------------------------------------------\n");
            writer.write(String.format("%-15s %-25s %-10s\n", "SKU", "Product Name", "Stock Qty"));
            writer.write("----------------------------------------------------\n");

            if (lowStock.isEmpty()) {
                writer.write("All products are sufficiently stocked.\n");
            } else {
                for (Product p : lowStock) {
                    String name = p.getName();
                    if (name.length() > 23) {
                        name = name.substring(0, 20) + "...";
                    }
                    writer.write(String.format("%-15s %-25s %-10d\n", p.getSku(), name, p.getStockQuantity()));
                }
            }
            writer.write("----------------------------------------------------\n");
            writer.flush();
            logger.info("Sales report successfully exported to: {}", file.getAbsolutePath());
        } catch (IOException e) {
            logger.error("Failed to export sales report", e);
        }
    }
}
