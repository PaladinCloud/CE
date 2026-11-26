package com.tmobile.pacman.commons.database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.util.*;


/**
 * The Class RDSDBManager.
 */
@Component
public class RDSDBManager {

    /**
     * The Constant dbURL.
     */
    @Value("${spring.datasource.url}")
    private String dbUrl;

    @Value("${spring.datasource.username}")
    private String dbUser;

    @Value("${spring.datasource.password}")
    private String dbPassword;

    private static Logger log = LoggerFactory.getLogger(RDSDBManager.class);

    /** Number of connection attempts before giving up. */
    private static final int MAX_CONNECTION_ATTEMPTS = 6;

    /** Delay between connection attempts, in milliseconds (6 x 30s ~= 3 minutes total). */
    private static final long CONNECTION_RETRY_DELAY_MS = 30_000L;


    /**
     * Gets the connection.
     *
     * Retries on transient failures (e.g. RDS "Too many connections") with a
     * backoff that spans roughly 2-3 minutes before giving up. This prevents a
     * short-lived connection burst from killing a long-running job, while still
     * failing if the database stays unreachable.
     *
     * @return the connection
     * @throws SQLException the SQL exception if a connection cannot be obtained
     */
    private Connection getConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", dbUser);
        props.setProperty("password", dbPassword);

        SQLException lastException = null;
        for (int attempt = 1; attempt <= MAX_CONNECTION_ATTEMPTS; attempt++) {
            try {
                return DriverManager.getConnection(dbUrl, props);
            } catch (SQLException e) {
                lastException = e;
                log.warn("Failed getting SQL connection (attempt {}/{}): {}", attempt,
                        MAX_CONNECTION_ATTEMPTS, e.getMessage());
                if (attempt < MAX_CONNECTION_ATTEMPTS) {
                    try {
                        Thread.sleep(CONNECTION_RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new SQLException("Interrupted while waiting to retry SQL connection", ie);
                    }
                }
            }
        }
        throw lastException;
    }

    /**
     * Execute query.
     *
     * @param query the query
     * @return the list
     */
    public List<Map<String, String>> executeQuery(String query) {
        List<Map<String, String>> results = new ArrayList<>();
        try (Connection conn = getConnection()) {
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(query)) {
                ResultSetMetaData rsmd = rs.getMetaData();
                int columnCount = rsmd.getColumnCount();
                Map<String, String> data;
                while (rs.next()) {
                    data = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        data.put(rsmd.getColumnName(i), rs.getString(i));
                    }
                    results.add(data);
                }
            } catch (Exception ex) {
                log.error(ex.getMessage());
            }
        } catch (Exception e) {
            log.error("Failed getting SQL connection", e);
            throw new RuntimeException(e);
        }
        return results;
    }

    public int executeUpdate(String query, List<Object> paramList) {
        try (Connection conn = getConnection()) {
            try (PreparedStatement preparedStatement = conn.prepareStatement(query)) {
                for (int i = 0; i < paramList.size(); i++) {
                    preparedStatement.setObject(i + 1, paramList.get(i));
                }
                return preparedStatement.executeUpdate();
            } catch (Exception ex) {
                log.error(ex.getMessage());
            }
        } catch (Exception e) {
            log.error("Failed getting SQL connection", e);
            throw new RuntimeException(e);
        }
        return 0;
    }

    public List<Map<String, String>> executeQueryWithParam(String query, List<Object> paramList) {
        List<Map<String, String>> results = new ArrayList<>();
        try (Connection conn = getConnection()) {
            try (PreparedStatement preparedStatement = conn.prepareStatement(query)) {
                for (int i = 0; i < paramList.size(); i++) {
                    preparedStatement.setObject(i + 1, paramList.get(i));
                }
                ResultSet rs = preparedStatement.executeQuery();
                ResultSetMetaData rsmd = rs.getMetaData();
                int columnCount = rsmd.getColumnCount();
                Map<String, String> data;
                while (rs.next()) {
                    data = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        data.put(rsmd.getColumnName(i), rs.getString(i));
                    }
                    results.add(data);
                }
            } catch (Exception ex) {
                log.error("Error Executing Query", ex);
            }
        } catch (Exception e) {
            log.error("Failed getting SQL connection", e);
            throw new RuntimeException(e);
        }
        return results;
    }
}
