package com.studentvault.service;

import com.studentvault.dao.ItemDAO;
import com.studentvault.model.Item;
import com.studentvault.model.ItemType;
import com.studentvault.util.VaultException;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Business logic for item management.
 *
 * <p>Orchestrates between {@link ItemDAO} and {@link FileStorageService}
 * so that adding or deleting an item always keeps the database record and
 * the physical file in sync.
 *
 * <p>Business rules enforced here:
 * <ul>
 *   <li>Title must not be blank</li>
 *   <li>File path must exist before insertion</li>
 *   <li>Opening a file requires the OS {@link Desktop} API</li>
 *   <li>Deleting a file-based item also removes the file from disk</li>
 * </ul>
 */
public class ItemService {

    private final ItemDAO            itemDAO;
    private final FileStorageService fileStorage;

    /**
     * Constructor.
     *
     * @param itemDAO     the DAO for item persistence
     * @param fileStorage the service for disk file management
     */
    public ItemService(ItemDAO itemDAO, FileStorageService fileStorage) {
        this.itemDAO     = itemDAO;
        this.fileStorage = fileStorage;
    }

    // ── ADD items ──────────────────────────────────────────────────────────

    /**
     * Copies a PDF or Image file into the vault and records it in the database.
     *
     * @param sourcePath absolute path to the file the user chose
     * @param type       must be PDF or IMAGE
     * @param title      display title (defaults to filename if blank)
     * @param categoryId owning category id, or {@code null}
     * @param tags       comma-separated tags
     * @return the saved Item with its generated id
     */
    public Item addFile(Path sourcePath, ItemType type, String title,
                        Integer categoryId, String tags) {
        if (type == ItemType.NOTE || type == ItemType.BOOKMARK) {
            throw new VaultException("Use addNote() or addBookmark() for type " + type);
        }
        if (!fileStorage.exists(null) && !sourcePath.toFile().exists()) {
            throw new VaultException("Source file does not exist: " + sourcePath);
        }

        // Use filename as title if none provided
        String resolvedTitle = (title != null && !title.isBlank())
            ? title.trim()
            : sourcePath.getFileName().toString();

        String relativePath = fileStorage.copyToVault(sourcePath, type);
        Item item = Item.forFile(resolvedTitle, type, categoryId, relativePath);
        item.setTags(tags != null ? tags : "");
        return itemDAO.insert(item);
    }

    /**
     * Creates a plain-text note stored directly in the database.
     *
     * @param title      display title (must not be blank)
     * @param content    the note body text
     * @param categoryId owning category id, or {@code null}
     * @param tags       comma-separated tags
     * @return the saved Note Item with its generated id
     */
    public Item addNote(String title, String content, Integer categoryId, String tags) {
        validateTitle(title);
        Item item = Item.forNote(title.trim(), categoryId,
                                  content != null ? content : "",
                                  tags    != null ? tags    : "");
        return itemDAO.insert(item);
    }

    /**
     * Creates a bookmark (web URL) stored in the database.
     *
     * @param title      display title (must not be blank)
     * @param url        the URL string (must not be blank)
     * @param categoryId owning category id, or {@code null}
     * @return the saved Bookmark Item with its generated id
     */
    public Item addBookmark(String title, String url, Integer categoryId) {
        validateTitle(title);
        if (url == null || url.isBlank()) {
            throw new VaultException("Bookmark URL must not be blank.");
        }
        Item item = Item.forBookmark(title.trim(), categoryId, url.trim());
        return itemDAO.insert(item);
    }

    // ── READ ───────────────────────────────────────────────────────────────

    /** Returns all items, newest first. */
    public List<Item> getAllItems() {
        return itemDAO.findAll();
    }

    /** Returns all items in a specific category. */
    public List<Item> getItemsByCategory(int categoryId) {
        return itemDAO.findByCategory(categoryId);
    }

    /** Returns all items of a given type. */
    public List<Item> getItemsByType(ItemType type) {
        return itemDAO.findByType(type);
    }

    /** Returns all favourited items. */
    public List<Item> getFavorites() {
        return itemDAO.findFavorites();
    }

    /** Finds a single item by id. */
    public Optional<Item> findById(int id) {
        return itemDAO.findById(id);
    }

    // ── UPDATE ─────────────────────────────────────────────────────────────

    /**
     * Renames an item (display title only — the file on disk is not renamed).
     */
    public void renameItem(int id, String newTitle) {
        validateTitle(newTitle);
        itemDAO.updateTitle(id, newTitle.trim());
    }

    /**
     * Saves updated content for a NOTE item.
     */
    public void saveNoteContent(Item item, String newContent) {
        item.setContent(newContent);
        itemDAO.update(item);
    }

    /**
     * Moves an item to a different category (or uncategorises it with null).
     */
    public void moveToCategory(int itemId, Integer categoryId) {
        itemDAO.updateCategory(itemId, categoryId);
    }

    /**
     * Toggles the favourite flag for an item.
     */
    public void toggleFavorite(int itemId, boolean favorite) {
        itemDAO.updateFavorite(itemId, favorite);
    }

    // ── DELETE ─────────────────────────────────────────────────────────────

    /**
     * Deletes an item from the database and removes its file from disk
     * (if the item has a file-based type).
     *
     * <p>The file deletion is best-effort: if the file is missing on disk
     * (e.g. manually deleted by the user), the DB record is still removed
     * without throwing an error.
     *
     * @param item the item to delete (must have a valid id)
     */
    public void deleteItem(Item item) {
        // Remove physical file first (non-fatal if it fails)
        if (item.hasFile()) {
            fileStorage.deleteFromVault(item.getFilePath());
        }
        // Remove database record
        itemDAO.delete(item.getId());
    }

    // ── OPEN with system app ───────────────────────────────────────────────

    /**
     * Opens a file-based item using the operating system's default application
     * (e.g. the default PDF viewer, image viewer, etc.).
     *
     * <p>For BOOKMARK items, opens the URL in the default web browser.
     *
     * @param item the item to open
     * @throws VaultException if the OS cannot open the file or URL
     */
    public void openWithSystemApp(Item item) {
        if (!Desktop.isDesktopSupported()) {
            throw new VaultException("Cannot open files: Desktop API is not supported on this system.");
        }
        Desktop desktop = Desktop.getDesktop();

        try {
            switch (item.getType()) {
                case PDF, IMAGE -> {
                    Path path = fileStorage.absolutePath(item.getFilePath());
                    if (!fileStorage.exists(item.getFilePath())) {
                        throw new VaultException("File not found on disk: " + item.getFilePath());
                    }
                    desktop.open(path.toFile());
                }
                case BOOKMARK -> {
                    String url = item.getContent();
                    if (url == null || url.isBlank()) {
                        throw new VaultException("Bookmark has no URL.");
                    }
                    // Ensure it has a scheme so the browser accepts it
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://" + url;
                    }
                    desktop.browse(new java.net.URI(url));
                }
                case NOTE -> throw new VaultException(
                    "Notes are edited inside Student Vault, not with an external app.");
            }
        } catch (IOException | java.net.URISyntaxException e) {
            throw new VaultException("Could not open item: " + item.getTitle(), e);
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────

    private void validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new VaultException("Item title must not be blank.");
        }
    }
}
