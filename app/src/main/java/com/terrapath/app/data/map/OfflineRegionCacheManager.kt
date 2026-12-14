package com.terrapath.app.data.map

import android.content.Context
import com.terrapath.app.domain.model.OfflineMapPack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import javax.inject.Inject
import javax.inject.Singleton

data class OfflineCacheProgress(
    val regionName: String,
    val progressFraction: Float,
    val downloadedMb: Double,
    val completedResources: Long,
    val requiredResources: Long
)

@Singleton
class OfflineRegionCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val styleBuilder: OfflineMapStyleBuilder
) {
    private val _downloadProgress = MutableStateFlow<OfflineCacheProgress?>(null)
    val downloadProgress: StateFlow<OfflineCacheProgress?> = _downloadProgress.asStateFlow()

    private var activeDownloadRegion: OfflineRegion? = null

    fun downloadVisibleRegion(
        regionName: String,
        bounds: LatLngBounds,
        baseMapMode: BaseMapMode,
        minZoom: Double = 10.0,
        maxZoom: Double = 15.0,
        onCompleted: (OfflineMapPack) -> Unit,
        onError: (String) -> Unit
    ) {
        if (_downloadProgress.value != null) {
            onError("Pengunduhan area peta lain sedang berlangsung.")
            return
        }

        val cleanName = regionName.trim().ifBlank { "Area Peta Offline" }
        val styleUrl = styleBuilder.resolveStyleUrlForOfflineCache(baseMapMode)
        val pixelRatio = context.resources.displayMetrics.density.coerceAtMost(2.0f)

        val definition = OfflineTilePyramidRegionDefinition(
            styleUrl,
            bounds,
            minZoom,
            maxZoom,
            pixelRatio
        )
        val metadata = """{"name":"${cleanName.replace("\"", "")}"}""".toByteArray(Charsets.UTF_8)

        _downloadProgress.value = OfflineCacheProgress(
            regionName = cleanName,
            progressFraction = 0f,
            downloadedMb = 0.0,
            completedResources = 0L,
            requiredResources = 0L
        )

        val offlineManager = OfflineManager.getInstance(context)
        offlineManager.createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    activeDownloadRegion = offlineRegion
                    offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                    offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                        override fun onStatusChanged(status: OfflineRegionStatus) {
                            val fraction = if (status.requiredResourceCount > 0L) {
                                (status.completedResourceCount.toFloat() / status.requiredResourceCount.toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val sizeMb = status.completedResourceSize / (1024.0 * 1024.0)

                            _downloadProgress.value = OfflineCacheProgress(
                                regionName = cleanName,
                                progressFraction = fraction,
                                downloadedMb = sizeMb,
                                completedResources = status.completedResourceCount,
                                requiredResources = status.requiredResourceCount
                            )

                            if (status.isComplete) {
                                offlineRegion.setObserver(null)
                                offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                activeDownloadRegion = null
                                _downloadProgress.value = null

                                val pack = OfflineMapPack(
                                    regionName = cleanName,
                                    filePath = OfflineMapPack.encodeCachedRegionPath(
                                        regionId = offlineRegion.id,
                                        styleModeName = baseMapMode.name
                                    ),
                                    fileSizeMb = sizeMb.coerceAtLeast(0.05),
                                    minLat = bounds.latitudeSouth,
                                    maxLat = bounds.latitudeNorth,
                                    minLng = bounds.longitudeWest,
                                    maxLng = bounds.longitudeEast,
                                    downloadedAt = System.currentTimeMillis()
                                )
                                onCompleted(pack)
                            }
                        }

                        override fun onError(error: OfflineRegionError) {
                            offlineRegion.setObserver(null)
                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            activeDownloadRegion = null
                            _downloadProgress.value = null
                            onError("Gagal mengunduh tile peta: ${error.message}")
                        }

                        override fun mapboxTileCountLimitExceeded(limit: Long) {
                            offlineRegion.setObserver(null)
                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            activeDownloadRegion = null
                            _downloadProgress.value = null
                            onError("Area peta terlalu luas (batas $limit tile). Perbesar zoom peta dulu sebelum menyimpan.")
                        }
                    })
                }

                override fun onError(error: String) {
                    _downloadProgress.value = null
                    onError("Gagal membuat area offline: $error")
                }
            }
        )
    }

    fun cancelActiveDownload() {
        val region = activeDownloadRegion ?: return
        region.setObserver(null)
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
            override fun onDelete() = Unit
            override fun onError(error: String) = Unit
        })
        activeDownloadRegion = null
        _downloadProgress.value = null
    }

    fun deleteCachedRegion(regionId: Long) {
        val offlineManager = OfflineManager.getInstance(context)
        offlineManager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val match = offlineRegions?.firstOrNull { it.id == regionId } ?: return
                match.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() = Unit
                    override fun onError(error: String) = Unit
                })
            }

            override fun onError(error: String) = Unit
        })
    }
}
