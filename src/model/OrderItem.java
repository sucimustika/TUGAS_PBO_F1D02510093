package model;

import java.math.BigDecimal;

/**
 * Represents a line item belonging to an Order.
 */
public class OrderItem {
    private final int id;
    private final int orderId;
    private final int menuItemId;
    private final String menuItemName;
    private final int prepSeconds;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal subtotal;

    public OrderItem(
            int id,
            int orderId,
            int menuItemId,
            String menuItemName,
            int prepSeconds,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {
        this.id = id;
        this.orderId = orderId;
        this.menuItemId = menuItemId;
        this.menuItemName = menuItemName;
        this.prepSeconds = prepSeconds;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.subtotal = subtotal;
    }

    public int getId() {
        return id;
    }

    public int getOrderId() {
        return orderId;
    }

    public int getMenuItemId() {
        return menuItemId;
    }

    public String getMenuItemName() {
        return menuItemName;
    }

    public int getPrepSeconds() {
        return prepSeconds;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }
}
