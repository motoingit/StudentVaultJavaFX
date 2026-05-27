package com.studentvault.dao;

import com.studentvault.model.Category;
import com.studentvault.util.VaultException;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for {@link Category}.
 *
 * <p>All methods obtain the connection from {@link DatabaseManager} and use
 * {@code try-with-resources} to guarantee that every {@link PreparedStatement}
 * and {@link ResultSet} is closed — no matter what happens.
 *
 * <p>This class contains <em>only</em> database logic. Business rules (e.g.
 * "a category cannot be deleted if it has items") belong in the service layer.
 */
public class CategoryDAO {

    // ── SQL constants ──────────────────────────────────────────────────────
    private static final String INSERT =
        "INSERT INTO categories (name, parent_id, color) VALUES (?, ?, ?)";

    private static final String SELECT_BY_ID =
        "SELECT id, name, parent_id, color, created_at FROM categories WHERE id = ?";

    private static final String SELECT_ALL =
        "SELECT id, name, parent_id, color, created_at FROM categories ORDER BY parent_id NULLS FIRST, name";

    private static final String SELECT_BY_PARENT =
        "SELECT id, name, parent_id, color, created_at FROM categories WHERE parent_id = ? ORDER BY name";

    private static final String SELECT_TOP_LEVEL =
        "SELECT id, name, parent_id, color, created_at FROM categories WHERE parent_id IS NULL ORDER BY name";

    private static final String UPDATE_NAME_COLOR =
        "UPDATE categories SET name = ?, color = ? WHERE id = ?";

    private static final String DELETE =
        "DELETE FROM categories WHERE id = ?";

    private static final String COUNT_ITEMS =
        "SELECT COUNT(*) FROM items WHERE category_id = ?";

    // ── Convenience shortcut ───────────────────────────────────────────────
    private Connection conn() {
        return DatabaseManager.getInstance().getConnection();
    }

    // ── CREATE ─────────────────────────────────────────────────────────────

    /**
     * Inserts a new category and returns it with its generated {@code id} set.
     *
     * @param category the category to insert (id is ignored on input)
     * @return the same category object with {@code id} populated
     * @throws VaultException on any database error
     */
    public Category insert(Category category) {
        try (PreparedStatement ps = conn().prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category.getName());
            if (category.getParentId() != null) {
                ps.setInt(2, category.getParentId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, category.getColor());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    category.setId(keys.getInt(1));
                }
            }
            return category;

        } catch (SQLException e) {
            throw new VaultException("Failed to insert category: " + category.getName(), e);
        }
    }

    // ── READ ───────────────────────────────────────────────────────────────

    /**
     * Finds a category by its primary key.
     *
     * @param id the category ID
     * @return an {@link Optional} containing the category, or empty if not found
     */
    public Optional<Category> findById(int id) {
        try (PreparedStatement ps = conn().prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(map(rs));
                }
            }
            return Optional.empty();

        } catch (SQLException e) {
            throw new VaultException("Failed to find category with id=" + id, e);
        }
    }

    /**
     * Returns all categories ordered: top-level first, then by name.
     */
    public List<Category> findAll() {
        return queryList(SELECT_ALL);
    }

    /**
     * Returns only top-level categories (parentId is null).
     */
    public List<Category> findTopLevel() {
        return queryList(SELECT_TOP_LEVEL);
    }

    /**
     * Returns all direct children of the given parent category.
     *
     * @param parentId the parent category ID
     */
    public List<Category> findByParent(int parentId) {
        try (PreparedStatement ps = conn().prepareStatement(SELECT_BY_PARENT)) {
            ps.setInt(1, parentId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Category> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        } catch (SQLException e) {
            throw new VaultException("Failed to find children of category id=" + parentId, e);
        }
    }

    /**
     * Returns the number of items directly belonging to a category.
     * Used by the service layer before deciding whether to block deletion.
     */
    public int countItems(int categoryId) {
        try (PreparedStatement ps = conn().prepareStatement(COUNT_ITEMS)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new VaultException("Failed to count items in category id=" + categoryId, e);
        }
    }

    // ── UPDATE ─────────────────────────────────────────────────────────────

    /**
     * Updates the name and color of an existing category.
     *
     * @param category the category with updated name/color (id must be valid)
     * @return {@code true} if a row was updated, {@code false} if id not found
     */
    public boolean update(Category category) {
        try (PreparedStatement ps = conn().prepareStatement(UPDATE_NAME_COLOR)) {
            ps.setString(1, category.getName());
            ps.setString(2, category.getColor());
            ps.setInt(3, category.getId());
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new VaultException("Failed to update category id=" + category.getId(), e);
        }
    }

    // ── DELETE ─────────────────────────────────────────────────────────────

    /**
     * Deletes a category by id.
     * The DB schema uses {@code ON DELETE CASCADE} so child categories are
     * removed automatically; items become uncategorised ({@code ON DELETE SET NULL}).
     *
     * @param id the category id to delete
     * @return {@code true} if a row was deleted
     */
    public boolean delete(int id) {
        try (PreparedStatement ps = conn().prepareStatement(DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new VaultException("Failed to delete category id=" + id, e);
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────

    /** Maps a single {@link ResultSet} row to a {@link Category} object. */
    private Category map(ResultSet rs) throws SQLException {
        int      id       = rs.getInt("id");
        String   name     = rs.getString("name");
        int      parentRaw = rs.getInt("parent_id");
        Integer  parentId = rs.wasNull() ? null : parentRaw;
        String   color    = rs.getString("color");
        String   created  = rs.getString("created_at");
        LocalDateTime createdAt = (created != null)
            ? LocalDateTime.parse(created.replace(" ", "T"))
            : LocalDateTime.now();

        return new Category(id, name, parentId, color, createdAt);
    }

    /** Runs a no-parameter SELECT query and collects results into a list. */
    private List<Category> queryList(String sql) {
        try (PreparedStatement ps = conn().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new VaultException("Failed to execute category query.", e);
        }
    }
}
