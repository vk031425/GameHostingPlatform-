
package org.gamehosting.migration.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConfig {

    private static final String DB_URL =
            System.getenv("DB_URL");

    private static final String DB_USERNAME =
            System.getenv("DB_USERNAME");

    private static final String DB_PASSWORD =
            System.getenv("DB_PASSWORD");

    public static Connection getConnection() throws SQLException {

        if (DB_URL == null || DB_USERNAME == null || DB_PASSWORD == null) {
            throw new IllegalStateException(
                    "Database environment variables are not configured."
            );
        }

        return DriverManager.getConnection(
                DB_URL,
                DB_USERNAME,
                DB_PASSWORD
        );
    }
}
