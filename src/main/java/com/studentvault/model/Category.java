//! Category.java — Plain model for category/folder with parent-child support - Category model + ItemType enum ✅

package com.studentvault.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a single category (folder) in the Student Vault hierarchy.
 *
 * <p>Categories support a two-level nesting: a top-level category has
 * {@code parentId == null}; a sub-category has a valid {@code parentId}.
 *
 * <p>This is a plain data class (POJO) with no JavaFX or database imports —
 * it belongs only to the model layer.
 */
public class Category {

    // ── Fields ────────────────────────────────────────────────────────────
    private int           id;
    private String        name;
    private Integer       parentId;   // null → top-level category
    private String        color;      // hex colour shown in the sidebar
    private LocalDateTime createdAt;

    // ── Constructors ──────────────────────────────────────────────────────

    /**
     * Full constructor — used when reading a row from the database.
     *
     * @param id        the database primary key
     * @param name      the display name (non-null, non-blank)
     * @param parentId  parent category ID, or {@code null} for top-level
     * @param color     hex colour string (e.g. {@code "#6C63FF"})
     * @param createdAt timestamp when the category was created
     */
    public Category(int id, String name, Integer parentId, String color, LocalDateTime createdAt) {
        this.id        = id;
        this.name      = Objects.requireNonNull(name, "Category name must not be null");
        this.parentId  = parentId;
        this.color     = (color != null) ? color : "#6C63FF";
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
    }

    /**
     * Creation constructor — used when the user creates a new category.
     * The {@code id} and {@code createdAt} are set by the database on insert.
     *
     * @param name     the display name
     * @param parentId parent category ID, or {@code null} for top-level
     * @param color    hex colour string
     */
    public Category(String name, Integer parentId, String color) {
        this(0, name, parentId, color, LocalDateTime.now());
    }

    // ── Getters / Setters ─────────────────────────────────────────────────

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "Category name must not be null");
    }

    public Integer getParentId() { return parentId; }
    public void setParentId(Integer parentId) { this.parentId = parentId; }

    public boolean isTopLevel() { return parentId == null; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    // ── Object overrides ──────────────────────────────────────────────────

    @Override
    public String toString() {
        return "Category{id=" + id + ", name='" + name + "', parentId=" + parentId + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Category c)) return false;
        return id == c.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
