package com.terrapath.app.domain.gis

import kotlin.math.abs

/**
 * Stabilizes noisy smartphone GNSS altitude readings (which often jitter ±10–30m indoors
 * or under forest canopy) using:
 * 1. Vertical accuracy gating (ignores wild vertical fixes once initialized)
 * 2. Physically plausible vertical speed clamping (max ~4.0 m/s for hiking)
 * 3. Sliding Median-of-5 window to kill multipath spikes
 * 4. Exponential Moving Average (EMA) smoothing
 */
class AltitudeFilter(
    private val maxVerticalAccuracyMeters: Float = 35f,
    private val maxVerticalSpeedMps: Double = 4.0,
    private val emaAlpha: Double = 0.25,
    private val windowSize: Int = 5
) {
    private val recentSamples = ArrayDeque<Double>()
    private var smoothedAltitude: Double? = null
    private var lastTimestampMs: Long = 0L

    @Synchronized
    fun reset() {
        recentSamples.clear()
        smoothedAltitude = null
        lastTimestampMs = 0L
    }

    @Synchronized
    fun update(
        rawMslMeters: Double,
        verticalAccuracyMeters: Float? = null,
        horizontalAccuracyMeters: Float? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): Double? {
        if (!rawMslMeters.isFinite()) return smoothedAltitude

        if (smoothedAltitude != null) {
            if (verticalAccuracyMeters != null && verticalAccuracyMeters > maxVerticalAccuracyMeters) {
                return smoothedAltitude
            }
            if (horizontalAccuracyMeters != null && horizontalAccuracyMeters > 45f) {
                return smoothedAltitude
            }
        }

        val prev = smoothedAltitude
        val gatedSample = if (prev != null && lastTimestampMs > 0L) {
            val dtSec = ((timestampMs - lastTimestampMs) / 1000.0).coerceAtLeast(1.0)
            val maxAllowedDelta = (maxVerticalSpeedMps * dtSec).coerceAtLeast(8.0)
            val delta = rawMslMeters - prev
            if (abs(delta) > maxAllowedDelta) {
                prev + delta.coerceIn(-maxAllowedDelta, maxAllowedDelta)
            } else {
                rawMslMeters
            }
        } else {
            rawMslMeters
        }

        recentSamples.addLast(gatedSample)
        while (recentSamples.size > windowSize) {
            recentSamples.removeFirst()
        }

        val sorted = recentSamples.sorted()
        val median = sorted[sorted.size / 2]

        val nextSmoothed = if (prev == null) {
            median
        } else {
            prev + emaAlpha * (median - prev)
        }

        val finalAltitude = if (nextSmoothed < 0.0 && nextSmoothed > -20.0) 0.0 else nextSmoothed

        smoothedAltitude = finalAltitude
        lastTimestampMs = timestampMs
        return finalAltitude
    }

    companion object {
        /**
         * Parses true Mean Sea Level (MSL / orthometric) altitude in meters directly from
         * hardware GNSS NMEA GGA sentences (`$GPGGA`, `$GNGGA`, `$GLGGA`, `$GAGGA`).
         *
         * Format: `$GNGGA,time,lat,N,lon,E,fixQuality,numSats,hdop,mslAltitude,M,geoidSep,M,,*cs`
         */
        fun parseNmeaGgaMslAltitude(nmeaMessage: String): Double? {
            val trimmed = nmeaMessage.trim()
            if (!trimmed.startsWith("$")) return null
            val parts = trimmed.substringBefore("*").split(",")
            if (parts.size < 11) return null

            val sentenceType = parts[0]
            if (!sentenceType.endsWith("GGA")) return null

            val fixQuality = parts[6].toIntOrNull() ?: 0
            if (fixQuality <= 0) return null

            val unit = parts[10]
            if (!unit.equals("M", ignoreCase = true)) return null

            return parts[9].toDoubleOrNull()?.takeIf { it.isFinite() }
        }
    }
}
