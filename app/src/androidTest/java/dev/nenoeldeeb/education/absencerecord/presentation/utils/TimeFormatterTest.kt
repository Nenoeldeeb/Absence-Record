package dev.nenoeldeeb.education.absencerecord.presentation.utils

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import android.text.format.DateFormat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimeFormatterTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val baseContext: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun contextForLocale(languageTag: String): Context {
        val config =
            Configuration(baseContext.resources.configuration).apply {
                setLocales(LocaleList.forLanguageTags(languageTag))
            }
        return baseContext.createConfigurationContext(config)
    }

    @Test
    fun format_24HourEnglish_matchesContractMatrix() {
        val context = contextForLocale("en-US")
        val expected =
            mapOf(
                -30 to "23:30",
                0 to "00:00",
                540 to "09:00",
                720 to "12:00",
                1380 to "23:00",
                1410 to "23:30",
                1440 to "00:00",
                1680 to "04:00"
            )
        expected.forEach { (minutes, text) ->
            assertEquals("24h mismatch for $minutes", text, TimeFormatter.format(minutes, context, is24Hour = true))
        }
    }

    @Test
    fun format_12HourEnglish_matchesContractMatrix() {
        val context = contextForLocale("en-US")
        val expected =
            mapOf(
                -30 to "11:30 PM",
                0 to "12:00 AM",
                540 to "9:00 AM",
                720 to "12:00 PM",
                1380 to "11:00 PM",
                1410 to "11:30 PM",
                1440 to "12:00 AM",
                1680 to "4:00 AM"
            )
        expected.forEach { (minutes, text) ->
            assertEquals("12h EN mismatch for $minutes", text, TimeFormatter.format(minutes, context, is24Hour = false))
        }
    }

    @Test
    fun format_12HourArabic_rendersLocalizedPeriodMarkersAndDigits() {
        val context = contextForLocale("ar-EG")
        val expectedPatterns =
            mapOf(
                -30 to Regex("^(11:30|١١:٣٠) م$"),
                0 to Regex("^(12:00|١٢:٠٠) ص$"),
                540 to Regex("^(9:00|٩:٠٠) ص$"),
                720 to Regex("^(12:00|١٢:٠٠) م$"),
                1380 to Regex("^(11:00|١١:٠٠) م$"),
                1410 to Regex("^(11:30|١١:٣٠) م$"),
                1440 to Regex("^(12:00|١٢:٠٠) ص$"),
                1680 to Regex("^(4:00|٤:٠٠) ص$")
            )
        expectedPatterns.forEach { (minutes, pattern) ->
            val actual = TimeFormatter.format(minutes, context, is24Hour = false)
            assertTrue("12h AR mismatch for $minutes: '$actual'", pattern.matches(actual))
        }
    }

    @Test
    fun format_24HourArabic_rendersZeroPaddedHoursAndMinutes() {
        val context = contextForLocale("ar-EG")
        val expectedPatterns =
            mapOf(
                0 to Regex("^(00:00|٠٠:٠٠)$"),
                540 to Regex("^(09:00|٠٩:٠٠)$"),
                1380 to Regex("^(23:00|٢٣:٠٠)$"),
                1440 to Regex("^(00:00|٠٠:٠٠)$"),
                1680 to Regex("^(04:00|٠٤:٠٠)$")
            )
        expectedPatterns.forEach { (minutes, pattern) ->
            val actual = TimeFormatter.format(minutes, context, is24Hour = true)
            assertTrue("24h AR mismatch for $minutes: '$actual'", pattern.matches(actual))
        }
    }

    @Test
    fun format_defaultTwoArgOverload_matchesSystem24HourSetting() {
        val systemIs24Hour = DateFormat.is24HourFormat(baseContext)
        listOf(-30, 0, 540, 720, 1380, 1410, 1440, 1680).forEach { minutes ->
            assertEquals(
                TimeFormatter.format(minutes, baseContext, is24Hour = systemIs24Hour),
                TimeFormatter.format(minutes, baseContext)
            )
        }
    }

    @Test
    fun formatTime_composable_recomposesWhenLocaleResourcesChange() {
        val localeState = mutableStateOf("en-US")
        var rendered = ""

        composeTestRule.setContent {
            val localizedContext = contextForLocale(localeState.value)
            CompositionLocalProvider(
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalResources provides localizedContext.resources
            ) {
                rendered = TimeFormatter.formatTime(minutes = 540, is24Hour = false)
            }
        }

        composeTestRule.runOnIdle { assertEquals("9:00 AM", rendered) }
        composeTestRule.runOnIdle { localeState.value = "ar-EG" }
        composeTestRule.runOnIdle {
            assertTrue("Expected localized Arabic 9:00 AM, got '$rendered'", Regex("^(9:00|٩:٠٠) ص$").matches(rendered))
        }
    }
}