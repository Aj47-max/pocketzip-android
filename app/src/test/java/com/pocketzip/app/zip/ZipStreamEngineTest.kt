package com.pocketzip.app.zip

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipStreamEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class LocalFolderTarget(private val root: File) : ExtractionTarget {
        override fun ensureDirectory(segments: List<String>) {
            val dir = segments.fold(root) { acc, seg -> File(acc, seg) }
            if (!dir.exists()) dir.mkdirs()
        }

        override fun openFileOutput(segments: List<String>, conflictPolicy: ConflictPolicy): OutputStream {
            val parent = segments.dropLast(1).fold(root) { acc, seg -> File(acc, seg) }
            if (!parent.exists()) parent.mkdirs()

            val fileName = segments.last()
            val existingNames = parent.list()?.toSet() ?: emptySet()
            val resolvedName = if (conflictPolicy == ConflictPolicy.OVERWRITE) {
                fileName
            } else {
                ZipPathSanitizer.deduplicateFileName(fileName, existingNames)
            }
            return FileOutputStream(File(parent, resolvedName))
        }
    }

    @Test
    fun `roundtrip compress and extract preserves content and folders`() {
        val sampleText = "Hello PocketZip Open Source!".toByteArray()
        val binaryBytes = ByteArray(4096) { (it % 251).toByte() }

        val sources = listOf(
            ZipSourceItem("docs/readme.txt", sampleText.size.toLong()) { ByteArrayInputStream(sampleText) },
            ZipSourceItem("data/blob.bin", binaryBytes.size.toLong()) { ByteArrayInputStream(binaryBytes) },
            ZipSourceItem("empty_dir", 0L, isDirectory = true) { null }
        )

        val zipOut = ByteArrayOutputStream()
        val compressionResult = ZipStreamEngine.createZip(
            items = sources,
            outputStream = zipOut,
            compressionLevel = CompressionLevel.BEST
        )

        assertEquals(2, compressionResult.archivedFiles)
        assertEquals(1, compressionResult.archivedDirectories)

        val zipBytes = zipOut.toByteArray()
        val inspected = ZipStreamEngine.inspectZip { ByteArrayInputStream(zipBytes) }
        assertEquals(3, inspected.entries.size)
        assertEquals(0, inspected.skippedUnsafeCount)

        val destDir = tempFolder.newFolder("extracted")
        val extractionResult = ZipStreamEngine.extractZip(
            openZipStream = { ByteArrayInputStream(zipBytes) },
            target = LocalFolderTarget(destDir),
            conflictPolicy = ConflictPolicy.RENAME
        )

        assertEquals(2, extractionResult.extractedFiles)
        assertEquals(1, extractionResult.createdDirectories)
        assertEquals(0, extractionResult.skippedUnsafeEntries)

        assertArrayEquals(sampleText, File(destDir, "docs/readme.txt").readBytes())
        assertArrayEquals(binaryBytes, File(destDir, "data/blob.bin").readBytes())
        assertTrue(File(destDir, "empty_dir").isDirectory)
    }

    @Test
    fun `extractZip blocks zip slip entries and extracts safe ones`() {
        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("malicious".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("safe/hello.txt"))
            zos.write("safe".toByteArray())
            zos.closeEntry()
        }

        val zipBytes = zipOut.toByteArray()
        val destDir = tempFolder.newFolder("safe_target")

        val result = ZipStreamEngine.extractZip(
            openZipStream = { ByteArrayInputStream(zipBytes) },
            target = LocalFolderTarget(destDir)
        )

        assertEquals(1, result.extractedFiles)
        assertEquals(1, result.skippedUnsafeEntries)
        assertTrue(File(destDir, "safe/hello.txt").exists())
        assertTrue(!File(destDir.parentFile, "evil.txt").exists())
    }

    @Test(expected = CancellationException::class)
    fun `createZip aborts immediately when cancelled`() {
        val sources = listOf(
            ZipSourceItem("a.txt", 3L) { ByteArrayInputStream("abc".toByteArray()) }
        )
        ZipStreamEngine.createZip(
            items = sources,
            outputStream = ByteArrayOutputStream(),
            isCancelled = { true }
        )
    }
}
