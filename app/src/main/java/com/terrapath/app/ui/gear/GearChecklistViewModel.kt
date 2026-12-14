package com.terrapath.app.ui.gear

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terrapath.app.domain.model.GearCategory
import com.terrapath.app.domain.model.GearItem
import com.terrapath.app.domain.repository.GearChecklistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GearUiState(
    val tripNames: List<String> = emptyList(),
    val selectedTrip: String = "",
    val items: List<GearItem> = emptyList(),
    val totalWeightGrams: Int = 0,
    val checkedWeightGrams: Int = 0,
    val checkedCount: Int = 0
)

@HiltViewModel
class GearChecklistViewModel @Inject constructor(
    private val repository: GearChecklistRepository
) : ViewModel() {

    private val _selectedTrip = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GearUiState> = combine(
        repository.observeTripNames(),
        repository.observeAllGear(),
        _selectedTrip
    ) { trips, allItems, selected ->
        val activeTrip = selected?.takeIf { it in trips } ?: trips.firstOrNull().orEmpty()
        val tripItems = allItems.filter { it.tripName == activeTrip }
        GearUiState(
            tripNames = trips,
            selectedTrip = activeTrip,
            items = tripItems,
            totalWeightGrams = tripItems.sumOf { it.weightGrams },
            checkedWeightGrams = tripItems.filter { it.isChecked }.sumOf { it.weightGrams },
            checkedCount = tripItems.count { it.isChecked }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GearUiState())

    fun selectTrip(tripName: String) {
        _selectedTrip.value = tripName
    }

    fun toggleItemChecked(item: GearItem) {
        viewModelScope.launch {
            repository.setItemChecked(item.id, !item.isChecked)
        }
    }

    fun addGearItem(
        tripName: String,
        itemName: String,
        category: GearCategory,
        weightGrams: Int
    ) {
        val cleanTrip = tripName.trim().ifBlank { uiState.value.selectedTrip.ifBlank { "Pendakian Baru" } }
        val cleanItem = itemName.trim()
        if (cleanItem.isBlank()) return

        viewModelScope.launch {
            repository.insertGearItem(
                GearItem(
                    tripName = cleanTrip,
                    itemName = cleanItem,
                    category = category,
                    weightGrams = weightGrams.coerceAtLeast(0),
                    isChecked = false
                )
            )
            _selectedTrip.value = cleanTrip
        }
    }

    fun deleteGearItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteGearItem(itemId)
        }
    }
}
