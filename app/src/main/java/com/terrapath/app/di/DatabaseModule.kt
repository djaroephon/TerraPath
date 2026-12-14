package com.terrapath.app.di

import android.content.Context
import androidx.room.Room
import com.terrapath.app.data.local.TerraPathDatabase
import com.terrapath.app.data.local.dao.GearChecklistDao
import com.terrapath.app.data.local.dao.OfflineMapDao
import com.terrapath.app.data.local.dao.TrackDao
import com.terrapath.app.data.local.dao.TrackPointDao
import com.terrapath.app.data.local.dao.WaypointDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TerraPathDatabase {
        return Room.databaseBuilder(
            context,
            TerraPathDatabase::class.java,
            TerraPathDatabase.DATABASE_NAME
        )
            .addMigrations(TerraPathDatabase.MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideTrackDao(db: TerraPathDatabase): TrackDao = db.trackDao()

    @Provides
    fun provideTrackPointDao(db: TerraPathDatabase): TrackPointDao = db.trackPointDao()

    @Provides
    fun provideWaypointDao(db: TerraPathDatabase): WaypointDao = db.waypointDao()

    @Provides
    fun provideOfflineMapDao(db: TerraPathDatabase): OfflineMapDao = db.offlineMapDao()

    @Provides
    fun provideGearChecklistDao(db: TerraPathDatabase): GearChecklistDao = db.gearChecklistDao()
}
