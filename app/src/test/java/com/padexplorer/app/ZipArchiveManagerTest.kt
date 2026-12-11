package com.padexplorer.app

import com.padexplorer.app.core.archive.ZipArchiveManager
import com.padexplorer.app.core.model.OperationResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipArchiveManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun createAndExtractZip_preservesNestedStructureAndFileContents() = runTest {
        val sourceRoot = tempFolder.newFolder("source")
        val nestedDir = File(sourceRoot, "docs/nested").apply { mkdirs() }
        val topFile = File(sourceRoot, "hello.txt").apply { writeText("Hello PadExplorer!") }
        val nestedFile = File(nestedDir, "notes.md").apply { writeText("# Notes\nLine 2") }

        val outputZip = File(tempFolder.root, "bundle.zip")
        val manager = ZipArchiveManager()

        val progressEntries = mutableListOf<String>()
        val createResult = manager.createZip(
            sourceFiles = listOf(topFile, File(sourceRoot, "docs")),
            outputZipFile = outputZip,
            onProgress = { entry, _ -> progressEntries.add(entry) }
        )

        assertTrue(createResult is OperationResult.Success)
        assertTrue(outputZip.exists() && outputZip.length() > 0L)
        assertTrue(progressEntries.any { it.endsWith("hello.txt") })
        assertTrue(progressEntries.any { it.endsWith("notes.md") })

        val extractDir = tempFolder.newFolder("extracted")
        val extractResult = manager.extractZip(zipFile = outputZip, destDir = extractDir)

        assertTrue(extractResult is OperationResult.Success)
        assertEquals("Hello PadExplorer!", File(extractDir, "hello.txt").readText())
        assertEquals("# Notes\nLine 2", File(extractDir, "docs/nested/notes.md").readText())
    }

    @Test
    fun createZip_failsOnEmptyInputOrMissingSource() = runTest {
        val manager = ZipArchiveManager()
        val outputZip = File(tempFolder.root, "empty.zip")

        val emptyResult = manager.createZip(emptyList(), outputZip)
        assertTrue(emptyResult is OperationResult.Failure)
        assertEquals("EMPTY_INPUT", (emptyResult as OperationResult.Failure).errorCode)

        val missingResult = manager.createZip(listOf(File(tempFolder.root, "does_not_exist.txt")), outputZip)
        assertTrue(missingResult is OperationResult.Failure)
        assertEquals("SOURCE_NOT_FOUND", (missingResult as OperationResult.Failure).errorCode)
    }

    @Test
    fun extractZip_respectsOverwriteFlag() = runTest {
        val srcFile = tempFolder.newFile("config.txt").apply { writeText("new-content") }
        val zipFile = File(tempFolder.root, "config.zip")
        val manager = ZipArchiveManager()

        assertTrue(manager.createZip(listOf(srcFile), zipFile) is OperationResult.Success)

        val destDir = tempFolder.newFolder("dest_no_overwrite")
        val existingTarget = File(destDir, "config.txt").apply { writeText("keep-existing") }

        val extractResult = manager.extractZip(zipFile = zipFile, destDir = destDir, overwrite = false)
        assertTrue(extractResult is OperationResult.Success)
        assertEquals("keep-existing", existingTarget.readText())
    }

    @Test
    fun extractZip_blocksMaliciousZipSlipEntries() = runTest {
        val maliciousZip = File(tempFolder.root, "zipslip.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.sh"))
            zos.write("#!/bin/sh\necho pwned\n".toByteArray())
            zos.closeEntry()
        }

        val sandboxParent = tempFolder.newFolder("sandbox_parent")
        val nestedDest = File(sandboxParent, "a/b").apply { mkdirs() }
        val expectedEscapedFile = File(sandboxParent, "evil.sh")

        val result = ZipArchiveManager().extractZip(zipFile = maliciousZip, destDir = nestedDest)

        assertTrue(result is OperationResult.Failure)
        assertEquals("ZIP_SLIP_DETECTED", (result as OperationResult.Failure).errorCode)
        assertFalse("Escaped file must not be created outside destDir", expectedEscapedFile.exists())
    }
}
