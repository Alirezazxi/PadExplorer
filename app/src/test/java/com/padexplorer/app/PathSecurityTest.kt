package com.padexplorer.app

import com.padexplorer.app.core.security.PathSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PathSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun normalizePath_collapsesSlashesAndResolvesDotSegments() {
        assertEquals("/", PathSecurity.normalizePath(""))
        assertEquals("/", PathSecurity.normalizePath("   "))
        assertEquals("/", PathSecurity.normalizePath("/a/b/../../.."))
        assertEquals(
            "/storage/emulated/0/Documents",
            PathSecurity.normalizePath("/storage/emulated/0//Download/./../Documents/")
        )
        assertEquals(
            "/storage/emulated/0/Download",
            PathSecurity.normalizePath("/storage\\emulated//0/Download/")
        )
        assertEquals("a/c", PathSecurity.normalizePath("a/b/../c"))
        assertEquals("../a", PathSecurity.normalizePath("../a"))
        assertEquals(".", PathSecurity.normalizePath("."))
    }

    @Test
    fun normalizePath_preservesContentUrisTrimmed() {
        val uri = "  content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fdata  "
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fdata",
            PathSecurity.normalizePath(uri)
        )
    }

    @Test
    fun isDescendantOrSame_blocksTraversalAndPrefixCollisions() {
        val base = "/storage/emulated/0"

        assertTrue(PathSecurity.isDescendantOrSame(base, "/storage/emulated/0"))
        assertTrue(PathSecurity.isDescendantOrSame(base, "/storage/emulated/0/Download/app.apk"))
        assertTrue(PathSecurity.isDescendantOrSame("/", "/storage/emulated/0"))

        assertFalse(PathSecurity.isDescendantOrSame(base, "/storage/emulated/0/../1/secret.txt"))
        assertFalse(PathSecurity.isDescendantOrSame(base, "/storage/emulated/0/../../etc/hosts"))
        assertFalse(PathSecurity.isDescendantOrSame(base, "/storage/emulated/00/other"))
    }

    @Test
    fun isDescendantOrSameCanonical_resolvesFilesystemPaths() {
        val root = tempFolder.newFolder("sandbox")
        val child = File(root, "sub/file.txt")
        val outside = tempFolder.newFolder("outside")

        assertTrue(PathSecurity.isDescendantOrSameCanonical(root, root))
        assertTrue(PathSecurity.isDescendantOrSameCanonical(root, child))
        assertFalse(PathSecurity.isDescendantOrSameCanonical(root, File(root, "../outside/secret.txt")))
        assertFalse(PathSecurity.isDescendantOrSameCanonical(root, outside))
    }

    @Test
    fun sanitizeFileName_removesSeparatorsNullBytesAndTraversalSegments() {
        assertEquals("report.pdf", PathSecurity.sanitizeFileName("  report.pdf  "))
        assertEquals("foo_bar_baz_.txt", PathSecurity.sanitizeFileName("foo/bar\\baz\u0000.txt"))
        assertEquals("unnamed", PathSecurity.sanitizeFileName(""))
        assertEquals("unnamed", PathSecurity.sanitizeFileName("   "))
        assertEquals("unnamed", PathSecurity.sanitizeFileName("."))
        assertEquals("unnamed", PathSecurity.sanitizeFileName(".."))
    }

    @Test
    fun isValidFileName_rejectsTraversalAndInvalidCharacters() {
        assertTrue(PathSecurity.isValidFileName("notes.md"))
        assertTrue(PathSecurity.isValidFileName(".nomedia"))

        assertFalse(PathSecurity.isValidFileName(""))
        assertFalse(PathSecurity.isValidFileName("   "))
        assertFalse(PathSecurity.isValidFileName("."))
        assertFalse(PathSecurity.isValidFileName(".."))
        assertFalse(PathSecurity.isValidFileName("dir/file.txt"))
        assertFalse(PathSecurity.isValidFileName("dir\\file.txt"))
        assertFalse(PathSecurity.isValidFileName("bad\u0000name.txt"))
    }

    @Test
    fun resolveCollisionName_appendsIncrementingSuffixBeforeExtension() {
        assertEquals(
            "file.txt",
            PathSecurity.resolveCollisionName(listOf("other.txt"), "file.txt")
        )
        assertEquals(
            "file (1).txt",
            PathSecurity.resolveCollisionName(listOf("file.txt"), "file.txt")
        )
        assertEquals(
            "file (2).txt",
            PathSecurity.resolveCollisionName(listOf("file.txt", "file (1).txt"), "file.txt")
        )
        assertEquals(
            "README (1)",
            PathSecurity.resolveCollisionName(listOf("README"), "README")
        )
        assertEquals(
            ".gitignore (1)",
            PathSecurity.resolveCollisionName(listOf(".gitignore"), ".gitignore")
        )
    }

    @Test
    fun resolveSafeZipEntryPath_allowsSafeEntriesAndBlocksZipSlip() {
        val destDir = tempFolder.newFolder("extract_dest")

        val safeFile = PathSecurity.resolveSafeZipEntryPath(destDir, "docs/readme.txt")
        assertEquals(File(destDir.canonicalFile, "docs/readme.txt").canonicalPath, safeFile.path)

        val traversalEntries = listOf(
            "../../evil.sh",
            "subdir/../../../evil.sh",
            "..\\..\\evil.bat",
            "../extract_dest_sibling/evil.txt",
            "",
            "null\u0000byte.txt"
        )

        for (maliciousEntry in traversalEntries) {
            var threw = false
            try {
                PathSecurity.resolveSafeZipEntryPath(destDir, maliciousEntry)
            } catch (_: SecurityException) {
                threw = true
            }
            assertTrue("Expected SecurityException for '$maliciousEntry'", threw)
        }
    }
}
