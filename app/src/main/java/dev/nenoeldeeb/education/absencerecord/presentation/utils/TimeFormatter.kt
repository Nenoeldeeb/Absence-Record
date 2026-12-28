package dev.nenoeldeeb.education.absencerecord.presentation.utils

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.nenoeldeeb.education.absencerecord.R
import kotlinx.datetime.LocalTime

object TimeFormatter {
    private const val MINUTES_PER_DAY = 1440
    private const val MINUTES_PER_HOUR = 60
    private const val HOURS_PER_HALF_DAY = 12

    internal data class WallClockParts(
        val localTime: LocalTime,
        val display12Hour: Int,
        val isAm: Boolean
    )

    internal fun toWallClockParts(minutes: Int): WallClockParts {
        val normalizedMinutes = minutes.mod(MINUTES_PER_DAY)
        val localTime = LocalTime(normalizedMinutes / MINUTES_PER_HOUR, normalizedMinutes % MINUTES_PER_HOUR)
        val hourMod12 = localTime.hour % HOURS_PER_HALF_DAY
        val display12Hour = if (hourMod12 == 0) HOURS_PER_HALF_DAY else hourMod12
        return WallClockParts(
            localTime = localTime,
            display12Hour = display12Hour,
            isAm = localTime.hour < HOURS_PER_HALF_DAY
        )
    }

    fun format(
        minutes: Int,
        context: Context,
        is24Hour: Boolean = DateFormat.is24HourFormat(context)
    ): String {
        val parts = toWallClockParts(minutes)
        return if (is24Hour) {
            context.getString(R.string.time_format_24h, parts.localTime.hour, parts.localTime.minute)
        } else {
            val period = context.getString(if (parts.isAm) R.string.time_period_am else R.string.time_period_pm)
            context.getString(R.string.time_format_12h, parts.display12Hour, parts.localTime.minute, period)
        }
    }

    @Composable
    fun formatTime(
        minutes: Int,
        is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current)
    ): String {
        val parts = toWallClockParts(minutes)
        return if (is24Hour) {
            stringResource(R.string.time_format_24h, parts.localTime.hour, parts.localTime.minute)
        } else {
            val period = stringResource(if (parts.isAm) R.string.time_period_am else R.string.time_period_pm)
            stringResource(R.string.time_format_12h, parts.display12Hour, parts.localTime.minute, period)
        }
    }
}