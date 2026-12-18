package service;

import dao.MenuDao;
import dao.OrderDao;
import model.MenuItem;
import model.Order;
import model.OrderStatus;

import javax.swing.SwingUtilities;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Orchestrates JDBC DAO operations and barista simulation on background threads,
 * always marshaling UI callbacks back to the Swing Event Dispatch Thread (EDT).
 */
public class CafeService {
    private final MenuDao menuDao;
    private final OrderDao orderDao;
    private final ExecutorService dbExecutor;
    private final ExecutorService baristaExecutor;
    private final Set<Integer> activeBrewOrderIds;

    public CafeService(MenuDao menuDao, OrderDao orderDao) {
        this.menuDao = menuDao;
        this.orderDao = orderDao;
        this.dbExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "cafe-db-worker");
            t.setDaemon(true);
            return t;
        });
        this.baristaExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "cafe-barista-worker");
            t.setDaemon(true);
            return t;
        });
        this.activeBrewOrderIds = Collections.synchronizedSet(new HashSet<>());
    }

    /**
     * Generic callback contract executed on the Swing EDT.
     */
    public interface AsyncCallback<T> {
        void onSuccess(T result);
        void onError(Throwable error);
    }

    /**
     * Listener contract for barista brewing progress updates on the Swing EDT.
     */
    public interface BrewListener {
        void onStarted(Order order, int totalSeconds);
        void onProgress(Order order, int elapsedSeconds, int totalSeconds, int percent);
        void onCompleted(Order order);
        void onFailed(Order order, Throwable error);
    }

    public void loadMenuItemsAsync(AsyncCallback<List<MenuItem>> callback) {
        dbExecutor.submit(() -> {
            try {
                List<MenuItem> items = menuDao.findAllActive();
                SwingUtilities.invokeLater(() -> callback.onSuccess(items));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void loadOrdersAsync(AsyncCallback<List<Order>> callback) {
        dbExecutor.submit(() -> {
            try {
                List<Order> orders = orderDao.findAllOrders();
                SwingUtilities.invokeLater(() -> callback.onSuccess(orders));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void loadOrderLogsAsync(int orderId, AsyncCallback<List<Order.LogEntry>> callback) {
        dbExecutor.submit(() -> {
            try {
                List<Order.LogEntry> logs = orderDao.findLogsByOrderId(orderId);
                SwingUtilities.invokeLater(() -> callback.onSuccess(logs));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void createOrderAsync(
            String customerName,
            int menuItemId,
            int quantity,
            String notes,
            AsyncCallback<Integer> callback
    ) {
        dbExecutor.submit(() -> {
            try {
                int newOrderId = orderDao.createOrder(customerName, menuItemId, quantity, notes);
                SwingUtilities.invokeLater(() -> callback.onSuccess(newOrderId));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void updateOrderStatusAsync(
            int orderId,
            OrderStatus status,
            String logMessage,
            AsyncCallback<Void> callback
    ) {
        dbExecutor.submit(() -> {
            try {
                orderDao.updateOrderStatus(orderId, status, logMessage);
                SwingUtilities.invokeLater(() -> callback.onSuccess(null));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void updateOrderNotesAsync(int orderId, String notes, AsyncCallback<Void> callback) {
        dbExecutor.submit(() -> {
            try {
                orderDao.updateOrderNotes(orderId, notes);
                SwingUtilities.invokeLater(() -> callback.onSuccess(null));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public void deleteOrderAsync(int orderId, AsyncCallback<Void> callback) {
        dbExecutor.submit(() -> {
            try {
                orderDao.deleteOrder(orderId);
                SwingUtilities.invokeLater(() -> callback.onSuccess(null));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> callback.onError(ex));
            }
        });
    }

    public boolean isBrewingOrQueuedInWorker(int orderId) {
        return activeBrewOrderIds.contains(orderId);
    }

    public boolean hasActiveBrewJobs() {
        return !activeBrewOrderIds.isEmpty();
    }

    /**
     * Queues a barista preparation simulation on the barista worker thread,
     * updating DB status to BREWING -> READY and notifying the EDT via invokeLater.
     */
    public void startBrewingAsync(Order order, BrewListener listener) {
        if (!activeBrewOrderIds.add(order.getId())) {
            SwingUtilities.invokeLater(() ->
                    listener.onFailed(order, new IllegalStateException("Order #" + order.getId() + " is already in the barista queue."))
            );
            return;
        }

        int totalSeconds = Math.max(order.getTotalPrepSeconds(), 1);
        baristaExecutor.submit(() -> {
            try {
                orderDao.updateOrderStatus(
                        order.getId(),
                        OrderStatus.BREWING,
                        "Barista started preparing " + order.getItemsSummary()
                );
                SwingUtilities.invokeLater(() -> listener.onStarted(order, totalSeconds));

                long totalMillis = totalSeconds * 1000L;
                long stepMillis = 200L;
                long elapsedMillis = 0L;

                while (elapsedMillis < totalMillis) {
                    long sleepTime = Math.min(stepMillis, totalMillis - elapsedMillis);
                    Thread.sleep(sleepTime);
                    elapsedMillis += sleepTime;

                    int elapsedSec = (int) Math.min(totalSeconds, Math.ceil(elapsedMillis / 1000.0));
                    int percent = (int) Math.min(100, (elapsedMillis * 100L) / totalMillis);
                    SwingUtilities.invokeLater(() ->
                            listener.onProgress(order, elapsedSec, totalSeconds, percent)
                    );
                }

                orderDao.updateOrderStatus(
                        order.getId(),
                        OrderStatus.READY,
                        "Completed brewing; ready for pickup"
                );
                SwingUtilities.invokeLater(() -> listener.onCompleted(order));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                SwingUtilities.invokeLater(() -> listener.onFailed(order, ex));
            } catch (Throwable ex) {
                SwingUtilities.invokeLater(() -> listener.onFailed(order, ex));
            } finally {
                activeBrewOrderIds.remove(order.getId());
            }
        });
    }

    public void shutdown() {
        dbExecutor.shutdown();
        baristaExecutor.shutdownNow();
        try {
            dbExecutor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
