package model;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a customer order together with its line items and audit log model.
 */
public class Order {
    private final int id;
    private final String customerName;
    private final OrderStatus status;
    private final String notes;
    private final BigDecimal totalAmount;
    private final Timestamp createdAt;
    private final Timestamp updatedAt;
    private final List<OrderItem> items;

    public Order(
            int id,
            String customerName,
            OrderStatus status,
            String notes,
            BigDecimal totalAmount,
            Timestamp createdAt,
            Timestamp updatedAt,
            List<OrderItem> items
    ) {
        this.id = id;
        this.customerName = customerName;
        this.status = status;
        this.notes = notes == null ? "" : notes;
        this.totalAmount = totalAmount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public int getId() {
        return id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void addItem(OrderItem item) {
        items.add(item);
    }

    public String getItemsSummary() {
        if (items.isEmpty()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(items.get(i).getMenuItemName());
        }
        return sb.toString();
    }

    public int getTotalQuantity() {
        int total = 0;
        for (OrderItem item : items) {
            total += item.getQuantity();
        }
        return total;
    }

    public int getTotalPrepSeconds() {
        int totalSeconds = 0;
        for (OrderItem item : items) {
            totalSeconds += item.getPrepSeconds() * item.getQuantity();
        }
        return Math.max(totalSeconds, 1);
    }

    /**
     * Immutable entry from the order_logs table for audit history display.
     */
    public static class LogEntry {
        private final int id;
        private final int orderId;
        private final OrderStatus status;
        private final String message;
        private final Timestamp createdAt;

        public LogEntry(int id, int orderId, OrderStatus status, String message, Timestamp createdAt) {
            this.id = id;
            this.orderId = orderId;
            this.status = status;
            this.message = message;
            this.createdAt = createdAt;
        }

        public int getId() {
            return id;
        }

        public int getOrderId() {
            return orderId;
        }

        public OrderStatus getStatus() {
            return status;
        }

        public String getMessage() {
            return message;
        }

        public Timestamp getCreatedAt() {
            return createdAt;
        }
    }
}
