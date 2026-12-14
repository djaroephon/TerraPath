package com.terrapath.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.terrapath.app.data.map.BaseMapMode
import com.terrapath.app.data.map.MapStyleSpec
import com.terrapath.app.data.map.OfflineCacheProgress
import com.terrapath.app.domain.gis.NavigationGuidance
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.ui.theme.AlertCrimson
import com.terrapath.app.ui.theme.AmoledBlack
import com.terrapath.app.ui.theme.ObsidianBorder
import com.terrapath.app.ui.theme.ObsidianCard
import com.terrapath.app.ui.theme.ObsidianSurface
import com.terrapath.app.ui.theme.SkyWaterBlue
import com.terrapath.app.ui.theme.TextMuted
import com.terrapath.app.ui.theme.TextPrimary
import com.terrapath.app.ui.theme.TextSecondary
import com.terrapath.app.ui.theme.TopoEmerald
import com.terrapath.app.ui.theme.TrailAmber
import com.terrapath.app.util.BackgroundProtectionStatus
import com.terrapath.app.util.BatteryOptimizationHelper
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.io.File
import java.util.Locale

private const val IMAGE_HEADING_ARROW = "terrapath-heading-arrow-img"
private const val SOURCE_REF_ROUTE = "terrapath-ref-route-source"
private const val LAYER_REF_ROUTE = "terrapath-ref-route-layer"
private const val SOURCE_GUIDE_LINE = "terrapath-guide-line-source"
private const val LAYER_GUIDE_LINE = "terrapath-guide-line-layer"
private const val SOURCE_RECORDED_TRACK = "terrapath-recorded-track-source"
private const val LAYER_RECORDED_TRACK = "terrapath-recorded-track-layer"
private const val SOURCE_WAYPOINTS = "terrapath-waypoints-source"
private const val LAYER_WAYPOINTS = "terrapath-waypoints-layer"
private const val SOURCE_CURRENT_LOC = "terrapath-current-loc-source"
private const val LAYER_CURRENT_LOC = "terrapath-current-loc-layer"

private enum class CameraFollowMode(val label: String) {
    FREE("Bebas"),
    FOLLOW_NORTH("Ikuti Lokasi"),
    NAVIGATE_COMPASS("Mode Kompas")
}

