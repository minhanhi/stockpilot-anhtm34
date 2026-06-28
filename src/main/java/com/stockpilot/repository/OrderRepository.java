package com.stockpilot.repository;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.util.DBConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC-based repository implementation for Order.
 * Manages transactional checkouts and order items.
 */
public class OrderRepository implements Repository<Order, Long> {

    @Override
    public Order save(Order entity) {
        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            // 1. Lock and adjust stock for each item in the order
            String lockSql = "SELECT name, stock_quantity, sku FROM products WHERE id = ? FOR UPDATE";
            String updateStockSql = "UPDATE products SET stock_quantity = stock_quantity - ? WHERE id = ?";
            
            try (PreparedStatement lockPs = conn.prepareStatement(lockSql);
                 PreparedStatement updateStockPs = conn.prepareStatement(updateStockSql)) {
                
                for (OrderItem item : entity.getItems()) {
                    lockPs.setLong(1, item.getProductId());
                    try (ResultSet rs = lockPs.executeQuery()) {
                        if (!rs.next()) {
                            throw new ProductNotFoundException("Product with ID " + item.getProductId() + " not found during checkout.");
                        }
                        
                        String name = rs.getString("name");
                        String sku = rs.getString("sku");
                        int currentStock = rs.getInt("stock_quantity");
                        
                        if (currentStock < item.getQuantity()) {
                            throw new InsufficientStockException(
                                    String.format("Insufficient stock for product '%s' (%s). Required: %d, Available: %d",
                                            name, sku, item.getQuantity(), currentStock)
                            );
                        }
                    }

                    // Decrement stock in database
                    updateStockPs.setInt(1, item.getQuantity());
                    updateStockPs.setLong(2, item.getProductId());
                    updateStockPs.executeUpdate();
                }
            }

            // 2. Insert Order
            String insertOrderSql = "INSERT INTO orders (customer_id, order_date, total_amount, status) VALUES (?, ?, ?, ?)";
            try (PreparedStatement orderPs = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                orderPs.setLong(1, entity.getCustomerId());
                orderPs.setTimestamp(2, Timestamp.valueOf(entity.getOrderDate()));
                orderPs.setBigDecimal(3, entity.getTotalAmount());
                orderPs.setString(4, entity.getStatus());
                
                orderPs.executeUpdate();
                
                try (ResultSet rs = orderPs.getGeneratedKeys()) {
                    if (rs.next()) {
                        entity.setId(rs.getLong(1));
                    }
                }
            }

            // 3. Insert Order Items
            String insertItemSql = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
            try (PreparedStatement itemPs = conn.prepareStatement(insertItemSql, Statement.RETURN_GENERATED_KEYS)) {
                for (OrderItem item : entity.getItems()) {
                    item.setOrderId(entity.getId());
                    itemPs.setLong(1, item.getOrderId());
                    itemPs.setLong(2, item.getProductId());
                    itemPs.setInt(3, item.getQuantity());
                    itemPs.setBigDecimal(4, item.getUnitPrice());
                    
                    itemPs.executeUpdate();
                    
                    try (ResultSet rs = itemPs.getGeneratedKeys()) {
                        if (rs.next()) {
                            item.setId(rs.getLong(1));
                        }
                    }
                }
            }

            conn.commit();
            return entity;
        } catch (SQLException | RuntimeException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    throw new DataAccessException("Failed to rollback transaction during checkout", ex);
                }
            }
            if (e instanceof ProductNotFoundException || e instanceof InsufficientStockException) {
                throw (RuntimeException) e;
            }
            throw new DataAccessException("Database transaction error during checkout", e);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    // Ignore or log connection close failures
                }
            }
        }
    }

    @Override
    public Optional<Order> findById(Long id) {
        String orderSql = "SELECT * FROM orders WHERE id = ?";
        String itemsSql = "SELECT * FROM order_items WHERE order_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement orderPs = conn.prepareStatement(orderSql);
             PreparedStatement itemsPs = conn.prepareStatement(itemsSql)) {

            orderPs.setLong(1, id);
            Order order = null;
            try (ResultSet rs = orderPs.executeQuery()) {
                if (rs.next()) {
                    order = new Order(
                            rs.getLong("id"),
                            rs.getLong("customer_id"),
                            rs.getTimestamp("order_date").toLocalDateTime(),
                            rs.getBigDecimal("total_amount"),
                            rs.getString("status")
                    );
                }
            }

            if (order != null) {
                itemsPs.setLong(1, id);
                try (ResultSet rs = itemsPs.executeQuery()) {
                    List<OrderItem> items = new ArrayList<>();
                    while (rs.next()) {
                        items.add(new OrderItem(
                                rs.getLong("id"),
                                rs.getLong("order_id"),
                                rs.getLong("product_id"),
                                rs.getInt("quantity"),
                                rs.getBigDecimal("unit_price")
                        ));
                    }
                    order.setItems(items);
                }
                return Optional.of(order);
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Error finding order by ID: " + id, e);
        }
    }

    @Override
    public List<Order> findAll() {
        String sql = "SELECT * FROM orders ORDER BY order_date DESC";
        List<Order> orders = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Order order = new Order(
                        rs.getLong("id"),
                        rs.getLong("customer_id"),
                        rs.getTimestamp("order_date").toLocalDateTime(),
                        rs.getBigDecimal("total_amount"),
                        rs.getString("status")
                );
                // Dynamically fetch items for each order for completeness
                order.setItems(findItemsByOrderId(order.getId()));
                orders.add(order);
            }
            return orders;
        } catch (SQLException e) {
            throw new DataAccessException("Error fetching all orders", e);
        }
    }

    @Override
    public Order update(Order entity) {
        String sql = "UPDATE orders SET customer_id = ?, order_date = ?, total_amount = ?, status = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, entity.getCustomerId());
            ps.setTimestamp(2, Timestamp.valueOf(entity.getOrderDate()));
            ps.setBigDecimal(3, entity.getTotalAmount());
            ps.setString(4, entity.getStatus());
            ps.setLong(5, entity.getId());
            
            ps.executeUpdate();
            return entity;
        } catch (SQLException e) {
            throw new DataAccessException("Error updating order: " + entity, e);
        }
    }

    @Override
    public void deleteById(Long id) {
        // Delete order items first due to foreign keys
        String deleteItemsSql = "DELETE FROM order_items WHERE order_id = ?";
        String deleteOrderSql = "DELETE FROM orders WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement itemsPs = conn.prepareStatement(deleteItemsSql);
             PreparedStatement orderPs = conn.prepareStatement(deleteOrderSql)) {
            
            itemsPs.setLong(1, id);
            itemsPs.executeUpdate();
            
            orderPs.setLong(1, id);
            orderPs.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Error deleting order with ID: " + id, e);
        }
    }

    private List<OrderItem> findItemsByOrderId(Long orderId) {
        String sql = "SELECT * FROM order_items WHERE order_id = ?";
        List<OrderItem> items = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new OrderItem(
                            rs.getLong("id"),
                            rs.getLong("order_id"),
                            rs.getLong("product_id"),
                            rs.getInt("quantity"),
                            rs.getBigDecimal("unit_price")
                    ));
                }
            }
            return items;
        } catch (SQLException e) {
            throw new DataAccessException("Error fetching items for order ID: " + orderId, e);
        }
    }
}
