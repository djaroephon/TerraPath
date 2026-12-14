package com.terrapath.app.data.repository

import com.terrapath.app.data.local.dao.TrackDao
import com.terrapath.app.data.local.dao.TrackPointDao
import com.terrapath.app.data.local.entity.toDomain
import com.terrapath.app.data.local.entity.toEntity
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackStatus
import com.terrapath.app.domain.repository.TrackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackRepositoryImpl @Inject constructor(
    private val trackDao: TrackDao,
    private val trackPointDao: TrackPointDao
) : TrackRepository {

    override fun observeAllTracks(): Flow<List<Track>> =
        trackDao.observeAllTracks().map { list -> list.map { it.toDomain() } }

    override fun observeTrack(trackId: Long): Flow<Track?> =
        trackDao.observeTrack(trackId).map { it?.toDomain() }

    override fun observeTrackPoints(trackId: Long): Flow<List<TrackPoint>> =
        trackPointDao.observePointsForTrack(trackId).map { list -> list.map { it.toDomain() } }

    override suspend fun getActiveTrack(): Track? =
        trackDao.getActiveTrack()?.toDomain()

    override suspend fun getTrackById(trackId: Long): Track? =
        trackDao.getTrackById(trackId)?.toDomain()

    override suspend fun getTrackPoints(trackId: Long): List<TrackPoint> =
        trackPointDao.getPointsForTrack(trackId).map { it.toDomain() }

    override suspend fun createTrack(track: Track): Long =
        trackDao.insert(track.toEntity())

    override suspend fun updateTrack(track: Track) {
        trackDao.update(track.toEntity())
    }

    override suspend fun updateTrackStatus(trackId: Long, status: TrackStatus, endTime: Long?) {
        trackDao.updateStatus(trackId, status, endTime)
    }

    override suspend fun insertTrackPoint(point: TrackPoint): Long =
        trackPointDao.insert(point.toEntity())

    override suspend fun deleteTrack(trackId: Long) {
        trackDao.deleteById(trackId)
    }
}
