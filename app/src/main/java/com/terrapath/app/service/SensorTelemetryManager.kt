package com.terrapath.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.terrapath.app.domain.gis.AltitudeFilter
import com.terrapath.app.domain.gis.GeoMath
import com.terrapath.app.domain.model.SensorTelemetry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Universal offline-capable sensor & GNSS telemetry manager for ALL Android devices (API 26–35):
 * - Magnetometer + Accelerometer -> Smooth live compass heading
 * - Barometer (if hardware present) -> Auto-calibrated barometric MDPL (only used once calibrated!)
 * - Direct hardware `LocationManager.GPS_PROVIDER` + `FusedLocationProviderClient`
 * - Hardware NMEA `$GNGGA/$GPGGA` + Jetpack `AltitudeConverterCompat` (EGM2008 offline geoid)
 *   + [AltitudeFilter] -> Accurate Mean Sea Level (MDPL) without Wi-Fi fake-zero or WGS84 bugs
 */
@Singleton
class SensorTelemetryManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mslAltitudeResolver: MslAltitudeResolver
) : SensorEventListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val barometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    private val altitudeFilter = AltitudeFilter()

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false
    private var isListeningSensors = false
    private var isListeningLocation = false

    private val _telemetry = MutableStateFlow(
        SensorTelemetry(
            hasCompassSensor = accelerometer != null && magnetometer != null,
            hasBarometerSensor = barometer != null
        )
    )
    val telemetry: StateFlow<SensorTelemetry> = _telemetry.asStateFlow()

    private val fusedLocationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            handleIncomingLocation(loc)
        }
    }

    private val directGpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleIncomingLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val nmeaListener = OnNmeaMessageListener { message, timestamp ->
        val msl = AltitudeFilter.parseNmeaGgaMslAltitude(message)
        if (msl != null) {
            mslAltitudeResolver.onNmeaMslReceived(
                msl,
                if (timestamp > 0L) timestamp else System.currentTimeMillis()
            )
        }
    }

    fun start() {
        if (!isListeningSensors) {
            accelerometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            barometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
            isListeningSensors = true
        }
        startLiveLocationUpdates()
    }

    @SuppressLint("MissingPermission")
    fun startLiveLocationUpdates() {
        if (!hasLocationPermission()) return

        runCatching {
            locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                handleIncomingLocation(it)
            }
        }
        runCatching {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleIncomingLocation(loc)
            }
        }

        if (isListeningLocation) return

        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2_500L,
                    0f,
                    directGpsListener,
                    Looper.getMainLooper()
                )
            }
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                locationManager.addNmeaListener(ContextCompat.getMainExecutor(context), nmeaListener)
            } else {
                @Suppress("DEPRECATION")
                locationManager.addNmeaListener(nmeaListener, Handler(Looper.getMainLooper()))
            }
        }

        runCatching {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
                .setMinUpdateIntervalMillis(2_000L)
                .build()
            fusedLocationClient.requestLocationUpdates(
                request,
                fusedLocationCallback,
                Looper.getMainLooper()
            )
        }

        isListeningLocation = true
    }

    fun stop() {
        if (isListeningSensors) {
            sensorManager.unregisterListener(this)
            isListeningSensors = false
        }
        if (isListeningLocation) {
            runCatching { fusedLocationClient.removeLocationUpdates(fusedLocationCallback) }
            runCatching { locationManager.removeUpdates(directGpsListener) }
            runCatching { locationManager.removeNmeaListener(nmeaListener) }
            isListeningLocation = false
        }
    }

    private fun handleIncomingLocation(location: Location) {
        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val speed = if (location.hasSpeed()) location.speed else 0f
        val gpsBearing = if (location.hasBearing() && speed > 0.6f) location.bearing else null

        scope.launch {
            val resolved = mslAltitudeResolver.resolveMslAltitude(location)
            val smoothedMsl = resolved?.let {
                altitudeFilter.update(
                    rawMslMeters = it.mslAltitudeMeters,
                    verticalAccuracyMeters = it.verticalAccuracyMeters,
                    horizontalAccuracyMeters = accuracy,
                    timestampMs = if (location.time > 0L) location.time else System.currentTimeMillis()
                )
            }

            _telemetry.update { current ->
                var updatedQnh = current.seaLevelPressureHpa
                var updatedBaroAlt = current.barometricAltitudeMeters
                var calibrated = current.isBarometerAutoCalibrated

                if (current.hasBarometerSensor &&
                    !calibrated &&
                    smoothedMsl != null &&
                    current.pressureHpa != null &&
                    (accuracy == null || accuracy < 20f)
                ) {
                    updatedQnh = GeoMath.calibrateSeaLevelPressureHpa(current.pressureHpa, smoothedMsl)
                    updatedBaroAlt = GeoMath.pressureToAltitudeMeters(current.pressureHpa, updatedQnh)
                    calibrated = true
                }

                current.copy(
                    liveLatitude = location.latitude,
                    liveLongitude = location.longitude,
                    liveGnssAltitudeMeters = smoothedMsl ?: current.liveGnssAltitudeMeters,
                    liveAccuracyMeters = accuracy ?: current.liveAccuracyMeters,
                    liveSpeedMps = speed,
                    liveGpsBearingDegrees = gpsBearing ?: current.liveGpsBearingDegrees,
                    seaLevelPressureHpa = updatedQnh,
                    barometricAltitudeMeters = updatedBaroAlt,
                    isBarometerAutoCalibrated = calibrated
                )
            }
        }
    }

    /**
     * Manual MDPL calibration (works on BOTH barometer phones and GPS-only phones).
     */
    fun calibrateManualAltitude(knownAltitudeMeters: Double) {
        mslAltitudeResolver.calibrateManualOffset(knownAltitudeMeters)
        altitudeFilter.reset()
        altitudeFilter.update(knownAltitudeMeters)

        val currentPressure = _telemetry.value.pressureHpa
        if (currentPressure != null) {
            val calibratedQnh = GeoMath.calibrateSeaLevelPressureHpa(currentPressure, knownAltitudeMeters)
            val recalibratedAlt = GeoMath.pressureToAltitudeMeters(currentPressure, calibratedQnh)
            _telemetry.update {
                it.copy(
                    seaLevelPressureHpa = calibratedQnh,
                    barometricAltitudeMeters = recalibratedAlt,
                    liveGnssAltitudeMeters = knownAltitudeMeters,
                    isBarometerAutoCalibrated = true,
                    hasManualCalibration = true
                )
            }
        } else {
            _telemetry.update {
                it.copy(
                    liveGnssAltitudeMeters = knownAltitudeMeters,
                    hasManualCalibration = true
                )
            }
        }
    }

    fun resetManualCalibration() {
        mslAltitudeResolver.resetManualOffset()
        altitudeFilter.reset()
        _telemetry.update {
            it.copy(
                hasManualCalibration = false,
                isBarometerAutoCalibrated = false
            )
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                lowPassFilter(event.values, gravity, hasGravity)
                hasGravity = true
                updateCompass()
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                lowPassFilter(event.values, geomagnetic, hasGeomagnetic)
                hasGeomagnetic = true
                updateCompass()
            }

            Sensor.TYPE_PRESSURE -> {
                val pressureHpa = event.values[0]
                val current = _telemetry.value
                val qnh = current.seaLevelPressureHpa
                val altitude = GeoMath.pressureToAltitudeMeters(pressureHpa, qnh)
                _telemetry.update {
                    it.copy(
                        pressureHpa = pressureHpa,
                        barometricAltitudeMeters = altitude
                    )
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun updateCompass() {
        if (!hasGravity || !hasGeomagnetic) return
        val success = SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
        if (!success) return
        SensorManager.getOrientation(rotationMatrix, orientationAngles)
        val azimuthRad = orientationAngles[0]
        val azimuthDeg = ((Math.toDegrees(azimuthRad.toDouble()).toFloat()) + 360f) % 360f
        _telemetry.update {
            it.copy(
                azimuthDegrees = azimuthDeg,
                cardinalDirection = GeoMath.azimuthToIndonesianCardinal(azimuthDeg)
            )
        }
    }

    private fun lowPassFilter(input: FloatArray, output: FloatArray, initialized: Boolean) {
        val alpha = 0.14f
        for (i in 0..2) {
            output[i] = if (!initialized) input[i] else output[i] + alpha * (input[i] - output[i])
        }
    }
}
