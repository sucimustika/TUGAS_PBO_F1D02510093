package dao;

import config.DbConfig;
import model.MenuItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for reading menu items from MariaDB/MySQL via JDBC.
 */
public class MenuDao {
    private final DbConfig dbConfig;

    public MenuDao(DbConfig dbConfig) {
        this.dbConfig = dbConfig;
    }

    public List<MenuItem> findAllActive() throws SQLException {
        String sql = "SELECT id, name, category, prep_seconds, price, is_active "
                + "FROM menu_items WHERE is_active = 1 ORDER BY id ASC";
        List<MenuItem> items = new ArrayList<>();

        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                items.add(mapRow(rs));
            }
        }
        return items;
    }

    public MenuItem findById(Connection conn, int menuItemId) throws SQLException {
        String sql = "SELECT id, name, category, prep_seconds, price, is_active "
                + "FROM menu_items WHERE id = ? AND is_active = 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, menuItemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    private MenuItem mapRow(ResultSet rs) throws SQLException {
        return new MenuItem(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("category"),
                rs.getInt("prep_seconds"),
                rs.getBigDecimal("price"),
                rs.getBoolean("is_active")
        );
    }
}
