package com.terrapath.app.data.local

import androidx.room.TypeConverter
import com.terrapath.app.domain.model.GearCategory
import com.terrapath.app.domain.model.TrackStatus
import com.terrapath.app.domain.model.WaypointCategory

class Converters {
    @TypeConverter
    fun fromTrackStatus(value: TrackStatus): String = value.name

    @TypeConverter
    fun toTrackStatus(value: String): TrackStatus =
        runCatching { TrackStatus.valueOf(value) }.getOrDefault(TrackStatus.COMPLETED)

    @TypeConverter
    fun fromWaypointCategory(value: WaypointCategory): String = value.name

    @TypeConverter
    fun toWaypointCategory(value: String): WaypointCategory =
        runCatching { WaypointCategory.valueOf(value) }.getOrDefault(WaypointCategory.POS)

    @TypeConverter
    fun fromGearCategory(value: GearCategory): String = value.name

    @TypeConverter
    fun toGearCategory(value: String): GearCategory =
        runCatching { GearCategory.valueOf(value) }.getOrDefault(GearCategory.PERSONAL)
}
