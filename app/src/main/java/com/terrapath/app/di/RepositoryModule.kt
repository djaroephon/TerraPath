package com.terrapath.app.di

import com.terrapath.app.data.repository.GearChecklistRepositoryImpl
import com.terrapath.app.data.repository.OfflineMapRepositoryImpl
import com.terrapath.app.data.repository.OfflineOnlyCloudSyncRepository
import com.terrapath.app.data.repository.TrackRepositoryImpl
import com.terrapath.app.data.repository.WaypointRepositoryImpl
import com.terrapath.app.domain.repository.CloudSyncRepository
import com.terrapath.app.domain.repository.GearChecklistRepository
import com.terrapath.app.domain.repository.OfflineMapRepository
import com.terrapath.app.domain.repository.TrackRepository
import com.terrapath.app.domain.repository.WaypointRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTrackRepository(impl: TrackRepositoryImpl): TrackRepository

    @Binds
    @Singleton
    abstract fun bindWaypointRepository(impl: WaypointRepositoryImpl): WaypointRepository

    @Binds
    @Singleton
    abstract fun bindOfflineMapRepository(impl: OfflineMapRepositoryImpl): OfflineMapRepository

    @Binds
    @Singleton
    abstract fun bindGearChecklistRepository(impl: GearChecklistRepositoryImpl): GearChecklistRepository

    @Binds
    @Singleton
    abstract fun bindCloudSyncRepository(impl: OfflineOnlyCloudSyncRepository): CloudSyncRepository
}
