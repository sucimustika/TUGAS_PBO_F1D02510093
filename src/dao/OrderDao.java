package dao;

import config.DbConfig;
import model.MenuItem;
import model.Order;
import model.OrderItem;
import model.OrderStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Transactional JDBC DAO for orders, order_items, and order_logs.
 */
public class OrderDao {
    private final DbConfig dbConfig;
    private final MenuDao menuDao;

    public OrderDao(DbConfig dbConfig, MenuDao menuDao) {
        this.dbConfig = dbConfig;
        this.menuDao = menuDao;
    }

    /**
     * Inserts an order, its order_item, and initial order_log in one JDBC transaction.
     */
    public int createOrder(String customerName, int menuItemId, int quantity, String notes) throws SQLException {
        if (customerName == null || customerName.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer / table name is required.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }

        String insertOrderSql = "INSERT INTO orders (customer_name, status, notes, total_amount) VALUES (?, ?, ?, ?)";
        String insertItemSql = "INSERT INTO order_items (order_id, menu_item_id, quantity, unit_price, subtotal) "
                + "VALUES (?, ?, ?, ?, ?)";
        String insertLogSql = "INSERT INTO order_logs (order_id, status, message) VALUES (?, ?, ?)";

        try (Connection conn = dbConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                MenuItem menu = menuDao.findById(conn, menuItemId);
                if (menu == null) {
                    throw new SQLException("Menu item not found or inactive (id=" + menuItemId + ").");
                }

                BigDecimal unitPrice = menu.getPrice();
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
                String cleanCustomer = customerName.trim();
                String cleanNotes = notes == null ? "" : notes.trim();

                int orderId;
                try (PreparedStatement psOrder = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                    psOrder.setString(1, cleanCustomer);
                    psOrder.setString(2, OrderStatus.QUEUED.name());
                    psOrder.setString(3, cleanNotes);
                    psOrder.setBigDecimal(4, subtotal);
                    psOrder.executeUpdate();

                    try (ResultSet keys = psOrder.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to retrieve generated order ID.");
                        }
                        orderId = keys.getInt(1);
                    }
                }

                try (PreparedStatement psItem = conn.prepareStatement(insertItemSql)) {
                    psItem.setInt(1, orderId);
                    psItem.setInt(2, menu.getId());
                    psItem.setInt(3, quantity);
                    psItem.setBigDecimal(4, unitPrice);
                    psItem.setBigDecimal(5, subtotal);
                    psItem.executeUpdate();
                }

                try (PreparedStatement psLog = conn.prepareStatement(insertLogSql)) {
                    psLog.setInt(1, orderId);
                    psLog.setString(2, OrderStatus.QUEUED.name());
                    psLog.setString(3, "Order created: " + menu.getName() + " x" + quantity);
                    psLog.executeUpdate();
                }

                conn.commit();
                return orderId;
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Reads all orders along with their joined menu item details.
     */
    public List<Order> findAllOrders() throws SQLException {
        String sql = "SELECT o.id AS order_id, o.customer_name, o.status, o.notes, o.total_amount, "
                + "o.created_at, o.updated_at, "
                + "oi.id AS item_id, oi.menu_item_id, m.name AS menu_name, m.prep_seconds, "
                + "oi.quantity, oi.unit_price, oi.subtotal "
                + "FROM orders o "
                + "LEFT JOIN order_items oi ON oi.order_id = o.id "
                + "LEFT JOIN menu_items m ON m.id = oi.menu_item_id "
                + "ORDER BY FIELD(o.status, 'BREWING', 'QUEUED', 'READY', 'CANCELLED'), o.id DESC, oi.id ASC";

        Map<Integer, Order> orderMap = new LinkedHashMap<>();

        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int orderId = rs.getInt("order_id");
                Order order = orderMap.get(orderId);
                if (order == null) {
                    order = new Order(
                            orderId,
                            rs.getString("customer_name"),
                            OrderStatus.fromString(rs.getString("status")),
                            rs.getString("notes"),
                            rs.getBigDecimal("total_amount"),
                            rs.getTimestamp("created_at"),
                            rs.getTimestamp("updated_at"),
                            new ArrayList<>()
                    );
                    orderMap.put(orderId, order);
                }

                int itemId = rs.getInt("item_id");
                if (!rs.wasNull()) {
                    OrderItem item = new OrderItem(
                            itemId,
                            orderId,
                            rs.getInt("menu_item_id"),
                            rs.getString("menu_name"),
                            rs.getInt("prep_seconds"),
                            rs.getInt("quantity"),
                            rs.getBigDecimal("unit_price"),
                            rs.getBigDecimal("subtotal")
                    );
                    order.addItem(item);
                }
            }
        }
        return new ArrayList<>(orderMap.values());
    }

    /**
     * Reads audit logs for the specified order.
     */
    public List<Order.LogEntry> findLogsByOrderId(int orderId) throws SQLException {
        String sql = "SELECT id, order_id, status, message, created_at "
                + "FROM order_logs WHERE order_id = ? ORDER BY id ASC";
        List<Order.LogEntry> logs = new ArrayList<>();

        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(new Order.LogEntry(
                            rs.getInt("id"),
                            rs.getInt("order_id"),
                            OrderStatus.fromString(rs.getString("status")),
                            rs.getString("message"),
                            rs.getTimestamp("created_at")
                    ));
                }
            }
        }
        return logs;
    }

    /**
     * Updates an order's status and records an audit log entry transactionally.
     */
    public void updateOrderStatus(int orderId, OrderStatus newStatus, String logMessage) throws SQLException {
        String updateSql = "UPDATE orders SET status = ? WHERE id = ?";
        String insertLogSql = "INSERT INTO order_logs (order_id, status, message) VALUES (?, ?, ?)";

        try (Connection conn = dbConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psUpdate = conn.prepareStatement(updateSql)) {
                    psUpdate.setString(1, newStatus.name());
                    psUpdate.setInt(2, orderId);
                    int affected = psUpdate.executeUpdate();
                    if (affected == 0) {
                        throw new SQLException("Order #" + orderId + " does not exist.");
                    }
                }

                try (PreparedStatement psLog = conn.prepareStatement(insertLogSql)) {
                    psLog.setInt(1, orderId);
                    psLog.setString(2, newStatus.name());
                    psLog.setString(3, logMessage);
                    psLog.executeUpdate();
                }

                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Updates an order's notes and records the update in order_logs transactionally.
     */
    public void updateOrderNotes(int orderId, String notes) throws SQLException {
        String selectStatusSql = "SELECT status FROM orders WHERE id = ?";
        String updateNotesSql = "UPDATE orders SET notes = ? WHERE id = ?";
        String insertLogSql = "INSERT INTO order_logs (order_id, status, message) VALUES (?, ?, ?)";
        String cleanNotes = notes == null ? "" : notes.trim();

        try (Connection conn = dbConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                OrderStatus currentStatus;
                try (PreparedStatement psSelect = conn.prepareStatement(selectStatusSql)) {
                    psSelect.setInt(1, orderId);
                    try (ResultSet rs = psSelect.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Order #" + orderId + " does not exist.");
                        }
                        currentStatus = OrderStatus.fromString(rs.getString("status"));
                    }
                }

                try (PreparedStatement psUpdate = conn.prepareStatement(updateNotesSql)) {
                    psUpdate.setString(1, cleanNotes);
                    psUpdate.setInt(2, orderId);
                    psUpdate.executeUpdate();
                }

                try (PreparedStatement psLog = conn.prepareStatement(insertLogSql)) {
                    psLog.setInt(1, orderId);
                    psLog.setString(2, currentStatus.name());
                    psLog.setString(3, cleanNotes.isEmpty() ? "Notes cleared" : "Notes updated: " + cleanNotes);
                    psLog.executeUpdate();
                }

                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    /**
     * Deletes an order and its dependent records inside a single transaction.
     */
    public void deleteOrder(int orderId) throws SQLException {
        String deleteLogsSql = "DELETE FROM order_logs WHERE order_id = ?";
        String deleteItemsSql = "DELETE FROM order_items WHERE order_id = ?";
        String deleteOrderSql = "DELETE FROM orders WHERE id = ?";

        try (Connection conn = dbConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psLogs = conn.prepareStatement(deleteLogsSql)) {
                    psLogs.setInt(1, orderId);
                    psLogs.executeUpdate();
                }
                try (PreparedStatement psItems = conn.prepareStatement(deleteItemsSql)) {
                    psItems.setInt(1, orderId);
                    psItems.executeUpdate();
                }
                try (PreparedStatement psOrder = conn.prepareStatement(deleteOrderSql)) {
                    psOrder.setInt(1, orderId);
                    int affected = psOrder.executeUpdate();
                    if (affected == 0) {
                        throw new SQLException("Order #" + orderId + " does not exist.");
                    }
                }

                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                restoreAutoCommit(conn);
            }
        }
    }

    private void rollbackQuietly(Connection conn, Exception original) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
        }
    }

    private void restoreAutoCommit(Connection conn) {
        try {
            if (!conn.getAutoCommit()) {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ignored) {
            // Connection is closing via try-with-resources.
        }
    }
}
