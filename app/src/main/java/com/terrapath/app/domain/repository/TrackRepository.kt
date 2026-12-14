package com.terrapath.app.domain.repository

import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackStatus
import kotlinx.coroutines.flow.Flow

interface TrackRepository {
    fun observeAllTracks(): Flow<List<Track>>
    fun observeTrack(trackId: Long): Flow<Track?>
    fun observeTrackPoints(trackId: Long): Flow<List<TrackPoint>>
    suspend fun getActiveTrack(): Track?
    suspend fun getTrackById(trackId: Long): Track?
    suspend fun getTrackPoints(trackId: Long): List<TrackPoint>
    suspend fun createTrack(track: Track): Long
    suspend fun updateTrack(track: Track)
    suspend fun updateTrackStatus(trackId: Long, status: TrackStatus, endTime: Long? = null)
    suspend fun insertTrackPoint(point: TrackPoint): Long
    suspend fun deleteTrack(trackId: Long)
}
