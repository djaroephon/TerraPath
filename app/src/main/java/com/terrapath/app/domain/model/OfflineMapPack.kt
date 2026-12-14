package com.terrapath.app.domain.model

data class OfflineMapPack(
    val id: Long = 0L,
    val regionName: String,
    val filePath: String,
    val fileSizeMb: Double,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val downloadedAt: Long
) {
    val isPmTiles: Boolean
        get() = filePath.endsWith(".pmtiles", ignoreCase = true)

    val isMbTiles: Boolean
        get() = filePath.endsWith(".mbtiles", ignoreCase = true)

    val isGpxTrail: Boolean
        get() = filePath.endsWith(".gpx", ignoreCase = true)

    val isCachedMapRegion: Boolean
        get() = filePath.startsWith(MAPLIBRE_REGION_PREFIX)

    val cachedRegionId: Long?
        get() = if (isCachedMapRegion) {
            filePath.removePrefix(MAPLIBRE_REGION_PREFIX).substringBefore("|").toLongOrNull()
        } else {
            null
        }

    val cachedStyleModeName: String?
        get() = if (isCachedMapRegion && filePath.contains("|")) {
            filePath.substringAfter("|")
        } else {
            null
        }

    val formatLabel: String
        get() = when {
            isCachedMapRegion -> "Area Peta Offline"
            isGpxTrail -> "Jalur GPX"
            isPmTiles -> "PMTiles"
            isMbTiles -> "MBTiles"
            else -> "Offline"
        }

    val centerLat: Double
        get() = (minLat + maxLat) / 2.0

    val centerLng: Double
        get() = (minLng + maxLng) / 2.0

    companion object {
        const val MAPLIBRE_REGION_PREFIX = "maplibre-region://"

        fun encodeCachedRegionPath(regionId: Long, styleModeName: String): String =
            "$MAPLIBRE_REGION_PREFIX$regionId|$styleModeName"
    }
}

data class MountainCatalogItem(
    val id: String,
    val regionName: String,
    val province: String,
    val elevationMdpl: Int,
    val estimatedSizeMb: Double,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val mapDownloadUrl: String,
    val gpxDownloadUrl: String? = null,
    val description: String
)
