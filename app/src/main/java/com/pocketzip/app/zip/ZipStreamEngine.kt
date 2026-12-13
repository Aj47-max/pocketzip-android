package com.pocketzip.app.zip

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CancellationException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Compression presets exposed to the user when creating ZIP archives.
 */
enum class CompressionLevel(val deflateLevel: Int, val label: String, val description: String) {
    FAST(Deflater.BEST_SPEED, "Fast", "Quickest compression, larger file"),
    BALANCED(Deflater.DEFAULT_COMPRESSION, "Balanced", "Good speed and size ratio"),
    BEST(Deflater.BEST_COMPRESSION, "Maximum", "Smallest file, slower compression")
}

enum class ConflictPolicy {
    RENAME,
    OVERWRITE
}

data class ZipEntryInfo(
    val path: String,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val isDirectory: Boolean,
    val lastModifiedMillis: Long
)

data class ZipInspectResult(
    val entries: List<ZipEntryInfo>,
    val skippedUnsafeCount: Int,
    val totalKnownUncompressedBytes: Long
)

data class ZipProgress(
    val processedItems: Int,
    val totalItems: Int,
    val currentItemName: String,
    val bytesProcessed: Long
)

data class ExtractionResult(
    val extractedFiles: Int,
    val createdDirectories: Int,
    val skippedUnsafeEntries: Int,
    val totalBytesExtracted: Long
)

data class CompressionResult(
    val archivedFiles: Int,
    val archivedDirectories: Int,
    val totalInputBytes: Long
)

data class ZipSourceItem(
    val relativePath: String,
    val sizeBytes: Long,
    val isDirectory: Boolean = false,
    val openStream: () -> InputStream?
)

/**
 * Abstraction over destination storage (Android SAF DocumentFile or local java.io.File in tests).
 */
interface ExtractionTarget {
    fun ensureDirectory(segments: List<String>)
    fun openFileOutput(segments: List<String>, conflictPolicy: ConflictPolicy): OutputStream
}

/**
 * Pure JVM ZIP compression and extraction engine with Zip-Slip protection,
 * streaming I/O, progress callbacks, and cooperative cancellation.
 */
object ZipStreamEngine {

    private const val BUFFER_SIZE = 32 * 1024

