package com.terrapath.app.ui.offlinemaps

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terrapath.app.data.map.MapPackDownloader
import com.terrapath.app.data.map.OfflineRegionCacheManager
import com.terrapath.app.domain.gis.GpxParserExporter
import com.terrapath.app.domain.model.OfflineMapPack
import com.terrapath.app.domain.repository.OfflineMapRepository
import com.terrapath.app.service.RecordingSessionManager
import com.terrapath.app.util.GpxShareHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class OfflineMapsViewModel @Inject constructor(
    private val offlineMapRepository: OfflineMapRepository,
    private val downloader: MapPackDownloader,
    private val offlineRegionCacheManager: OfflineRegionCacheManager,
    private val gpxShareHelper: GpxShareHelper,
    private val sessionManager: RecordingSessionManager
) : ViewModel() {

    val downloadedMaps: StateFlow<List<OfflineMapPack>> = offlineMapRepository
        .observeOfflineMaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeOfflineMap: StateFlow<OfflineMapPack?> = sessionManager.activeOfflineMap

    private val _shareIntent = MutableStateFlow<Intent?>(null)
    val shareIntent: StateFlow<Intent?> = _shareIntent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun importLocalMap(uri: Uri) {
        viewModelScope.launch {
            downloader.importLocalMapFile(uri).onSuccess { pack ->
                val savedId = offlineMapRepository.saveOfflineMap(pack)
                val savedPack = pack.copy(id = savedId)
                activatePack(savedPack)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Gagal mengimpor file lokal."
            }
        }
    }

    fun activatePack(pack: OfflineMapPack) {
        viewModelScope.launch {
            sessionManager.setActiveOfflineMap(pack)
            if (pack.isGpxTrail) {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        File(pack.filePath).inputStream().use { stream ->
                            GpxParserExporter.parse(stream, fallbackName = pack.regionName)
                        }
                    }.getOrNull()
                }
                if (parsed != null && parsed.trackPoints.size >= 2) {
                    sessionManager.setReferenceRoute(
                        name = pack.regionName,
                        points = parsed.trackPoints,
                        waypoints = parsed.waypoints
                    )
                    _statusMessage.value =
                        "Jalur '${pack.regionName}' dibuka di tab Peta & Navigator aktif."
                } else {
                    _statusMessage.value =
                        "Jalur '${pack.regionName}' aktif di tab Peta."
                }
            } else {
                _statusMessage.value = "Peta offline '${pack.regionName}' aktif di tab Peta."
            }
        }
    }

    fun exportPack(pack: OfflineMapPack) {
        if (pack.isCachedMapRegion) {
            _statusMessage.value = "Area peta cache tersimpan internal dan siap dibuka langsung di tab Peta."
            return
        }
        val file = File(pack.filePath)
        if (!file.exists()) {
            _statusMessage.value = "File tidak ditemukan di penyimpanan lokal."
            return
        }
        runCatching {
            gpxShareHelper.buildShareGpxIntent(file, pack.regionName)
        }.onSuccess { intent ->
            _shareIntent.value = intent
        }.onFailure { err ->
            _statusMessage.value = "Gagal mengekspor file: ${err.message}"
        }
    }

    fun renamePack(pack: OfflineMapPack, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) {
            _statusMessage.value = "Nama peta tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            offlineMapRepository.renameOfflineMap(pack.id, cleanName)
            if (activeOfflineMap.value?.id == pack.id) {
                sessionManager.setActiveOfflineMap(pack.copy(regionName = cleanName))
            }
            _statusMessage.value = "Nama diubah menjadi '$cleanName'."
        }
    }

    fun deletePack(pack: OfflineMapPack) {
        viewModelScope.launch {
            if (activeOfflineMap.value?.id == pack.id) {
                sessionManager.setActiveOfflineMap(null)
                if (pack.isGpxTrail) sessionManager.clearReferenceRoute()
            }
            if (pack.isCachedMapRegion) {
                pack.cachedRegionId?.let { offlineRegionCacheManager.deleteCachedRegion(it) }
            } else {
                downloader.deletePackFile(pack.filePath)
            }
            offlineMapRepository.deleteOfflineMap(pack.id)
            _statusMessage.value = "'${pack.regionName}' dihapus dari Peta Offline."
        }
    }

    fun clearShareIntent() {
        _shareIntent.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
