package com.stockpilot.service;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service class for producing sales reports and inventory analytics using Stream API.
 */
public class ReportService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    /**
     * Constructs a ReportService.
     *
     * @param orderRepository the order database repository
     * @param productRepository the product database repository
     */
    public ReportService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    /**
     * Computes the top-N best-selling products based on quantity sold.
     *
     * @param n the number of products to return
     * @return a sorted list of Product to total quantity entries
     */
    public List<Map.Entry<Product, Integer>> topSellingProducts(int n) {
        List<Order> orders = orderRepository.findAll();
        
        Map<Long, Integer> productQuantities = orders.stream()
                .flatMap(order -> order.getItems().stream())
                .collect(Collectors.groupingBy(
                        OrderItem::getProductId,
                        Collectors.summingInt(OrderItem::getQuantity)
                ));

        return productQuantities.entrySet().stream()
                .map(entry -> {
                    Product p = productRepository.findById(entry.getKey()).orElse(null);
                    return Map.entry(p, entry.getValue());
                })
                .filter(entry -> entry.getKey() != null)
                .sorted((e1, e2) -> e2.getValue().compareTo(e1.getValue()))
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * Computes total revenue grouped by product category.
     *
     * @return a Map of Category String to total revenue BigDecimal
     */
    public Map<String, BigDecimal> revenueByCategory() {
        List<Order> orders = orderRepository.findAll();
        
        return orders.stream()
                .flatMap(order -> order.getItems().stream())
                .collect(Collectors.groupingBy(
                        item -> {
                            Product p = productRepository.findById(item.getProductId()).orElse(null);
                            return p != null ? p.getCategory() : "Unknown";
                        },
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())),
                                BigDecimal::add
                        )
                ));
    }

    /**
     * Filters products that fall below a certain stock threshold.
     *
     * @param threshold the stock limit
     * @return list of low stock products sorted by stock quantity ascending
     */
    public List<Product> lowStockProducts(int threshold) {
        List<Product> products = productRepository.findAll();
        
        return products.stream()
                .filter(p -> p.getStockQuantity() < threshold)
                .sorted((p1, p2) -> Integer.compare(p1.getStockQuantity(), p2.getStockQuantity()))
                .collect(Collectors.toList());
    }

    /**
     * Computes total revenue earned within a specific date range.
     *
     * @param from starting date (inclusive)
     * @param to ending date (inclusive)
     * @return sum of order totals
     */
    public BigDecimal totalRevenueInPeriod(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return BigDecimal.ZERO;
        }
        LocalDateTime startOfDay = from.atStartOfDay();
        LocalDateTime endOfDay = to.plusDays(1).atStartOfDay().minusNanos(1);
        
        List<Order> orders = orderRepository.findAll();
        
        return orders.stream()
                .filter(o -> !o.getOrderDate().isBefore(startOfDay) && !o.getOrderDate().isAfter(endOfDay))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
