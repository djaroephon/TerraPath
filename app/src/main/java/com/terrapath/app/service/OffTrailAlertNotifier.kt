package com.terrapath.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Triggers distinctive haptic vibration patterns and audible warning tones
 * when the hiker drifts > 35m off the loaded reference GPX route,
 * designed to be noticed even when the phone is locked inside a pocket.
 */
@Singleton
class OffTrailAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var lastAlertTimestampMs: Long = 0L

    fun triggerAlertIfCooldownElapsed() {
        val now = System.currentTimeMillis()
        if (now - lastAlertTimestampMs < ALERT_COOLDOWN_MS) return
        lastAlertTimestampMs = now

        vibrateOffTrailPattern()
        playWarningBeep()
    }

    fun resetCooldown() {
        lastAlertTimestampMs = 0L
    }

    private fun vibrateOffTrailPattern() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0, 300, 150, 300, 150, 600)
        val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(
                effect,
                android.os.VibrationAttributes.Builder()
                    .setUsage(android.os.VibrationAttributes.USAGE_ALARM)
                    .build()
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
    }

    private val toneGenerator: ToneGenerator? by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull()
    }

    private fun playWarningBeep() {
        val played = runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 900) ?: false
        }.getOrDefault(false)

        if (!played) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            }
        }
    }

    companion object {
        private const val ALERT_COOLDOWN_MS = 15_000L
    }
}
