package com.parking.server;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Shared fixtures for the disposable database, never the application's db1 database. */
public abstract class MySqlIntegrationSupport {

    private static final List<String> SETTINGS = List.of("db.url", "db.user", "db.password");
    private static final Properties PREVIOUS = new Properties();
    private static String url;
    private static String user;
    private static String password;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        url = System.getenv().getOrDefault("PARKING_TEST_DB_URL",
                "jdbc:mysql://127.0.0.1:3307/parking_test"
                        + "?allowPublicKeyRetrieval=true&useSSL=false&connectTimeout=5000&socketTimeout=10000");
        user = System.getenv().getOrDefault("PARKING_TEST_DB_USER", "parking_test");
        password = System.getenv().getOrDefault("PARKING_TEST_DB_PASSWORD", "parking-test-password");
        if (!url.matches("jdbc:mysql://[^/]+/parking_test(?:\\?.*)?")) {
            throw new IllegalArgumentException("Integration tests require the disposable parking_test database");
        }
        PREVIOUS.clear();
        for (String setting : SETTINGS) {
            if (System.getProperty(setting) != null) {
                PREVIOUS.setProperty(setting, System.getProperty(setting));
            }
        }
        // Do not reuse application connection settings, even if the caller set db.* properties.
        System.setProperty("db.url", url);
        System.setProperty("db.user", user);
        System.setProperty("db.password", password);

        String schema = Files.readString(Path.of("db/schema.sql")).replaceAll("(?m)^\\s*--.*$", "");
        try (Connection connection = fixtureConnection()) {
            if (!"parking_test".equals(connection.getCatalog())) {
                throw new IllegalStateException("Refusing to initialize any database except parking_test");
            }
            for (String sql : schema.split(";")) {
                String statement = sql.trim();
                String upper = statement.toUpperCase(Locale.ROOT);
                // Use the production table definitions without selecting or creating db1.
                if (statement.isEmpty() || upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) {
                    continue;
                }
                try (PreparedStatement prepared = connection.prepareStatement(statement)) {
                    prepared.execute();
                }
            }
        }
    }

    @BeforeEach
    void resetFixtures() throws Exception {
        try (Connection connection = fixtureConnection()) {
            for (String sql : List.of("DELETE FROM parking", "DELETE FROM employee",
                    "DELETE FROM vehiclerent", "DELETE FROM admin")) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.executeUpdate();
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO admin (username, password) VALUES (?, ?)")) {
                for (String[] account : List.of(new String[]{"admin", "admin-pass"},
                        new String[]{"other", "other-pass"})) {
                    statement.setString(1, account[0]);
                    statement.setString(2, account[1]);
                    statement.executeUpdate();
                }
            }
        }
    }

    @AfterAll
    static void restoreApplicationSettings() {
        for (String setting : SETTINGS) {
            if (PREVIOUS.containsKey(setting)) {
                System.setProperty(setting, PREVIOUS.getProperty(setting));
            } else {
                System.clearProperty(setting);
            }
        }
    }

    private static Connection fixtureConnection() throws Exception {
        return DriverManager.getConnection(url, user, password);
    }

    protected static Properties params(String... values) {
        Properties params = new Properties();
        for (int i = 0; i < values.length; i += 2) {
            params.setProperty(values[i], values[i + 1]);
        }
        return params;
    }
}
