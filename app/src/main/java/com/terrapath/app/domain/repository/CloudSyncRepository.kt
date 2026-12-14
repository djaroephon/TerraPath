package com.terrapath.app.domain.repository

import com.terrapath.app.domain.model.MountainCatalogItem
import java.io.File

/**
 * Optional Cloud Sync abstraction designed for Laravel 12 REST API or Supabase (PostgreSQL + PostGIS).
 * Default implementation works 100% offline with a curated local mountain catalog.
 */
interface CloudSyncRepository {
    suspend fun fetchMountainCatalog(): Result<List<MountainCatalogItem>>
    suspend fun uploadCommunityGpx(trackTitle: String, mountainName: String, gpxFile: File): Result<Unit>
}
