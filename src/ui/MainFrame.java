package ui;

import config.DbConfig;
import model.MenuItem;
import model.Order;
import model.OrderStatus;
import service.CafeService;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * Main Swing window for the Smart Cafe Barista Order Board.
 * Follows a clean split-pane layout without decorative clutter.
 */
public class MainFrame extends JFrame {
    private static final Color BG_APP = new Color(245, 246, 248);
    private static final Color BG_SURFACE = Color.WHITE;
    private static final Color BORDER_MUTED = new Color(216, 221, 227);
    private static final Color TEXT_PRIMARY = new Color(31, 36, 43);
    private static final Color TEXT_MUTED = new Color(96, 106, 118);

    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private final CafeService cafeService;
    private final DbConfig dbConfig;
    private final OrderTableModel orderTableModel;

    // Header controls
    private final JLabel boardStatusLabel = new JLabel("Ready");
    private final JButton refreshButton = new JButton("Refresh");

    // New Order form controls
    private final JTextField customerField = new JTextField(16);
    private final JComboBox<MenuItem> menuComboBox = new JComboBox<>();
    private final JSpinner quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
    private final JTextField notesField = new JTextField(16);
    private final JLabel orderPreviewLabel = new JLabel("Total: Rp 0 | Prep: 0s");
    private final JButton saveOrderButton = new JButton("Save Order");
    private final JLabel saveStatusLabel = new JLabel("Ready");

    // Selected Order controls
    private final JLabel selectedOrderLabel = new JLabel("No order selected");
    private final JTextField editNotesField = new JTextField(16);
    private final JButton updateNotesButton = new JButton("Update Notes");
    private final JButton startBrewButton = new JButton("Start Brewing");
    private final JButton markReadyButton = new JButton("Mark Ready");
    private final JButton cancelOrderButton = new JButton("Cancel Order");
    private final JButton deleteOrderButton = new JButton("Delete Order");

    // Board table & barista queue controls
    private final JTable orderTable;
    private final JLabel baristaStatusLabel = new JLabel("Barista idle");
    private final JProgressBar brewProgressBar = new JProgressBar(0, 100);
    private final JTextArea logTextArea = new JTextArea(5, 40);

    private Integer pendingSelectOrderId = null;

    public MainFrame(CafeService cafeService, DbConfig dbConfig) {
        super("Smart Cafe - Barista Order Board");
        this.cafeService = cafeService;
        this.dbConfig = dbConfig;
        this.orderTableModel = new OrderTableModel();
        this.orderTable = new JTable(orderTableModel);

        initComponents();
        registerListeners();
        loadInitialData();
    }

