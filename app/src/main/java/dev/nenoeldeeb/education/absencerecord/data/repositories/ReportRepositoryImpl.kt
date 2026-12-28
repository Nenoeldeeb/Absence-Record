package dev.nenoeldeeb.education.absencerecord.data.repositories

import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import dev.nenoeldeeb.education.absencerecord.data.utils.CalendarImageGenerator
import dev.nenoeldeeb.education.absencerecord.data.utils.ReportFileNameSanitizer
import dev.nenoeldeeb.education.absencerecord.domain.models.StudentError
import dev.nenoeldeeb.education.absencerecord.domain.repositories.ReportRepository
import dev.nenoeldeeb.education.absencerecord.domain.services.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.io.asOutputStream
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

class ReportRepositoryImpl(
    private val context: Context,
    private val dispatcherProvider: DispatcherProvider
) : ReportRepository {
    override suspend fun generateAndSaveReport(
        studentName: String,
        month: LocalDate,
        attendance: List<LocalDate>
    ): Result<String> =
        withContext(dispatcherProvider.io) {
            var reportPath: Path? = null
            try {
                val markedDays = attendance.map { it.day }.toSet()
                val bitmap =
                    CalendarImageGenerator.generateCalendarBitmap(
                        context = context,
                        month = month,
                        studentName = studentName,
                        markedDays = markedDays
                    )

                val fileName = ReportFileNameSanitizer.buildReportFileName(studentName, month)
                val cacheDirPath = Path(context.cacheDir.path, "shared_images")
                SystemFileSystem.createDirectories(cacheDirPath, mustCreate = false)
                val path = Path(cacheDirPath, fileName)
                reportPath = path
                val compressed =
                    SystemFileSystem.sink(path, append = false).buffered().asOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                if (!compressed) {
                    SystemFileSystem.delete(path, mustExist = false)
                    return@withContext Result.failure(StudentError.ReportGeneration)
                }
                val authority = "dev.nenoeldeeb.education.absencerecord.fileprovider"
                // Sole platform File boundary: FileProvider has no Path/String overload (FR-007).
                val uri = FileProvider.getUriForFile(context, authority, File(path.toString()))
                Result.success(uri.toString())
            } catch (e: Exception) {
                reportPath?.let { runCatching { SystemFileSystem.delete(it, mustExist = false) } }
                if (e is CancellationException) throw e
                Result.failure(StudentError.ReportGeneration)
            }
        }
}