package com.pocketzip.app.zip

/**
 * Security and naming utilities for ZIP archive entry paths.
 */
object ZipPathSanitizer {

    /**
     * Validates and normalizes an entry path from an untrusted ZIP archive.
     *
     * Returns normalized path segments if safe, or null if the entry attempts
     * path traversal (Zip Slip), uses absolute/drive paths, or resolves to empty.
     */
    fun sanitizeEntryPath(rawEntryName: String): List<String>? {
        if (rawEntryName.isBlank() || rawEntryName.indexOf('\u0000') >= 0) {
            return null
        }

        val normalized = rawEntryName.replace('\\', '/')
        if (normalized.startsWith("/")) {
            return null
        }
        // Reject Windows drive-qualified paths such as "C:/foo" or "C:foo"
        if (normalized.length >= 2 && normalized[0].isLetter() && normalized[1] == ':') {
            return null
        }

        val segments = mutableListOf<String>()
        for (rawSegment in normalized.split('/')) {
            if (rawSegment.isEmpty() || rawSegment == ".") {
                continue
            }
            if (rawSegment == "..") {
                return null
            }
            segments.add(rawSegment)
        }

        return segments.takeIf { it.isNotEmpty() }
    }

    /**
     * Returns a unique ZIP entry path inside [usedNames] by appending " (n)"
     * before the file extension when collisions occur.
     */
    fun deduplicateEntryPath(rawPath: String, usedNames: MutableSet<String>): String {
        val normalized = rawPath.replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) return "file"

        if (usedNames.add(normalized)) {
            return normalized
        }

        val lastSlash = normalized.lastIndexOf('/')
        val dirPrefix = if (lastSlash >= 0) normalized.substring(0, lastSlash + 1) else ""
        val fileName = if (lastSlash >= 0) normalized.substring(lastSlash + 1) else normalized

        val lastDot = fileName.lastIndexOf('.')
        val baseName = if (lastDot > 0) fileName.substring(0, lastDot) else fileName
        val extension = if (lastDot > 0) fileName.substring(lastDot) else ""

        var counter = 1
        while (true) {
            val candidate = "$dirPrefix$baseName ($counter)$extension"
            if (usedNames.add(candidate)) {
                return candidate
            }
            counter++
        }
    }

    /**
     * Infers a safe conflict-free filename when extracting into a directory that
     * already contains [existingNames].
     */
    fun deduplicateFileName(fileName: String, existingNames: Set<String>): String {
        if (fileName !in existingNames) return fileName

        val lastDot = fileName.lastIndexOf('.')
        val baseName = if (lastDot > 0) fileName.substring(0, lastDot) else fileName
        val extension = if (lastDot > 0) fileName.substring(lastDot) else ""

        var counter = 1
        while (true) {
            val candidate = "$baseName ($counter)$extension"
            if (candidate !in existingNames) {
                return candidate
            }
            counter++
        }
    }
}
