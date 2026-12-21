package com.medicalhub.database.connection;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.nio.file.Files;
import java.nio.file.Path;
/**
 * Pattern Singleton per la connessione JDBC al database SQLite embedded locale (REQ-I-03).
 * Usa esclusivamente percorsi relativi (medicalhub.db) per garantire la portabilità.
 */
public final class DatabaseConnection {
	private static final String DEFAULT_URL = resolveDefaultUrl();
    private static DatabaseConnection instance;

    private String jdbcUrl;
    private Connection connection;

    private DatabaseConnection(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    private static String resolveDefaultUrl() {
        if (Files.isDirectory(Path.of("MED_database"))) {
            return "jdbc:sqlite:MED_database/medicalhub.db";
        }
        if (Files.isDirectory(Path.of("../MED_database"))) {
            return "jdbc:sqlite:../MED_database/medicalhub.db";
        }
        return "jdbc:sqlite:medicalhub.db";
    }

	public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection(DEFAULT_URL);
        }
        return instance;
    }

    public synchronized void configureForTests(String customJdbcUrl) {
        closeQuietly();
        this.jdbcUrl = customJdbcUrl != null && !customJdbcUrl.isBlank() ? customJdbcUrl : DEFAULT_URL;
    }

    public synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(jdbcUrl);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON;");
            }
        }
        return connection;
    }

    public synchronized void closeQuietly() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // Chiusura sicura
            }
            connection = null;
        }
    }
}