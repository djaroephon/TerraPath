package com.terrapath.app.ui.gear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terrapath.app.domain.model.GearCategory
import com.terrapath.app.domain.model.GearItem
import com.terrapath.app.ui.theme.AlertCrimson
import com.terrapath.app.ui.theme.AmoledBlack
import com.terrapath.app.ui.theme.ObsidianBorder
import com.terrapath.app.ui.theme.ObsidianCard
import com.terrapath.app.ui.theme.TextMuted
import com.terrapath.app.ui.theme.TextPrimary
import com.terrapath.app.ui.theme.TextSecondary
import com.terrapath.app.ui.theme.TopoEmerald
import com.terrapath.app.ui.theme.TrailAmber
import java.util.Locale

@Composable
fun GearChecklistScreen(
    viewModel: GearChecklistViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
                Text(
                    text = "Logistik & Daftar Alat",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Catat perlengkapan Personal, Kelompok, & Logistik beserta berat ransel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backpack,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "Daftar Logistik Masih Kosong",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tekan tombol + di kanan bawah untuk menambahkan daftar alat dan logistik pendakian Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.tripNames.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.tripNames) { trip ->
                                    FilterChip(
                                        selected = trip == state.selectedTrip,
                                        onClick = { viewModel.selectTrip(trip) },
                                        label = { Text(trip) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TopoEmerald.copy(alpha = 0.2f),
                                            selectedLabelColor = TopoEmerald
                                        )
                                    )
                                }
                            }
                        }
                    }

                    item {
                        WeightSummaryCard(state)
                    }

                    GearCategory.entries.forEach { category ->
                        val group = state.items.filter { it.category == category }
                        if (group.isNotEmpty()) {
                            item(key = "header_${category.name}") {
                                val groupKg = group.sumOf { it.weightGrams } / 1000.0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TopoEmerald
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2f kg", groupKg),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TrailAmber
                                    )
                                }
                            }

                            items(group, key = { it.id }) { item ->
                                GearItemRow(
                                    item = item,
                                    onToggle = { viewModel.toggleItemChecked(item) },
                                    onDelete = { viewModel.deleteGearItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = TopoEmerald,
            contentColor = AmoledBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Tambah Item Logistik")
        }
    }

    if (showAddDialog) {
        AddGearDialog(
            defaultTrip = state.selectedTrip.ifBlank { "Pendakian Baru" },
            onDismiss = { showAddDialog = false },
            onConfirm = { trip, name, category, weight ->
                showAddDialog = false
                viewModel.addGearItem(trip, name, category, weight)
            }
        )
    }
}

@Composable
private fun WeightSummaryCard(state: GearUiState) {
    val totalKg = state.totalWeightGrams / 1000.0
    val packedKg = state.checkedWeightGrams / 1000.0
    val progress = if (state.items.isNotEmpty()) {
        state.checkedCount.toFloat() / state.items.size.toFloat()
    } else {
        0f
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("TOTAL BEBAN", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(
                        text = String.format(Locale.US, "%.2f kg", totalKg),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("SUDAH DIKEMAS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.2f kg (%d/%d)",
                            packedKg,
                            state.checkedCount,
                            state.items.size
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TopoEmerald
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = TopoEmerald,
                trackColor = ObsidianBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }
    }
}

@Composable
private fun GearItemRow(
    item: GearItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = TopoEmerald,
                    checkmarkColor = AmoledBlack
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.itemName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isChecked) TextMuted else TextPrimary,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = "${item.weightGrams} g",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = AlertCrimson.copy(alpha = 0.8f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddGearDialog(
    defaultTrip: String,
    onDismiss: () -> Unit,
    onConfirm: (tripName: String, itemName: String, category: GearCategory, weightGrams: Int) -> Unit
) {
    var tripName by remember { mutableStateOf(defaultTrip) }
    var itemName by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("250") }
    var selectedCategory by remember { mutableStateOf(GearCategory.PERSONAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Tambah Alat / Logistik", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tripName,
                    onValueChange = { tripName = it },
                    label = { Text("Nama Trip / Ekspedisi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Nama Barang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Berat (gram)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GearCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TopoEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = TopoEmerald
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        tripName,
                        itemName,
                        selectedCategory,
                        weightText.toIntOrNull() ?: 0
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TopoEmerald,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
