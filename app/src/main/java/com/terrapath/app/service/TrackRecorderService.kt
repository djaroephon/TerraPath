package com.terrapath.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.terrapath.app.MainActivity
import com.terrapath.app.R
import com.terrapath.app.TerraPathApp
import com.terrapath.app.domain.gis.AltitudeFilter
import com.terrapath.app.domain.gis.FilterDecision
import com.terrapath.app.domain.gis.GeoMath
import com.terrapath.app.domain.gis.TrackPointFilter
import com.terrapath.app.domain.model.OfflineMapPack
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackStatus
import com.terrapath.app.domain.repository.OfflineMapRepository
import com.terrapath.app.domain.repository.TrackRepository
import com.terrapath.app.domain.repository.WaypointRepository
import com.terrapath.app.util.GpxShareHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import javax.inject.Inject

/**
 * Foreground GPS Recording Service engineered for 100% offline / Airplane Mode reliability
 * on ALL Android phones (API 26–35):
 * - Direct hardware `LocationManager.GPS_PROVIDER` (pure satellite GNSS, zero internet/GMS required)
 * - Companion `FusedLocationProviderClient`
 * - True Mean Sea Level (MDPL) conversion via [MslAltitudeResolver] (NMEA GGA + EGM2008 offline geoid)
 * - Smoothed altitude via [AltitudeFilter] so elevation gain (`tanjakan`) stays accurate
 * - Auto-saves completed trail into Room `offline_maps` as `.gpx` upon Stop / Selesai
 */
@AndroidEntryPoint
class TrackRecorderService : LifecycleService() {

    @Inject lateinit var trackRepository: TrackRepository
    @Inject lateinit var waypointRepository: WaypointRepository
    @Inject lateinit var offlineMapRepository: OfflineMapRepository
    @Inject lateinit var gpxShareHelper: GpxShareHelper
    @Inject lateinit var sessionManager: RecordingSessionManager
    @Inject lateinit var trackPointFilter: TrackPointFilter
    @Inject lateinit var offTrailAlertNotifier: OffTrailAlertNotifier
    @Inject lateinit var sensorTelemetryManager: SensorTelemetryManager
    @Inject lateinit var mslAltitudeResolver: MslAltitudeResolver

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationManager: LocationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var timerJob: Job? = null

    private val recordingMutex = Mutex()
    private val altitudeFilter = AltitudeFilter()

    private var activeTrack: Track? = null
    private val acceptedPoints = mutableListOf<TrackPoint>()
    private var isPaused: Boolean = false
    private var sessionStartMs: Long = 0L

