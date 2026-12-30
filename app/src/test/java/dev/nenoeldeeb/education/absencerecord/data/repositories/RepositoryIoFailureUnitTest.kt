package dev.nenoeldeeb.education.absencerecord.data.repositories

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import dev.nenoeldeeb.education.absencerecord.data.utils.CalendarImageGenerator
import dev.nenoeldeeb.education.absencerecord.domain.models.StudentError
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.Buffer
import kotlinx.io.asInputStream
import kotlinx.io.asOutputStream
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readString
import kotlinx.io.writeString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.io.OutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.test.assertFailsWith

class RepositoryIoFailureUnitTest {
    private lateinit var context: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var tempRoot: Path
    private val dispatchers = ImmediateDispatcherProvider()

    @BeforeEach
    fun setUp() {
        context = mockk(relaxed = true)
        contentResolver = mockk(relaxed = true)
        every { context.contentResolver } returns contentResolver
        mockkStatic(Uri::class)
        mockkObject(CalendarImageGenerator)
        tempRoot = Path(SystemTemporaryDirectory, "repo-io-failure-${Random.nextLong().toULong()}")
        SystemFileSystem.createDirectories(tempRoot, mustCreate = false)
        every { context.cacheDir } returns File(tempRoot.toString())
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(Uri::class)
        unmockkObject(CalendarImageGenerator)
        deleteRecursively(tempRoot)
    }

    private fun deleteRecursively(path: Path) {
        if (!SystemFileSystem.exists(path)) return
        val metadata = SystemFileSystem.metadataOrNull(path)
        if (metadata?.isDirectory == true) {
            SystemFileSystem.list(path).forEach(::deleteRecursively)
        }
        SystemFileSystem.delete(path, mustExist = false)
    }

    private fun mockUri(
        uriString: String,
        scheme: String,
        path: String? = null
    ): Uri {
        val uri = mockk<Uri>()
        every { Uri.parse(uriString) } returns uri
        every { uri.scheme } returns scheme
        every { uri.path } returns path
        return uri
    }

    @Test
    fun `readTextFromUri decodes UTF-8 content within maxBytes`() =
        runTest {
            val payload = "مرحبا 🎉\nLine 2"
            val uri = mockUri("content://test/read", "content")
            every { contentResolver.openInputStream(uri) } returns
                Buffer().apply { writeString(payload) }.asInputStream()
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.readTextFromUri("content://test/read", 1024L)

            assertTrue(result.isSuccess)
            assertEquals(payload, result.getOrNull())
        }

    @Test
    fun `writeTextToUri flushes UTF-8 content to content OutputStream`() =
        runTest {
            val payload = "مرحبا 🎉\nLine 2"
            val output = Buffer()
            val uri = mockUri("content://test/write", "content")
            every { contentResolver.openOutputStream(uri, "wt") } returns output.asOutputStream()
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.writeTextToUri("content://test/write", payload)

            assertTrue(result.isSuccess)
            verify(exactly = 1) { contentResolver.openOutputStream(uri, "wt") }
            assertEquals(payload, output.readString())
        }

    @Test
    fun `readTextFromUri returns FileRead when openInputStream is null`() =
        runTest {
            val uri = mockUri("content://test/missing", "content")
            every { contentResolver.openInputStream(uri) } returns null
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.readTextFromUri("content://test/missing", 1024L)

            assertEquals(StudentError.FileRead, result.exceptionOrNull())
        }

    @Test
    fun `readTextFromUri returns ImportFileTooLarge when ASCII bytes exceed maxBytes`() =
        runTest {
            val uri = mockUri("content://test/big", "content")
            every { contentResolver.openInputStream(uri) } returns
                Buffer().apply { writeString("x".repeat(1025)) }.asInputStream()
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.readTextFromUri("content://test/big", 1024L)

            assertEquals(StudentError.ImportFileTooLarge, result.exceptionOrNull())
        }

    @Test
    fun `readTextFromUri returns ImportFileTooLarge when multi-byte Arabic exceeds maxBytes`() =
        runTest {
            val uri = mockUri("content://test/arabic", "content")
            every { contentResolver.openInputStream(uri) } returns
                Buffer().apply { writeString("ط".repeat(600)) }.asInputStream()
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.readTextFromUri("content://test/arabic", 1024L)

            assertEquals(StudentError.ImportFileTooLarge, result.exceptionOrNull())
        }

