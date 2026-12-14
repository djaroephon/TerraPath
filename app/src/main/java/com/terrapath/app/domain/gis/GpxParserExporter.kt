package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.model.WaypointCategory
import org.w3c.dom.Element
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

data class ParsedGpxRoute(
    val name: String,
    val trackPoints: List<TrackPoint>,
    val waypoints: List<Waypoint>
)

/**
 * Standard GPX 1.1 XML parser and exporter.
 * Uses standard JVM/Android DOM parser so it runs cleanly on both Android devices and JVM unit tests.
 */
object GpxParserExporter {

    private fun isoUtcFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    fun parse(inputStream: InputStream, fallbackName: String = "Jalur GPX"): ParsedGpxRoute {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val document = factory.newDocumentBuilder().parse(inputStream)
        document.documentElement.normalize()

        val nameNodes = document.getElementsByTagName("name")
        val routeName = if (nameNodes.length > 0 && !nameNodes.item(0).textContent.isNullOrBlank()) {
            nameNodes.item(0).textContent.trim()
        } else {
            fallbackName
        }

        val points = mutableListOf<TrackPoint>()
        val trkptNodes = document.getElementsByTagName("trkpt")
        val ptNodes = if (trkptNodes.length > 0) trkptNodes else document.getElementsByTagName("rtept")

        val dateFormat = isoUtcFormat()
        val now = System.currentTimeMillis()

        for (i in 0 until ptNodes.length) {
            val el = ptNodes.item(i) as? Element ?: continue
            val lat = el.getAttribute("lat").toDoubleOrNull() ?: continue
            val lon = el.getAttribute("lon").toDoubleOrNull() ?: continue
            val ele = el.firstChildText("ele")?.toDoubleOrNull() ?: 0.0
            val timeText = el.firstChildText("time")
            val timestamp = timeText?.let { runCatching { dateFormat.parse(it)?.time }.getOrNull() }
                ?: (now + i * 1000L)

            points += TrackPoint(
                trackId = 0L,
                latitude = lat,
                longitude = lon,
                altitude = ele,
                accuracy = 5f,
                speed = 0f,
                timestamp = timestamp
            )
        }

        val waypoints = mutableListOf<Waypoint>()
        val wptNodes = document.getElementsByTagName("wpt")
        for (i in 0 until wptNodes.length) {
            val el = wptNodes.item(i) as? Element ?: continue
            val lat = el.getAttribute("lat").toDoubleOrNull() ?: continue
            val lon = el.getAttribute("lon").toDoubleOrNull() ?: continue
            val ele = el.firstChildText("ele")?.toDoubleOrNull() ?: 0.0
            val title = el.firstChildText("name") ?: "Titik ${i + 1}"
            val desc = el.firstChildText("desc") ?: ""
            val typeStr = el.firstChildText("type") ?: ""
            val category = WaypointCategory.entries.firstOrNull {
                it.name.equals(typeStr, ignoreCase = true) || it.label.equals(typeStr, ignoreCase = true)
            } ?: WaypointCategory.POS

            waypoints += Waypoint(
                trackId = 0L,
                title = title,
                category = category,
                notes = desc,
                latitude = lat,
                longitude = lon,
                altitude = ele,
                timestamp = now
            )
        }

        return ParsedGpxRoute(
            name = routeName,
            trackPoints = points,
            waypoints = waypoints
        )
    }

    fun exportToGpxXml(
        track: Track,
        points: List<TrackPoint>,
        waypoints: List<Waypoint>
    ): String {
        val dateFormat = isoUtcFormat()
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine(
            """<gpx version="1.1" creator="TerraPath Android" xmlns="http://www.topografix.com/GPX/1/1">"""
        )
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>${escapeXml(track.title)}</name>")
        sb.appendLine("    <desc>${escapeXml(track.mountainName)}</desc>")
        sb.appendLine("    <time>${dateFormat.format(Date(track.startTime))}</time>")
        sb.appendLine("  </metadata>")

        for (wpt in waypoints) {
            sb.appendLine(
                """  <wpt lat="${formatCoord(wpt.latitude)}" lon="${formatCoord(wpt.longitude)}">"""
            )
            sb.appendLine("    <ele>${formatEle(wpt.altitude)}</ele>")
            sb.appendLine("    <time>${dateFormat.format(Date(wpt.timestamp))}</time>")
            sb.appendLine("    <name>${escapeXml(wpt.title)}</name>")
            if (wpt.notes.isNotBlank()) {
                sb.appendLine("    <desc>${escapeXml(wpt.notes)}</desc>")
            }
            sb.appendLine("    <type>${escapeXml(wpt.category.label)}</type>")
            sb.appendLine("  </wpt>")
        }

        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${escapeXml(track.title)}</name>")
        sb.appendLine("    <type>${escapeXml(track.mountainName)}</type>")
        sb.appendLine("    <trkseg>")
        for (pt in points) {
            sb.appendLine(
                """      <trkpt lat="${formatCoord(pt.latitude)}" lon="${formatCoord(pt.longitude)}">"""
            )
            sb.appendLine("        <ele>${formatEle(pt.altitude)}</ele>")
            sb.appendLine("        <time>${dateFormat.format(Date(pt.timestamp))}</time>")
            sb.appendLine("      </trkpt>")
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    private fun Element.firstChildText(tagName: String): String? {
        val list = getElementsByTagName(tagName)
        return if (list.length > 0) list.item(0).textContent?.trim() else null
    }

    private fun formatCoord(value: Double): String = String.format(Locale.US, "%.7f", value)
    private fun formatEle(value: Double): String = String.format(Locale.US, "%.1f", value)

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
