package me.rexsystems.rexHoppers.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SQLite or MySQL, through one connection on one background thread. All writes run in the
 * order they were asked for, so a delete never loses to an older save. Paper ships both JDBC
 * drivers, so nothing is shaded.
 */
public final class HopperStore {

    public record Options(String type, File sqliteFile, String host, int port, String database,
                          String username, String password, String parameters, String table) {
    }

    private final Options options;
    private final Logger logger;
    private final boolean mysql;
    private final String table;
    private final ExecutorService executor;
    private Connection connection;
    private final java.util.Set<String> deleted = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public HopperStore(Options options, Logger logger) {
        this.options = options;
        this.logger = logger;
        this.mysql = "mysql".equalsIgnoreCase(options.type()) || "mariadb".equalsIgnoreCase(options.type());
        this.table = options.table() == null || !options.table().matches("[A-Za-z0-9_]+")
                ? "rexhoppers_hoppers" : options.table();
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RexHoppers-Storage");
            thread.setDaemon(true);
            return thread;
        });
    }

    public boolean mysql() {
        return mysql;
    }

    /** Opens the connection and makes the table. Runs on the calling thread. */
    public void open() throws SQLException {
        CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
            try {
                connection();
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + table + " ("
                            + "id VARCHAR(36) NOT NULL PRIMARY KEY,"
                            + "world VARCHAR(64) NOT NULL,"
                            + "x INT NOT NULL, y INT NOT NULL, z INT NOT NULL,"
                            + "type VARCHAR(64) NOT NULL,"
                            + "level INT NOT NULL,"
                            + "owner VARCHAR(36) NOT NULL,"
                            + "owner_name VARCHAR(32) NOT NULL,"
                            + "data " + (mysql ? "MEDIUMTEXT" : "TEXT") + " NOT NULL,"
                            + "placed_at BIGINT NOT NULL,"
                            + "updated_at BIGINT NOT NULL)");
                }
            } catch (SQLException failure) {
                throw new IllegalStateException(failure);
            }
        }, executor);
        try {
            future.get(30, TimeUnit.SECONDS);
        } catch (Exception failure) {
            Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
            if (cause.getCause() instanceof SQLException sql) {
                throw sql;
            }
            throw new SQLException("Could not open storage: " + cause.getMessage(), cause);
        }
    }

    private Connection connection() throws SQLException {
        if (connection != null) {
            try {
                if (!connection.isClosed() && (!mysql || connection.isValid(2))) {
                    return connection;
                }
            } catch (SQLException ignored) {
                // Reconnect below.
            }
            closeQuietly();
        }
        if (mysql) {
            String parameters = options.parameters() == null ? "" : options.parameters();
            String url = "jdbc:mysql://" + options.host() + ":" + options.port() + "/" + options.database()
                    + (parameters.isEmpty() ? "" : (parameters.startsWith("?") ? parameters : "?" + parameters));
            connection = DriverManager.getConnection(url, options.username(), options.password());
        } else {
            File file = options.sqliteFile();
            if (file.getParentFile() != null) {
                file.getParentFile().mkdirs();
            }
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException ignored) {
                // Paper ships the driver; DriverManager finds it either way.
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA synchronous=NORMAL");
            }
        }
        return connection;
    }

    public CompletableFuture<List<HopperRow>> loadAll() {
        return CompletableFuture.supplyAsync(() -> {
            List<HopperRow> rows = new ArrayList<>();
            try (PreparedStatement statement = connection().prepareStatement(
                    "SELECT id, world, x, y, z, type, level, owner, owner_name, data, placed_at FROM " + table);
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(new HopperRow(result.getString(1), result.getString(2), result.getInt(3),
                            result.getInt(4), result.getInt(5), result.getString(6), result.getInt(7),
                            result.getString(8), result.getString(9), result.getString(10), result.getLong(11)));
                }
            } catch (SQLException failure) {
                logger.log(Level.SEVERE, "Could not load hoppers", failure);
                throw new IllegalStateException(failure);
            }
            return rows;
        }, executor);
    }

    public CompletableFuture<Void> save(Collection<HopperRow> rows) {
        if (rows.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<HopperRow> copy = List.copyOf(rows);
        return CompletableFuture.runAsync(() -> write(copy), executor);
    }

    public CompletableFuture<Void> delete(String id) {
        // Ids are never reused, so any save still queued for this id must be skipped.
        deleted.add(id);
        return CompletableFuture.runAsync(() -> {
            try (PreparedStatement statement = connection().prepareStatement("DELETE FROM " + table + " WHERE id = ?")) {
                statement.setString(1, id);
                statement.executeUpdate();
            } catch (SQLException failure) {
                logger.log(Level.WARNING, "Could not delete hopper " + id, failure);
            }
        }, executor);
    }

    private void write(List<HopperRow> rows) {
        String sql = "REPLACE INTO " + table
                + " (id, world, x, y, z, type, level, owner, owner_name, data, placed_at, updated_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        long now = System.currentTimeMillis();
        try {
            Connection connection = connection();
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int batched = 0;
                for (HopperRow row : rows) {
                    if (deleted.contains(row.id())) {
                        continue;
                    }
                    batched++;
                    statement.setString(1, row.id());
                    statement.setString(2, row.world());
                    statement.setInt(3, row.x());
                    statement.setInt(4, row.y());
                    statement.setInt(5, row.z());
                    statement.setString(6, row.type());
                    statement.setInt(7, row.level());
                    statement.setString(8, row.owner() == null ? "" : row.owner());
                    String name = row.ownerName() == null ? "?" : row.ownerName();
                    statement.setString(9, name.length() > 32 ? name.substring(0, 32) : name);
                    statement.setString(10, row.data());
                    statement.setLong(11, row.placedAt());
                    statement.setLong(12, now);
                    statement.addBatch();
                }
                if (batched > 0) {
                    statement.executeBatch();
                }
                connection.commit();
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException failure) {
            logger.log(Level.SEVERE, "Could not save " + rows.size() + " hopper(s)", failure);
        }
    }

    /** Waits for queued writes, then closes. Called from onDisable. */
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                logger.warning("Storage writes did not finish within 30 seconds.");
                executor.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        closeQuietly();
    }

    private void closeQuietly() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }
}
