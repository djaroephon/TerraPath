package com.terrapath.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackStatus

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "mountain_name")
    val mountainName: String,

    @ColumnInfo(name = "start_time")
    val startTime: Long,

    @ColumnInfo(name = "end_time")
    val endTime: Long? = null,

    @ColumnInfo(name = "total_distance_meters")
    val totalDistanceMeters: Double = 0.0,

    @ColumnInfo(name = "elevation_gain_meters")
    val elevationGainMeters: Double = 0.0,

    @ColumnInfo(name = "max_altitude")
    val maxAltitude: Double = 0.0,

    @ColumnInfo(name = "status")
    val status: TrackStatus = TrackStatus.RECORDING
)

fun TrackEntity.toDomain() = Track(
    id = id,
    title = title,
    mountainName = mountainName,
    startTime = startTime,
    endTime = endTime,
    totalDistanceMeters = totalDistanceMeters,
    elevationGainMeters = elevationGainMeters,
    maxAltitude = maxAltitude,
    status = status
)

fun Track.toEntity() = TrackEntity(
    id = id,
    title = title,
    mountainName = mountainName,
    startTime = startTime,
    endTime = endTime,
    totalDistanceMeters = totalDistanceMeters,
    elevationGainMeters = elevationGainMeters,
    maxAltitude = maxAltitude,
    status = status
)
