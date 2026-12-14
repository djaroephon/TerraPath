package com.terrapath.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.terrapath.app.domain.gis.GpxParserExporter
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.Waypoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exports recorded tracks + waypoints to standard GPX 1.1 XML
 * and builds an offline Android share [Intent] backed by [FileProvider]
 * (compatible with WhatsApp, Bluetooth, and Nearby Share).
 */
@Singleton
class GpxShareHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun exportTrackToGpxFile(
        track: Track,
        points: List<TrackPoint>,
        waypoints: List<Waypoint>
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.getExternalFilesDir("exports") ?: context.filesDir, "")
        if (!exportDir.exists()) exportDir.mkdirs()
        writeGpxFile(exportDir, track, points, waypoints)
    }

    /**
     * Saves a recorded track as an offline .gpx trail pack inside `externalFilesDir/maps/trails/`
     * so it immediately appears inside Peta Offline and can be shared or re-opened on the map.
     */
    suspend fun saveTrackAsOfflineTrailGpx(
        track: Track,
        points: List<TrackPoint>,
        waypoints: List<Waypoint>
    ): File = withContext(Dispatchers.IO) {
        val trailsDir = File(context.getExternalFilesDir("maps") ?: context.filesDir, "trails")
        if (!trailsDir.exists()) trailsDir.mkdirs()
        writeGpxFile(trailsDir, track, points, waypoints)
    }

    private fun writeGpxFile(
        targetDir: File,
        track: Track,
        points: List<TrackPoint>,
        waypoints: List<Waypoint>
    ): File {
        val safeTitle = track.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "track_${track.id}" }

        val gpxFile = File(targetDir, "${safeTitle}_${track.id}.gpx")
        val xml = GpxParserExporter.exportToGpxXml(track, points, waypoints)
        gpxFile.writeText(xml, Charsets.UTF_8)
        return gpxFile
    }

    fun buildShareGpxIntent(gpxFile: File, trackTitle: String): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            gpxFile
        )
        val mimeType = when {
            gpxFile.name.endsWith(".gpx", ignoreCase = true) -> "application/gpx+xml"
            else -> "application/octet-stream"
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "TerraPath: $trackTitle")
            putExtra(Intent.EXTRA_TEXT, "Jalur / Peta offline '$trackTitle' diekspor dari TerraPath.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Ekspor & Bagikan ($trackTitle)")
    }
}
