//! Item model (factory methods, relative filePath) ✅

package com.studentvault.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * The central data entity of Student Vault.
 *
 * <p>One {@code Item} represents one piece of stored content — a PDF file,
 * an image, a plain-text note, or a web bookmark. The {@link #type} field
 * determines which optional fields are populated:
 *
 * <table border="1">
 *   <tr><th>Type</th><th>filePath</th><th>content</th></tr>
 *   <tr><td>PDF / IMAGE</td><td>relative path inside vault</td><td>null</td></tr>
 *   <tr><td>NOTE</td><td>optional .txt file path</td><td>note body text</td></tr>
 *   <tr><td>BOOKMARK</td><td>null</td><td>the URL string</td></tr>
 * </table>
 */
public class Item {

    // ── Fields ────────────────────────────────────────────────────────────
    private int           id;
    private String        title;
    private ItemType      type;
    private Integer       categoryId;   // null → uncategorised
    private String        filePath;     // RELATIVE path from DATA_ROOT — never absolute
    private String        content;      // note body or bookmark URL
    private String        tags;         // comma-separated tag string
    private String        description;
    private boolean       favorite;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ── Full constructor (used when reading from the database) ────────────

    /**
     * @param id          database primary key
     * @param title       display title (non-null)
     * @param type        content type (non-null)
     * @param categoryId  owning category ID, or {@code null}
     * @param filePath    path relative to {@code AppConstants.DATA_ROOT}
     * @param content     note body or bookmark URL
     * @param tags        comma-separated tags
     * @param description optional description
     * @param favorite    whether the item is marked as favourite
     * @param createdAt   creation timestamp
     * @param updatedAt   last-modified timestamp
     */
    public Item(int id, String title, ItemType type, Integer categoryId,
                String filePath, String content, String tags, String description,
                boolean favorite, LocalDateTime createdAt, LocalDateTime updatedAt) {

        this.id          = id;
        this.title       = Objects.requireNonNull(title, "Item title must not be null");
        this.type        = Objects.requireNonNull(type,  "Item type must not be null");
        this.categoryId  = categoryId;
        this.filePath    = filePath;
        this.content     = content;
        this.tags        = (tags != null) ? tags : "";
        this.description = (description != null) ? description : "";
        this.favorite    = favorite;
        this.createdAt   = (createdAt != null) ? createdAt : LocalDateTime.now();
        this.updatedAt   = (updatedAt != null) ? updatedAt : LocalDateTime.now();
    }

    /**
     * Creation constructor — used when building a new item before insert.
     * {@code id}, {@code createdAt}, and {@code updatedAt} are set by the DB.
     */
    public Item(String title, ItemType type, Integer categoryId,
                String filePath, String content, String tags, String description) {
        this(0, title, type, categoryId, filePath, content, tags, description,
             false, LocalDateTime.now(), LocalDateTime.now());
    }

    // ── Convenience factory methods ───────────────────────────────────────

    /** Build a new PDF or IMAGE item referencing a vault-relative file path. */
    public static Item forFile(String title, ItemType type, Integer categoryId, String relativePath) {
        if (type == ItemType.NOTE || type == ItemType.BOOKMARK) {
            throw new IllegalArgumentException("Use forNote() or forBookmark() for " + type);
        }
        return new Item(title, type, categoryId, relativePath, null, "", "");
    }

    /** Build a new NOTE item. */
    public static Item forNote(String title, Integer categoryId, String noteContent, String tags) {
        return new Item(title, ItemType.NOTE, categoryId, null, noteContent, tags, "");
    }

    /** Build a new BOOKMARK item. */
    public static Item forBookmark(String title, Integer categoryId, String url) {
        return new Item(title, ItemType.BOOKMARK, categoryId, null, url, "", "");
    }

    // ── Getters / Setters ─────────────────────────────────────────────────

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) {
        this.title = Objects.requireNonNull(title, "Item title must not be null");
    }

    public ItemType getType() { return type; }

    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = (tags != null) ? tags : ""; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    /** Convenience: does this item represent an on-disk file? */
    public boolean hasFile() { return filePath != null && !filePath.isBlank(); }

    // ── Object overrides ──────────────────────────────────────────────────

    @Override
    public String toString() {
        return "Item{id=" + id + ", title='" + title + "', type=" + type + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Item item)) return false;
        return id == item.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
