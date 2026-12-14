package com.terrapath.app.ui.map

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.terrapath.app.domain.model.WaypointCategory
import com.terrapath.app.ui.theme.AmoledBlack
import com.terrapath.app.ui.theme.ObsidianCard
import com.terrapath.app.ui.theme.ObsidianBorder
import com.terrapath.app.ui.theme.TextPrimary
import com.terrapath.app.ui.theme.TextSecondary
import com.terrapath.app.ui.theme.TopoEmerald
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddWaypointDialog(
    latitude: Double?,
    longitude: Double?,
    altitudeMeters: Double?,
    createPhotoFile: () -> File,
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: WaypointCategory, notes: String, photoPath: String?) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(WaypointCategory.POS) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var showCamera by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
    }

    if (showCamera) {
        val targetFile = remember { createPhotoFile() }
        CameraCaptureDialog(
            outputFile = targetFile,
            onPhotoCaptured = { path ->
                capturedPhotoPath = path
                showCamera = false
            },
            onDismiss = { showCamera = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text(
                text = "Tandai Titik Penting (Waypoint)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val coordText = if (latitude != null && longitude != null) {
                    String.format(
                        Locale.US,
                        "%.5f, %.5f • %d mdpl",
                        latitude,
                        longitude,
                        altitudeMeters?.toInt() ?: 0
                    )
                } else {
                    "Menggunakan koordinat terakhir / pusat peta"
                }
                Text(
                    text = coordText,
                    style = MaterialTheme.typography.labelMedium,
                    color = TopoEmerald
                )

                Text(
                    text = "Kategori Titik",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaypointCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TopoEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = TopoEmerald
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Titik (mis. Pos 2 / Mata Air)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan lapangan (opsional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            showCamera = true
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (capturedPhotoPath != null) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = TopoEmerald
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (capturedPhotoPath != null) {
                                "Foto Terlampir (Terkompresi) — Ambil Ulang"
                            } else {
                                "Ambil Foto Lapangan via CameraX"
                            },
                            color = TextPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title.trim(), selectedCategory, notes.trim(), capturedPhotoPath) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Simpan Titik")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
