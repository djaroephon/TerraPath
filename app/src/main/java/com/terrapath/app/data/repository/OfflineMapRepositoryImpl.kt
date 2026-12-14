package com.terrapath.app.data.repository

import com.terrapath.app.data.local.dao.OfflineMapDao
import com.terrapath.app.data.local.entity.toDomain
import com.terrapath.app.data.local.entity.toEntity
import com.terrapath.app.domain.model.OfflineMapPack
import com.terrapath.app.domain.repository.OfflineMapRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineMapRepositoryImpl @Inject constructor(
    private val offlineMapDao: OfflineMapDao
) : OfflineMapRepository {

    override fun observeOfflineMaps(): Flow<List<OfflineMapPack>> =
        offlineMapDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getOfflineMapById(id: Long): OfflineMapPack? =
        offlineMapDao.getById(id)?.toDomain()

    override suspend fun saveOfflineMap(pack: OfflineMapPack): Long =
        offlineMapDao.insert(pack.toEntity())

    override suspend fun renameOfflineMap(id: Long, newName: String) {
        offlineMapDao.rename(id, newName)
    }

    override suspend fun deleteOfflineMap(id: Long) {
        offlineMapDao.deleteById(id)
    }
}
