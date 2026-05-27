package com.studentvault.service;

import com.studentvault.dao.CategoryDAO;
import com.studentvault.dao.ItemDAO;
import com.studentvault.model.Category;
import com.studentvault.util.VaultException;

import java.util.List;
import java.util.Optional;

/**
 * Business logic for category management.
 *
 * <p>This layer sits between the UI controllers and the DAO layer.
 * Controllers call this service; this service calls DAOs. No controller
 * should ever call a DAO directly.
 *
 * <p>Business rules enforced here:
 * <ul>
 *   <li>Category names must be non-blank</li>
 *   <li>Max 2 levels of nesting (top-level + one sub-level)</li>
 *   <li>Cannot delete a category that still has items (with a flag to force)</li>
 * </ul>
 */
public class CategoryService {

    private final CategoryDAO categoryDAO;
    private final ItemDAO     itemDAO;

    /**
     * Constructor — dependencies are passed in for testability.
     * In the app, call {@code new CategoryService(new CategoryDAO(), new ItemDAO())}.
     */
    public CategoryService(CategoryDAO categoryDAO, ItemDAO itemDAO) {
        this.categoryDAO = categoryDAO;
        this.itemDAO     = itemDAO;
    }

    // ── CREATE ─────────────────────────────────────────────────────────────

    /**
     * Creates a new top-level category.
     *
     * @param name  display name (must not be blank)
     * @param color hex colour string (e.g. "#6C63FF")
     * @return the newly created Category with its id set
     */
    public Category createCategory(String name, String color) {
        return createCategory(name, null, color);
    }

    /**
     * Creates a new category, optionally nested under a parent.
     *
     * @param name     display name (must not be blank)
     * @param parentId parent category id, or {@code null} for top-level
     * @param color    hex colour string
     * @return the newly created Category with its id set
     * @throws VaultException if the name is blank or nesting exceeds 2 levels
     */
    public Category createCategory(String name, Integer parentId, String color) {
        if (name == null || name.isBlank()) {
            throw new VaultException("Category name must not be blank.");
        }

        // Enforce 2-level nesting limit
        if (parentId != null) {
            Category parent = categoryDAO.findById(parentId)
                .orElseThrow(() -> new VaultException("Parent category not found: id=" + parentId));
            if (parent.getParentId() != null) {
                throw new VaultException(
                    "Cannot nest more than 2 levels deep. " +
                    "'" + parent.getName() + "' is already a sub-category.");
            }
        }

        Category category = new Category(name.trim(), parentId, color);
        return categoryDAO.insert(category);
    }

    // ── READ ───────────────────────────────────────────────────────────────

    /** Returns all categories (top-level first, then by name). */
    public List<Category> getAllCategories() {
        return categoryDAO.findAll();
    }

    /** Returns only top-level categories (no parent). */
    public List<Category> getTopLevelCategories() {
        return categoryDAO.findTopLevel();
    }

    /** Returns direct children of a parent category. */
    public List<Category> getSubCategories(int parentId) {
        return categoryDAO.findByParent(parentId);
    }

    /** Finds a category by id. */
    public Optional<Category> findById(int id) {
        return categoryDAO.findById(id);
    }

    // ── UPDATE ─────────────────────────────────────────────────────────────

    /**
     * Renames a category and/or changes its colour.
     *
     * @param id      the category to update
     * @param newName new display name (must not be blank)
     * @param color   new hex colour
     * @return the updated Category
     */
    public Category renameCategory(int id, String newName, String color) {
        if (newName == null || newName.isBlank()) {
            throw new VaultException("Category name must not be blank.");
        }
        Category category = categoryDAO.findById(id)
            .orElseThrow(() -> new VaultException("Category not found: id=" + id));

        category.setName(newName.trim());
        category.setColor(color);
        categoryDAO.update(category);
        return category;
    }

    // ── DELETE ─────────────────────────────────────────────────────────────

    /**
     * Deletes a category.
     *
     * <p>Items in the deleted category become uncategorised (the DB handles
     * this via {@code ON DELETE SET NULL}).
     * Child sub-categories are also deleted (via {@code ON DELETE CASCADE}).
     *
     * @param id    the category to delete
     * @param force if {@code false}, throws if the category contains items;
     *              if {@code true}, deletes anyway (items become uncategorised)
     */
    public void deleteCategory(int id, boolean force) {
        if (!force) {
            int itemCount = categoryDAO.countItems(id);
            if (itemCount > 0) {
                throw new VaultException(
                    "Category contains " + itemCount + " item(s). " +
                    "Move or delete them first, or confirm force-delete.");
            }
        }
        categoryDAO.delete(id);
    }
}
