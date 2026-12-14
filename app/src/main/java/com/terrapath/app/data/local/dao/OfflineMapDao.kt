package com.terrapath.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.terrapath.app.data.local.entity.OfflineMapEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineMapDao {
    @Query("SELECT * FROM offline_maps ORDER BY downloaded_at DESC")
    fun observeAll(): Flow<List<OfflineMapEntity>>

    @Query("SELECT * FROM offline_maps WHERE id = :id")
    suspend fun getById(id: Long): OfflineMapEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OfflineMapEntity): Long

    @Query("UPDATE offline_maps SET region_name = :newName WHERE id = :id")
    suspend fun rename(id: Long, newName: String)

    @Query("DELETE FROM offline_maps WHERE id = :id")
    suspend fun deleteById(id: Long)
}
