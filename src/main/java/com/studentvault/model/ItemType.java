package com.studentvault.model;

/**
 * Represents the type of content stored in an {@link Item}.
 *
 * <p>This enum is persisted to the database as its name string
 * (e.g., {@code "PDF"}, {@code "IMAGE"}).
 */
public enum ItemType {

    /** An uploaded PDF document. */
    PDF,

    /** An uploaded image (PNG, JPG, GIF, etc.). */
    IMAGE,

    /** A plain-text note created inside the app. */
    NOTE,

    /** A web URL / bookmark. */
    BOOKMARK;

    /**
     * Parses a database value back into an {@link ItemType}.
     * Case-insensitive for safety.
     *
     * @param value the string stored in the DB column
     * @return the matching ItemType
     * @throws IllegalArgumentException if the value does not match any type
     */
    public static ItemType fromString(String value) {
        if (value == null) throw new IllegalArgumentException("ItemType value must not be null");
        return switch (value.toUpperCase()) {
            case "PDF"      -> PDF;
            case "IMAGE"    -> IMAGE;
            case "NOTE"     -> NOTE;
            case "BOOKMARK" -> BOOKMARK;
            default -> throw new IllegalArgumentException("Unknown ItemType: " + value);
        };
    }
}
