package com.terrapath.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.terrapath.app.data.local.entity.GearChecklistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GearChecklistDao {
    @Query("SELECT * FROM gear_checklists ORDER BY trip_name ASC, category ASC, item_name ASC")
    fun observeAll(): Flow<List<GearChecklistEntity>>

    @Query("SELECT * FROM gear_checklists WHERE trip_name = :tripName ORDER BY category ASC, item_name ASC")
    fun observeByTrip(tripName: String): Flow<List<GearChecklistEntity>>

    @Query("SELECT DISTINCT trip_name FROM gear_checklists ORDER BY trip_name ASC")
    fun observeTripNames(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM gear_checklists")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: GearChecklistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GearChecklistEntity>)

    @Query("UPDATE gear_checklists SET is_checked = :isChecked WHERE id = :itemId")
    suspend fun setChecked(itemId: Long, isChecked: Boolean)

    @Query("DELETE FROM gear_checklists WHERE id = :itemId")
    suspend fun deleteById(itemId: Long)
}
