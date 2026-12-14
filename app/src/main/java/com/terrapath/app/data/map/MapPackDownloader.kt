package com.terrapath.app.data.map

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.terrapath.app.domain.gis.GpxParserExporter
import com.terrapath.app.domain.model.MountainCatalogItem
import com.terrapath.app.domain.model.OfflineMapPack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles importing local offline maps/trails (.gpx, .mbtiles, .pmtiles) into
 * private external app storage (`Context.getExternalFilesDir("maps")`).
 */
@Singleton
class MapPackDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val mbTilesLocalServer: MbTilesLocalServer
) {

    private fun mapsDir(): File {
        val dir = File(context.getExternalFilesDir("maps") ?: context.filesDir, "packs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun downloadCatalogPack(
        item: MountainCatalogItem,
        onProgress: (Float) -> Unit = {}
    ): Result<OfflineMapPack> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = if (item.mapDownloadUrl.endsWith(".mbtiles", ignoreCase = true)) {
                "mbtiles"
            } else {
                "pmtiles"
            }
            val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(mapsDir(), "$safeName.$ext")

            val request = Request.Builder().url(item.mapDownloadUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Gagal mengunduh paket peta (HTTP ${response.code}).")
                }
                val body = response.body ?: error("Body respons kosong")
                val totalBytes = body.contentLength()
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var bytesRead: Int
                        var copied = 0L
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            copied += bytesRead
                            if (totalBytes > 0) {
                                onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            val sizeMb = targetFile.length() / (1024.0 * 1024.0)
            OfflineMapPack(
                regionName = item.regionName,
                filePath = targetFile.absolutePath,
                fileSizeMb = sizeMb,
                minLat = item.minLat,
                maxLat = item.maxLat,
                minLng = item.minLng,
                maxLng = item.maxLng,
                downloadedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun importLocalMapFile(
        uri: Uri,
        regionNameOverride: String? = null
    ): Result<OfflineMapPack> = withContext(Dispatchers.IO) {
        runCatching {
            val originalName = queryDisplayName(uri) ?: "offline_map_${System.currentTimeMillis()}.gpx"
            val ext = originalName.substringAfterLast('.', "").lowercase()
            require(ext == "gpx" || ext == "mbtiles" || ext == "pmtiles") {
                "Format tidak didukung (.$ext). Pilih file .gpx, .mbtiles, atau .pmtiles."
            }

            val destFile = File(mapsDir(), "${System.currentTimeMillis()}_$originalName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: error("Tidak dapat membaca file yang dipilih.")

            var parsedName: String? = null
            var minLat = 5.21
            var maxLat = 5.52
            var minLng = 95.32
            var maxLng = 95.73

            if (ext == "gpx") {
                val parsed = destFile.inputStream().use { stream ->
                    GpxParserExporter.parse(stream, fallbackName = originalName.substringBeforeLast('.'))
                }
                parsedName = parsed.name
                val allCoords = parsed.trackPoints.map { it.latitude to it.longitude } +
                    parsed.waypoints.map { it.latitude to it.longitude }
                if (allCoords.isNotEmpty()) {
                    minLat = allCoords.minOf { it.first }
                    maxLat = allCoords.maxOf { it.first }
                    minLng = allCoords.minOf { it.second }
                    maxLng = allCoords.maxOf { it.second }
                }
            } else if (ext == "mbtiles") {
                mbTilesLocalServer.inspectBounds(destFile.absolutePath)?.let { bounds ->
                    minLng = bounds[0]
                    minLat = bounds[1]
                    maxLng = bounds[2]
                    maxLat = bounds[3]
                }
            }

            val displayRegion = regionNameOverride?.takeIf { it.isNotBlank() }
                ?: parsedName?.takeIf { it.isNotBlank() }
                ?: originalName.substringBeforeLast('.').replace('_', ' ')

            OfflineMapPack(
                regionName = displayRegion,
                filePath = destFile.absolutePath,
                fileSizeMb = destFile.length() / (1024.0 * 1024.0),
                minLat = minLat,
                maxLat = maxLat,
                minLng = minLng,
                maxLng = maxLng,
                downloadedAt = System.currentTimeMillis()
            )
        }
    }

    fun deletePackFile(filePath: String) {
        runCatching {
            val file = File(filePath)
            if (file.exists()) file.delete()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
