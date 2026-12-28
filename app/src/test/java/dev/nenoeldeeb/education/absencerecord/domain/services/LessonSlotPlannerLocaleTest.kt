package dev.nenoeldeeb.education.absencerecord.domain.services

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import java.util.Locale

/**
 * Intentional JVM host-locale boundary test (`jvmTest`-only) proving [LessonSlotPlanner]'s
 * `String.lowercase()` tie-breaking stays immune to process-wide [Locale.setDefault] changes
 * (`tr-TR`, `ar-EG`, `en-US`) (FR-001, FR-002). Pure `commonTest`-portable tie-break tests live
 * in [LessonSlotPlannerOrderingTest].
 */
@Isolated
class LessonSlotPlannerLocaleTest {
    private val tenOClock = 10 * 60
    private val localeTags = listOf("tr-TR", "ar-EG", "en-US")

    private fun withDefaultLocale(
        languageTag: String,
        block: () -> Unit
    ) {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag(languageTag))
            block()
        } finally {
            Locale.setDefault(original)
        }
    }

    private fun student(
        id: Int,
        name: String,
        busyStarts: List<Int> = emptyList()
    ): LessonSlotPlanner.StudentInput =
        LessonSlotPlanner.StudentInput(
            id = id,
            name = name,
            busy = busyStarts.map { LessonSlotPlanner.BusyWindow(it, durationMinutes = 30) }
        )

    @Test
    fun `mixed-case I and i tie-break identically across Turkish Arabic and English`() {
        val students =
            listOf(
                student(1, "Ibrahim", listOf(tenOClock + 30)),
                student(2, "Jamal", listOf(tenOClock + 30)),
                student(3, "hannah", listOf(tenOClock + 30))
            )

        localeTags.forEach { tag ->
            withDefaultLocale(tag) {
                val names = LessonSlotPlanner.plan(tenOClock, 60, students).plan.slots.map { it.studentName }
                assertEquals(listOf("hannah", "Ibrahim", "Jamal"), names, "mismatch under locale $tag")
            }
        }
    }

    @Test
    fun `students with no commitment tie-break identically across locales`() {
        val students =
            listOf(
                student(1, "Ibrahim"),
                student(2, "Jamal"),
                student(3, "hannah"),
                student(4, "inaya")
            )

        val orders =
            localeTags.map { tag ->
                var ids: List<Int> = emptyList()
                withDefaultLocale(tag) {
                    ids = LessonSlotPlanner.plan(tenOClock, 60, students).plan.slots.map { it.studentId }
                }
                ids
            }

        assertEquals(listOf(3, 1, 4, 2), orders.first())
        orders.forEachIndexed { index, ids ->
            assertEquals(orders.first(), ids, "mismatch under locale ${localeTags[index]}")
        }
    }

    @Test
    fun `Arabic student names order deterministically across locales`() {
        val students =
            listOf(
                student(1, "ياسر", listOf(tenOClock + 30)),
                student(2, "أحمد", listOf(tenOClock + 30)),
                student(3, "محمد", listOf(tenOClock + 30))
            )

        val orders =
            localeTags.map { tag ->
                var names: List<String> = emptyList()
                withDefaultLocale(tag) {
                    names = LessonSlotPlanner.plan(tenOClock, 60, students).plan.slots.map { it.studentName }
                }
                names
            }

        orders.forEachIndexed { index, names ->
            assertEquals(orders.first(), names, "mismatch under locale ${localeTags[index]}")
        }
    }
}