    @Test
    fun `readTextFromUri rethrows CancellationException`() {
        val uri = mockUri("content://test/cancel", "content")
        every { contentResolver.openInputStream(uri) } throws CancellationException("cancelled")
        val repo = StorageRepositoryImpl(context, dispatchers)

        assertFailsWith<CancellationException> {
            runBlocking { repo.readTextFromUri("content://test/cancel", 1024L) }
        }
    }

    @Test
    fun `writeTextToUri returns FileWrite when content openOutputStream is null`() =
        runTest {
            val uri = mockUri("content://test/out", "content")
            every { contentResolver.openOutputStream(uri, "wt") } returns null
            val repo = StorageRepositoryImpl(context, dispatchers)

            val result = repo.writeTextToUri("content://test/out", "hello")

            assertEquals(StudentError.FileWrite, result.exceptionOrNull())
        }

    @Test
    fun `writeTextToUri returns FileWrite when file uri path is null or blank`() =
        runTest {
            mockUri("file://", "file", path = null)
            mockUri("file://blank", "file", path = "   ")
            val repo = StorageRepositoryImpl(context, dispatchers)

            assertEquals(StudentError.FileWrite, repo.writeTextToUri("file://", "x").exceptionOrNull())
            assertEquals(StudentError.FileWrite, repo.writeTextToUri("file://blank", "x").exceptionOrNull())
        }

    @Test
    fun `writeTextToUri rethrows CancellationException`() {
        val uri = mockUri("content://test/cancel-write", "content")
        every { contentResolver.openOutputStream(uri, "wt") } throws CancellationException("cancelled")
        val repo = StorageRepositoryImpl(context, dispatchers)

        assertFailsWith<CancellationException> {
            runBlocking { repo.writeTextToUri("content://test/cancel-write", "x") }
        }
    }

    @Test
    fun `generateAndSaveReport deletes partial file and fails when compress returns false`() =
        runTest {
            val month = LocalDate(2023, 10, 1)
            val expectedPath = Path(tempRoot, "shared_images", "calendar_Test Student_2023-10-01.png")
            val bitmap = mockk<Bitmap>()
            every { CalendarImageGenerator.generateCalendarBitmap(context, month, "Test Student", any()) } returns bitmap
            every { bitmap.compress(Bitmap.CompressFormat.PNG, 100, any()) } answers {
                thirdArg<OutputStream>().apply {
                    write(byteArrayOf(1, 2, 3))
                    flush()
                }
                false
            }
            val repo = ReportRepositoryImpl(context, dispatchers)

            val result = repo.generateAndSaveReport("Test Student", month, emptyList())

            assertEquals(StudentError.ReportGeneration, result.exceptionOrNull())
            assertFalse(SystemFileSystem.exists(expectedPath))
        }

    @Test
    fun `generateAndSaveReport deletes partial file and fails when compress throws`() =
        runTest {
            val month = LocalDate(2023, 10, 1)
            val expectedPath = Path(tempRoot, "shared_images", "calendar_Test Student_2023-10-01.png")
            val bitmap = mockk<Bitmap>()
            every { CalendarImageGenerator.generateCalendarBitmap(context, month, "Test Student", any()) } returns bitmap
            every { bitmap.compress(Bitmap.CompressFormat.PNG, 100, any()) } answers {
                thirdArg<OutputStream>().apply {
                    write(byteArrayOf(1, 2, 3))
                    flush()
                }
                throw RuntimeException("disk full")
            }
            val repo = ReportRepositoryImpl(context, dispatchers)

            val result = repo.generateAndSaveReport("Test Student", month, emptyList())

            assertEquals(StudentError.ReportGeneration, result.exceptionOrNull())
            assertFalse(SystemFileSystem.exists(expectedPath))
        }

    @Test
    fun `generateAndSaveReport rethrows CancellationException`() {
        val month = LocalDate(2023, 10, 1)
        every {
            CalendarImageGenerator.generateCalendarBitmap(context, month, "Test Student", any())
        } throws CancellationException("cancelled")
        val repo = ReportRepositoryImpl(context, dispatchers)

        assertFailsWith<CancellationException> {
            runBlocking { repo.generateAndSaveReport("Test Student", month, emptyList()) }
        }
    }
}