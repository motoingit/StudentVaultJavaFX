package com.studentvault.dao;

import com.studentvault.model.Item;
import com.studentvault.model.ItemType;
import com.studentvault.util.VaultException;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for {@link Item}.
 *
 * <p>Handles full CRUD plus full-text search via SQLite's FTS5 engine.
 * All methods use {@code try-with-resources} — no connection is ever left open.
 *
 * <p>The FTS5 virtual table ({@code items_fts}) is kept in sync automatically
 * by the triggers created in {@link DatabaseManager}. No manual FTS maintenance
 * is needed here.
 */
public class ItemDAO {

    // ── SQL constants ──────────────────────────────────────────────────────
    private static final String INSERT = """
        INSERT INTO items
            (title, type, category_id, file_path, content, tags, description, is_favorite)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """;

    private static final String SELECT_COLS =
        "id, title, type, category_id, file_path, content, tags, description, is_favorite, created_at, updated_at";

    private static final String SELECT_BY_ID =
        "SELECT " + SELECT_COLS + " FROM items WHERE id = ?";

    private static final String SELECT_ALL =
        "SELECT " + SELECT_COLS + " FROM items ORDER BY updated_at DESC";

    private static final String SELECT_BY_CATEGORY =
        "SELECT " + SELECT_COLS + " FROM items WHERE category_id = ? ORDER BY updated_at DESC";

    private static final String SELECT_BY_TYPE =
        "SELECT " + SELECT_COLS + " FROM items WHERE type = ? ORDER BY updated_at DESC";

    private static final String SELECT_FAVORITES =
        "SELECT " + SELECT_COLS + " FROM items WHERE is_favorite = 1 ORDER BY updated_at DESC";

    private static final String UPDATE = """
        UPDATE items
           SET title = ?, category_id = ?, file_path = ?, content = ?,
               tags = ?, description = ?, is_favorite = ?, updated_at = datetime('now')
         WHERE id = ?
        """;

    private static final String UPDATE_FAVORITE =
        "UPDATE items SET is_favorite = ?, updated_at = datetime('now') WHERE id = ?";

    private static final String UPDATE_TITLE =
        "UPDATE items SET title = ?, updated_at = datetime('now') WHERE id = ?";

    private static final String UPDATE_CATEGORY =
        "UPDATE items SET category_id = ?, updated_at = datetime('now') WHERE id = ?";

    private static final String DELETE =
        "DELETE FROM items WHERE id = ?";

    // FTS5 search — MATCH runs across title, content, tags, description
    private static final String SEARCH_FTS = """
        SELECT %s FROM items
         WHERE id IN (
               SELECT rowid FROM items_fts WHERE items_fts MATCH ?
         )
         ORDER BY updated_at DESC
        """.formatted(SELECT_COLS);

    // Fallback LIKE search (used when the query is too short for FTS5)
    private static final String SEARCH_LIKE = """
        SELECT %s FROM items
         WHERE title LIKE ? OR tags LIKE ? OR description LIKE ? OR content LIKE ?
         ORDER BY updated_at DESC
        """.formatted(SELECT_COLS);

    // ── Convenience shortcut ───────────────────────────────────────────────
    private Connection conn() {
        return DatabaseManager.getInstance().getConnection();
    }

    // ── CREATE ─────────────────────────────────────────────────────────────

