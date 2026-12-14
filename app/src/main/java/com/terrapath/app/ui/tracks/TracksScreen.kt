package com.terrapath.app.ui.tracks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackStatus
import com.terrapath.app.ui.map.formatDuration
import com.terrapath.app.ui.theme.AlertCrimson
import com.terrapath.app.ui.theme.AmoledBlack
import com.terrapath.app.ui.theme.ObsidianBorder
import com.terrapath.app.ui.theme.ObsidianCard
import com.terrapath.app.ui.theme.TextMuted
import com.terrapath.app.ui.theme.TextPrimary
import com.terrapath.app.ui.theme.TextSecondary
import com.terrapath.app.ui.theme.TopoEmerald
import com.terrapath.app.ui.theme.TrailAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TracksScreen(
    onOpenMap: () -> Unit = {},
    viewModel: TracksViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val detail by viewModel.selectedDetail.collectAsStateWithLifecycle()
    val shareIntent by viewModel.shareIntent.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(shareIntent) {
        shareIntent?.let { intent ->
            context.startActivity(intent)
            viewModel.clearShareIntent()
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                Text(
                    text = "Riwayat Pendakian",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Analisis jalur, durasi bergerak vs istirahat, & ekspor GPX offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Terrain,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Belum ada riwayat jalur",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Mulai perekaman dari tab Peta untuk mencatat jalur GPS Anda secara offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        TrackCard(
                            track = track,
                            onClick = { viewModel.loadTrackDetail(track) },
                            onExportGpx = { viewModel.exportAndShareGpx(track) },
                            onUseReference = {
                                viewModel.loadAsReferenceRoute(track)
                                onOpenMap()
                            },
                            onDelete = { viewModel.deleteTrack(track.id) }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    detail?.let { breakdown ->
        TrackDetailDialog(
            detail = breakdown,
            onExportGpx = { viewModel.exportAndShareGpx(breakdown.track) },
            onDismiss = { viewModel.dismissDetail() }
        )
    }
}

@Composable
private fun TrackCard(
    track: Track,
    onClick: () -> Unit,
    onExportGpx: () -> Unit,
    onUseReference: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")) }
    val statusColor = when (track.status) {
        TrackStatus.RECORDING -> TopoEmerald
        TrackStatus.PAUSED -> TrailAmber
        TrackStatus.COMPLETED -> TextSecondary
    }

    val statusLabel = when (track.status) {
        TrackStatus.RECORDING -> "Merekam"
        TrackStatus.PAUSED -> "Dijeda"
        TrackStatus.COMPLETED -> "Selesai"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${track.mountainName} • ${dateFormat.format(Date(track.startTime))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatChip("Jarak", String.format(Locale.US, "%.2f km", track.totalDistanceMeters / 1000.0))
                StatChip("Tanjakan", "+${track.elevationGainMeters.toInt()} m")
                StatChip("Puncak", "${track.maxAltitude.toInt()} mdpl")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onExportGpx,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TopoEmerald,
                        contentColor = AmoledBlack
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ekspor GPX", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onUseReference,
                    border = BorderStroke(1.dp, TrailAmber.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.Route,
                        contentDescription = null,
                        tint = TrailAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Navigasi", color = TrailAmber)
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = AlertCrimson)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
    }
}

@Composable
private fun TrackDetailDialog(
    detail: TrackDetailBreakdown,
    onExportGpx: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text(detail.track.title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ElevationProfileChart(points = detail.points)
                Text("Kawasan: ${detail.track.mountainName}", color = TextSecondary)
                Text(
                    String.format(
                        Locale.US,
                        "Total Jarak: %.2f km (%d titik GPS)",
                        detail.stats.totalDistanceMeters / 1000.0,
                        detail.pointCount
                    ),
                    color = TextPrimary
                )
                Text(
                    "Total Tanjakan: +${detail.stats.elevationGainMeters.toInt()} m",
                    color = TopoEmerald
                )
                Text(
                    "Elevasi Min / Maks: ${detail.stats.minAltitudeMeters.toInt()} – ${detail.stats.maxAltitudeMeters.toInt()} mdpl",
                    color = TextPrimary
                )
                Text(
                    "Durasi Bergerak: ${formatDuration(detail.stats.movingDurationMs)}",
                    color = TextPrimary
                )
                Text(
                    "Durasi Istirahat: ${formatDuration(detail.stats.restingDurationMs)}",
                    color = TrailAmber
                )
                Text(
                    "Titik Penting (Waypoints): ${detail.waypoints.size}",
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onExportGpx,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Bagikan .GPX")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = TextSecondary)
            }
        }
    )
}
