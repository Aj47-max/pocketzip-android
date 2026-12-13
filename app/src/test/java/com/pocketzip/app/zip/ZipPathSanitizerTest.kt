package com.pocketzip.app.zip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZipPathSanitizerTest {

    @Test
    fun `accepts normal relative paths and normalizes backslashes`() {
        assertEquals(listOf("notes.txt"), ZipPathSanitizer.sanitizeEntryPath("notes.txt"))
        assertEquals(listOf("docs", "2026", "report.pdf"), ZipPathSanitizer.sanitizeEntryPath("docs/2026/report.pdf"))
        assertEquals(listOf("photos", "img.jpg"), ZipPathSanitizer.sanitizeEntryPath("photos\\img.jpg"))
        assertEquals(listOf("a", "b.txt"), ZipPathSanitizer.sanitizeEntryPath("./a/./b.txt"))
    }

    @Test
    fun `rejects zip slip traversal and absolute paths`() {
        assertNull(ZipPathSanitizer.sanitizeEntryPath("../secret.txt"))
        assertNull(ZipPathSanitizer.sanitizeEntryPath("foo/../../etc/passwd"))
        assertNull(ZipPathSanitizer.sanitizeEntryPath("/etc/passwd"))
        assertNull(ZipPathSanitizer.sanitizeEntryPath("C:\\Windows\\system32\\cmd.exe"))
        assertNull(ZipPathSanitizer.sanitizeEntryPath("foo\u0000bar.txt"))
        assertNull(ZipPathSanitizer.sanitizeEntryPath(""))
        assertNull(ZipPathSanitizer.sanitizeEntryPath("./"))
    }

    @Test
    fun `deduplicates colliding entry paths cleanly`() {
        val used = mutableSetOf<String>()
        assertEquals("photo.jpg", ZipPathSanitizer.deduplicateEntryPath("photo.jpg", used))
        assertEquals("photo (1).jpg", ZipPathSanitizer.deduplicateEntryPath("photo.jpg", used))
        assertEquals("photo (2).jpg", ZipPathSanitizer.deduplicateEntryPath("photo.jpg", used))
        assertEquals("README", ZipPathSanitizer.deduplicateEntryPath("README", used))
        assertEquals("README (1)", ZipPathSanitizer.deduplicateEntryPath("README", used))
    }
}
