package com.terrapath.app.di

import com.terrapath.app.domain.gis.OffTrailDetector
import com.terrapath.app.domain.gis.TrackPointFilter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object EngineModule {

    @Provides
    @Singleton
    fun provideTrackPointFilter(): TrackPointFilter = TrackPointFilter(
        maxAccuracyMeters = TrackPointFilter.DEFAULT_MAX_ACCURACY_METERS,
        minDisplacementMeters = TrackPointFilter.DEFAULT_MIN_DISPLACEMENT_METERS
    )

    @Provides
    @Singleton
    fun provideOffTrailDetector(): OffTrailDetector = OffTrailDetector(
        thresholdMeters = OffTrailDetector.DEFAULT_OFF_TRAIL_THRESHOLD_METERS,
        consecutiveThreshold = OffTrailDetector.DEFAULT_CONSECUTIVE_READINGS
    )

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}
