package com.terrapath.app.domain.model

enum class GearCategory(val label: String) {
    PERSONAL("Personal"),
    KELOMPOK("Kelompok"),
    LOGISTIK("Logistik")
}

data class GearItem(
    val id: Long = 0L,
    val tripName: String,
    val itemName: String,
    val category: GearCategory,
    val weightGrams: Int,
    val isChecked: Boolean = false
)
