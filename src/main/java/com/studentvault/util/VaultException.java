//! VaultException.java — Domain exception wrapper ✅

package com.studentvault.util;

/**
 * Domain-level exception for Student Vault.
 *
 * <p>Wraps low-level exceptions (SQLite errors, IO errors) so that the
 * service and controller layers never need to import {@code java.sql.SQLException}
 * directly. This keeps the upper layers clean and the exception messages
 * user-friendly.
 *
 * <p><b>Usage pattern:</b>
 * <pre>{@code
 * try {
 *     itemDAO.insert(item);
 * } catch (SQLException e) {
 *     throw new VaultException("Could not save item: " + item.getTitle(), e);
 * }
 * }</pre>
 */
public class VaultException extends RuntimeException {

    /**
     * Creates a new VaultException with a descriptive message.
     *
     * @param message human-readable description of what went wrong
     */
    public VaultException(String message) {
        super(message);
    }

    /**
     * Creates a new VaultException wrapping a lower-level cause.
     *
     * @param message human-readable description of what went wrong
     * @param cause   the original exception (e.g. SQLException, IOException)
     */
    public VaultException(String message, Throwable cause) {
        super(message, cause);
    }
}
