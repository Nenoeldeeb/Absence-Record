package dev.nenoeldeeb.education.absencerecord.data.repositories

import android.content.Context
import androidx.core.net.toUri
import dev.nenoeldeeb.education.absencerecord.domain.models.StudentError
import dev.nenoeldeeb.education.absencerecord.domain.repositories.StorageRepository
import dev.nenoeldeeb.education.absencerecord.domain.services.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.coroutines.cancellation.CancellationException

class StorageRepositoryImpl(
    private val context: Context,
    private val dispatcherProvider: DispatcherProvider
) : StorageRepository {
    override suspend fun readTextFromUri(
        uriString: String,
        maxBytes: Long
    ): Result<String> =
        withContext(dispatcherProvider.io) {
            try {
                val uri = uriString.toUri()
                val stream = context.contentResolver.openInputStream(uri)
                if (stream == null) return@withContext Result.failure(StudentError.FileRead)
                stream.asSource().use { rawSource ->
                    val buffer = Buffer()
                    var total = 0L
                    while (true) {
                        val read = rawSource.readAtMostTo(buffer, READ_CHUNK_BYTES)
                        if (read <= 0L) break
                        total += read
                        // Bail the moment the limit is crossed, so an oversize
                        // file is never decoded into memory (FR-003, FR-063).
                        // Streaming into pooled segments also avoids copying a
                        // second contiguous byte array before UTF-8 decoding.
                        if (total > maxBytes) {
                            buffer.clear()
                            return@withContext Result.failure(StudentError.ImportFileTooLarge)
                        }
                    }
                    Result.success(buffer.readString())
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(StudentError.FileRead)
            }
        }

    override suspend fun writeTextToUri(
        uriString: String,
        text: String
    ): Result<Unit> =
        withContext(dispatcherProvider.io) {
            try {
                val uri = uriString.toUri()
                // For file URIs, write through SystemFileSystem with append = false to truncate
                if (uri.scheme == "file") {
                    val path = uri.path?.takeIf { it.isNotBlank() } ?: return@withContext Result.failure(StudentError.FileWrite)
                    SystemFileSystem.sink(Path(path), append = false).buffered().use { sink ->
                        sink.writeString(text)
                    }
                    Result.success(Unit)
                } else {
                    // For other URI schemes (content://, etc.), use ContentResolver with "wt" to
                    // request O_TRUNC (MODE_TRUNCATE) so shorter overwrites truncate on API 29+ (FR-005).
                    val outputStream =
                        context.contentResolver.openOutputStream(uri, "wt")
                            ?: return@withContext Result.failure(StudentError.FileWrite)
                    outputStream.asSink().buffered().use { sink ->
                        sink.writeString(text)
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(StudentError.FileWrite)
            }
        }

    private companion object {
        /** Read granularity; unrelated to the limit, which is enforced cumulatively. */
        const val READ_CHUNK_BYTES = 8L * 1024L
    }
}