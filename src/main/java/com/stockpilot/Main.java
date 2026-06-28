package com.stockpilot;

import com.stockpilot.concurrent.FlashSaleSimulator;
import com.stockpilot.discount.BulkDiscount;
import com.stockpilot.discount.DiscountPolicy;
import com.stockpilot.discount.NoDiscount;
import com.stockpilot.discount.PercentageDiscount;
import com.stockpilot.exception.DataAccessException;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.functional.PricingRule;
import com.stockpilot.io.CsvImporter;
import com.stockpilot.io.ReportExporter;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.CustomerService;
import com.stockpilot.service.OrderService;
import com.stockpilot.service.ProductService;
import com.stockpilot.service.ReportService;
import com.stockpilot.util.DBConnection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrance class for the StockPilot Console Application.
 */
public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static final Scanner scanner = new Scanner(System.in);
    
    private static ProductService productService;
    private static CustomerService customerService;
    private static OrderService orderService;
    private static ReportService reportService;
    private static CsvImporter csvImporter;
    private static ReportExporter reportExporter;
    private static FlashSaleSimulator flashSaleSimulator;

    private static Thread autoExportThread;
    private static volatile boolean running = true;

    public static void main(String[] args) {
        logger.info("Starting StockPilot Application...");
        
        try {
            // Force DB initialization
            DBConnection.getConnection().close();
        } catch (Exception e) {
            System.err.println("CRITICAL: Failed to connect to the database. Application exiting.");
            logger.error("DB Initialization failed", e);
            return;
        }

        // Initialize components
        ProductRepository productRepo = new ProductRepository();
        CustomerRepository customerRepo = new CustomerRepository();
        OrderRepository orderRepo = new OrderRepository();

        productService = new ProductService(productRepo);
        customerService = new CustomerService(customerRepo);
        orderService = new OrderService(orderRepo, productRepo, customerRepo);
        reportService = new ReportService(orderRepo, productRepo);
        
        csvImporter = new CsvImporter(productRepo);
        reportExporter = new ReportExporter(productRepo);
        flashSaleSimulator = new FlashSaleSimulator(productRepo);

        // Start background auto exporter
        startBackgroundAutoExport();

        System.out.println("===============================================");
        System.out.println("  Welcome to StockPilot - Ready for Operations");
        System.out.println("===============================================");

        while (running) {
            printMenu();
            System.out.print("Select an option: ");
            String choice = scanner.nextLine().trim();
            System.out.println();
            try {
                handleMenuChoice(choice);
            } catch (ProductNotFoundException | InsufficientStockException | InvalidInputException e) {
                System.out.println("ERROR: " + e.getMessage());
                logger.warn("Validation or business logic error handled in CLI: {}", e.getMessage());
            } catch (DataAccessException e) {
                System.out.println("DATABASE ERROR: " + e.getMessage());
                logger.error("Database error handled in CLI", e);
            } catch (Exception e) {
                System.out.println("UNEXPECTED ERROR: " + e.getMessage());
                logger.error("Unexpected error caught in CLI loop", e);
            }
            System.out.println();
        }
    }

    private static void startBackgroundAutoExport() {
        autoExportThread = new Thread(() -> {
            while (running) {
                try {
                    // Export reports periodically every 30 seconds
                    Thread.sleep(30000);
                    if (!running) break;

                    List<Product> lowStock = reportService.lowStockProducts(10);
                    Map<String, BigDecimal> revenue = reportService.revenueByCategory();
                    
                    reportExporter.exportSalesReport(lowStock, revenue, "output");
                    logger.info("Background Auto-Export Thread refreshed sales_report.txt successfully.");
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    logger.error("Error occurred in background auto-export thread", e);
                }
            }
        });
        autoExportThread.setDaemon(true);
        autoExportThread.setName("BackgroundAutoExporter");
        autoExportThread.start();
    }

    private static void printMenu() {
        System.out.println("=== StockPilot Inventory & Order Management ===");
        System.out.println("1. Product Management");
        System.out.println("   1.1 Add Product");
        System.out.println("   1.2 List All Products");
        System.out.println("   1.3 Find Product by SKU");
        System.out.println("   1.4 Update Product");
        System.out.println("   1.5 Delete Product");
        System.out.println("   1.6 Update Stock Quantity");
        System.out.println("2. Customer Management");
        System.out.println("   2.1 Add Customer");
        System.out.println("   2.2 List Customers");
        System.out.println("3. Order Processing");
        System.out.println("   3.1 Add Item to Cart");
        System.out.println("   3.2 View Cart");
        System.out.println("   3.3 Checkout");
        System.out.println("   3.4 View Order History");
        System.out.println("4. Reports & Analytics");
        System.out.println("   4.1 Top-N Best-Selling Products");
        System.out.println("   4.2 Revenue by Category");
        System.out.println("   4.3 Low-Stock Alert");
        System.out.println("   4.4 Revenue in Period");
        System.out.println("5. Import / Export");
        System.out.println("   5.1 Import Products from CSV");
        System.out.println("   5.2 Export Invoice");
        System.out.println("   5.3 Export Sales Report");
        System.out.println("6. Flash Sale Simulation");
        System.out.println("   6.1 Run Flash Sale (with sync)");
        System.out.println("   6.2 Demo Race Condition (without sync)");
        System.out.println("0. Exit");
        System.out.println("===============================================");
    }

    private static void handleMenuChoice(String choice) {
        switch (choice) {
            case "1.1":
                addProduct();
                break;
            case "1.2":
                listAllProducts();
                break;
            case "1.3":
                findProductBySku();
                break;
            case "1.4":
                updateProduct();
                break;
            case "1.5":
                deleteProduct();
                break;
            case "1.6":
                updateStockQuantity();
                break;
            case "2.1":
                addCustomer();
                break;
            case "2.2":
                listCustomers();
                break;
            case "3.1":
                addItemToCart();
                break;
            case "3.2":
                viewCart();
                break;
            case "3.3":
                checkout();
                break;
            case "3.4":
                viewOrderHistory();
                break;
            case "4.1":
                topSellingProducts();
                break;
            case "4.2":
                revenueByCategory();
                break;
            case "4.3":
                lowStockAlert();
                break;
            case "4.4":
                revenueInPeriod();
                break;
            case "5.1":
                importProductsFromCsv();
                break;
            case "5.2":
                exportInvoice();
                break;
            case "5.3":
                exportSalesReport();
                break;
            case "6.1":
                runFlashSale(true);
                break;
            case "6.2":
                runFlashSale(false);
                break;
            case "0":
                exitApplication();
                break;
            default:
                System.out.println("Invalid option. Please try again.");
                break;
        }
    }

    private static void addProduct() {
        System.out.print("Enter SKU (format: ABC-1234): ");
        String sku = scanner.nextLine().trim();
        System.out.print("Enter Product Name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Enter Category: ");
        String category = scanner.nextLine().trim();
        System.out.print("Enter Price: ");
        BigDecimal price = new BigDecimal(scanner.nextLine().trim());
        System.out.print("Enter Stock Quantity: ");
        int stock = Integer.parseInt(scanner.nextLine().trim());

        Product product = new Product(sku, name, category, price, stock);
        Product saved = productService.addProduct(product);
        System.out.printf("Product added successfully with ID: %d\n", saved.getId());
    }

    private static void listAllProducts() {
        List<Product> products = productService.getAllProducts();
        if (products.isEmpty()) {
            System.out.println("No products found.");
            return;
        }
        System.out.format("%-5s %-12s %-25s %-18s %-12s %-8s\n", "ID", "SKU", "Name", "Category", "Price", "Stock");
        System.out.println("--------------------------------------------------------------------------------");
        for (Product p : products) {
            System.out.format("%-5d %-12s %-25s %-18s $%-11.2f %-8d\n",
                    p.getId(), p.getSku(), p.getName(), p.getCategory(), p.getPrice(), p.getStockQuantity());
        }
    }

    private static void findProductBySku() {
        System.out.print("Enter SKU to find: ");
        String sku = scanner.nextLine().trim();
        Product p = productService.findBySku(sku);
        System.out.println("Product Details:");
        System.out.println("ID:            " + p.getId());
        System.out.println("SKU:           " + p.getSku());
        System.out.println("Name:          " + p.getName());
        System.out.println("Category:      " + p.getCategory());
        System.out.println("Price:         $" + p.getPrice());
        System.out.println("Stock Balance: " + p.getStockQuantity());
    }

    private static void updateProduct() {
        System.out.print("Enter ID of Product to update: ");
        Long id = Long.parseLong(scanner.nextLine().trim());
        System.out.print("Enter new SKU (format: ABC-1234): ");
        String sku = scanner.nextLine().trim();
        System.out.print("Enter new Product Name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Enter new Category: ");
        String category = scanner.nextLine().trim();
        System.out.print("Enter new Price: ");
        BigDecimal price = new BigDecimal(scanner.nextLine().trim());
        System.out.print("Enter new Stock Quantity: ");
        int stock = Integer.parseInt(scanner.nextLine().trim());

        Product product = new Product(id, sku, name, category, price, stock);
        productService.updateProduct(product);
        System.out.println("Product updated successfully.");
    }

    private static void deleteProduct() {
        System.out.print("Enter ID of Product to delete: ");
        Long id = Long.parseLong(scanner.nextLine().trim());
        productService.deleteProduct(id);
        System.out.println("Product deleted successfully.");
    }

    private static void updateStockQuantity() {
        System.out.print("Enter SKU: ");
        String sku = scanner.nextLine().trim();
        System.out.print("Enter New Stock Quantity: ");
        int stock = Integer.parseInt(scanner.nextLine().trim());
        productService.updateStockQuantity(sku, stock);
        System.out.println("Stock updated successfully.");
    }

    private static void addCustomer() {
        System.out.print("Enter Customer Name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Enter Customer Email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Enter Customer Phone: ");
        String phone = scanner.nextLine().trim();

        Customer customer = new Customer(name, email, phone);
        Customer saved = customerService.addCustomer(customer);
        System.out.printf("Customer registered successfully with ID: %d\n", saved.getId());
    }

    private static void listCustomers() {
        List<Customer> customers = customerService.getAllCustomers();
        if (customers.isEmpty()) {
            System.out.println("No customers registered.");
            return;
        }
        System.out.format("%-5s %-25s %-30s %-20s\n", "ID", "Name", "Email", "Phone");
        System.out.println("--------------------------------------------------------------------------------");
        for (Customer c : customers) {
            System.out.format("%-5d %-25s %-30s %-20s\n", c.getId(), c.getName(), c.getEmail(), c.getPhone());
        }
    }

    private static void addItemToCart() {
        System.out.print("Enter SKU of item to add: ");
        String sku = scanner.nextLine().trim();
        System.out.print("Enter Quantity: ");
        int qty = Integer.parseInt(scanner.nextLine().trim());

        orderService.addToCart(sku, qty);
        System.out.printf("Added %d of product '%s' to cart.\n", qty, sku);
    }

    private static void viewCart() {
        Map<String, Integer> cart = orderService.getCart();
        if (cart.isEmpty()) {
            System.out.println("Your cart is empty.");
            return;
        }

        System.out.println("--- Your Cart ---");
        System.out.format("%-12s %-25s %-8s %-12s %-12s\n", "SKU", "Product Name", "Qty", "Unit Price", "Subtotal");
        System.out.println("--------------------------------------------------------------------------------");
        
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<String, Integer> entry : cart.entrySet()) {
            Product p = productService.findBySku(entry.getKey());
            BigDecimal itemSubtotal = p.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            subtotal = subtotal.add(itemSubtotal);
            System.out.format("%-12s %-25s %-8d $%-11.2f $%-11.2f\n",
                    p.getSku(), p.getName(), entry.getValue(), p.getPrice(), itemSubtotal);
        }
        System.out.println("--------------------------------------------------------------------------------");
        System.out.printf("Cart Subtotal: $%.2f\n", subtotal);
    }

    private static void checkout() {
        System.out.print("Enter Customer ID: ");
        Long customerId = Long.parseLong(scanner.nextLine().trim());

        // Select Discount Policy
        System.out.println("Choose a Discount Policy:");
        System.out.println("1. No Discount");
        System.out.println("2. Percentage Discount");
        System.out.println("3. Bulk Quantity Discount");
        System.out.print("Option: ");
        String discChoice = scanner.nextLine().trim();

        DiscountPolicy policy;
        switch (discChoice) {
            case "2":
                System.out.print("Enter discount percentage (e.g. 10.0 for 10%): ");
                double pct = Double.parseDouble(scanner.nextLine().trim());
                policy = new PercentageDiscount(pct);
                break;
            case "3":
                System.out.print("Enter minimum total quantity threshold: ");
                int thresholdQty = Integer.parseInt(scanner.nextLine().trim());
                System.out.print("Enter discount percentage rate (e.g. 15.0): ");
                double bulkPct = Double.parseDouble(scanner.nextLine().trim());
                policy = new BulkDiscount(thresholdQty, bulkPct);
                break;
            default:
                policy = new NoDiscount();
                break;
        }

        // Demonstrate PricingRule Lambda implementation
        System.out.print("Apply a 10% holiday surcharge/tax to checkout total? (y/n): ");
        String applyTax = scanner.nextLine().trim().toLowerCase();
        
        PricingRule pricingRule;
        if (applyTax.equals("y") || applyTax.equals("yes")) {
            // Apply 10% surcharge
            pricingRule = (baseTotal, order) -> baseTotal.multiply(BigDecimal.valueOf(1.10))
                    .setScale(2, RoundingMode.HALF_UP);
            System.out.println("Holiday surcharge lambda (10% tax) will be applied.");
        } else {
            pricingRule = (baseTotal, order) -> baseTotal;
        }

        Order order = orderService.checkout(customerId, policy, pricingRule);
        System.out.println("\nOrder placed successfully!");
        System.out.printf("Order ID:       %d\n", order.getId());
        System.out.printf("Total Amount:   $%.2f\n", order.getTotalAmount());
        System.out.println("Polymorphic Policy: " + policy.describe());

        // Export Invoice automatically on successful checkout
        reportExporter.exportInvoice(order, "output");
        System.out.println("Invoice saved to output/" + order.getId() + "_invoice.txt");
    }

    private static void viewOrderHistory() {
        List<Order> history = new OrderRepository().findAll();
        if (history.isEmpty()) {
            System.out.println("No order history found.");
            return;
        }
        System.out.format("%-8s %-12s %-25s %-12s %-10s\n", "OrderID", "CustID", "Order Date", "Total", "Status");
        System.out.println("--------------------------------------------------------------------------------");
        for (Order o : history) {
            System.out.format("%-8d %-12d %-25s $%-11.2f %-10s\n",
                    o.getId(), o.getCustomerId(), o.getOrderDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                    o.getTotalAmount(), o.getStatus());
        }
    }

    private static void topSellingProducts() {
        System.out.print("Enter value for N: ");
        int n = Integer.parseInt(scanner.nextLine().trim());
        List<Map.Entry<Product, Integer>> topSelling = reportService.topSellingProducts(n);
        if (topSelling.isEmpty()) {
            System.out.println("No sales items found.");
            return;
        }
        System.out.println("--- Top " + n + " Best-Selling Products ---");
        System.out.format("%-15s %-25s %-10s\n", "SKU", "Name", "Qty Sold");
        System.out.println("--------------------------------------------------------------------------------");
        for (Map.Entry<Product, Integer> entry : topSelling) {
            Product p = entry.getKey();
            System.out.format("%-15s %-25s %-10d\n", p.getSku(), p.getName(), entry.getValue());
        }
    }

    private static void revenueByCategory() {
        Map<String, BigDecimal> revenue = reportService.revenueByCategory();
        if (revenue.isEmpty()) {
            System.out.println("No sales revenue recorded.");
            return;
        }
        System.out.println("--- Revenue Grouped by Category ---");
        System.out.format("%-25s %-15s\n", "Category", "Revenue");
        System.out.println("-----------------------------------------------");
        revenue.forEach((category, total) -> System.out.format("%-25s $%-14.2f\n", category, total));
    }

    private static void lowStockAlert() {
        System.out.print("Enter stock threshold: ");
        int threshold = Integer.parseInt(scanner.nextLine().trim());
        List<Product> lowStock = reportService.lowStockProducts(threshold);
        if (lowStock.isEmpty()) {
            System.out.println("No products are below threshold stock quantity " + threshold);
            return;
        }
        System.out.println("--- Low Stock Alerts ---");
        System.out.format("%-15s %-25s %-10s\n", "SKU", "Name", "Stock Balance");
        System.out.println("-----------------------------------------------------------------");
        for (Product p : lowStock) {
            System.out.format("%-15s %-25s %-10d\n", p.getSku(), p.getName(), p.getStockQuantity());
        }
    }

    private static void revenueInPeriod() {
        System.out.print("Enter Start Date (yyyy-MM-dd): ");
        LocalDate from = LocalDate.parse(scanner.nextLine().trim());
        System.out.print("Enter End Date (yyyy-MM-dd): ");
        LocalDate to = LocalDate.parse(scanner.nextLine().trim());

        BigDecimal revenue = reportService.totalRevenueInPeriod(from, to);
        System.out.printf("Total sales revenue from %s to %s: $%.2f\n", from, to, revenue);
    }

    private static void importProductsFromCsv() {
        System.out.print("Enter CSV File Path [default: products.csv]: ");
        String path = scanner.nextLine().trim();
        if (path.isEmpty()) {
            path = "products.csv";
        }
        int successCount = csvImporter.importProducts(path);
        System.out.printf("CSV import complete. Imported %d valid products successfully.\n", successCount);
    }

    private static void exportInvoice() {
        System.out.print("Enter Order ID: ");
        Long orderId = Long.parseLong(scanner.nextLine().trim());
        Order order = new OrderRepository().findById(orderId).orElse(null);
        if (order == null) {
            System.out.println("Order not found for ID: " + orderId);
            return;
        }
        reportExporter.exportInvoice(order, "output");
        System.out.println("Invoice successfully exported to output/" + orderId + "_invoice.txt");
    }

    private static void exportSalesReport() {
        List<Product> lowStock = reportService.lowStockProducts(10);
        Map<String, BigDecimal> revenue = reportService.revenueByCategory();
        reportExporter.exportSalesReport(lowStock, revenue, "output");
        System.out.println("Sales report exported successfully to output/sales_report.txt");
    }

    private static void runFlashSale(boolean withSync) {
        System.out.print("Enter SKU of product to simulate: ");
        String sku = scanner.nextLine().trim();
        System.out.print("Enter Initial Stock: ");
        int stock = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Enter Number of Concurrent Threads: ");
        int threads = Integer.parseInt(scanner.nextLine().trim());

        System.out.println("Initializing flash sale simulation threads...");
        String result;
        if (withSync) {
            result = flashSaleSimulator.runWithSync(sku, stock, threads);
        } else {
            result = flashSaleSimulator.runWithoutSync(sku, stock, threads);
        }
        System.out.println("\nSimulation Result:");
        System.out.println(result);
    }

    private static void exitApplication() {
        System.out.println("Shutting down background threads...");
        running = false;
        if (autoExportThread != null) {
            autoExportThread.interrupt();
            try {
                autoExportThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println("Thank you for using StockPilot. Goodbye!");
    }
}
