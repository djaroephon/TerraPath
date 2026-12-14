package com.terrapath.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.model.WaypointCategory

@Entity(
    tableName = "waypoints",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["track_id"])]
)
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "track_id")
    val trackId: Long,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "category")
    val category: WaypointCategory,

    @ColumnInfo(name = "notes")
    val notes: String,

    @ColumnInfo(name = "latitude")
    val latitude: Double,

    @ColumnInfo(name = "longitude")
    val longitude: Double,

    @ColumnInfo(name = "altitude")
    val altitude: Double,

    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long
)

fun WaypointEntity.toDomain() = Waypoint(
    id = id,
    trackId = trackId,
    title = title,
    category = category,
    notes = notes,
    latitude = latitude,
    longitude = longitude,
    altitude = altitude,
    photoPath = photoPath,
    timestamp = timestamp
)

fun Waypoint.toEntity() = WaypointEntity(
    id = id,
    trackId = trackId,
    title = title,
    category = category,
    notes = notes,
    latitude = latitude,
    longitude = longitude,
    altitude = altitude,
    photoPath = photoPath,
    timestamp = timestamp
)
