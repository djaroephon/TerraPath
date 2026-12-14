package com.terrapath.app.domain.repository

import com.terrapath.app.domain.model.OfflineMapPack
import kotlinx.coroutines.flow.Flow

interface OfflineMapRepository {
    fun observeOfflineMaps(): Flow<List<OfflineMapPack>>
    suspend fun getOfflineMapById(id: Long): OfflineMapPack?
    suspend fun saveOfflineMap(pack: OfflineMapPack): Long
    suspend fun renameOfflineMap(id: Long, newName: String)
    suspend fun deleteOfflineMap(id: Long)
}
