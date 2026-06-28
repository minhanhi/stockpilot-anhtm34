package com.stockpilot.util;

import com.stockpilot.exception.DataAccessException;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Singleton database connection manager for the H2 database.
 * Auto-initializes the schema on first load.
 */
public class DBConnection {
    private static final Logger logger = LoggerFactory.getLogger(DBConnection.class);
    private static final String URL = "jdbc:h2:./data/stockpilot;DB_CLOSE_DELAY=-1;AUTO_SERVER=TRUE";
    private static final String USER = "sa";
    private static final String PASSWORD = "";

    static {
        // Ensure the ./data directory exists before H2 creates files
        File dataDir = new File("data");
        if (!dataDir.exists()) {
            if (dataDir.mkdirs()) {
                logger.info("Created database directory: data/");
            }
        }

        // Run DDL script schema.sql to initialize tables
        try (Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            InputStream is = DBConnection.class.getClassLoader().getResourceAsStream("schema.sql");
            if (is == null) {
                throw new DataAccessException("schema.sql not found on classpath");
            }

            String schemaSql;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                schemaSql = reader.lines().collect(Collectors.joining("\n"));
            }

            stmt.execute(schemaSql);
            logger.info("Database schema applied/verified successfully.");
        } catch (Exception e) {
            logger.error("Failed to initialize database schema", e);
            throw new DataAccessException("Failed to initialize database schema", e);
        }
    }

    private DBConnection() {}

    /**
     * Gets a new Connection to the H2 database.
     * Callers must close the Connection using try-with-resources.
     *
     * @return a new JDBC Connection instance
     * @throws DataAccessException if a database access error occurs
     */
    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (SQLException e) {
            logger.error("Failed to obtain H2 connection", e);
            throw new DataAccessException("Failed to obtain H2 connection", e);
        }
    }
}
