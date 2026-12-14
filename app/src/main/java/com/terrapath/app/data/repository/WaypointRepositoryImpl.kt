package com.terrapath.app.data.repository

import com.terrapath.app.data.local.dao.WaypointDao
import com.terrapath.app.data.local.entity.toDomain
import com.terrapath.app.data.local.entity.toEntity
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.repository.WaypointRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WaypointRepositoryImpl @Inject constructor(
    private val waypointDao: WaypointDao
) : WaypointRepository {

    override fun observeWaypointsForTrack(trackId: Long): Flow<List<Waypoint>> =
        waypointDao.observeWaypointsForTrack(trackId).map { list -> list.map { it.toDomain() } }

    override fun observeAllWaypoints(): Flow<List<Waypoint>> =
        waypointDao.observeAllWaypoints().map { list -> list.map { it.toDomain() } }

    override suspend fun getWaypointsForTrack(trackId: Long): List<Waypoint> =
        waypointDao.getWaypointsForTrack(trackId).map { it.toDomain() }

    override suspend fun insertWaypoint(waypoint: Waypoint): Long =
        waypointDao.insert(waypoint.toEntity())

    override suspend fun deleteWaypoint(waypointId: Long) {
        waypointDao.deleteById(waypointId)
    }
}
