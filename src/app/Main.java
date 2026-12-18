package app;

import config.DbConfig;
import dao.MenuDao;
import dao.OrderDao;
import service.CafeService;
import ui.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Application entry point. Initializes Swing LookAndFeel and starts the UI on the EDT.
 */
public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Keep default Swing LookAndFeel if system LAF is unavailable.
        }

        SwingUtilities.invokeLater(() -> {
            DbConfig dbConfig = new DbConfig();
            MenuDao menuDao = new MenuDao(dbConfig);
            OrderDao orderDao = new OrderDao(dbConfig, menuDao);
            CafeService cafeService = new CafeService(menuDao, orderDao);

            MainFrame frame = new MainFrame(cafeService, dbConfig);
            frame.setVisible(true);
        });
    }
}
