// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.File;

/**
 * Normalizes filenames, strips path traversals, removes reserved/control characters,
 * and resolves local filesystem name collisions safely. Compatible with Android API 9+.
 */
public final class FilenameSanitizer {

    public static final String DEFAULT_FILENAME = "unnamed_file";
    private static final int MAX_COLLISION_TRIES = 10000;

    private FilenameSanitizer() {
    }

    /**
     * Sanitizes an uploaded or remote filename.
     * Extracts only the base name, removes null bytes, path traversal sequences ('../', '..\'),
     * reserved characters (&lt;, &gt;, :, ", /, \, |, ?, *), control characters, and trailing dots/spaces.
     *
     * @param rawFilename original input name
     * @return sanitized safe filename (never null or empty)
     */
    public static String sanitize(String rawFilename) {
        if (rawFilename == null) {
            return DEFAULT_FILENAME;
        }

        // 1. Remove null bytes and path components
        String name = rawFilename.replace('\0', ' ').trim();
        // Handle Unix and Windows path separators
        int lastSlash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (lastSlash >= 0 && lastSlash < name.length() - 1) {
            name = name.substring(lastSlash + 1);
        } else if (lastSlash == name.length() - 1) {
            name = "";
        }

        // 2. Strip control characters and reserved characters
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 32 || c == 127) {
                continue; // Ignore ASCII control characters
            }
            switch (c) {
                case '<':
                case '>':
                case ':':
                case '"':
                case '/':
                case '\\':
                case '|':
                case '?':
                case '*':
                    sb.append('_');
                    break;
                default:
                    sb.append(c);
                    break;
            }
        }
        name = sb.toString().trim();

        // 3. Remove leading dots that hide files (unless it has characters following) or traversal dots
        while (name.startsWith("../") || name.startsWith("..\\")) {
            name = name.substring(3).trim();
        }
        while (name.startsWith("./") || name.startsWith(".\\")) {
            name = name.substring(2).trim();
        }

        // 4. Strip trailing dots and spaces (problematic on Windows & FAT32)
        while (name.endsWith(".") || name.endsWith(" ")) {
            name = name.substring(0, name.length() - 1);
        }

        // 5. Fallback if empty or consists entirely of reserved/stripped chars
        if (name.length() == 0 || ".".equals(name) || "..".equals(name)) {
            return DEFAULT_FILENAME;
        }

        // 6. Check for reserved MS-DOS names (CON, PRN, AUX, NUL, COM1..9, LPT1..9)
        String upper = name.toUpperCase();
        int dot = upper.indexOf('.');
        String baseUpper = (dot >= 0) ? upper.substring(0, dot) : upper;
        if (isDosReservedName(baseUpper)) {
            name = "_" + name;
        }

        return name;
    }

    private static boolean isDosReservedName(String base) {
        if ("CON".equals(base) || "PRN".equals(base) || "AUX".equals(base) || "NUL".equals(base)) {
            return true;
        }
        if (base.length() == 4) {
            char p = base.charAt(3);
            if (p >= '1' && p <= '9') {
                String prefix = base.substring(0, 3);
                if ("COM".equals(prefix) || "LPT".equals(prefix)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Resolves filename collisions in the target directory by appending " (1)", " (2)", etc.
     *
     * @param targetDir        directory where the file will be saved
     * @param proposedFilename sanitized proposed filename
     * @return non-colliding filename
     */
    public static String resolveCollision(File targetDir, String proposedFilename) {
        String cleanName = sanitize(proposedFilename);
        if (targetDir == null || !targetDir.exists()) {
            return cleanName;
        }

        File targetFile = new File(targetDir, cleanName);
        if (!targetFile.exists()) {
            return cleanName;
        }

        // Split into stem and extension
        String stem;
        String extension;
        int lastDot = cleanName.lastIndexOf('.');
        if (lastDot > 0) {
            stem = cleanName.substring(0, lastDot);
            extension = cleanName.substring(lastDot);
        } else {
            stem = cleanName;
            extension = "";
        }

        for (int i = 1; i <= MAX_COLLISION_TRIES; i++) {
            String candidate = stem + " (" + i + ")" + extension;
            File candidateFile = new File(targetDir, candidate);
            if (!candidateFile.exists()) {
                return candidate;
            }
        }

        // If all tries collide, append timestamp
        return stem + "_" + System.currentTimeMillis() + extension;
    }
}
