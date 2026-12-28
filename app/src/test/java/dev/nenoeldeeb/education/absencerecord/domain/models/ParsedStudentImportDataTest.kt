package dev.nenoeldeeb.education.absencerecord.domain.models

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@DisplayName("ParsedStudentImportData Tests")
class ParsedStudentImportDataTest {
    @Test
    fun `should create ParsedStudentImportData with explicit id`() {
        // Arrange
        val exportData =
            StudentExportData(name = "John Doe", dates = listOf("2024-12-23", "2024-12-24"))

        // Act
        val parsed = ParsedStudentImportData(exportData, id = 1)

        // Assert
        assertEquals(exportData, parsed.originalData)
        assertEquals(1, parsed.id)
    }

    @Test
    fun `should distinguish duplicate student rows with distinct explicit ids`() {
        // Arrange
        val exportData = StudentExportData(name = "John Doe", dates = listOf("2024-12-23"))

        // Act
        val parsed1 = ParsedStudentImportData(exportData, id = 1)
        val parsed2 = ParsedStudentImportData(exportData, id = 2)

        // Assert
        assertNotEquals(parsed2.id, parsed1.id)
        assertNotEquals(parsed2, parsed1)
    }

    @Test
    fun `should handle empty dates list`() {
        // Arrange
        val exportData = StudentExportData(name = "John Doe", dates = emptyList())

        // Act
        val parsed = ParsedStudentImportData(exportData, id = 1)

        // Assert
        assertTrue(parsed.originalData.dates.isEmpty())
        assertEquals(1, parsed.id)
    }

    @Test
    fun `should handle large dates list`() {
        // Arrange
        val dates =
            (1..365).map { day ->
                "2024-${(day / 30 + 1).toString().padStart(2, '0')}-${(day % 30 + 1).toString().padStart(2, '0')}"
            }
        val exportData = StudentExportData(name = "John Doe", dates = dates)

        // Act
        val parsed = ParsedStudentImportData(exportData, id = 1)

        // Assert
        assertEquals(365, parsed.originalData.dates.size)
    }

    @Test
    fun `should support equality comparison`() {
        // Arrange
        val exportData1 = StudentExportData(name = "John", dates = listOf("2024-12-23"))
        val exportData2 = StudentExportData(name = "Jane", dates = listOf("2024-12-23"))
        val parsed1 = ParsedStudentImportData(exportData1, id = 1)
        val sameDataSameId = ParsedStudentImportData(exportData1.copy(), id = 1)
        val sameDataDifferentId = ParsedStudentImportData(exportData1, id = 2)
        val differentDataSameId = ParsedStudentImportData(exportData2, id = 1)

        // Assert
        assertEquals(sameDataSameId, parsed1)
        assertNotEquals(sameDataDifferentId, parsed1)
        assertNotEquals(differentDataSameId, parsed1)
    }

    @Test
    fun `should support copy functionality`() {
        // Arrange
        val exportData1 = StudentExportData(name = "John", dates = listOf("2024-12-23"))
        val exportData2 = StudentExportData(name = "Jane", dates = listOf("2024-12-24"))
        val original = ParsedStudentImportData(exportData1, id = 1)

        // Act
        val copied = original.copy(originalData = exportData2)

        // Assert
        assertEquals(exportData2, copied.originalData)
        assertNotEquals(original.originalData, copied.originalData)
        assertEquals(original.id, copied.id)
    }

    @Test
    fun `should preserve original data reference`() {
        // Arrange
        val exportData =
            StudentExportData(name = "John Doe", dates = listOf("2024-12-23", "2024-12-24"))

        // Act
        val parsed = ParsedStudentImportData(exportData, id = 1)

        // Assert
        assertSame(exportData, parsed.originalData)
        assertEquals("John Doe", parsed.originalData.name)
        assertEquals(listOf("2024-12-23", "2024-12-24"), parsed.originalData.dates)
    }
}