package com.terrapath.app.service

import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.core.location.LocationCompat
import androidx.core.location.altitude.AltitudeConverterCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedMslAltitude(
    val mslAltitudeMeters: Double,
    val verticalAccuracyMeters: Float?,
    val isTrueMsl: Boolean
)

/**
 * Converts Android's raw WGS84 ellipsoidal GPS altitude into true Mean Sea Level (MDPL)
 * offline on ALL Android versions (API 26–35), while filtering out bogus Wi-Fi/Cell
 * locations that report fake `altitude == 0.0` (common on Vivo/OPPO/Xiaomi devices).
 */
@Singleton
class MslAltitudeResolver @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var latestNmeaMslMeters: Double? = null

    @Volatile
    private var latestNmeaTimestampMs: Long = 0L

    @Volatile
    private var manualOffsetMeters: Double = 0.0

    @Volatile
    private var lastRawMslMeters: Double? = null

    fun onNmeaMslReceived(mslMeters: Double, timestampMs: Long = System.currentTimeMillis()) {
        if (!mslMeters.isFinite()) return
        latestNmeaMslMeters = mslMeters
        latestNmeaTimestampMs = timestampMs
    }

    /**
     * Calibrates an additive offset so the displayed MDPL matches a known elevation
     * (e.g. a Pos or Basecamp elevation marker).
     */
    fun calibrateManualOffset(knownAltitudeMeters: Double) {
        val currentRaw = lastRawMslMeters ?: return
        manualOffsetMeters = knownAltitudeMeters - currentRaw
    }

    fun resetManualOffset() {
        manualOffsetMeters = 0.0
    }

    suspend fun resolveMslAltitude(location: Location): ResolvedMslAltitude? {
        val now = System.currentTimeMillis()
        val verticalAcc = if (LocationCompat.hasVerticalAccuracy(location)) {
            LocationCompat.getVerticalAccuracyMeters(location)
        } else {
            null
        }

        val nmeaMsl = latestNmeaMslMeters
        if (nmeaMsl != null && (now - latestNmeaTimestampMs) <= NMEA_FRESHNESS_MS) {
            lastRawMslMeters = nmeaMsl
            return ResolvedMslAltitude(
                mslAltitudeMeters = nmeaMsl + manualOffsetMeters,
                verticalAccuracyMeters = verticalAcc,
                isTrueMsl = true
            )
        }

        if (!isReliableAltitudeSource(location, verticalAcc)) {
            return null
        }

        if (LocationCompat.hasMslAltitude(location)) {
            val rawMsl = LocationCompat.getMslAltitudeMeters(location)
            lastRawMslMeters = rawMsl
            return ResolvedMslAltitude(
                mslAltitudeMeters = rawMsl + manualOffsetMeters,
                verticalAccuracyMeters = verticalAcc,
                isTrueMsl = true
            )
        }

        val convertedMsl = withContext(Dispatchers.IO) {
            runCatching {
                val copy = Location(location)
                AltitudeConverterCompat.addMslAltitudeToLocation(context, copy)
                if (LocationCompat.hasMslAltitude(copy)) {
                    LocationCompat.getMslAltitudeMeters(copy)
                } else {
                    null
                }
            }.getOrNull()
        }

        if (convertedMsl != null && convertedMsl.isFinite()) {
            lastRawMslMeters = convertedMsl
            return ResolvedMslAltitude(
                mslAltitudeMeters = convertedMsl + manualOffsetMeters,
                verticalAccuracyMeters = verticalAcc,
                isTrueMsl = true
            )
        }

        return null
    }

    private fun isReliableAltitudeSource(location: Location, verticalAcc: Float?): Boolean {
        if (!location.hasAltitude()) return false

        if (location.provider == LocationManager.NETWORK_PROVIDER) return false

        val isExactZero = abs(location.altitude) < 0.0001
        if (isExactZero && (verticalAcc == null || verticalAcc <= 0f)) return false

        if (verticalAcc != null && verticalAcc > 50f) return false

        if (location.provider != LocationManager.GPS_PROVIDER && location.hasAccuracy() && location.accuracy > 30f) {
            return false
        }

        return true
    }

    companion object {
        private const val NMEA_FRESHNESS_MS = 10_000L
    }
}
