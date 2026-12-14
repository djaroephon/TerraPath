package com.terrapath.app.domain.repository

import com.terrapath.app.domain.model.GearItem
import kotlinx.coroutines.flow.Flow

interface GearChecklistRepository {
    fun observeAllGear(): Flow<List<GearItem>>
    fun observeGearByTrip(tripName: String): Flow<List<GearItem>>
    fun observeTripNames(): Flow<List<String>>
    suspend fun insertGearItem(item: GearItem): Long
    suspend fun setItemChecked(itemId: Long, isChecked: Boolean)
    suspend fun deleteGearItem(itemId: Long)
    suspend fun seedDefaultTripIfEmpty()
}
