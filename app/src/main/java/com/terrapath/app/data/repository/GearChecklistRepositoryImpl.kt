package com.terrapath.app.data.repository

import com.terrapath.app.data.local.dao.GearChecklistDao
import com.terrapath.app.data.local.entity.toDomain
import com.terrapath.app.data.local.entity.toEntity
import com.terrapath.app.domain.model.GearItem
import com.terrapath.app.domain.repository.GearChecklistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GearChecklistRepositoryImpl @Inject constructor(
    private val gearChecklistDao: GearChecklistDao
) : GearChecklistRepository {

    override fun observeAllGear(): Flow<List<GearItem>> =
        gearChecklistDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeGearByTrip(tripName: String): Flow<List<GearItem>> =
        gearChecklistDao.observeByTrip(tripName).map { list -> list.map { it.toDomain() } }

    override fun observeTripNames(): Flow<List<String>> =
        gearChecklistDao.observeTripNames()

    override suspend fun insertGearItem(item: GearItem): Long =
        gearChecklistDao.insert(item.toEntity())

    override suspend fun setItemChecked(itemId: Long, isChecked: Boolean) {
        gearChecklistDao.setChecked(itemId, isChecked)
    }

    override suspend fun deleteGearItem(itemId: Long) {
        gearChecklistDao.deleteById(itemId)
    }

    override suspend fun seedDefaultTripIfEmpty() {
    }
}
