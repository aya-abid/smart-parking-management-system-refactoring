package com.parking.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens a database connection. Callers own and close it with try-with-resources.
 * Settings can be changed with -Ddb.url, -Ddb.user and -Ddb.password.
 */
public final class DbLoader {

    private DbLoader() {
    }

    public static Connection openConnection() throws SQLException {
        return DriverManager.getConnection(
                System.getProperty("db.url", "jdbc:mysql://127.0.0.1:3306/db1"),
                System.getProperty("db.user", "root"),
                System.getProperty("db.password", ""));
    }
}