    private val fusedLocationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (isPaused) return
            for (location in result.locations) {
                enqueueLocation(location)
            }
        }
    }

    private val directGpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (isPaused) return
            enqueueLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TRACK_TITLE).orEmpty().ifBlank { "Jalur Pendakian Baru" }
                val mountain = intent.getStringExtra(EXTRA_MOUNTAIN_NAME).orEmpty().ifBlank { "Lokasi Lapangan" }
                startRecordingSession(title, mountain)
            }
            ACTION_PAUSE -> pauseRecordingSession()
            ACTION_RESUME -> resumeRecordingSession()
            ACTION_STOP -> stopRecordingSession()
        }
        return START_STICKY
    }

    private fun startRecordingSession(title: String, mountainName: String) {
        if (activeTrack != null && !isPaused) return

        acquireWakeLock()
        sensorTelemetryManager.start()
        offTrailAlertNotifier.resetCooldown()
        altitudeFilter.reset()

        val initialNotification = buildNotification(
            contentText = "Mencari sinyal satelit GNSS (offline)…",
            paused = false
        )
        startForegroundCompat(initialNotification)

        lifecycleScope.launch(Dispatchers.IO) {
            recordingMutex.withLock {
                val existing = trackRepository.getActiveTrack()
                val track = if (existing != null) {
                    val existingPts = trackRepository.getTrackPoints(existing.id)
                    acceptedPoints.clear()
                    acceptedPoints.addAll(existingPts)
                    trackRepository.updateTrackStatus(existing.id, TrackStatus.RECORDING)
                    existing.copy(status = TrackStatus.RECORDING)
                } else {
                    acceptedPoints.clear()
                    val now = System.currentTimeMillis()
                    val newTrack = Track(
                        title = title,
                        mountainName = mountainName,
                        startTime = now,
                        status = TrackStatus.RECORDING
                    )
                    val insertedId = trackRepository.createTrack(newTrack)
                    val created = newTrack.copy(id = insertedId)

                    val live = sensorTelemetryManager.telemetry.value
                    if (live.liveLatitude != null &&
                        live.liveLongitude != null &&
                        (live.liveAccuracyMeters != null && live.liveAccuracyMeters < TrackPointFilter.DEFAULT_MAX_ACCURACY_METERS)
                    ) {
                        val initialAlt = live.effectiveAltitudeMeters ?: 0.0
                        altitudeFilter.update(initialAlt, timestampMs = now)
                        val startPoint = TrackPoint(
                            trackId = insertedId,
                            latitude = live.liveLatitude,
                            longitude = live.liveLongitude,
                            altitude = initialAlt,
                            accuracy = live.liveAccuracyMeters,
                            speed = live.liveSpeedMps,
                            timestamp = now
                        )
                        val ptId = trackRepository.insertTrackPoint(startPoint)
                        acceptedPoints.add(startPoint.copy(id = ptId))
                    }
                    created
                }

                activeTrack = track
                sessionStartMs = track.startTime
                isPaused = false

                val stats = GeoMath.computeStats(acceptedPoints)
                sessionManager.updateTelemetry {
                    it.copy(
                        activeTrackId = track.id,
                        trackTitle = track.title,
                        mountainName = track.mountainName,
                        status = TrackStatus.RECORDING,
                        recordedPoints = acceptedPoints.toList(),
                        currentPoint = acceptedPoints.lastOrNull(),
                        totalDistanceMeters = stats.totalDistanceMeters,
                        elevationGainMeters = stats.elevationGainMeters,
                        maxAltitudeMeters = stats.maxAltitudeMeters,
                        movingDurationMs = stats.movingDurationMs,
                        restingDurationMs = stats.restingDurationMs,
                        elapsedDurationMs = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
                    )
                }
            }

            startLocationUpdates()
            startElapsedTimer()
        }
    }

    private fun pauseRecordingSession() {
        val track = activeTrack ?: return
        isPaused = true
        stopLocationUpdates()

        lifecycleScope.launch(Dispatchers.IO) {
            trackRepository.updateTrackStatus(track.id, TrackStatus.PAUSED)
            activeTrack = track.copy(status = TrackStatus.PAUSED)
            sessionManager.updateTelemetry { it.copy(status = TrackStatus.PAUSED) }
            updateNotification(paused = true)
        }
    }

    private fun resumeRecordingSession() {
        val track = activeTrack ?: return
        isPaused = false

        lifecycleScope.launch(Dispatchers.IO) {
            trackRepository.updateTrackStatus(track.id, TrackStatus.RECORDING)
            activeTrack = track.copy(status = TrackStatus.RECORDING)
            sessionManager.updateTelemetry { it.copy(status = TrackStatus.RECORDING) }
            startLocationUpdates()
            updateNotification(paused = false)
        }
    }

    private fun stopRecordingSession() {
        stopLocationUpdates()
        timerJob?.cancel()
        timerJob = null

        lifecycleScope.launch(Dispatchers.IO) {
            recordingMutex.withLock {
                val track = activeTrack ?: trackRepository.getActiveTrack()
                if (track != null) {
                    val now = System.currentTimeMillis()
                    val pointsSnapshot = if (acceptedPoints.isNotEmpty()) {
                        acceptedPoints.toList()
                    } else {
                        trackRepository.getTrackPoints(track.id)
                    }
                    val waypointsSnapshot = waypointRepository.getWaypointsForTrack(track.id)
                    val stats = GeoMath.computeStats(pointsSnapshot)

                    val completedTrack = track.copy(
                        endTime = now,
                        totalDistanceMeters = stats.totalDistanceMeters,
                        elevationGainMeters = stats.elevationGainMeters,
                        maxAltitude = stats.maxAltitudeMeters,
                        status = TrackStatus.COMPLETED
                    )
                    trackRepository.updateTrack(completedTrack)

                    runCatching {
                        val gpxFile = gpxShareHelper.saveTrackAsOfflineTrailGpx(
                            track = completedTrack,
                            points = pointsSnapshot,
                            waypoints = waypointsSnapshot
                        )
                        val live = sensorTelemetryManager.telemetry.value
                        val minLat = pointsSnapshot.minOfOrNull { it.latitude } ?: live.liveLatitude ?: 5.4480
                        val maxLat = pointsSnapshot.maxOfOrNull { it.latitude } ?: live.liveLatitude ?: 5.4480
                        val minLng = pointsSnapshot.minOfOrNull { it.longitude } ?: live.liveLongitude ?: 95.6580
                        val maxLng = pointsSnapshot.maxOfOrNull { it.longitude } ?: live.liveLongitude ?: 95.6580

                        offlineMapRepository.saveOfflineMap(
                            OfflineMapPack(
                                regionName = completedTrack.title,
                                filePath = gpxFile.absolutePath,
                                fileSizeMb = gpxFile.length() / (1024.0 * 1024.0),
                                minLat = minLat,
                                maxLat = maxLat,
                                minLng = minLng,
                                maxLng = maxLng,
                                downloadedAt = now
                            )
                        )
                    }
                }
                activeTrack = null
                acceptedPoints.clear()
                isPaused = false
                altitudeFilter.reset()
                sessionManager.resetTelemetry()
            }
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun enqueueLocation(location: Location) {
        lifecycleScope.launch(Dispatchers.IO) {
            recordingMutex.withLock {
                handleIncomingLocationLocked(location)
            }
        }
    }

    private suspend fun handleIncomingLocationLocked(location: Location) {
        val track = activeTrack ?: return
        val timestamp = if (location.time > 0L) location.time else System.currentTimeMillis()
        val horizontalAcc = if (location.hasAccuracy()) location.accuracy else 999f

        sessionManager.updateTelemetry {
            it.copy(latestAccuracyMeters = horizontalAcc)
        }

        val sensorState = sensorTelemetryManager.telemetry.value
        val resolvedMsl = mslAltitudeResolver.resolveMslAltitude(location)
        val smoothedGnssMsl = resolvedMsl?.let {
            altitudeFilter.update(
                rawMslMeters = it.mslAltitudeMeters,
                verticalAccuracyMeters = it.verticalAccuracyMeters,
                horizontalAccuracyMeters = horizontalAcc,
                timestampMs = timestamp
            )
        }

        val effectiveAltitude = when {
            sensorState.hasBarometerSensor &&
                sensorState.isBarometerAutoCalibrated &&
                sensorState.barometricAltitudeMeters != null ->
                sensorState.barometricAltitudeMeters
            smoothedGnssMsl != null -> smoothedGnssMsl
            else -> sensorState.effectiveAltitudeMeters ?: acceptedPoints.lastOrNull()?.altitude ?: 0.0
        }

        val candidate = TrackPoint(
            trackId = track.id,
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = effectiveAltitude,
            accuracy = horizontalAcc,
            speed = if (location.hasSpeed()) location.speed else 0f,
            timestamp = timestamp
        )

        val offTrailEval = if (candidate.accuracy < TrackPointFilter.DEFAULT_MAX_ACCURACY_METERS) {
            sessionManager.offTrailDetector.evaluatePosition(candidate.latitude, candidate.longitude)
        } else {
            null
        }

        if (offTrailEval != null) {
            sessionManager.updateTelemetry {
                it.copy(
                    offTrailDistanceMeters = offTrailEval.distanceToRouteMeters,
                    isOffTrailAlertActive = offTrailEval.shouldTriggerAlert
                )
            }
            if (offTrailEval.shouldTriggerAlert) {
                offTrailAlertNotifier.triggerAlertIfCooldownElapsed()
                postOffTrailAlertNotification(offTrailEval.distanceToRouteMeters)
            }
        }

        val decision = trackPointFilter.evaluate(candidate, acceptedPoints.lastOrNull())
        if (decision is FilterDecision.Rejected) {
            sessionManager.updateTelemetry {
                it.copy(filteredOutCount = it.filteredOutCount + 1)
            }
            return
        }

        val insertedId = trackRepository.insertTrackPoint(candidate)
        val persistedPoint = candidate.copy(id = insertedId)
        acceptedPoints.add(persistedPoint)

        val stats = GeoMath.computeStats(acceptedPoints)
        val updatedTrack = track.copy(
            totalDistanceMeters = stats.totalDistanceMeters,
            elevationGainMeters = stats.elevationGainMeters,
            maxAltitude = stats.maxAltitudeMeters
        )
        activeTrack = updatedTrack
        trackRepository.updateTrack(updatedTrack)

        sessionManager.updateTelemetry {
            it.copy(
                currentPoint = persistedPoint,
                recordedPoints = acceptedPoints.toList(),
                totalDistanceMeters = stats.totalDistanceMeters,
                elevationGainMeters = stats.elevationGainMeters,
                maxAltitudeMeters = stats.maxAltitudeMeters,
                movingDurationMs = stats.movingDurationMs,
                restingDurationMs = stats.restingDurationMs
            )
        }
        updateNotification(paused = false)
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    MIN_LOCATION_INTERVAL_MS,
                    0f,
                    directGpsListener,
                    Looper.getMainLooper()
                )
            }
        }

        runCatching {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_INTERVAL_MS)
                .setMinUpdateIntervalMillis(MIN_LOCATION_INTERVAL_MS)
                .setWaitForAccurateLocation(false)
                .build()
            fusedLocationClient.requestLocationUpdates(
                request,
                fusedLocationCallback,
                Looper.getMainLooper()
            )
        }
    }

    private fun stopLocationUpdates() {
        runCatching { locationManager.removeUpdates(directGpsListener) }
        runCatching { fusedLocationClient.removeLocationUpdates(fusedLocationCallback) }
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            while (isActive) {
                if (!isPaused && activeTrack != null) {
                    val elapsed = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
                    sessionManager.updateTelemetry { it.copy(elapsedDurationMs = elapsed) }
                }
                delay(1000L)
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_TRACKING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID_TRACKING, notification)
        }
    }

    private fun updateNotification(paused: Boolean) {
        val state = sessionManager.telemetry.value
        val distKm = state.totalDistanceMeters / 1000.0
        val altText = state.currentPoint?.altitude?.toInt()?.let { "$it mdpl" } ?: "-- mdpl"
        val summary = String.format(
            Locale.US,
            "%.2f km • +%d m • %s",
            distKm,
            state.elevationGainMeters.toInt(),
            altText
        )
        val notification = buildNotification(contentText = summary, paused = paused)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID_TRACKING, notification)
    }

    private fun buildNotification(contentText: String, paused: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleIntent = Intent(this, TrackRecorderService::class.java).apply {
            action = if (paused) ACTION_RESUME else ACTION_PAUSE
        }
        val togglePendingIntent = PendingIntent.getService(
            this, 1, toggleIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, TrackRecorderService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 2, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (paused) {
            getString(R.string.notification_tracking_paused)
        } else {
            getString(R.string.notification_tracking_title)
        }

        return NotificationCompat.Builder(this, TerraPathApp.CHANNEL_TRACKING_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, if (paused) "Lanjut" else "Jeda", togglePendingIntent)
            .addAction(0, "Selesai", stopPendingIntent)
            .build()
    }

    private fun postOffTrailAlertNotification(distanceMeters: Double) {
        val notification = NotificationCompat.Builder(this, TerraPathApp.CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("PERINGATAN: Keluar Jalur!")
            .setContentText(
                String.format(
                    Locale.US,
                    "Posisi melenceng %.0f m dari jalur referensi GPX. Segera periksa peta.",
                    distanceMeters
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID_OFF_TRAIL, notification)
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TerraPath::TrackRecorderWakeLock").apply {
            setReferenceCounted(false)
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    override fun onDestroy() {
        stopLocationUpdates()
        timerJob?.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.terrapath.app.action.START_RECORDING"
        const val ACTION_PAUSE = "com.terrapath.app.action.PAUSE_RECORDING"
        const val ACTION_RESUME = "com.terrapath.app.action.RESUME_RECORDING"
        const val ACTION_STOP = "com.terrapath.app.action.STOP_RECORDING"

        const val EXTRA_TRACK_TITLE = "extra_track_title"
        const val EXTRA_MOUNTAIN_NAME = "extra_mountain_name"

        private const val LOCATION_INTERVAL_MS = 4_000L
        private const val MIN_LOCATION_INTERVAL_MS = 3_000L
        private const val NOTIFICATION_ID_TRACKING = 1001
        private const val NOTIFICATION_ID_OFF_TRAIL = 1002

        fun start(context: Context, trackTitle: String, mountainName: String) {
            val intent = Intent(context, TrackRecorderService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TRACK_TITLE, trackTitle)
                putExtra(EXTRA_MOUNTAIN_NAME, mountainName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, TrackRecorderService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun resume(context: Context) {
            val intent = Intent(context, TrackRecorderService::class.java).apply {
                action = ACTION_RESUME
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TrackRecorderService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
