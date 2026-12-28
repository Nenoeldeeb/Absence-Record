package dev.nenoeldeeb.education.absencerecord.data.utils

import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReportFileNameSanitizerTest {
    private val month = LocalDate(2023, 10, 1)

    @Test
    fun `normal English name stays unchanged`() {
        assertEquals(
            "calendar_Test Student_2023-10-01.png",
            ReportFileNameSanitizer.buildReportFileName("Test Student", month)
        )
    }

    @Test
    fun `normal Arabic name stays unchanged`() {
        assertEquals(
            "calendar_محمد أحمد_2023-10-01.png",
            ReportFileNameSanitizer.buildReportFileName("محمد أحمد", month)
        )
    }

    @Test
    fun `path separators and null bytes are replaced with underscores`() {
        assertEquals(
            "calendar_أحمد _ مجموعة ١_2023-10-01.png",
            ReportFileNameSanitizer.buildReportFileName("أحمد / مجموعة ١", month)
        )
        assertEquals(
            "Ali_B",
            ReportFileNameSanitizer.sanitizeStudentName("Ali\\B")
        )
        assertEquals(
            "a_b",
            ReportFileNameSanitizer.sanitizeStudentName("a\u0000b")
        )
    }

    @Test
    fun `traversal sequences are replaced with underscores`() {
        val fromRelative = ReportFileNameSanitizer.sanitizeStudentName("../secret")
        val fromMiddle = ReportFileNameSanitizer.sanitizeStudentName("a..b")
        val fromDots = ReportFileNameSanitizer.sanitizeStudentName("....")

        assertEquals("__secret", fromRelative)
        assertEquals("a_b", fromMiddle)
        assertEquals("__", fromDots)
        listOf(fromRelative, fromMiddle, fromDots).forEach { sanitized ->
            assertFalse(sanitized.contains(".."))
            assertFalse(sanitized.contains('/'))
            assertFalse(sanitized.contains('\\'))
        }
    }

    @Test
    fun `empty name falls back to single underscore`() {
        assertEquals("_", ReportFileNameSanitizer.sanitizeStudentName(""))
        assertEquals(
            "calendar___2023-10-01.png",
            ReportFileNameSanitizer.buildReportFileName("", month)
        )
    }

    @Test
    fun `overlong Arabic name truncates to 200 UTF-8 bytes on whole characters`() {
        val overlongArabic = "ط".repeat(120)
        val sanitized = ReportFileNameSanitizer.sanitizeStudentName(overlongArabic)
        val fullName = ReportFileNameSanitizer.buildReportFileName(overlongArabic, month)

        assertEquals(100, sanitized.length)
        assertEquals(200, sanitized.encodeToByteArray().size)
        assertTrue(fullName.encodeToByteArray().size < 255)
    }

    @Test
    fun `surrogate pair straddling 200-byte boundary is dropped cleanly`() {
        val input = "a".repeat(198) + "🎉"
        val sanitized = ReportFileNameSanitizer.sanitizeStudentName(input)

        assertEquals("a".repeat(198), sanitized)
        assertEquals(198, sanitized.encodeToByteArray().size)
        assertFalse(sanitized.last().isHighSurrogate())
    }

    @Test
    fun `pure emoji overflow truncates to whole surrogate pairs within 200 bytes`() {
        val input = "🎉".repeat(60)
        val sanitized = ReportFileNameSanitizer.sanitizeStudentName(input)

        assertEquals("🎉".repeat(50), sanitized)
        assertEquals(200, sanitized.encodeToByteArray().size)
        assertFalse(sanitized.last().isHighSurrogate())
    }
}