package com.stockpilot.model;

import com.stockpilot.exception.InvalidInputException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a Customer's Order in the system.
 */
public class Order {
    private Long id;
    private Long customerId;
    private LocalDateTime orderDate;
    private BigDecimal totalAmount;
    private String status;
    private List<OrderItem> items = new ArrayList<>();

    public Order() {}

    public Order(Long customerId, LocalDateTime orderDate, BigDecimal totalAmount, String status) {
        setCustomerId(customerId);
        setOrderDate(orderDate);
        setTotalAmount(totalAmount);
        setStatus(status);
    }

    public Order(Long id, Long customerId, LocalDateTime orderDate, BigDecimal totalAmount, String status) {
        this.id = id;
        setCustomerId(customerId);
        setOrderDate(orderDate);
        setTotalAmount(totalAmount);
        setStatus(status);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        if (customerId == null) {
            throw new InvalidInputException("Customer ID cannot be null");
        }
        this.customerId = customerId;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        if (orderDate == null) {
            throw new InvalidInputException("Order date cannot be null");
        }
        this.orderDate = orderDate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidInputException("Total amount cannot be null or negative");
        }
        this.totalAmount = totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new InvalidInputException("Order status cannot be null or blank");
        }
        this.status = status.trim();
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public void addItem(OrderItem item) {
        if (item != null) {
            this.items.add(item);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Order{id=%d, customerId=%d, orderDate=%s, totalAmount=$%.2f, status='%s', itemsCount=%d}",
                id, customerId, orderDate, totalAmount, status, items.size());
    }
}
