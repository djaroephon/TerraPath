package com.terrapath.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.terrapath.app.data.local.dao.GearChecklistDao
import com.terrapath.app.data.local.dao.OfflineMapDao
import com.terrapath.app.data.local.dao.TrackDao
import com.terrapath.app.data.local.dao.TrackPointDao
import com.terrapath.app.data.local.dao.WaypointDao
import com.terrapath.app.data.local.entity.GearChecklistEntity
import com.terrapath.app.data.local.entity.OfflineMapEntity
import com.terrapath.app.data.local.entity.TrackEntity
import com.terrapath.app.data.local.entity.TrackPointEntity
import com.terrapath.app.data.local.entity.WaypointEntity

@Database(
    entities = [
        TrackEntity::class,
        TrackPointEntity::class,
        WaypointEntity::class,
        OfflineMapEntity::class,
        GearChecklistEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class TerraPathDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun trackPointDao(): TrackPointDao
    abstract fun waypointDao(): WaypointDao
    abstract fun offlineMapDao(): OfflineMapDao
    abstract fun gearChecklistDao(): GearChecklistDao

    companion object {
        const val DATABASE_NAME = "terrapath.db"

        /**
         * Cleans up the initial pre-seeded sample gear checklist from v1 installs
         * while preserving any tracks or offline maps recorded by the user.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM gear_checklists WHERE trip_name = 'Ekspedisi Seulawah Agam'")
            }
        }
    }
}
