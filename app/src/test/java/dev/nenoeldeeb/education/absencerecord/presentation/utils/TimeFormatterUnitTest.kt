package dev.nenoeldeeb.education.absencerecord.presentation.utils

import android.content.Context
import dev.nenoeldeeb.education.absencerecord.R
import io.mockk.every
import io.mockk.mockk
import kotlinx.datetime.LocalTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TimeFormatterUnitTest {
    private val cases =
        listOf(
            TimeCase(-30, LocalTime(23, 30), 11, false, "23:30", "11:30 PM", "11:30 م"),
            TimeCase(0, LocalTime(0, 0), 12, true, "00:00", "12:00 AM", "12:00 ص"),
            TimeCase(540, LocalTime(9, 0), 9, true, "09:00", "9:00 AM", "9:00 ص"),
            TimeCase(720, LocalTime(12, 0), 12, false, "12:00", "12:00 PM", "12:00 م"),
            TimeCase(1380, LocalTime(23, 0), 11, false, "23:00", "11:00 PM", "11:00 م"),
            TimeCase(1410, LocalTime(23, 30), 11, false, "23:30", "11:30 PM", "11:30 م"),
            TimeCase(1440, LocalTime(0, 0), 12, true, "00:00", "12:00 AM", "12:00 ص"),
            TimeCase(1680, LocalTime(4, 0), 4, true, "04:00", "4:00 AM", "4:00 ص"),
            TimeCase(-1440, LocalTime(0, 0), 12, true, "00:00", "12:00 AM", "12:00 ص"),
            TimeCase(1439, LocalTime(23, 59), 11, false, "23:59", "11:59 PM", "11:59 م")
        )

    private fun mockContext(
        am: String,
        pm: String,
        digitMapper: (String) -> String = { it }
    ): Context =
        mockk {
            every { getString(R.string.time_period_am) } returns am
            every { getString(R.string.time_period_pm) } returns pm
            every { getString(R.string.time_format_24h, any(), any()) } answers {
                val formatArgs = secondArg<Array<out Any?>>()
                val hour = formatArgs[0] as Int
                val minute = formatArgs[1] as Int
                digitMapper("${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}")
            }
            every { getString(R.string.time_format_12h, any(), any(), any()) } answers {
                val formatArgs = secondArg<Array<out Any?>>()
                val hour = formatArgs[0] as Int
                val minute = formatArgs[1] as Int
                val period = formatArgs[2] as String
                "${digitMapper("$hour:${minute.toString().padStart(2, '0')}")} $period"
            }
        }

    private fun toArabicIndicDigits(value: String): String =
        buildString(value.length) {
            value.forEach { ch ->
                append(if (ch in '0'..'9') ('٠' + (ch - '0')) else ch)
            }
        }

    @Test
    fun `toWallClockParts normalizes negative end-of-day and overflow minutes`() {
        cases.forEach { case ->
            val parts = TimeFormatter.toWallClockParts(case.minutes)
            assertEquals(case.expectedTime, parts.localTime, "localTime mismatch for ${case.minutes}")
            assertEquals(case.expectedDisplay12Hour, parts.display12Hour, "12h hour mismatch for ${case.minutes}")
            assertEquals(case.expectedIsAm, parts.isAm, "isAm mismatch for ${case.minutes}")
        }
    }

    @Test
    fun `format renders 24-hour times with integer hour and minute args`() {
        val context = mockContext(am = "AM", pm = "PM")
        cases.forEach { case ->
            assertEquals(
                case.expected24h,
                TimeFormatter.format(case.minutes, context, is24Hour = true),
                "24h mismatch for ${case.minutes}"
            )
        }
    }

    @Test
    fun `format renders 12-hour English times with AM and PM period resources`() {
        val context = mockContext(am = "AM", pm = "PM")
        cases.forEach { case ->
            assertEquals(
                case.expected12hEn,
                TimeFormatter.format(case.minutes, context, is24Hour = false),
                "12h EN mismatch for ${case.minutes}"
            )
        }
    }

    @Test
    fun `format renders 12-hour Arabic times and preserves integer args for locale digits`() {
        val westernContext = mockContext(am = "ص", pm = "م")
        val arabicDigitsContext = mockContext(am = "ص", pm = "م", ::toArabicIndicDigits)
        cases.forEach { case ->
            assertEquals(
                case.expected12hAr,
                TimeFormatter.format(case.minutes, westernContext, is24Hour = false),
                "12h AR mismatch for ${case.minutes}"
            )
        }
        assertEquals("٩:٠٠ ص", TimeFormatter.format(540, arabicDigitsContext, is24Hour = false))
        assertEquals("١٢:٠٠ م", TimeFormatter.format(720, arabicDigitsContext, is24Hour = false))
    }

    private data class TimeCase(
        val minutes: Int,
        val expectedTime: LocalTime,
        val expectedDisplay12Hour: Int,
        val expectedIsAm: Boolean,
        val expected24h: String,
        val expected12hEn: String,
        val expected12hAr: String
    )
}