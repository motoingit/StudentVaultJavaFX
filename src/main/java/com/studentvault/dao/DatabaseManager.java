//! DatabaseManager.java — handles opening/closing DB connection + schema ✅

package com.studentvault.dao;

import com.studentvault.util.AppConstants;
import com.studentvault.util.VaultException;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages the single SQLite database connection for the application.
 *
 * <h2>Design decisions</h2>
 * <ul>
 *   <li><b>Singleton</b> — one connection for the whole app lifetime; SQLite
 *       is single-writer by design, so there is no benefit in a pool.</li>
 *   <li><b>AutoCloseable</b> — implements {@code AutoCloseable} so it can be
 *       used in a {@code try-with-resources} block if needed, and so
 *       {@link com.studentvault.App#stop()} can close it cleanly on exit.</li>
 *   <li><b>Schema init</b> — the DDL runs on every startup but uses
 *       {@code CREATE TABLE IF NOT EXISTS}, so it is safe to call repeatedly.</li>
 * </ul>
 *
 * <h2>Typical usage</h2>
 * <pre>{@code
 * // In App.start():
 * DatabaseManager.getInstance().initialise();
 *
 * // In a DAO method:
 * try (Connection conn = DatabaseManager.getInstance().getConnection();
 *      PreparedStatement ps = conn.prepareStatement(SQL)) {
 *     ...
 * }
 *
 * // In App.stop():
 * DatabaseManager.getInstance().close();
 * }</pre>
 */
public class DatabaseManager implements AutoCloseable {

    // ── Singleton ─────────────────────────────────────────────────────────
    private static DatabaseManager instance;

    private Connection connection;

    /** Private constructor — use {@link #getInstance()} */
    private DatabaseManager() {}

    /**
     * Returns the application-wide singleton instance.
     * Thread-safe: the app only runs on the JavaFX Application Thread.
     */
    public static DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    // ── Initialisation ────────────────────────────────────────────────────

    /**
     * Opens the SQLite connection and creates all tables if they do not exist.
     *
     * <p>Also ensures the vault directory structure on disk is present.
     * Call this once from {@code App.start()} before any DAO is used.
     *
     * @throws VaultException if the database cannot be opened or the schema
     *                        cannot be applied
     */
    public void initialise() {
        createDirectories();
        openConnection();
        applySchema();
        System.out.println("[DB] Initialised at: " + AppConstants.DB_PATH.toAbsolutePath());
    }

    // ── Connection access ─────────────────────────────────────────────────

    /**
     * Returns the live database connection.
     *
     * <p>DAOs must <em>not</em> close this connection themselves — they
     * should only close their own {@code PreparedStatement} and
     * {@code ResultSet} objects.
     *
     * @return the open {@link Connection}
     * @throws VaultException if the connection has not been opened yet
     */
    public Connection getConnection() {
        if (connection == null) {
            throw new VaultException(
                "DatabaseManager.initialise() must be called before getConnection().");
        }
        return connection;
    }

    // ── AutoCloseable / shutdown ───────────────────────────────────────────

    /**
     * Closes the database connection. Called from {@code App.stop()}.
     * Safe to call multiple times.
     */
    @Override
    public void close() {
        if (connection != null) {
            try {
                connection.close();
                connection = null;
                System.out.println("[DB] Connection closed.");
            } catch (SQLException e) {
                // Log and continue — we are shutting down anyway
                System.err.println("[DB] Warning: failed to close connection cleanly: " + e.getMessage());
            }
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private void createDirectories() {
        try {
            // Create every vault directory (DATA_ROOT, files/, pdfs/, images/, notes/)
            Files.createDirectories(AppConstants.PDF_DIR);
            Files.createDirectories(AppConstants.IMAGE_DIR);
            Files.createDirectories(AppConstants.NOTES_DIR);
        } catch (IOException e) {
            throw new VaultException(
                "Could not create vault directories at: " + AppConstants.DATA_ROOT, e);
        }
    }

    private void openConnection() {
        try {
            connection = DriverManager.getConnection(AppConstants.dbUrl());
            // Enforce foreign key constraints — SQLite disables them by default
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON;");
                // Use WAL mode for better concurrent read performance
                st.execute("PRAGMA journal_mode = WAL;");
            }
        } catch (SQLException e) {
            throw new VaultException(
                "Could not open database at: " + AppConstants.DB_PATH, e);
        }
    }

    private void applySchema() {
        // Each statement is executed independently to avoid issues with
        // SQLite triggers that contain semicolons inside their bodies.
        String[] statements = {

            // ── Categories ─────────────────────────────────────────────────────────
            """
            CREATE TABLE IF NOT EXISTS categories (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                name       TEXT    NOT NULL,
                parent_id  INTEGER REFERENCES categories(id) ON DELETE CASCADE,
                color      TEXT    NOT NULL DEFAULT '#6C63FF',
                created_at TEXT    NOT NULL DEFAULT (datetime('now'))
            )
            """,

            // ── Items ──────────────────────────────────────────────────────────────
            """
            CREATE TABLE IF NOT EXISTS items (
                id           INTEGER PRIMARY KEY AUTOINCREMENT,
                title        TEXT    NOT NULL,
                type         TEXT    NOT NULL
                                     CHECK(type IN ('PDF','IMAGE','NOTE','BOOKMARK')),
                category_id  INTEGER REFERENCES categories(id) ON DELETE SET NULL,
                file_path    TEXT,
                content      TEXT,
                tags         TEXT    NOT NULL DEFAULT '',
                description  TEXT    NOT NULL DEFAULT '',
                is_favorite  INTEGER NOT NULL DEFAULT 0,
                created_at   TEXT    NOT NULL DEFAULT (datetime('now')),
                updated_at   TEXT    NOT NULL DEFAULT (datetime('now'))
            )
            """,

            // ── FTS5 virtual table for full-text search ────────────────────────────
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS items_fts USING fts5(
                title, content, tags, description,
                content='items',
                content_rowid='id'
            )
            """,

            // ── FTS sync triggers ──────────────────────────────────────────────────
            """
            CREATE TRIGGER IF NOT EXISTS items_ai AFTER INSERT ON items BEGIN
                INSERT INTO items_fts(rowid, title, content, tags, description)
                VALUES (new.id, new.title, new.content, new.tags, new.description);
            END
            """,

            """
            CREATE TRIGGER IF NOT EXISTS items_ad AFTER DELETE ON items BEGIN
                INSERT INTO items_fts(items_fts, rowid, title, content, tags, description)
                VALUES ('delete', old.id, old.title, old.content, old.tags, old.description);
            END
            """,

            """
            CREATE TRIGGER IF NOT EXISTS items_au AFTER UPDATE ON items BEGIN
                INSERT INTO items_fts(items_fts, rowid, title, content, tags, description)
                VALUES ('delete', old.id, old.title, old.content, old.tags, old.description);
                INSERT INTO items_fts(rowid, title, content, tags, description)
                VALUES (new.id, new.title, new.content, new.tags, new.description);
            END
            """,

            // ── Settings key-value store ───────────────────────────────────────────
            """
            CREATE TABLE IF NOT EXISTS settings (
                key   TEXT PRIMARY KEY,
                value TEXT NOT NULL DEFAULT ''
            )
            """,

            // Seed default theme (INSERT OR IGNORE = no-op if already seeded)
            "INSERT OR IGNORE INTO settings (key, value) VALUES ('theme', 'dark')"
        };

        try (Statement st = connection.createStatement()) {
            for (String sql : statements) {
                st.execute(sql.strip());
            }
            System.out.println("[DB] Schema applied successfully.");
        } catch (SQLException e) {
            throw new VaultException("Failed to apply database schema.", e);
        }
    }
}
