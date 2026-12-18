package config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Loads JDBC connection settings from environment variables or config.properties,
 * falling back to local MariaDB/MySQL defaults without hardcoding secrets.
 */
public class DbConfig {
    private static final String DEFAULT_HOST = "localhost";
    private static final String DEFAULT_PORT = "3306";
    private static final String DEFAULT_DB = "smart_cafe";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";
    private static final String CONFIG_FILE = "config.properties";

    private final String host;
    private final String port;
    private final String database;
    private final String user;
    private final String password;

    public DbConfig() {
        Properties fileProps = loadPropertiesFile();
        this.host = resolveSetting("SMART_CAFE_DB_HOST", fileProps, "db.host", DEFAULT_HOST);
        this.port = resolveSetting("SMART_CAFE_DB_PORT", fileProps, "db.port", DEFAULT_PORT);
        this.database = resolveSetting("SMART_CAFE_DB_NAME", fileProps, "db.name", DEFAULT_DB);
        this.user = resolveSetting("SMART_CAFE_DB_USER", fileProps, "db.user", DEFAULT_USER);
        this.password = resolveSettingAllowEmpty("SMART_CAFE_DB_PASSWORD", fileProps, "db.password", DEFAULT_PASSWORD);
    }

    private Properties loadPropertiesFile() {
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(CONFIG_FILE)) {
            props.load(in);
        } catch (IOException ignored) {
            // Optional config.properties; defaults/env vars will be used if absent.
        }
        return props;
    }

    private String resolveSetting(String envKey, Properties props, String propKey, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.trim().isEmpty()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        if (propVal != null && !propVal.trim().isEmpty()) {
            return propVal.trim();
        }
        return fallback;
    }

    private String resolveSettingAllowEmpty(String envKey, Properties props, String propKey, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null) {
            return envVal;
        }
        String propVal = props.getProperty(propKey);
        if (propVal != null) {
            return propVal;
        }
        return fallback;
    }

    public String getJdbcUrl() {
        return String.format(
                "jdbc:mysql://%s:%s/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Makassar",
                host, port, database
        );
    }

    public String getConnectionSummary() {
        return String.format("%s:%s/%s (user: %s)", host, port, database, user);
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(getJdbcUrl(), user, password);
    }
}
