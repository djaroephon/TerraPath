package com.terrapath.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.terrapath.app.data.local.entity.WaypointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WaypointDao {
    @Query("SELECT * FROM waypoints WHERE track_id = :trackId ORDER BY timestamp ASC")
    fun observeWaypointsForTrack(trackId: Long): Flow<List<WaypointEntity>>

    @Query("SELECT * FROM waypoints ORDER BY timestamp DESC")
    fun observeAllWaypoints(): Flow<List<WaypointEntity>>

    @Query("SELECT * FROM waypoints WHERE track_id = :trackId ORDER BY timestamp ASC")
    suspend fun getWaypointsForTrack(trackId: Long): List<WaypointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(waypoint: WaypointEntity): Long

    @Query("DELETE FROM waypoints WHERE id = :waypointId")
    suspend fun deleteById(waypointId: Long)
}