    fun inspectZip(openZipStream: () -> InputStream): ZipInspectResult {
        val entries = mutableListOf<ZipEntryInfo>()
        var skippedUnsafe = 0
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(openZipStream())).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val safeSegments = ZipPathSanitizer.sanitizeEntryPath(entry.name)
                if (safeSegments == null) {
                    skippedUnsafe++
                    zis.closeEntry()
                    continue
                }
                val cleanPath = safeSegments.joinToString("/") + if (entry.isDirectory) "/" else ""
                val entrySize = entry.size
                if (!entry.isDirectory && entrySize > 0L) {
                    totalBytes += entrySize
                }
                entries.add(
                    ZipEntryInfo(
                        path = cleanPath,
                        sizeBytes = entrySize,
                        compressedSizeBytes = entry.compressedSize,
                        isDirectory = entry.isDirectory,
                        lastModifiedMillis = entry.time
                    )
                )
                zis.closeEntry()
            }
        }

        return ZipInspectResult(
            entries = entries,
            skippedUnsafeCount = skippedUnsafe,
            totalKnownUncompressedBytes = totalBytes
        )
    }

    fun extractZip(
        openZipStream: () -> InputStream,
        target: ExtractionTarget,
        conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME,
        onProgress: (ZipProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): ExtractionResult {
        val inspection = inspectZip(openZipStream)
        val totalEntries = inspection.entries.size

        var extractedFiles = 0
        var createdDirs = 0
        var skippedUnsafe = 0
        var totalBytes = 0L
        var processedCount = 0
        val buffer = ByteArray(BUFFER_SIZE)

        ZipInputStream(BufferedInputStream(openZipStream())).use { zis ->
            while (true) {
                checkCancelled(isCancelled)
                val entry = zis.nextEntry ?: break
                val safeSegments = ZipPathSanitizer.sanitizeEntryPath(entry.name)
                if (safeSegments == null) {
                    skippedUnsafe++
                    zis.closeEntry()
                    continue
                }

                processedCount++
                val displayPath = safeSegments.joinToString("/")
                onProgress(
                    ZipProgress(
                        processedItems = processedCount,
                        totalItems = totalEntries.coerceAtLeast(processedCount),
                        currentItemName = displayPath,
                        bytesProcessed = totalBytes
                    )
                )

                if (entry.isDirectory) {
                    target.ensureDirectory(safeSegments)
                    createdDirs++
                } else {
                    val parentSegments = safeSegments.dropLast(1)
                    if (parentSegments.isNotEmpty()) {
                        target.ensureDirectory(parentSegments)
                    }
                    target.openFileOutput(safeSegments, conflictPolicy).use { out ->
                        BufferedOutputStream(out).use { bos ->
                            while (true) {
                                checkCancelled(isCancelled)
                                val read = zis.read(buffer)
                                if (read == -1) break
                                bos.write(buffer, 0, read)
                                totalBytes += read
                            }
                            bos.flush()
                        }
                    }
                    extractedFiles++
                }
                zis.closeEntry()
            }
        }

        return ExtractionResult(
            extractedFiles = extractedFiles,
            createdDirectories = createdDirs,
            skippedUnsafeEntries = skippedUnsafe,
            totalBytesExtracted = totalBytes
        )
    }

    fun createZip(
        items: List<ZipSourceItem>,
        outputStream: OutputStream,
        compressionLevel: CompressionLevel = CompressionLevel.BALANCED,
        onProgress: (ZipProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): CompressionResult {
        if (items.isEmpty()) {
            throw IllegalArgumentException("At least one file or folder is required to create a ZIP archive.")
        }

        var archivedFiles = 0
        var archivedDirs = 0
        var totalInputBytes = 0L
        val usedNames = HashSet<String>(items.size)
        val buffer = ByteArray(BUFFER_SIZE)

        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            zos.setLevel(compressionLevel.deflateLevel)

            items.forEachIndexed { index, item ->
                checkCancelled(isCancelled)

                val cleanSegments = ZipPathSanitizer.sanitizeEntryPath(item.relativePath)
                    ?: listOf("item_${index + 1}")
                val rawEntryPath = cleanSegments.joinToString("/")

                onProgress(
                    ZipProgress(
                        processedItems = index + 1,
                        totalItems = items.size,
                        currentItemName = rawEntryPath,
                        bytesProcessed = totalInputBytes
                    )
                )

                if (item.isDirectory) {
                    val dirPath = rawEntryPath.trimEnd('/') + "/"
                    if (usedNames.add(dirPath)) {
                        zos.putNextEntry(ZipEntry(dirPath))
                        zos.closeEntry()
                        archivedDirs++
                    }
                } else {
                    val uniquePath = ZipPathSanitizer.deduplicateEntryPath(rawEntryPath, usedNames)
                    val input = item.openStream()
                        ?: throw IOException("Unable to open input stream for $rawEntryPath")
                    zos.putNextEntry(ZipEntry(uniquePath))
                    input.use { stream ->
                        BufferedInputStream(stream).use { bis ->
                            while (true) {
                                checkCancelled(isCancelled)
                                val read = bis.read(buffer)
                                if (read == -1) break
                                zos.write(buffer, 0, read)
                                totalInputBytes += read
                            }
                        }
                    }
                    zos.closeEntry()
                    archivedFiles++
                }
            }
            zos.finish()
        }

        return CompressionResult(
            archivedFiles = archivedFiles,
            archivedDirectories = archivedDirs,
            totalInputBytes = totalInputBytes
        )
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) {
            throw CancellationException("Operation cancelled by user")
        }
    }
}
