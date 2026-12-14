package com.terrapath.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.terrapath.app.domain.model.GearCategory
import com.terrapath.app.domain.model.GearItem

@Entity(
    tableName = "gear_checklists",
    indices = [Index(value = ["trip_name"])]
)
data class GearChecklistEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "trip_name")
    val tripName: String,

    @ColumnInfo(name = "item_name")
    val itemName: String,

    @ColumnInfo(name = "category")
    val category: GearCategory,

    @ColumnInfo(name = "weight_grams")
    val weightGrams: Int,

    @ColumnInfo(name = "is_checked")
    val isChecked: Boolean = false
)

fun GearChecklistEntity.toDomain() = GearItem(
    id = id,
    tripName = tripName,
    itemName = itemName,
    category = category,
    weightGrams = weightGrams,
    isChecked = isChecked
)

fun GearItem.toEntity() = GearChecklistEntity(
    id = id,
    tripName = tripName,
    itemName = itemName,
    category = category,
    weightGrams = weightGrams,
    isChecked = isChecked
)