    /**
     * Inserts a new item and returns it with its generated {@code id} set.
     *
     * @param item the item to insert (id is ignored on input)
     * @return the same item with {@code id} populated
     * @throws VaultException on any database error
     */
    public Item insert(Item item) {
        try (PreparedStatement ps = conn().prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, item.getTitle());
            ps.setString(2, item.getType().name());
            setNullableInt(ps, 3, item.getCategoryId());
            setNullableString(ps, 4, item.getFilePath());
            setNullableString(ps, 5, item.getContent());
            ps.setString(6, item.getTags());
            ps.setString(7, item.getDescription());
            ps.setInt(8, item.isFavorite() ? 1 : 0);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
            return item;

        } catch (SQLException e) {
            throw new VaultException("Failed to insert item: " + item.getTitle(), e);
        }
    }

    // ── READ ───────────────────────────────────────────────────────────────

    /**
     * Finds a single item by its primary key.
     */
    public Optional<Item> findById(int id) {
        try (PreparedStatement ps = conn().prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new VaultException("Failed to find item with id=" + id, e);
        }
    }

    /**
     * Returns all items ordered by last-modified date, newest first.
     */
    public List<Item> findAll() {
        return queryList(SELECT_ALL);
    }

    /**
     * Returns all items belonging to a specific category.
     */
    public List<Item> findByCategory(int categoryId) {
        try (PreparedStatement ps = conn().prepareStatement(SELECT_BY_CATEGORY)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return mapList(rs);
            }
        } catch (SQLException e) {
            throw new VaultException("Failed to find items in category id=" + categoryId, e);
        }
    }

    /**
     * Returns all items of a specific type (PDF, IMAGE, NOTE, BOOKMARK).
     */
    public List<Item> findByType(ItemType type) {
        try (PreparedStatement ps = conn().prepareStatement(SELECT_BY_TYPE)) {
            ps.setString(1, type.name());
            try (ResultSet rs = ps.executeQuery()) {
                return mapList(rs);
            }
        } catch (SQLException e) {
            throw new VaultException("Failed to find items of type " + type, e);
        }
    }

    /**
     * Returns all favourite items.
     */
    public List<Item> findFavorites() {
        return queryList(SELECT_FAVORITES);
    }

    // ── SEARCH ─────────────────────────────────────────────────────────────

    /**
     * Full-text searches across title, content, tags, and description using
     * SQLite FTS5. Falls back to a LIKE search for very short queries.
     *
     * <p>FTS5 requires the query to be at least 3 characters and not consist
     * only of special characters. The fallback handles short inputs gracefully.
     *
     * @param query the search term (trimmed before use)
     * @return matching items ordered by last-modified date
     */
    public List<Item> search(String query) {
        if (query == null || query.isBlank()) return findAll();

        String trimmed = query.trim();

        // FTS5 works best with ≥3 characters
        if (trimmed.length() >= 3) {
            try (PreparedStatement ps = conn().prepareStatement(SEARCH_FTS)) {
                // Append * for prefix matching so "java" finds "javascript"
                ps.setString(1, trimmed + "*");
                try (ResultSet rs = ps.executeQuery()) {
                    return mapList(rs);
                }
            } catch (SQLException e) {
                // FTS can throw for unusual query syntax — fall through to LIKE
                System.err.println("[ItemDAO] FTS search failed, using LIKE fallback: " + e.getMessage());
            }
        }

        // LIKE fallback
        return searchLike(trimmed);
    }

    private List<Item> searchLike(String term) {
        String pattern = "%" + term + "%";
        try (PreparedStatement ps = conn().prepareStatement(SEARCH_LIKE)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                return mapList(rs);
            }
        } catch (SQLException e) {
            throw new VaultException("Search failed for query: " + term, e);
        }
    }

    // ── UPDATE ─────────────────────────────────────────────────────────────

    /**
     * Full update — replaces all mutable fields of an existing item.
     *
     * @param item the item with updated fields (id must be valid)
     * @return {@code true} if a row was updated
     */
    public boolean update(Item item) {
        try (PreparedStatement ps = conn().prepareStatement(UPDATE)) {
            ps.setString(1, item.getTitle());
            setNullableInt(ps, 2, item.getCategoryId());
            setNullableString(ps, 3, item.getFilePath());
            setNullableString(ps, 4, item.getContent());
            ps.setString(5, item.getTags());
            ps.setString(6, item.getDescription());
            ps.setInt(7, item.isFavorite() ? 1 : 0);
            ps.setInt(8, item.getId());
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new VaultException("Failed to update item id=" + item.getId(), e);
        }
    }

    /**
     * Toggles the favourite flag without touching other fields.
     */
    public boolean updateFavorite(int id, boolean favorite) {
        try (PreparedStatement ps = conn().prepareStatement(UPDATE_FAVORITE)) {
            ps.setInt(1, favorite ? 1 : 0);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new VaultException("Failed to update favorite for item id=" + id, e);
        }
    }

    /**
     * Renames an item without touching other fields.
     */
    public boolean updateTitle(int id, String newTitle) {
        try (PreparedStatement ps = conn().prepareStatement(UPDATE_TITLE)) {
            ps.setString(1, newTitle);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new VaultException("Failed to rename item id=" + id, e);
        }
    }

    /**
     * Moves an item to a different category (or uncategorises it if null).
     */
    public boolean updateCategory(int id, Integer categoryId) {
        try (PreparedStatement ps = conn().prepareStatement(UPDATE_CATEGORY)) {
            setNullableInt(ps, 1, categoryId);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new VaultException("Failed to move item id=" + id + " to category=" + categoryId, e);
        }
    }

    // ── DELETE ─────────────────────────────────────────────────────────────

    /**
     * Deletes an item by id. The FTS5 sync trigger fires automatically.
     *
     * @param id the item id to delete
     * @return {@code true} if a row was deleted
     */
    public boolean delete(int id) {
        try (PreparedStatement ps = conn().prepareStatement(DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new VaultException("Failed to delete item id=" + id, e);
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────

    /** Maps a single {@link ResultSet} row to an {@link Item}. */
    private Item map(ResultSet rs) throws SQLException {
        int      id          = rs.getInt("id");
        String   title       = rs.getString("title");
        ItemType type        = ItemType.fromString(rs.getString("type"));
        int      catRaw      = rs.getInt("category_id");
        Integer  categoryId  = rs.wasNull() ? null : catRaw;
        String   filePath    = rs.getString("file_path");
        String   content     = rs.getString("content");
        String   tags        = rs.getString("tags");
        String   description = rs.getString("description");
        boolean  favorite    = rs.getInt("is_favorite") == 1;

        String createdStr = rs.getString("created_at");
        String updatedStr = rs.getString("updated_at");
        LocalDateTime createdAt = parseDateTime(createdStr);
        LocalDateTime updatedAt = parseDateTime(updatedStr);

        return new Item(id, title, type, categoryId, filePath, content,
                        tags, description, favorite, createdAt, updatedAt);
    }

    private List<Item> mapList(ResultSet rs) throws SQLException {
        List<Item> list = new ArrayList<>();
        while (rs.next()) list.add(map(rs));
        return list;
    }

    /** Runs a no-parameter SELECT query and collects results. */
    private List<Item> queryList(String sql) {
        try (PreparedStatement ps = conn().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return mapList(rs);
        } catch (SQLException e) {
            throw new VaultException("Failed to execute item query.", e);
        }
    }

    /** Sets an integer parameter that may be SQL NULL. */
    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value != null) ps.setInt(index, value);
        else               ps.setNull(index, Types.INTEGER);
    }

    /** Sets a String parameter that may be SQL NULL. */
    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value != null) ps.setString(index, value);
        else               ps.setNull(index, Types.VARCHAR);
    }

    /** Parses SQLite's datetime strings (space or T separator). */
    private LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) return LocalDateTime.now();
        return LocalDateTime.parse(s.replace(" ", "T"));
    }
}