    private void initComponents() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(960, 620));
        setPreferredSize(new Dimension(1080, 680));

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(BG_APP);
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        setContentPane(root);

        root.add(buildHeaderPanel(), BorderLayout.NORTH);

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                buildLeftPanel(),
                buildRightPanel()
        );
        splitPane.setDividerLocation(345);
        splitPane.setResizeWeight(0.0);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        root.add(splitPane, BorderLayout.CENTER);

        pack();
        setLocationRelativeTo(null);
        updateSelectedOrderControls();
    }

    private JPanel buildHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(BG_SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_MUTED),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JPanel titleGroup = new JPanel(new GridLayout(2, 1, 0, 2));
        titleGroup.setOpaque(false);

        JLabel title = new JLabel("Smart Cafe - Barista Order Board");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        title.setForeground(TEXT_PRIMARY);

        JLabel dbInfo = new JLabel("Database: " + dbConfig.getConnectionSummary());
        dbInfo.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        dbInfo.setForeground(TEXT_MUTED);

        titleGroup.add(title);
        titleGroup.add(dbInfo);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightActions.setOpaque(false);
        boardStatusLabel.setForeground(TEXT_MUTED);
        rightActions.add(boardStatusLabel);
        rightActions.add(refreshButton);

        header.add(titleGroup, BorderLayout.WEST);
        header.add(rightActions, BorderLayout.EAST);
        return header;
    }

    private JPanel buildLeftPanel() {
        JPanel left = new JPanel(new BorderLayout(0, 10));
        left.setOpaque(false);
        left.add(buildNewOrderPanel(), BorderLayout.NORTH);
        left.add(buildSelectedOrderPanel(), BorderLayout.CENTER);
        return left;
    }

    private JPanel buildNewOrderPanel() {
        JPanel panel = createSectionPanel("New Order");
        panel.setLayout(new BorderLayout(0, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        menuComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof MenuItem) {
                    setText(value.toString());
                }
                return this;
            }
        });

        addFormRow(form, gbc, 0, "Customer / Table:", customerField);
        addFormRow(form, gbc, 1, "Menu Item:", menuComboBox);
        addFormRow(form, gbc, 2, "Quantity:", quantitySpinner);
        addFormRow(form, gbc, 3, "Notes:", notesField);

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        orderPreviewLabel.setForeground(TEXT_MUTED);
        orderPreviewLabel.setBorder(new EmptyBorder(4, 0, 2, 0));
        form.add(orderPreviewLabel, gbc);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        saveStatusLabel.setForeground(TEXT_MUTED);
        footer.add(saveOrderButton, BorderLayout.WEST);
        footer.add(saveStatusLabel, BorderLayout.CENTER);

        panel.add(form, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildSelectedOrderPanel() {
        JPanel panel = createSectionPanel("Order Actions");
        panel.setLayout(new BorderLayout(0, 10));

        JPanel topInfo = new JPanel(new GridLayout(3, 1, 0, 6));
        topInfo.setOpaque(false);

        selectedOrderLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        selectedOrderLabel.setForeground(TEXT_PRIMARY);

        JPanel notesRow = new JPanel(new BorderLayout(6, 0));
        notesRow.setOpaque(false);
        notesRow.add(editNotesField, BorderLayout.CENTER);
        notesRow.add(updateNotesButton, BorderLayout.EAST);

        topInfo.add(selectedOrderLabel);
        topInfo.add(new JLabel("Edit Order Notes:"));
        topInfo.add(notesRow);

        JPanel actionGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        actionGrid.setOpaque(false);
        actionGrid.add(startBrewButton);
        actionGrid.add(markReadyButton);
        actionGrid.add(cancelOrderButton);
        actionGrid.add(deleteOrderButton);

        JPanel wrapper = new JPanel(new BorderLayout(0, 10));
        wrapper.setOpaque(false);
        wrapper.add(topInfo, BorderLayout.NORTH);
        wrapper.add(actionGrid, BorderLayout.SOUTH);

        panel.add(wrapper, BorderLayout.NORTH);
        return panel;
    }

    private JPanel buildRightPanel() {
        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.setOpaque(false);

        JPanel tablePanel = createSectionPanel("Order Queue & History");
        tablePanel.setLayout(new BorderLayout());

        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderTable.setRowHeight(26);
        orderTable.setShowGrid(true);
        orderTable.setGridColor(new Color(234, 237, 240));
        orderTable.setFillsViewportHeight(true);
        orderTable.getTableHeader().setReorderingAllowed(false);

        configureTableColumns();
        orderTable.setDefaultRenderer(OrderStatus.class, new StatusCellRenderer());

        JScrollPane tableScroll = new JScrollPane(orderTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(BORDER_MUTED));
        tablePanel.add(tableScroll, BorderLayout.CENTER);

        JPanel queuePanel = createSectionPanel("Barista Queue & Order Logs");
        queuePanel.setLayout(new BorderLayout(0, 8));

        JPanel brewRow = new JPanel(new BorderLayout(10, 4));
        brewRow.setOpaque(false);
        baristaStatusLabel.setForeground(TEXT_PRIMARY);
        brewProgressBar.setStringPainted(true);
        brewProgressBar.setValue(0);
        brewProgressBar.setString("Idle");
        brewRow.add(baristaStatusLabel, BorderLayout.NORTH);
        brewRow.add(brewProgressBar, BorderLayout.CENTER);

        logTextArea.setEditable(false);
        logTextArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        logTextArea.setBackground(new Color(250, 251, 252));
        logTextArea.setBorder(new EmptyBorder(4, 6, 4, 6));
        JScrollPane logScroll = new JScrollPane(logTextArea);
        logScroll.setBorder(BorderFactory.createLineBorder(BORDER_MUTED));

        queuePanel.add(brewRow, BorderLayout.NORTH);
        queuePanel.add(logScroll, BorderLayout.CENTER);

        right.add(tablePanel, BorderLayout.CENTER);
        right.add(queuePanel, BorderLayout.SOUTH);
        return right;
    }

    private void configureTableColumns() {
        TableColumnModel cols = orderTable.getColumnModel();
        cols.getColumn(0).setPreferredWidth(42);   // ID
        cols.getColumn(0).setMaxWidth(60);
        cols.getColumn(1).setPreferredWidth(140);  // Customer
        cols.getColumn(2).setPreferredWidth(120);  // Menu
        cols.getColumn(3).setPreferredWidth(42);   // Qty
        cols.getColumn(3).setMaxWidth(55);
        cols.getColumn(4).setPreferredWidth(85);   // Total
        cols.getColumn(5).setPreferredWidth(50);   // Prep
        cols.getColumn(5).setMaxWidth(65);
        cols.getColumn(6).setPreferredWidth(85);   // Status
        cols.getColumn(7).setPreferredWidth(130);  // Notes
        cols.getColumn(8).setPreferredWidth(75);   // Created

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        cols.getColumn(0).setCellRenderer(centerRenderer);
        cols.getColumn(3).setCellRenderer(centerRenderer);
        cols.getColumn(5).setCellRenderer(centerRenderer);
        cols.getColumn(8).setCellRenderer(centerRenderer);
    }

    private JPanel createSectionPanel(String title) {
        JPanel panel = new JPanel();
        panel.setBackground(BG_SURFACE);
        Border line = BorderFactory.createLineBorder(BORDER_MUTED);
        TitledBorder titled = BorderFactory.createTitledBorder(line, title);
        titled.setTitleColor(TEXT_PRIMARY);
        titled.setTitleFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        panel.setBorder(BorderFactory.createCompoundBorder(titled, new EmptyBorder(8, 10, 10, 10)));
        return panel;
    }

    private void addFormRow(JPanel form, GridBagConstraints gbc, int row, String labelText, Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weightx = 0.0;
        JLabel label = new JLabel(labelText);
        label.setForeground(TEXT_PRIMARY);
        form.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(field, gbc);
    }

    private void registerListeners() {
        menuComboBox.addActionListener(e -> updateOrderPreview());
        quantitySpinner.addChangeListener(e -> updateOrderPreview());

        saveOrderButton.addActionListener(e -> handleSaveOrder());
        notesField.addActionListener(e -> handleSaveOrder());
        refreshButton.addActionListener(e -> loadOrdersAsync("Refreshing..."));

        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectedOrderControls();
                loadSelectedOrderLogs();
            }
        });

        updateNotesButton.addActionListener(e -> handleUpdateNotes());
        startBrewButton.addActionListener(e -> handleStartBrewing());
        markReadyButton.addActionListener(e -> handleMarkReady());
        cancelOrderButton.addActionListener(e -> handleCancelOrder());
        deleteOrderButton.addActionListener(e -> handleDeleteOrder());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (cafeService.hasActiveBrewJobs()) {
                    int confirm = JOptionPane.showConfirmDialog(
                            MainFrame.this,
                            "A barista brew job is still running. Exit anyway?",
                            "Confirm Exit",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE
                    );
                    if (confirm != JOptionPane.YES_OPTION) {
                        return;
                    }
                }
                cafeService.shutdown();
                dispose();
                System.exit(0);
            }
        });
    }

    private void loadInitialData() {
        boardStatusLabel.setText("Loading menu & orders...");
        refreshButton.setEnabled(false);

        cafeService.loadMenuItemsAsync(new CafeService.AsyncCallback<List<MenuItem>>() {
            @Override
            public void onSuccess(List<MenuItem> items) {
                menuComboBox.removeAllItems();
                for (MenuItem item : items) {
                    menuComboBox.addItem(item);
                }
                updateOrderPreview();
                loadOrdersAsync("Loading orders...");
            }

            @Override
            public void onError(Throwable error) {
                refreshButton.setEnabled(true);
                boardStatusLabel.setText("Database connection error");
                showError("Failed to load menu items from database", error);
            }
        });
    }

    private void loadOrdersAsync(String loadingText) {
        refreshButton.setEnabled(false);
        boardStatusLabel.setText(loadingText);

        Order currentlySelected = getSelectedOrder();
        if (pendingSelectOrderId == null && currentlySelected != null) {
            pendingSelectOrderId = currentlySelected.getId();
        }

        cafeService.loadOrdersAsync(new CafeService.AsyncCallback<List<Order>>() {
            @Override
            public void onSuccess(List<Order> orders) {
                orderTableModel.setOrders(orders);
                restoreTableSelection();
                updateSelectedOrderControls();
                boardStatusLabel.setText("Loaded " + orders.size() + " orders");
                refreshButton.setEnabled(true);
            }

            @Override
            public void onError(Throwable error) {
                pendingSelectOrderId = null;
                boardStatusLabel.setText("Load failed");
                refreshButton.setEnabled(true);
                showError("Failed to load orders from database", error);
            }
        });
    }

    private void restoreTableSelection() {
        if (pendingSelectOrderId != null) {
            int row = orderTableModel.findRowByOrderId(pendingSelectOrderId);
            if (row >= 0) {
                orderTable.setRowSelectionInterval(row, row);
            }
            pendingSelectOrderId = null;
        }
    }

    private void updateOrderPreview() {
        MenuItem selectedMenu = (MenuItem) menuComboBox.getSelectedItem();
        if (selectedMenu == null) {
            orderPreviewLabel.setText("Total: Rp 0 | Prep: 0s");
            return;
        }
        int qty = (Integer) quantitySpinner.getValue();
        BigDecimal total = selectedMenu.getPrice().multiply(BigDecimal.valueOf(qty));
        int prep = selectedMenu.getPrepSeconds() * qty;

        NumberFormat nf = NumberFormat.getNumberInstance(ID_LOCALE);
        nf.setMaximumFractionDigits(0);
        orderPreviewLabel.setText("Total: Rp " + nf.format(total) + " | Est. Brew: " + prep + "s");
    }

    private void handleSaveOrder() {
        String customerName = customerField.getText().trim();
        MenuItem selectedMenu = (MenuItem) menuComboBox.getSelectedItem();
        int quantity = (Integer) quantitySpinner.getValue();
        String notes = notesField.getText().trim();

        if (customerName.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Customer / Table name cannot be empty.",
                    "Validation",
                    JOptionPane.WARNING_MESSAGE
            );
            customerField.requestFocusInWindow();
            return;
        }
        if (selectedMenu == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "No active menu item is loaded.",
                    "Validation",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        // Required UX flow: click handler -> disable button -> show label "Saving..."
        saveOrderButton.setEnabled(false);
        saveStatusLabel.setText("Saving...");

        cafeService.createOrderAsync(
                customerName,
                selectedMenu.getId(),
                quantity,
                notes,
                new CafeService.AsyncCallback<Integer>() {
                    @Override
                    public void onSuccess(Integer newOrderId) {
                        saveOrderButton.setEnabled(true);
                        saveStatusLabel.setText("Saved (#" + newOrderId + ")");
                        customerField.setText("");
                        notesField.setText("");
                        quantitySpinner.setValue(1);
                        pendingSelectOrderId = newOrderId;
                        loadOrdersAsync("Refreshing board...");
                    }

                    @Override
                    public void onError(Throwable error) {
                        saveOrderButton.setEnabled(true);
                        saveStatusLabel.setText("Save failed");
                        showError("Failed to save order (transaction rolled back)", error);
                    }
                }
        );
    }

    private void handleUpdateNotes() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }

        String updatedNotes = editNotesField.getText().trim();
        updateNotesButton.setEnabled(false);
        boardStatusLabel.setText("Saving...");

        pendingSelectOrderId = selected.getId();
        cafeService.updateOrderNotesAsync(selected.getId(), updatedNotes, new CafeService.AsyncCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateNotesButton.setEnabled(true);
                boardStatusLabel.setText("Notes updated");
                loadOrdersAsync("Refreshing...");
            }

            @Override
            public void onError(Throwable error) {
                updateNotesButton.setEnabled(true);
                boardStatusLabel.setText("Update failed");
                showError("Failed to update order notes", error);
            }
        });
    }

    private void handleStartBrewing() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        if (selected.getStatus() != OrderStatus.QUEUED) {
            JOptionPane.showMessageDialog(
                    this,
                    "Only QUEUED orders can be started.",
                    "Barista Queue",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        startBrewButton.setEnabled(false);
        baristaStatusLabel.setText("Queued for barista: #" + selected.getId() + " (" + selected.getItemsSummary() + ")");

        cafeService.startBrewingAsync(selected, new CafeService.BrewListener() {
            @Override
            public void onStarted(Order order, int totalSeconds) {
                baristaStatusLabel.setText("Brewing #" + order.getId() + " - " + order.getItemsSummary()
                        + " (0s / " + totalSeconds + "s)");
                brewProgressBar.setValue(0);
                brewProgressBar.setString("0%");
                pendingSelectOrderId = order.getId();
                loadOrdersAsync("Brewing #" + order.getId() + "...");
            }

            @Override
            public void onProgress(Order order, int elapsedSeconds, int totalSeconds, int percent) {
                baristaStatusLabel.setText("Brewing #" + order.getId() + " - " + order.getItemsSummary()
                        + " (" + elapsedSeconds + "s / " + totalSeconds + "s)");
                brewProgressBar.setValue(percent);
                brewProgressBar.setString(percent + "%");
            }

            @Override
            public void onCompleted(Order order) {
                baristaStatusLabel.setText("Completed #" + order.getId() + " (" + order.getItemsSummary() + ")");
                brewProgressBar.setValue(100);
                brewProgressBar.setString("100% - Ready");
                pendingSelectOrderId = order.getId();
                loadOrdersAsync("Order #" + order.getId() + " ready");
            }

            @Override
            public void onFailed(Order order, Throwable error) {
                baristaStatusLabel.setText("Barista idle (error on #" + order.getId() + ")");
                brewProgressBar.setValue(0);
                brewProgressBar.setString("Error");
                updateSelectedOrderControls();
                showError("Barista simulation failed for Order #" + order.getId(), error);
            }
        });
    }

    private void handleMarkReady() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        markReadyButton.setEnabled(false);
        boardStatusLabel.setText("Updating...");
        pendingSelectOrderId = selected.getId();

        cafeService.updateOrderStatusAsync(
                selected.getId(),
                OrderStatus.READY,
                "Marked ready manually by barista",
                new CafeService.AsyncCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        boardStatusLabel.setText("Order #" + selected.getId() + " marked READY");
                        loadOrdersAsync("Refreshing...");
                    }

                    @Override
                    public void onError(Throwable error) {
                        updateSelectedOrderControls();
                        boardStatusLabel.setText("Update failed");
                        showError("Failed to mark order ready", error);
                    }
                }
        );
    }

    private void handleCancelOrder() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Cancel Order #" + selected.getId() + " (" + selected.getCustomerName() + ")?",
                "Confirm Cancel",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        cancelOrderButton.setEnabled(false);
        boardStatusLabel.setText("Cancelling...");
        pendingSelectOrderId = selected.getId();

        cafeService.updateOrderStatusAsync(
                selected.getId(),
                OrderStatus.CANCELLED,
                "Order cancelled by operator",
                new CafeService.AsyncCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        boardStatusLabel.setText("Order #" + selected.getId() + " cancelled");
                        loadOrdersAsync("Refreshing...");
                    }

                    @Override
                    public void onError(Throwable error) {
                        updateSelectedOrderControls();
                        boardStatusLabel.setText("Cancel failed");
                        showError("Failed to cancel order", error);
                    }
                }
        );
    }

    private void handleDeleteOrder() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        if (cafeService.isBrewingOrQueuedInWorker(selected.getId())) {
            JOptionPane.showMessageDialog(
                    this,
                    "Cannot delete Order #" + selected.getId() + " while it is actively brewing.",
                    "Barista Queue",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete Order #" + selected.getId() + " (" + selected.getCustomerName() + ")?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        deleteOrderButton.setEnabled(false);
        boardStatusLabel.setText("Deleting...");

        cafeService.deleteOrderAsync(selected.getId(), new CafeService.AsyncCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                boardStatusLabel.setText("Order #" + selected.getId() + " deleted");
                logTextArea.setText("");
                loadOrdersAsync("Refreshing...");
            }

            @Override
            public void onError(Throwable error) {
                updateSelectedOrderControls();
                boardStatusLabel.setText("Delete failed");
                showError("Failed to delete order", error);
            }
        });
    }

    private void loadSelectedOrderLogs() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            logTextArea.setText("");
            return;
        }

        int orderId = selected.getId();
        cafeService.loadOrderLogsAsync(orderId, new CafeService.AsyncCallback<List<Order.LogEntry>>() {
            @Override
            public void onSuccess(List<Order.LogEntry> logs) {
                Order current = getSelectedOrder();
                if (current == null || current.getId() != orderId) {
                    return;
                }
                SimpleDateFormat df = new SimpleDateFormat("HH:mm:ss");
                StringBuilder sb = new StringBuilder();
                for (Order.LogEntry entry : logs) {
                    String time = entry.getCreatedAt() == null ? "--:--:--" : df.format(entry.getCreatedAt());
                    sb.append(String.format("[%s] #%d (%s) - %s%n",
                            time, entry.getOrderId(), entry.getStatus(), entry.getMessage()));
                }
                logTextArea.setText(sb.toString());
            }

            @Override
            public void onError(Throwable error) {
                logTextArea.setText("Failed to load logs: " + error.getMessage());
            }
        });
    }

    private Order getSelectedOrder() {
        int viewRow = orderTable.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        return orderTableModel.getOrderAt(viewRow);
    }

    private void updateSelectedOrderControls() {
        Order selected = getSelectedOrder();
        if (selected == null) {
            selectedOrderLabel.setText("No order selected");
            editNotesField.setText("");
            editNotesField.setEnabled(false);
            updateNotesButton.setEnabled(false);
            startBrewButton.setEnabled(false);
            markReadyButton.setEnabled(false);
            cancelOrderButton.setEnabled(false);
            deleteOrderButton.setEnabled(false);
            return;
        }

        selectedOrderLabel.setText(String.format(
                "#%d - %s [%s]",
                selected.getId(),
                selected.getCustomerName(),
                selected.getStatus()
        ));
        editNotesField.setText(selected.getNotes());
        editNotesField.setEnabled(true);
        updateNotesButton.setEnabled(true);

        boolean isQueued = selected.getStatus() == OrderStatus.QUEUED;
        boolean isBrewing = selected.getStatus() == OrderStatus.BREWING;
        boolean isLockedInWorker = cafeService.isBrewingOrQueuedInWorker(selected.getId());

        startBrewButton.setEnabled(isQueued && !isLockedInWorker);
        markReadyButton.setEnabled((isQueued || isBrewing) && !isLockedInWorker);
        cancelOrderButton.setEnabled((isQueued || isBrewing) && !isLockedInWorker);
        deleteOrderButton.setEnabled(!isLockedInWorker);
    }

    private void showError(String title, Throwable error) {
        String message = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Minimal, neutral status renderer without decorative gradients or neon colors.
     */
    private static class StatusCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(getFont().deriveFont(Font.BOLD));

            if (!isSelected && value instanceof OrderStatus) {
                OrderStatus status = (OrderStatus) value;
                switch (status) {
                    case QUEUED:
                        setForeground(new Color(71, 85, 105));
                        setBackground(new Color(241, 245, 249));
                        break;
                    case BREWING:
                        setForeground(new Color(180, 83, 9));
                        setBackground(new Color(254, 243, 199));
                        break;
                    case READY:
                        setForeground(new Color(21, 128, 61));
                        setBackground(new Color(220, 252, 231));
                        break;
                    case CANCELLED:
                        setForeground(new Color(185, 28, 28));
                        setBackground(new Color(254, 226, 226));
                        break;
                }
            }
            return this;
        }
    }
}
