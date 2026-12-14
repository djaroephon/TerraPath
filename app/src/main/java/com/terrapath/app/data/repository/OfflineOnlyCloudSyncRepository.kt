package com.terrapath.app.data.repository

import com.terrapath.app.domain.model.MountainCatalogItem
import com.terrapath.app.domain.repository.CloudSyncRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first default implementation.
 * Provides curated Indonesian mountain bounding boxes and placeholder pack URLs.
 * Replace or extend this binding in RepositoryModule to connect to Laravel 12 REST API or Supabase PostGIS.
 */
@Singleton
class OfflineOnlyCloudSyncRepository @Inject constructor() : CloudSyncRepository {

    override suspend fun fetchMountainCatalog(): Result<List<MountainCatalogItem>> {
        val catalog = listOf(
            MountainCatalogItem(
                id = "goh-leumo",
                regionName = "Gunung Goh Leumo",
                province = "Aceh Besar",
                elevationMdpl = 1138,
                estimatedSizeMb = 18.4,
                minLat = 5.2100,
                maxLat = 5.3600,
                minLng = 95.3200,
                maxLng = 95.4800,
                mapDownloadUrl = "https://maps.terrapath.example/packs/goh_leumo_topo.pmtiles",
                gpxDownloadUrl = "https://maps.terrapath.example/gpx/goh_leumo_main.gpx",
                description = "Kontur topografi 10m + jalur setapak kawasan Goh Leumo."
            ),
            MountainCatalogItem(
                id = "seulawah-agam",
                regionName = "Gunung Seulawah Agam",
                province = "Aceh Besar",
                elevationMdpl = 1810,
                estimatedSizeMb = 26.8,
                minLat = 5.3800,
                maxLat = 5.5200,
                minLng = 95.5800,
                maxLng = 95.7300,
                mapDownloadUrl = "https://maps.terrapath.example/packs/seulawah_agam_topo.pmtiles",
                gpxDownloadUrl = "https://maps.terrapath.example/gpx/seulawah_agam_saree.gpx",
                description = "Peta vektor topografi kawah, punggungan, dan jalur pendakian via Saree."
            ),
            MountainCatalogItem(
                id = "burni-telong",
                regionName = "Gunung Burni Telong",
                province = "Bener Meriah, Aceh",
                elevationMdpl = 2624,
                estimatedSizeMb = 29.5,
                minLat = 4.7100,
                maxLat = 4.8300,
                minLng = 96.7600,
                maxLng = 96.8800,
                mapDownloadUrl = "https://maps.terrapath.example/packs/burni_telong_topo.pmtiles",
                gpxDownloadUrl = "https://maps.terrapath.example/gpx/burni_telong_rembune.gpx",
                description = "Kontur ketinggian rapat + jalur pendakian Desa Rembune hingga puncak."
            ),
            MountainCatalogItem(
                id = "leuser",
                regionName = "Kawasan Gunung Leuser",
                province = "Aceh Tenggara",
                elevationMdpl = 3404,
                estimatedSizeMb = 39.2,
                minLat = 3.6200,
                maxLat = 3.8800,
                minLng = 97.0800,
                maxLng = 97.3500,
                mapDownloadUrl = "https://maps.terrapath.example/packs/gunung_leuser_topo.pmtiles",
                gpxDownloadUrl = "https://maps.terrapath.example/gpx/leuser_kedah.gpx",
                description = "Ekspedisi panjang via Kedah lengkap dengan kontur sungai & camp."
            )
        )
        return Result.success(catalog)
    }

    override suspend fun uploadCommunityGpx(
        trackTitle: String,
        mountainName: String,
        gpxFile: File
    ): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException(
                "Mode Offline-First aktif. Hubungkan endpoint Laravel 12 / Supabase untuk mengunggah GPX komunitas."
            )
        )
    }
}
