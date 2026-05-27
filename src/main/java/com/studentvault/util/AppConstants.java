//! AppConstants.java — DATA_ROOT + all derived paths ✅


package com.studentvault.util;

import java.nio.file.Path;

/**
 * Application-wide constants — the SINGLE SOURCE OF TRUTH for every path
 * and configuration value used by Student Vault.
 *
 * <h2>How to relocate the vault</h2>
 * Change {@link #DATA_ROOT} only. Every other constant is derived from it
 * automatically. No other class should ever construct a file path manually.
 *
 * <pre>
 * DATA_ROOT/
 *   student_vault.db        ← SQLite database
 *   files/
 *     pdfs/                 ← uploaded PDF files
 *     images/               ← uploaded images
 *     notes/                ← saved plain-text notes
 * </pre>
 */
public final class AppConstants {

    // ╔══════════════════════════════════════════════════════════════════════╗
    // ║  ★  CHANGE THIS ONE LINE TO MOVE THE ENTIRE VAULT  ★               ║
    // ║  user.dir = the directory where the JVM was launched (project root  ║
    // ║  when running via Maven).  Switch to user.home for a "real install" ║
    // ╚══════════════════════════════════════════════════════════════════════╝
    public static final Path DATA_ROOT = Path.of(System.getProperty("user.dir"), "data");

    // ── Derived paths — DO NOT hardcode these anywhere else in the codebase ──
    public static final Path DB_PATH    = DATA_ROOT.resolve("student_vault.db");
    public static final Path FILES_DIR  = DATA_ROOT.resolve("files");
    public static final Path PDF_DIR    = FILES_DIR.resolve("pdfs");
    public static final Path IMAGE_DIR  = FILES_DIR.resolve("images");
    public static final Path NOTES_DIR  = FILES_DIR.resolve("notes");

    // ── Application metadata ──────────────────────────────────────────────
    public static final String APP_NAME    = "Student Vault";
    public static final String APP_VERSION = "1.0.0";

    // ── Window defaults ───────────────────────────────────────────────────
    public static final double WINDOW_WIDTH  = 1100;
    public static final double WINDOW_HEIGHT = 680;
    public static final double WINDOW_MIN_W  = 700;
    public static final double WINDOW_MIN_H  = 450;

    // ── Settings keys (stored in the 'settings' DB table) ────────────────
    public static final String SETTING_THEME         = "theme";
    public static final String SETTING_LAST_CATEGORY = "last_category_id";

    // ── Theme values ──────────────────────────────────────────────────────
    public static final String THEME_DARK  = "dark";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DEFAULT = THEME_DARK;

    /**
     * Returns the JDBC connection URL derived from {@link #DB_PATH}.
     * Always use this method — never build the URL string by hand.
     */
    public static String dbUrl() {
        return "jdbc:sqlite:" + DB_PATH.toAbsolutePath().toString().replace("\\", "/");
    }

    // Utility class — no instances allowed
    private AppConstants() {
        throw new UnsupportedOperationException("AppConstants is a utility class.");
    }
}