@Composable
fun MapScreen(
    viewModel: MapViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val sensor by viewModel.sensorTelemetry.collectAsStateWithLifecycle()
    val referenceRoute by viewModel.referenceRoute.collectAsStateWithLifecycle()
    val guidance by viewModel.navigationGuidance.collectAsStateWithLifecycle()
    val activeOfflineMap by viewModel.activeOfflineMap.collectAsStateWithLifecycle()
    val baseMapMode by viewModel.baseMapMode.collectAsStateWithLifecycle()
    val waypoints by viewModel.visibleWaypoints.collectAsStateWithLifecycle()
    val offlineDownload by viewModel.offlineDownloadProgress.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val latestWaypoints by rememberUpdatedState(waypoints)

    val snackbarHostState = remember { SnackbarHostState() }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var cameraMode by remember { mutableStateOf(CameraFollowMode.FOLLOW_NORTH) }
    var protectionStatus by remember { mutableStateOf(BatteryOptimizationHelper.inspectStatus(context)) }

    var showStartDialog by remember { mutableStateOf(false) }
    var showStopConfirmDialog by remember { mutableStateOf(false) }
    var showWaypointDialog by remember { mutableStateOf(false) }
    var showLayerDialog by remember { mutableStateOf(false) }
    var showNavigatorMenu by remember { mutableStateOf(false) }
    var showMdplDialog by remember { mutableStateOf(false) }
    var showSaveAreaDialog by remember { mutableStateOf(false) }
    var showProtectionDialog by remember { mutableStateOf(false) }
    var selectedWaypoint by remember { mutableStateOf<Waypoint?>(null) }

    val gpxPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importReferenceGpx(uri)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    var usedOfflineFallback by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    viewModel.refreshLiveLocation()
                    protectionStatus = BatteryOptimizationHelper.inspectStatus(context)
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    val liveLatLng: Pair<Double, Double>? = if (sensor.liveLatitude != null && sensor.liveLongitude != null) {
        sensor.liveLatitude!! to sensor.liveLongitude!!
    } else {
        telemetry.currentPoint?.let { it.latitude to it.longitude }
    }
    val headingDeg: Float = sensor.effectiveHeadingDegrees

    LaunchedEffect(mapLibreMap, activeOfflineMap, baseMapMode) {
        val map = mapLibreMap ?: return@LaunchedEffect
        styleReady = false
        usedOfflineFallback = false
        val styleSpec = viewModel.buildStyle(activeOfflineMap, baseMapMode)
        val styleBuilder = when (styleSpec) {
            is MapStyleSpec.StyleUrl -> Style.Builder().fromUri(styleSpec.url)
            is MapStyleSpec.StyleJson -> Style.Builder().fromJson(styleSpec.json)
        }
        map.setStyle(styleBuilder) { style ->
            ensureOverlaySourcesAndLayers(style)
            styleReady = true
            updateMapOverlays(
                style = style,
                recordedPoints = telemetry.recordedPoints,
                referencePoints = referenceRoute?.points.orEmpty(),
                waypoints = waypoints,
                currentLatLng = liveLatLng,
                headingDegrees = headingDeg,
                guidance = guidance
            )
        }
        activeOfflineMap?.let { pack ->
            cameraMode = CameraFollowMode.FREE
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(pack.centerLat, pack.centerLng))
                        .zoom(14.0)
                        .bearing(0.0)
                        .tilt(0.0)
                        .build()
                )
            )
        }
    }

    LaunchedEffect(mapLibreMap, liveLatLng, headingDeg, cameraMode) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val loc = liveLatLng ?: return@LaunchedEffect
        when (cameraMode) {
            CameraFollowMode.FREE -> Unit
            CameraFollowMode.FOLLOW_NORTH -> {
                val currentZoom = map.cameraPosition.zoom.coerceAtLeast(15.5)
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(loc.first, loc.second))
                            .zoom(currentZoom)
                            .bearing(0.0)
                            .tilt(0.0)
                            .build()
                    ),
                    450
                )
            }
            CameraFollowMode.NAVIGATE_COMPASS -> {
                val currentZoom = map.cameraPosition.zoom.coerceAtLeast(16.5)
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(loc.first, loc.second))
                            .zoom(currentZoom)
                            .bearing(headingDeg.toDouble())
                            .tilt(30.0)
                            .build()
                    ),
                    350
                )
            }
        }
    }

    LaunchedEffect(
        styleReady,
        telemetry.recordedPoints,
        liveLatLng,
        headingDeg,
        referenceRoute,
        waypoints,
        guidance
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!styleReady || !style.isFullyLoaded) return@LaunchedEffect
        updateMapOverlays(
            style = style,
            recordedPoints = telemetry.recordedPoints,
            referencePoints = referenceRoute?.points.orEmpty(),
            waypoints = waypoints,
            currentLatLng = liveLatLng,
            headingDegrees = headingDeg,
            guidance = guidance
        )
    }

    val liveMdpl: Double? = sensor.effectiveAltitudeMeters ?: telemetry.currentPoint?.altitude
    val liveAccuracy: Float? = sensor.liveAccuracyMeters ?: telemetry.latestAccuracyMeters

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapLibreMap = map
                        map.uiSettings.isCompassEnabled = false
                        map.uiSettings.isAttributionEnabled = false
                        map.uiSettings.isLogoEnabled = false
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(5.4480, 95.6580))
                            .zoom(11.0)
                            .build()

                        map.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                            override fun onMoveBegin(detector: MoveGestureDetector) {
                                if (cameraMode != CameraFollowMode.FREE) {
                                    cameraMode = CameraFollowMode.FREE
                                }
                            }
                            override fun onMove(detector: MoveGestureDetector) = Unit
                            override fun onMoveEnd(detector: MoveGestureDetector) = Unit
                        })

                        mapView.addOnDidFailLoadingMapListener {
                            if (!styleReady && !usedOfflineFallback) {
                                usedOfflineFallback = true
                                map.setStyle(Style.Builder().fromJson(viewModel.buildOfflineFallbackStyleJson())) { style ->
                                    ensureOverlaySourcesAndLayers(style)
                                    styleReady = true
                                    updateMapOverlays(
                                        style = style,
                                        recordedPoints = telemetry.recordedPoints,
                                        referencePoints = referenceRoute?.points.orEmpty(),
                                        waypoints = latestWaypoints,
                                        currentLatLng = liveLatLng,
                                        headingDegrees = headingDeg,
                                        guidance = guidance
                                    )
                                }
                            }
                        }

                        map.addOnMapClickListener { clickedLatLng ->
                            val screenPoint = map.projection.toScreenLocation(clickedLatLng)
                            val hitFeatures = map.queryRenderedFeatures(screenPoint, LAYER_WAYPOINTS)
                            val hitKey = hitFeatures.firstOrNull()?.getStringProperty("wpt_key")
                            if (hitKey != null) {
                                val matched = latestWaypoints.firstOrNull { waypointKey(it) == hitKey }
                                if (matched != null) {
                                    selectedWaypoint = matched
                                    return@addOnMapClickListener true
                                }
                            }
                            false
                        }
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Explore,
                            contentDescription = "Kompas",
                            tint = TopoEmerald,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = -headingDeg }
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = String.format(Locale.US, "%03.0f° %s", headingDeg, sensor.cardinalDirection),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }

                Surface(
                    color = ObsidianSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, TrailAmber.copy(alpha = 0.7f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showMdplDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terrain,
                            contentDescription = "Ketinggian MDPL",
                            tint = TrailAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (liveMdpl != null) {
                                "${liveMdpl.toInt()} mdpl"
                            } else {
                                "Mencari GPS…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TrailAmber,
                            maxLines = 1
                        )
                    }
                }

                val gpsColor = when {
                    liveAccuracy == null -> TextMuted
                    liveAccuracy < 15f -> TopoEmerald
                    liveAccuracy < 28f -> TrailAmber
                    else -> AlertCrimson
                }
                val gpsLabel = when {
                    liveAccuracy == null -> "Cari"
                    liveAccuracy < 15f -> "Baik"
                    liveAccuracy < 28f -> "Sedang"
                    else -> "Lemah"
                }
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, gpsColor.copy(alpha = 0.55f)),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(gpsColor)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "GPS $gpsLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            offlineDownload?.let { dl ->
                OfflineDownloadProgressBanner(
                    progress = dl,
                    onCancel = { viewModel.cancelMapDownload() }
                )
            }

            guidance?.let { nav ->
                NavigatorBannerCard(
                    guidance = nav,
                    isOffTrailAlarm = telemetry.isOffTrailAlertActive,
                    onClose = { viewModel.stopNavigation() }
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 205.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            FloatingMapCircleButton(
                icon = Icons.Default.Shield,
                contentDescription = "Perlindungan GPS & Baterai",
                tint = if (protectionStatus.isFullyProtected) TopoEmerald else TrailAmber,
                containerColor = ObsidianCard,
                onClick = {
                    protectionStatus = BatteryOptimizationHelper.inspectStatus(context)
                    showProtectionDialog = true
                }
            )

            FloatingMapCircleButton(
                icon = Icons.Default.CloudDownload,
                contentDescription = "Simpan Area Peta Offline",
                tint = SkyWaterBlue,
                containerColor = ObsidianCard,
                onClick = { showSaveAreaDialog = true }
            )

            FloatingMapCircleButton(
                icon = Icons.Default.Layers,
                contentDescription = "Ganti Tampilan Peta",
                tint = TextPrimary,
                containerColor = ObsidianCard,
                onClick = { showLayerDialog = true }
            )

            FloatingMapCircleButton(
                icon = Icons.Default.Route,
                contentDescription = "Navigator & Rute",
                tint = if (guidance != null) AmoledBlack else TrailAmber,
                containerColor = if (guidance != null) TrailAmber else ObsidianCard,
                onClick = { showNavigatorMenu = true }
            )

            val modeIcon = when (cameraMode) {
                CameraFollowMode.NAVIGATE_COMPASS -> Icons.Default.Navigation
                CameraFollowMode.FOLLOW_NORTH -> Icons.Default.GpsFixed
                CameraFollowMode.FREE -> Icons.Default.MyLocation
            }
            val modeContainer = when (cameraMode) {
                CameraFollowMode.NAVIGATE_COMPASS -> SkyWaterBlue
                CameraFollowMode.FOLLOW_NORTH -> TopoEmerald
                CameraFollowMode.FREE -> ObsidianCard
            }
            val modeTint = if (cameraMode == CameraFollowMode.FREE) TopoEmerald else AmoledBlack

            FloatingMapCircleButton(
                icon = modeIcon,
                contentDescription = cameraMode.label,
                tint = modeTint,
                containerColor = modeContainer,
                onClick = {
                    viewModel.refreshLiveLocation()
                    cameraMode = when (cameraMode) {
                        CameraFollowMode.FREE -> CameraFollowMode.FOLLOW_NORTH
                        CameraFollowMode.FOLLOW_NORTH -> CameraFollowMode.NAVIGATE_COMPASS
                        CameraFollowMode.NAVIGATE_COMPASS -> CameraFollowMode.FOLLOW_NORTH
                    }
                }
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianSurface.copy(alpha = 0.96f)),
            border = BorderStroke(1.dp, ObsidianBorder),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    FriendlyMetricItem(
                        label = "Jarak",
                        value = formatDistanceFriendly(telemetry.totalDistanceMeters)
                    )
                    FriendlyMetricItem(
                        label = "Tanjakan",
                        value = "+${telemetry.elevationGainMeters.toInt()} m",
                        valueColor = TopoEmerald
                    )
                    FriendlyMetricItem(
                        label = "Durasi",
                        value = formatDuration(telemetry.elapsedDurationMs)
                    )
                }

                if (!telemetry.hasActiveSession) {
                    Button(
                        onClick = { showStartDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TopoEmerald,
                            contentColor = AmoledBlack
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Mulai Rekam Perjalanan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AmoledBlack
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (telemetry.isPaused) viewModel.resumeRecording() else viewModel.pauseRecording()
                            },
                            border = BorderStroke(1.dp, TrailAmber.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = if (telemetry.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                tint = TrailAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (telemetry.isPaused) "Lanjut" else "Jeda",
                                color = TrailAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = { showWaypointDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TopoEmerald,
                                contentColor = AmoledBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tandai Titik", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        Button(
                            onClick = { showStopConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertCrimson.copy(alpha = 0.18f),
                                contentColor = AlertCrimson
                            ),
                            border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Selesai", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 165.dp)
        )
    }

    selectedWaypoint?.let { wpt ->
        WaypointDetailDialog(
            waypoint = wpt,
            onNavigate = {
                selectedWaypoint = null
                viewModel.navigateToWaypoint(wpt)
                cameraMode = CameraFollowMode.NAVIGATE_COMPASS
            },
            onDismiss = { selectedWaypoint = null }
        )
    }

    if (showSaveAreaDialog) {
        SaveOfflineAreaDialog(
            currentMapModeLabel = baseMapMode.label,
            onConfirm = { regionName ->
                showSaveAreaDialog = false
                val bounds = mapLibreMap?.projection?.visibleRegion?.latLngBounds
                if (bounds != null) {
                    viewModel.downloadVisibleMapArea(regionName, bounds)
                }
            },
            onDismiss = { showSaveAreaDialog = false }
        )
    }

    if (showProtectionDialog) {
        BackgroundProtectionDialog(
            status = protectionStatus,
            onOpenLocationSettings = {
                context.startActivity(BatteryOptimizationHelper.buildAppPermissionsSettingsIntent(context))
            },
            onOpenBatterySettings = {
                context.startActivity(BatteryOptimizationHelper.buildBatteryOptimizationIntent(context))
            },
            onDismiss = { showProtectionDialog = false }
        )
    }

    if (showLayerDialog) {
        AlertDialog(
            onDismissRequest = { showLayerDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Pilih Tampilan Peta", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BaseMapMode.entries.forEach { mode ->
                        val selected = baseMapMode == mode
                        Surface(
                            color = if (selected) TopoEmerald.copy(alpha = 0.18f) else ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (selected) TopoEmerald else ObsidianBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setBaseMapMode(mode)
                                    showLayerDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) TopoEmerald else TextPrimary
                                )
                                Text(
                                    text = when (mode) {
                                        BaseMapMode.VECTOR -> "Cepat & jelas untuk jalan, sungai, dan label tempat."
                                        BaseMapMode.TOPO -> "Menampilkan garis kontur elevasi & puncak gunung."
                                        BaseMapMode.DARK -> "Hemat baterai layar saat pendakian malam hari."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLayerDialog = false }) {
                    Text("Tutup", color = TextSecondary)
                }
            }
        )
    }

    if (showNavigatorMenu) {
        AlertDialog(
            onDismissRequest = { showNavigatorMenu = false },
            containerColor = ObsidianCard,
            title = { Text("Navigator Jalur", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Aktifkan penunjuk arah panah real-time & estimasi waktu tiba (ETA).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Button(
                        onClick = {
                            showNavigatorMenu = false
                            gpxPickerLauncher.launch(arrayOf("*/*"))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TopoEmerald,
                            contentColor = AmoledBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Muat Rute Referensi (.GPX)", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            showNavigatorMenu = false
                            viewModel.startBacktrackNavigation()
                            cameraMode = CameraFollowMode.NAVIGATE_COMPASS
                        },
                        border = BorderStroke(1.dp, TrailAmber),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, tint = TrailAmber)
                        Spacer(Modifier.width(8.dp))
                        Text("Pandu Pulang ke Titik Awal", color = TrailAmber, fontWeight = FontWeight.SemiBold)
                    }

                    if (waypoints.isNotEmpty()) {
                        Text(
                            text = "Arahkan ke Titik Penting (${waypoints.size}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        waypoints.take(5).forEach { wpt ->
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showNavigatorMenu = false
                                        viewModel.navigateToWaypoint(wpt)
                                        cameraMode = CameraFollowMode.NAVIGATE_COMPASS
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Navigation,
                                        contentDescription = null,
                                        tint = SkyWaterBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${wpt.title} (${wpt.category.label})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (guidance != null) {
                        TextButton(
                            onClick = {
                                showNavigatorMenu = false
                                viewModel.stopNavigation()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Hentikan Navigasi Aktif", color = AlertCrimson)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNavigatorMenu = false }) {
                    Text("Tutup", color = TextSecondary)
                }
            }
        )
    }

    if (showMdplDialog) {
        MdplCalibrationDialog(
            currentMdpl = liveMdpl,
            sourceLabel = sensor.altitudeSourceLabel,
            hasBarometer = sensor.hasBarometerSensor,
            onCalibrate = { known ->
                showMdplDialog = false
                viewModel.calibrateManualMdpl(known)
            },
            onResetAuto = {
                showMdplDialog = false
                viewModel.resetMdplCalibration()
            },
            onDismiss = { showMdplDialog = false }
        )
    }

    if (showStartDialog) {
        StartHikeDialog(
            defaultMountain = activeOfflineMap?.regionName ?: "",
            onDismiss = { showStartDialog = false },
            onStart = { title, mountain ->
                showStartDialog = false
                viewModel.startRecording(title, mountain)
                cameraMode = CameraFollowMode.FOLLOW_NORTH
            }
        )
    }

    if (showStopConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Selesaikan & Simpan Jalur?", color = TextPrimary) },
            text = {
                Text(
                    "Rekaman jalur akan disimpan ke Riwayat dan otomatis masuk ke tab Offline supaya bisa dibuka kembali atau dibagikan ke file .gpx.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirmDialog = false
                        viewModel.stopRecording()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TopoEmerald,
                        contentColor = AmoledBlack
                    )
                ) {
                    Text("Simpan Jalur", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }

    if (showWaypointDialog) {
        AddWaypointDialog(
            latitude = liveLatLng?.first,
            longitude = liveLatLng?.second,
            altitudeMeters = liveMdpl,
            createPhotoFile = { viewModel.photoCompressionHelper.createTempCaptureFile() },
            onDismiss = { showWaypointDialog = false },
            onConfirm = { title, category, notes, photoPath ->
                showWaypointDialog = false
                viewModel.saveWaypoint(title, category, notes, photoPath)
            }
        )
    }
}

@Composable
private fun OfflineDownloadProgressBanner(
    progress: OfflineCacheProgress,
    onCancel: () -> Unit
) {
    val pct = (progress.progressFraction * 100f).toInt()
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface.copy(alpha = 0.96f)),
        border = BorderStroke(1.dp, SkyWaterBlue.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mengunduh '${progress.regionName}' ($pct% • ${String.format(Locale.US, "%.1f", progress.downloadedMb)} MB)",
                    style = MaterialTheme.typography.labelMedium,
                    color = SkyWaterBlue,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCancel, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Batal Unduh", tint = AlertCrimson)
                }
            }
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                color = SkyWaterBlue,
                trackColor = ObsidianBorder,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SaveOfflineAreaDialog(
    currentMapModeLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var regionName by remember { mutableStateOf("Area Peta Gunung") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Simpan Area Peta Offline", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Area peta yang sedang terlihat di layar (mode $currentMapModeLabel) akan diunduh ke penyimpanan HP agar tetap tampil saat Mode Pesawat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Tips: Perbesar zoom ke area gunung tujuan agar ukuran unduhan hemat & cepat.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TrailAmber
                )
                OutlinedTextField(
                    value = regionName,
                    onValueChange = { regionName = it },
                    label = { Text("Nama Area Peta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(regionName.trim().ifBlank { "Area Peta Offline" }) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Unduh Sekarang", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun WaypointDetailDialog(
    waypoint: Waypoint,
    onNavigate: () -> Unit,
    onDismiss: () -> Unit
) {
    val photoFile = waypoint.photoPath?.let { File(it) }?.takeIf { it.exists() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(waypoint.title, color = TextPrimary, modifier = Modifier.weight(1f))
                Surface(
                    color = TopoEmerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = waypoint.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TopoEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (photoFile != null) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = waypoint.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Text(
                    text = String.format(
                        Locale.US,
                        "Ketinggian: %d mdpl • %.5f, %.5f",
                        waypoint.altitude.toInt(),
                        waypoint.latitude,
                        waypoint.longitude
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TrailAmber
                )

                if (waypoint.notes.isNotBlank()) {
                    Text(
                        text = waypoint.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                } else {
                    Text(
                        text = "Tidak ada catatan tambahan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onNavigate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Arahkan ke Sini", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun BackgroundProtectionDialog(
    status: BackgroundProtectionStatus,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Perlindungan GPS & Baterai", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Agar perekaman jalur tetap jalan lancar saat layar HP mati di dalam saku (khususnya Vivo, Xiaomi, OPPO, Samsung):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                ProtectionCheckRow(
                    title = "Lokasi Sepanjang Waktu",
                    subtitle = if (status.hasBackgroundLocation) "Sudah aktif" else "Buka Izin → Lokasi → Izinkan sepanjang waktu",
                    isOk = status.hasBackgroundLocation,
                    onClick = onOpenLocationSettings
                )

                ProtectionCheckRow(
                    title = "Bebas Penghemat Baterai",
                    subtitle = if (status.isBatteryUnrestricted) "Sudah bebas batasan" else "Ketuk untuk izinkan berjalan di latar belakang",
                    isOk = status.isBatteryUnrestricted,
                    onClick = onOpenBatterySettings
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Mengerti", color = TopoEmerald, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ProtectionCheckRow(
    title: String,
    subtitle: String,
    isOk: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isOk) TopoEmerald.copy(alpha = 0.6f) else TrailAmber.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.BatteryChargingFull,
                contentDescription = null,
                tint = if (isOk) TopoEmerald else TrailAmber,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun NavigatorBannerCard(
    guidance: NavigationGuidance,
    isOffTrailAlarm: Boolean,
    onClose: () -> Unit
) {
    val isWarning = isOffTrailAlarm || !guidance.isOnTrail
    val bgColor = if (isWarning) AlertCrimson else ObsidianSurface.copy(alpha = 0.96f)
    val contentColor = if (isWarning) AmoledBlack else TextPrimary
    val subColor = if (isWarning) AmoledBlack.copy(alpha = 0.8f) else TextSecondary
    val arrowBg = if (isWarning) AmoledBlack.copy(alpha = 0.16f) else TopoEmerald.copy(alpha = 0.18f)
    val arrowTint = if (isWarning) AmoledBlack else TopoEmerald
    val etaLabel = formatEtaFriendly(guidance.estimatedTimeRemainingMs)

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, if (isWarning) AlertCrimson else TopoEmerald.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(arrowBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isWarning) Icons.Default.Warning else Icons.Default.Navigation,
                    contentDescription = "Arah Navigasi",
                    tint = arrowTint,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            rotationZ = if (isWarning) 0f else guidance.relativeTurnDegrees
                        }
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isWarning) {
                        "Keluar jalur ${guidance.offTrailDistanceMeters.toInt()} m — ${guidance.turnDirection.label}"
                    } else {
                        guidance.turnDirection.label
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1
                )
                val metaText = buildString {
                    append(guidance.targetName)
                    append(" • Sisa ")
                    append(formatDistanceFriendly(guidance.remainingRouteMeters))
                    if (etaLabel.isNotBlank()) {
                        append(" • ETA ")
                        append(etaLabel)
                    }
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor,
                    maxLines = 1
                )
            }

            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Tutup Navigator", tint = contentColor)
            }
        }
    }
}

@Composable
private fun FloatingMapCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        border = BorderStroke(1.dp, ObsidianBorder),
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(46.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun MdplCalibrationDialog(
    currentMdpl: Double?,
    sourceLabel: String,
    hasBarometer: Boolean,
    onCalibrate: (Double) -> Unit,
    onResetAuto: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputMdpl by remember { mutableStateOf(currentMdpl?.toInt()?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Info & Kalibrasi MDPL", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ketinggian saat ini: ${currentMdpl?.toInt() ?: "--"} mdpl ($sourceLabel)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TrailAmber
                )
                Text(
                    text = if (hasBarometer) {
                        "HP Anda memiliki sensor Barometer & GPS MSL. Untuk akurasi maksimal, uji di ruang terbuka atau masukkan ketinggian pos yang diketahui."
                    } else {
                        "Ketinggian dihitung otomatis dari satelit GPS (MSL EGM2008). Uji di ruang terbuka agar sinyal satelit akurat, atau atur angka referensi di bawah."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = inputMdpl,
                    onValueChange = { inputMdpl = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Set Ketinggian Diketahui (mdpl)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = inputMdpl.toDoubleOrNull()
                    if (value != null) onCalibrate(value) else onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResetAuto) {
                    Text("Reset Otomatis", color = TrailAmber)
                }
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun StartHikeDialog(
    defaultMountain: String,
    onDismiss: () -> Unit,
    onStart: (title: String, mountain: String) -> Unit
) {
    var title by remember {
        mutableStateOf(if (defaultMountain.isNotBlank()) "Jalur $defaultMountain" else "Perjalanan Baru")
    }
    var mountain by remember { mutableStateOf(defaultMountain) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Mulai Rekam Perjalanan", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Jalur / Perjalanan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mountain,
                    onValueChange = { mountain = it },
                    label = { Text("Nama Gunung / Lokasi (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onStart(
                        title.trim().ifBlank { "Perjalanan Baru" },
                        mountain.trim().ifBlank { "Lokasi Lapangan" }
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Mulai", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun FriendlyMetricItem(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

private fun waypointKey(wpt: Waypoint): String =
    "${wpt.id}_${wpt.title}_${String.format(Locale.US, "%.5f_%.5f", wpt.latitude, wpt.longitude)}"

private fun ensureOverlaySourcesAndLayers(style: Style) {
    if (style.getImage(IMAGE_HEADING_ARROW) == null) {
        style.addImage(IMAGE_HEADING_ARROW, createHeadingArrowBitmap())
    }

    if (style.getSource(SOURCE_REF_ROUTE) == null) {
        style.addSource(GeoJsonSource(SOURCE_REF_ROUTE))
        style.addLayer(
            LineLayer(LAYER_REF_ROUTE, SOURCE_REF_ROUTE).withProperties(
                PropertyFactory.lineColor("#FFB84D"),
                PropertyFactory.lineWidth(4.0f),
                PropertyFactory.lineDasharray(arrayOf(2.5f, 1.5f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    if (style.getSource(SOURCE_GUIDE_LINE) == null) {
        style.addSource(GeoJsonSource(SOURCE_GUIDE_LINE))
        style.addLayer(
            LineLayer(LAYER_GUIDE_LINE, SOURCE_GUIDE_LINE).withProperties(
                PropertyFactory.lineColor("#4FC3F7"),
                PropertyFactory.lineWidth(3.0f),
                PropertyFactory.lineDasharray(arrayOf(1.5f, 1.5f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }

    if (style.getSource(SOURCE_RECORDED_TRACK) == null) {
        style.addSource(GeoJsonSource(SOURCE_RECORDED_TRACK))
        style.addLayer(
            LineLayer(LAYER_RECORDED_TRACK, SOURCE_RECORDED_TRACK).withProperties(
                PropertyFactory.lineColor("#2EE58B"),
                PropertyFactory.lineWidth(5.0f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    if (style.getSource(SOURCE_WAYPOINTS) == null) {
        style.addSource(GeoJsonSource(SOURCE_WAYPOINTS))
        style.addLayer(
            CircleLayer(LAYER_WAYPOINTS, SOURCE_WAYPOINTS).withProperties(
                PropertyFactory.circleRadius(9.0f),
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f)
            )
        )
    }

    if (style.getSource(SOURCE_CURRENT_LOC) == null) {
        style.addSource(GeoJsonSource(SOURCE_CURRENT_LOC))
        style.addLayer(
            SymbolLayer(LAYER_CURRENT_LOC, SOURCE_CURRENT_LOC).withProperties(
                PropertyFactory.iconImage(IMAGE_HEADING_ARROW),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(1.0f)
            )
        )
    }
}

private fun updateMapOverlays(
    style: Style,
    recordedPoints: List<TrackPoint>,
    referencePoints: List<TrackPoint>,
    waypoints: List<Waypoint>,
    currentLatLng: Pair<Double, Double>?,
    headingDegrees: Float,
    guidance: NavigationGuidance?
) {
    val refFeatures = if (referencePoints.size >= 2) {
        val line = LineString.fromLngLats(
            referencePoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        )
        FeatureCollection.fromFeature(Feature.fromGeometry(line))
    } else {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    }
    style.getSourceAs<GeoJsonSource>(SOURCE_REF_ROUTE)?.setGeoJson(refFeatures)

    val guideFeatures = if (currentLatLng != null && guidance != null) {
        val line = LineString.fromLngLats(
            listOf(
                Point.fromLngLat(currentLatLng.second, currentLatLng.first),
                Point.fromLngLat(guidance.targetLng, guidance.targetLat)
            )
        )
        FeatureCollection.fromFeature(Feature.fromGeometry(line))
    } else {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    }
    style.getSourceAs<GeoJsonSource>(SOURCE_GUIDE_LINE)?.setGeoJson(guideFeatures)

    val trackFeatures = if (recordedPoints.size >= 2) {
        val line = LineString.fromLngLats(
            recordedPoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        )
        FeatureCollection.fromFeature(Feature.fromGeometry(line))
    } else {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    }
    style.getSourceAs<GeoJsonSource>(SOURCE_RECORDED_TRACK)?.setGeoJson(trackFeatures)

    val waypointFeatures = waypoints.map { wpt ->
        Feature.fromGeometry(Point.fromLngLat(wpt.longitude, wpt.latitude)).apply {
            addStringProperty("wpt_key", waypointKey(wpt))
            addStringProperty("title", wpt.title)
            addStringProperty("color", wpt.category.markerColorHex)
        }
    }
    style.getSourceAs<GeoJsonSource>(SOURCE_WAYPOINTS)
        ?.setGeoJson(FeatureCollection.fromFeatures(waypointFeatures))

    val locFeatures = currentLatLng?.let { (lat, lng) ->
        FeatureCollection.fromFeature(
            Feature.fromGeometry(Point.fromLngLat(lng, lat)).apply {
                addNumberProperty("bearing", headingDegrees)
            }
        )
    } ?: FeatureCollection.fromFeatures(emptyList<Feature>())
    style.getSourceAs<GeoJsonSource>(SOURCE_CURRENT_LOC)?.setGeoJson(locFeatures)
}

private fun createHeadingArrowBitmap(): Bitmap {
    val size = 120
    val cx = size / 2f
    val cy = size / 2f
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val conePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            cx, cy, cx,
            Color.argb(145, 79, 195, 247),
            Color.argb(0, 79, 195, 247),
            Shader.TileMode.CLAMP
        )
    }
    val conePath = Path().apply {
        moveTo(cx, cy)
        lineTo(cx - 34f, 8f)
        lineTo(cx + 34f, 8f)
        close()
    }
    canvas.drawPath(conePath, conePaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 18f, borderPaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(41, 182, 246)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 13f, dotPaint)

    val arrowPath = Path().apply {
        moveTo(cx, cy - 29f)
        lineTo(cx - 9f, cy - 15f)
        lineTo(cx + 9f, cy - 15f)
        close()
    }
    canvas.drawPath(arrowPath, borderPaint)

    return bitmap
}

fun formatDistanceFriendly(meters: Double): String =
    if (meters < 1000.0) {
        "${meters.toInt()} m"
    } else {
        String.format(Locale.US, "%.2f km", meters / 1000.0)
    }

fun formatEtaFriendly(durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val totalMinutes = (durationMs / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}j ${minutes}m"
        hours > 0 -> "${hours}j"
        else -> "${minutes} mnt"
    }
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
