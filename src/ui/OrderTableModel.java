package ui;

import model.Order;
import model.OrderStatus;

import javax.swing.table.AbstractTableModel;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Table model for displaying orders on the Smart Cafe order board.
 */
public class OrderTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {
            "ID", "Customer / Table", "Menu", "Qty", "Total", "Prep", "Status", "Notes", "Created"
    };
    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private final List<Order> orders = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");

    public void setOrders(List<Order> newOrders) {
        orders.clear();
        if (newOrders != null) {
            orders.addAll(newOrders);
        }
        fireTableDataChanged();
    }

    public Order getOrderAt(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= orders.size()) {
            return null;
        }
        return orders.get(rowIndex);
    }

    public int findRowByOrderId(int orderId) {
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).getId() == orderId) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return orders.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        if (columnIndex == 0 || columnIndex == 3) {
            return Integer.class;
        }
        if (columnIndex == 6) {
            return OrderStatus.class;
        }
        return String.class;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Order order = orders.get(rowIndex);
        switch (columnIndex) {
            case 0:
                return order.getId();
            case 1:
                return order.getCustomerName();
            case 2:
                return order.getItemsSummary();
            case 3:
                return order.getTotalQuantity();
            case 4:
                return formatCurrency(order.getTotalAmount());
            case 5:
                return order.getTotalPrepSeconds() + "s";
            case 6:
                return order.getStatus();
            case 7:
                return order.getNotes().isEmpty() ? "-" : order.getNotes();
            case 8:
                return formatTimestamp(order.getCreatedAt());
            default:
                return "";
        }
    }

    private String formatCurrency(BigDecimal amount) {
        if (amount == null) {
            return "Rp 0";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(ID_LOCALE);
        nf.setMaximumFractionDigits(0);
        return "Rp " + nf.format(amount);
    }

    private String formatTimestamp(Timestamp ts) {
        if (ts == null) {
            return "-";
        }
        return timeFormat.format(ts);
    }
}
