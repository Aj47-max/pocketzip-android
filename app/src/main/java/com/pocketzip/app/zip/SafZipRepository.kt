package com.pocketzip.app.zip

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class SelectedSource(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

data class DocumentMetadata(
    val displayName: String,
    val sizeBytes: Long
)

/**
 * Android Storage Access Framework (SAF) adapter for [ZipStreamEngine].
 */
class SafZipRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    fun queryMetadata(uri: Uri): DocumentMetadata {
        var name: String? = null
        var size = -1L

        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }

        val fallbackName = DocumentFile.fromSingleUri(context, uri)?.name
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "archive"

        return DocumentMetadata(
            displayName = name ?: fallbackName,
            sizeBytes = size
        )
    }

    fun getTreeDisplayName(treeUri: Uri): String {
        return DocumentFile.fromTreeUri(context, treeUri)?.name
            ?: treeUri.lastPathSegment?.substringAfterLast(':')
            ?: "Selected folder"
    }

    fun inspectZip(zipUri: Uri): ZipInspectResult {
        return ZipStreamEngine.inspectZip { openInputStream(zipUri) }
    }

    fun extractZip(
        zipUri: Uri,
        destinationTreeUri: Uri,
        conflictPolicy: ConflictPolicy,
        onProgress: (ZipProgress) -> Unit,
        isCancelled: () -> Boolean
    ): ExtractionResult {
        val rootTree = DocumentFile.fromTreeUri(context, destinationTreeUri)
            ?: throw IOException("Unable to access the selected destination folder.")

        if (!rootTree.canWrite()) {
            throw IOException("Selected folder is read-only. Please choose another destination.")
        }

        val target = SafExtractionTarget(rootTree)
        return ZipStreamEngine.extractZip(
            openZipStream = { openInputStream(zipUri) },
            target = target,
            conflictPolicy = conflictPolicy,
            onProgress = onProgress,
            isCancelled = isCancelled
        )
    }

    fun collectSourcesFromFileUris(uris: List<Uri>): List<SelectedSource> {
        return uris.map { uri ->
            val meta = queryMetadata(uri)
            SelectedSource(
                id = uri.toString(),
                uri = uri,
                displayName = meta.displayName,
                relativePath = meta.displayName,
                sizeBytes = meta.sizeBytes.coerceAtLeast(0L),
                isDirectory = false
            )
        }
    }

    fun collectSourcesFromFolder(treeUri: Uri): List<SelectedSource> {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IOException("Unable to open selected folder.")

        val rootName = rootDoc.name?.takeIf { it.isNotBlank() } ?: "folder"
        val results = mutableListOf<SelectedSource>()
        traverseFolder(rootDoc, rootName, results)
        return results
    }

    private fun traverseFolder(
        folder: DocumentFile,
        currentPath: String,
        out: MutableList<SelectedSource>
    ) {
        val children = folder.listFiles()
        if (children.isEmpty()) {
            out.add(
                SelectedSource(
                    id = "${folder.uri}#$currentPath",
                    uri = folder.uri,
                    displayName = folder.name ?: currentPath,
                    relativePath = currentPath,
                    sizeBytes = 0L,
                    isDirectory = true
                )
            )
            return
        }

        for (child in children) {
            val childName = child.name ?: continue
            val childPath = "$currentPath/$childName"
            if (child.isDirectory) {
                traverseFolder(child, childPath, out)
            } else {
                out.add(
                    SelectedSource(
                        id = child.uri.toString(),
                        uri = child.uri,
                        displayName = childName,
                        relativePath = childPath,
                        sizeBytes = child.length().coerceAtLeast(0L),
                        isDirectory = false
                    )
                )
            }
        }
    }

    fun createZip(
        sources: List<SelectedSource>,
        destinationZipUri: Uri,
        compressionLevel: CompressionLevel,
        onProgress: (ZipProgress) -> Unit,
        isCancelled: () -> Boolean
    ): CompressionResult {
        val zipItems = sources.map { source ->
            ZipSourceItem(
                relativePath = source.relativePath,
                sizeBytes = source.sizeBytes,
                isDirectory = source.isDirectory,
                openStream = {
                    if (source.isDirectory) null else resolver.openInputStream(source.uri)
                }
            )
        }

        val outStream = resolver.openOutputStream(destinationZipUri, "w")
            ?: throw IOException("Unable to open output stream for destination ZIP.")

        return try {
            ZipStreamEngine.createZip(
                items = zipItems,
                outputStream = outStream,
                compressionLevel = compressionLevel,
                onProgress = onProgress,
                isCancelled = isCancelled
            )
        } catch (t: Throwable) {
            // Clean up incomplete ZIP file if cancelled or failed
            runCatching { DocumentFile.fromSingleUri(context, destinationZipUri)?.delete() }
            throw t
        }
    }

    private fun openInputStream(uri: Uri): InputStream {
        return resolver.openInputStream(uri)
            ?: throw IOException("Unable to read selected file.")
    }

    /**
     * Caches SAF directory handles and child entries to avoid O(n^2) provider lookups
     * when extracting archives with many files and nested folders.
     */
    private inner class SafExtractionTarget(rootTree: DocumentFile) : ExtractionTarget {
        private val dirCache = HashMap<List<String>, DocumentFile>().apply {
            put(emptyList(), rootTree)
        }
        private val childrenCache = HashMap<List<String>, MutableMap<String, DocumentFile>>()

        override fun ensureDirectory(segments: List<String>) {
            resolveOrCreateDirectory(segments)
        }

        override fun openFileOutput(
            segments: List<String>,
            conflictPolicy: ConflictPolicy
        ): OutputStream {
            val parentSegments = segments.dropLast(1)
            val fileName = segments.last()
            val parentDir = resolveOrCreateDirectory(parentSegments)
            val children = getOrLoadChildren(parentSegments, parentDir)

            val existing = children[fileName]
            val targetName = when {
                existing == null -> fileName
                conflictPolicy == ConflictPolicy.OVERWRITE -> {
                    existing.delete()
                    children.remove(fileName)
                    fileName
                }
                else -> ZipPathSanitizer.deduplicateFileName(fileName, children.keys)
            }

            // Use octet-stream so SAF providers preserve the exact filename extension.
            val createdFile = parentDir.createFile("application/octet-stream", targetName)
                ?: throw IOException("Failed to create file: $targetName")
            children[targetName] = createdFile

            return resolver.openOutputStream(createdFile.uri, "w")
                ?: throw IOException("Failed to open output stream for: $targetName")
        }

        private fun resolveOrCreateDirectory(segments: List<String>): DocumentFile {
            dirCache[segments]?.let { return it }

            var currentPath = emptyList<String>()
            var currentDir = dirCache.getValue(emptyList())

            for (segment in segments) {
                val nextPath = currentPath + segment
                val cached = dirCache[nextPath]
                if (cached != null) {
                    currentDir = cached
                    currentPath = nextPath
                    continue
                }

                val children = getOrLoadChildren(currentPath, currentDir)
                val existing = children[segment]
                val nextDir = if (existing != null && existing.isDirectory) {
                    existing
                } else {
                    val dirName = if (existing != null) {
                        ZipPathSanitizer.deduplicateFileName(segment, children.keys)
                    } else {
                        segment
                    }
                    val created = currentDir.createDirectory(dirName)
                        ?: throw IOException("Failed to create folder: $dirName")
                    children[dirName] = created
                    created
                }

                dirCache[nextPath] = nextDir
                currentDir = nextDir
                currentPath = nextPath
            }
            return currentDir
        }

        private fun getOrLoadChildren(
            dirPath: List<String>,
            dir: DocumentFile
        ): MutableMap<String, DocumentFile> {
            return childrenCache.getOrPut(dirPath) {
                val map = HashMap<String, DocumentFile>()
                for (child in dir.listFiles()) {
                    val name = child.name ?: continue
                    map[name] = child
                }
                map
            }
        }
    }
}
