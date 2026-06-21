package com.studentvault.service;

import com.studentvault.dao.ItemDAO;
import com.studentvault.model.Item;
import com.studentvault.model.ItemType;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Provides search functionality across all vault items.
 *
 * <p>Delegates the actual SQL query to {@link ItemDAO#search(String)} which
 * uses SQLite FTS5 (full-text search) with a LIKE fallback for short queries.
 * This service layer adds filtering capabilities on top of the raw results.
 */
public class SearchService {

    private final ItemDAO itemDAO;

    public SearchService(ItemDAO itemDAO) {
        this.itemDAO = itemDAO;
    }

    /**
     * Searches all items by query string.
     * Returns all items if the query is blank.
     *
     * @param query raw search string from the user
     * @return matching items, newest first
     */
    public List<Item> search(String query) {
        return itemDAO.search(query);
    }

    /**
     * Searches within a specific category only.
     *
     * @param query      raw search string
     * @param categoryId category to restrict results to
     */
    public List<Item> searchInCategory(String query, int categoryId) {
        return itemDAO.search(query).stream()
            .filter(item -> item.getCategoryId() != null
                         && item.getCategoryId() == categoryId)
            .collect(Collectors.toList());
    }

    /**
     * Searches within a specific item type only (e.g., only PDFs).
     *
     * @param query raw search string
     * @param type  the type to filter results to
     */
    public List<Item> searchByType(String query, ItemType type) {
        return itemDAO.search(query).stream()
            .filter(item -> item.getType() == type)
            .collect(Collectors.toList());
    }

    /**
     * Searches only within favourite items.
     */
    public List<Item> searchFavorites(String query) {
        return itemDAO.search(query).stream()
            .filter(Item::isFavorite)
            .collect(Collectors.toList());
    }
}
