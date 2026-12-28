package dev.nenoeldeeb.education.absencerecord.presentation.utils

import android.content.Context
import android.media.AudioManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class SoundPlayerThrottleTest {
    private lateinit var timeSource: TestTimeSource
    private lateinit var context: Context
    private lateinit var audioManager: AudioManager

    @BeforeEach
    fun setUp() {
        timeSource = TestTimeSource()
        SoundPlayer.resetForTesting(timeSource)
        audioManager = mockk()
        context =
            mockk {
                every { getSystemService(Context.AUDIO_SERVICE) } returns audioManager
            }
        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_NORMAL
    }

    @AfterEach
    fun tearDown() {
        SoundPlayer.resetForTesting()
    }

    @Test
    fun `first tap plays immediately when lastPlayedMark is uninitialized`() {
        assertTrue(SoundPlayer.shouldPlay(context))
    }

    @Test
    fun `taps within 150ms are throttled without resetting the cooldown window`() {
        assertTrue(SoundPlayer.shouldPlay(context))

        assertFalse(SoundPlayer.shouldPlay(context))
        timeSource += 149.milliseconds
        assertFalse(SoundPlayer.shouldPlay(context))

        timeSource += 1.milliseconds
        assertTrue(SoundPlayer.shouldPlay(context))
    }

    @Test
    fun `silent and vibrate modes suppress playback without arming the mark`() {
        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_SILENT
        assertFalse(SoundPlayer.shouldPlay(context))

        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_VIBRATE
        assertFalse(SoundPlayer.shouldPlay(context))

        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_NORMAL
        assertTrue(SoundPlayer.shouldPlay(context))

        timeSource += 150.milliseconds
        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_SILENT
        assertFalse(SoundPlayer.shouldPlay(context))

        timeSource += 10.milliseconds
        every { audioManager.ringerMode } returns AudioManager.RINGER_MODE_NORMAL
        assertTrue(SoundPlayer.shouldPlay(context))
    }

    @Test
    fun `AudioManager exception falls back to allowing playback and arms the mark`() {
        every { context.getSystemService(Context.AUDIO_SERVICE) } throws RuntimeException("audio unavailable")

        assertTrue(SoundPlayer.shouldPlay(context))
        assertFalse(SoundPlayer.shouldPlay(context))

        timeSource += 150.milliseconds
        assertTrue(SoundPlayer.shouldPlay(context))
    }
}