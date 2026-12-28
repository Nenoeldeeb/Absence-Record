package dev.nenoeldeeb.education.absencerecord.data.repositories

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation tests for [StorageRepositoryImpl].
 *
 * These tests verify that ContentResolver-based file I/O operations
 * work correctly on a real Android device/emulator.
 */
@RunWith(AndroidJUnit4::class)
class StorageRepositoryImplTest {
    private lateinit var context: Context
    private lateinit var testDir: Path
    private val testFiles = mutableListOf<Path>()

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        testDir = TestFileSystemHelper.cacheSubDir(context, "storage_test")
    }

    @After
    fun tearDown() {
        // Clean up test files
        testFiles.forEach(TestFileSystemHelper::delete)
        TestFileSystemHelper.deleteRecursively(testDir)
    }

    /**
     * Creates a repository with a test dispatcher that uses the current test scheduler.
     * Must be called from within a runTest block to ensure scheduler compatibility.
     */
    private fun createRepository(scheduler: TestCoroutineScheduler): StorageRepositoryImpl {
        val testDispatcher = StandardTestDispatcher(scheduler)
        return StorageRepositoryImpl(
            context = context,
            dispatcherProvider = TestDispatcherProvider(testDispatcher)
        )
    }

    private fun createTestFile(
        name: String,
        content: String = ""
    ): Path {
        val file = Path(testDir, name)
        TestFileSystemHelper.writeText(file, content)
        testFiles.add(file)
        return file
    }

    private fun getFileUri(file: Path): Uri = TestFileSystemHelper.toFileUri(file)

    private fun getContentUri(name: String): Uri = TestFileSystemHelper.toCacheContentUri("storage_test", name)

    // region readTextFromUri tests

    @Test
    fun readTextFromUri_existingFile_returnsContent() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val expectedContent = "Hello, World!\nThis is test content."
            val file = createTestFile("read_test.txt", expectedContent)
            val uri = getFileUri(file)

            // Act
            val result = repository.readTextFromUri(uri.toString())

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(expectedContent, result.getOrNull())
        }

    @Test
    fun readTextFromUri_emptyFile_returnsEmptyString() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("empty.txt", "")
            val uri = getFileUri(file)

            // Act
            val result = repository.readTextFromUri(uri.toString())

            // Assert
            assertTrue(result.isSuccess)
            assertEquals("", result.getOrNull())
        }

    @Test
    fun readTextFromUri_unicodeContent_handlesCorrectly() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val unicodeContent = "مرحبا بالعالم\n日本語\n🎉🎊"
            val file = createTestFile("unicode.txt", unicodeContent)
            val uri = getFileUri(file)

            // Act
            val result = repository.readTextFromUri(uri.toString())

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(unicodeContent, result.getOrNull())
        }

    @Test
    fun readTextFromUri_invalidUri_returnsFailure() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val invalidUri = "file:///non/existent/path/file.txt"

            // Act
            val result = repository.readTextFromUri(invalidUri)

            // Assert
            assertTrue(result.isFailure)
        }

    @Test
    fun readTextFromUri_largeFile_handlesCorrectly() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val largeContent = "Line of text\n".repeat(1000)
            val file = createTestFile("large.txt", largeContent)
            val uri = getFileUri(file)

            // Act
            val result = repository.readTextFromUri(uri.toString())

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(largeContent, result.getOrNull())
        }

    // endregion

    // region writeTextToUri tests

    @Test
    fun writeTextToUri_newContent_writesSuccessfully() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("write_test.txt")
            val uri = getFileUri(file)
            val contentToWrite = "New content to write"

            // Act
            val result = repository.writeTextToUri(uri.toString(), contentToWrite)

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(contentToWrite, TestFileSystemHelper.readText(file))
        }

    @Test
    fun writeTextToUri_overwritesExistingContent() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("overwrite_test.txt", "Original content")
            val uri = getFileUri(file)
            val newContent = "Overwritten content"

            // Act
            val result = repository.writeTextToUri(uri.toString(), newContent)

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(newContent, TestFileSystemHelper.readText(file))
        }

    @Test
    fun writeTextToUri_emptyString_writesEmptyFile() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("empty_write.txt", "Will be cleared")
            val uri = getFileUri(file)

            // Act
            val result = repository.writeTextToUri(uri.toString(), "")

            // Assert
            assertTrue(result.isSuccess)
            assertEquals("", TestFileSystemHelper.readText(file))
        }

    @Test
    fun writeTextToUri_unicodeContent_handlesCorrectly() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("unicode_write.txt")
            val uri = getFileUri(file)
            val unicodeContent = "العربية\n中文\n🚀✨"

            // Act
            val result = repository.writeTextToUri(uri.toString(), unicodeContent)

            // Assert
            assertTrue(result.isSuccess)
            assertEquals(unicodeContent, TestFileSystemHelper.readText(file))
        }

    @Test
    fun writeTextToUri_contentUri_truncatesShorterAndEmptyOverwrites() =
        runTest {
            val repository = createRepository(testScheduler)
            val initial =
                """{"version":3,"students":[{"name":"محمد أحمد إبراهيم","notes":"long prior backup payload"}]}"""
            val shorter = """{"version":3}"""
            val file = createTestFile("content_overwrite.json", initial)
            val uri = getContentUri("content_overwrite.json")

            val shorterResult = repository.writeTextToUri(uri.toString(), shorter)
            assertTrue(shorterResult.isSuccess)
            assertEquals(shorter, TestFileSystemHelper.readText(file))
            assertEquals(shorter, repository.readTextFromUri(uri.toString()).getOrNull())

            val emptyResult = repository.writeTextToUri(uri.toString(), "")
            assertTrue(emptyResult.isSuccess)
            assertEquals(0L, TestFileSystemHelper.byteSize(file))
            assertEquals("", repository.readTextFromUri(uri.toString()).getOrNull())
        }

    @Test
    fun openOutputStreamModeWt_requestsTruncateFlagOnDevice() {
        assertTrue((ParcelFileDescriptor.parseMode("wt") and ParcelFileDescriptor.MODE_TRUNCATE) != 0)
    }

    // endregion

    // region round-trip tests

    @Test
    fun writeAndRead_preservesContent() =
        runTest {
            // Arrange
            val repository = createRepository(testScheduler)
            val file = createTestFile("roundtrip.txt")
            val uri = getFileUri(file)
            val content = "Test content for round-trip\nMultiple lines\n\tWith tabs"

            // Act - Write
            val writeResult = repository.writeTextToUri(uri.toString(), content)
            assertTrue(writeResult.isSuccess)

            // Act - Read back
            val readResult = repository.readTextFromUri(uri.toString())

            // Assert
            assertTrue(readResult.isSuccess)
            assertEquals(content, readResult.getOrNull())
        }

    // endregion
}