package com.terrapath.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.terrapath.app.domain.model.OfflineMapPack

@Entity(tableName = "offline_maps")
data class OfflineMapEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "region_name")
    val regionName: String,

    @ColumnInfo(name = "file_path")
    val filePath: String,

    @ColumnInfo(name = "file_size_mb")
    val fileSizeMb: Double,

    @ColumnInfo(name = "min_lat")
    val minLat: Double,

    @ColumnInfo(name = "max_lat")
    val maxLat: Double,

    @ColumnInfo(name = "min_lng")
    val minLng: Double,

    @ColumnInfo(name = "max_lng")
    val maxLng: Double,

    @ColumnInfo(name = "downloaded_at")
    val downloadedAt: Long
)

fun OfflineMapEntity.toDomain() = OfflineMapPack(
    id = id,
    regionName = regionName,
    filePath = filePath,
    fileSizeMb = fileSizeMb,
    minLat = minLat,
    maxLat = maxLat,
    minLng = minLng,
    maxLng = maxLng,
    downloadedAt = downloadedAt
)

fun OfflineMapPack.toEntity() = OfflineMapEntity(
    id = id,
    regionName = regionName,
    filePath = filePath,
    fileSizeMb = fileSizeMb,
    minLat = minLat,
    maxLat = maxLat,
    minLng = minLng,
    maxLng = maxLng,
    downloadedAt = downloadedAt
)
