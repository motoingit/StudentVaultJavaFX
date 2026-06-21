package com.studentvault.service;

import com.studentvault.model.ItemType;
import com.studentvault.util.AppConstants;
import com.studentvault.util.VaultException;

import java.io.IOException;
import java.nio.file.*;

/**
 * Manages physical files on disk inside the Student Vault storage folder.
 *
 * <h2>Core contract</h2>
 * <ul>
 *   <li>Files are <em>copied</em> into the vault — the original source file
 *       is never modified or moved.</li>
 *   <li>The vault-relative path (e.g., {@code "files/pdfs/lecture01.pdf"})
 *       is what gets stored in the database {@code file_path} column —
 *       never an absolute path.</li>
 *   <li>Reconstruct the absolute path at runtime with
 *       {@link #absolutePath(String)}.  Change {@code AppConstants.DATA_ROOT}
 *       and every resolution still works automatically.</li>
 * </ul>
 *
 * <h2>Filename collisions</h2>
 * If a file with the same name already exists in the target folder, a numeric
 * suffix is appended: {@code lecture.pdf} → {@code lecture_2.pdf}, etc.
 */
public class FileStorageService {

    // ── Copy file into vault ───────────────────────────────────────────────

    /**
     * Copies a source file into the correct vault sub-directory based on its
     * {@link ItemType} and returns the <em>relative</em> path from
     * {@link AppConstants#DATA_ROOT}.
     *
     * <p>Example return value: {@code "files/pdfs/lecture01.pdf"}
     *
     * @param sourcePath absolute path to the file the user selected
     * @param type       PDF or IMAGE (NOTE content is stored in DB, not disk)
     * @return the vault-relative path stored in the {@code items.file_path} column
     * @throws VaultException   if the copy operation fails
     * @throws IllegalArgumentException if the type does not use file storage
     */
    public String copyToVault(Path sourcePath, ItemType type) {
        Path targetDir = resolveTargetDir(type);
        Path targetPath = resolveUniquePath(targetDir, sourcePath.getFileName().toString());

        try {
            Files.copy(sourcePath, targetPath, StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            throw new VaultException(
                "Could not copy file into vault: " + sourcePath.getFileName(), e);
        }

        // Return the path RELATIVE to DATA_ROOT (e.g., "files/pdfs/lecture.pdf")
        return AppConstants.DATA_ROOT.relativize(targetPath).toString().replace("\\", "/");
    }

    // ── Delete file from vault ─────────────────────────────────────────────

    /**
     * Deletes a file from the vault given its stored relative path.
     *
     * <p>Safe to call with {@code null} or blank input — those cases are
     * silently ignored (bookmarks and notes have no physical file).
     *
     * @param relativePath the value from {@code items.file_path}
     */
    public void deleteFromVault(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;

        Path target = absolutePath(relativePath);
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            // Non-fatal: log and continue. The DB record will still be removed.
            System.err.println("[FileStorage] Warning: could not delete file: "
                               + target + " — " + e.getMessage());
        }
    }

    // ── Path resolution helpers ────────────────────────────────────────────

    /**
     * Reconstructs the absolute {@link Path} from a vault-relative path string.
     *
     * <p>This is the single place where relative → absolute conversion happens.
     * Changing {@code AppConstants.DATA_ROOT} makes all resolutions follow.
     *
     * @param relativePath the value stored in {@code items.file_path}
     * @return the absolute {@link Path} on the current filesystem
     */
    public Path absolutePath(String relativePath) {
        return AppConstants.DATA_ROOT.resolve(relativePath);
    }

    /**
     * Returns {@code true} if the file for a given relative path actually
     * exists on disk. Useful for detecting missing files after a vault move.
     */
    public boolean exists(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return false;
        return Files.exists(absolutePath(relativePath));
    }

    // ── Private helpers ────────────────────────────────────────────────────

    /** Returns the target directory inside the vault for the given type. */
    private Path resolveTargetDir(ItemType type) {
        return switch (type) {
            case PDF   -> AppConstants.PDF_DIR;
            case IMAGE -> AppConstants.IMAGE_DIR;
            default    -> throw new IllegalArgumentException(
                "Type " + type + " does not use file storage. Use DB content field instead.");
        };
    }

    /**
     * Returns a {@link Path} that does not already exist, adding a numeric
     * suffix if necessary.
     *
     * <p>{@code lecture.pdf} → {@code lecture_2.pdf} → {@code lecture_3.pdf} …
     */
    private Path resolveUniquePath(Path dir, String filename) {
        Path candidate = dir.resolve(filename);
        if (!Files.exists(candidate)) return candidate;

        // Split name and extension
        int dot = filename.lastIndexOf('.');
        String base = (dot > 0) ? filename.substring(0, dot) : filename;
        String ext  = (dot > 0) ? filename.substring(dot) : "";

        int counter = 2;
        while (Files.exists(candidate)) {
            candidate = dir.resolve(base + "_" + counter + ext);
            counter++;
        }
        return candidate;
    }
}
