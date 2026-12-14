package com.terrapath.app.domain.repository

import com.terrapath.app.domain.model.Waypoint
import kotlinx.coroutines.flow.Flow

interface WaypointRepository {
    fun observeWaypointsForTrack(trackId: Long): Flow<List<Waypoint>>
    fun observeAllWaypoints(): Flow<List<Waypoint>>
    suspend fun getWaypointsForTrack(trackId: Long): List<Waypoint>
    suspend fun insertWaypoint(waypoint: Waypoint): Long
    suspend fun deleteWaypoint(waypointId: Long)
}
