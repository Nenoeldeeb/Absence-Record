package dev.nenoeldeeb.education.absencerecord.presentation.utils

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Utility object for playing audio feedback sounds for attendance actions.
 * Uses Android's ToneGenerator for lightweight system tones without requiring
 * external audio files.
 */
object SoundPlayer {
    private const val VOLUME_PERCENTAGE = 80
    private const val TONE_DURATION_MS = 150
    private const val RELEASE_DELAY_MS = 250L
    private val MIN_INTERVAL = 150.milliseconds

    @Volatile
    private var timeSource: TimeSource = TimeSource.Monotonic

    @Volatile
    private var lastPlayedMark: TimeMark? = null

    internal fun resetForTesting(testTimeSource: TimeSource = TimeSource.Monotonic) {
        timeSource = testTimeSource
        lastPlayedMark = null
    }

    fun playAddAttendanceSound(context: Context) {
        if (!shouldPlay(context)) return
        playTone(ToneGenerator.TONE_PROP_BEEP)
    }

    fun playRemoveAttendanceSound(context: Context) {
        if (!shouldPlay(context)) return
        playTone(ToneGenerator.TONE_PROP_NACK)
    }

    internal fun shouldPlay(context: Context): Boolean {
        val previousMark = lastPlayedMark
        if (previousMark != null && previousMark.elapsedNow() < MIN_INTERVAL) return false
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val isNormal = audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL
            if (isNormal) {
                lastPlayedMark = timeSource.markNow()
            }
            isNormal
        } catch (_: Exception) {
            lastPlayedMark = timeSource.markNow()
            true
        }
    }

    private fun playTone(toneType: Int) {
        try {
            val toneGenerator = ToneGenerator(AudioManager.STREAM_SYSTEM, VOLUME_PERCENTAGE)
            try {
                toneGenerator.startTone(toneType, TONE_DURATION_MS)
            } catch (_: Exception) {
                // Tone failed to start; still release below.
            }
            try {
                Handler(Looper.getMainLooper()).postDelayed(
                    {
                        try {
                            toneGenerator.release()
                        } catch (_: Exception) {
                            // Best effort release.
                        }
                    },
                    RELEASE_DELAY_MS
                )
            } catch (_: Exception) {
                try {
                    toneGenerator.release()
                } catch (_: Exception) {
                    // Best effort release.
                }
            }
        } catch (_: Exception) {
            // Silently fail if audio is unavailable - don't disrupt main functionality
        }
    }
}