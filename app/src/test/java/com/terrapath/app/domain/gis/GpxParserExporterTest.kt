package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackStatus
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.model.WaypointCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class GpxParserExporterTest {

    @Test
    fun exportAndParseRoundTripPreservesTrackPointsAndWaypoints() {
        val track = Track(
            id = 7L,
            title = "Ekspedisi Goh Leumo",
            mountainName = "Gunung Goh Leumo",
            startTime = 1_700_000_000_000L,
            status = TrackStatus.COMPLETED
        )
        val points = listOf(
            TrackPoint(trackId = 7L, latitude = 5.2600, longitude = 95.3900, altitude = 450.5, accuracy = 6f, speed = 1f, timestamp = 1_700_000_000_000L),
            TrackPoint(trackId = 7L, latitude = 5.2650, longitude = 95.3950, altitude = 620.0, accuracy = 5f, speed = 1f, timestamp = 1_700_000_300_000L)
        )
        val waypoints = listOf(
            Waypoint(
                trackId = 7L,
                title = "Sumber Air Pos 1",
                category = WaypointCategory.SUMBER_AIR,
                notes = "Debit deras & jernih",
                latitude = 5.2625,
                longitude = 95.3925,
                altitude = 530.0,
                timestamp = 1_700_000_150_000L
            )
        )

        val xml = GpxParserExporter.exportToGpxXml(track, points, waypoints)
        assertTrue(xml.contains("<gpx version=\"1.1\""))
        assertTrue(xml.contains("Sumber Air Pos 1"))

        val parsed = GpxParserExporter.parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        assertEquals("Ekspedisi Goh Leumo", parsed.name)
        assertEquals(2, parsed.trackPoints.size)
        assertEquals(5.2600, parsed.trackPoints[0].latitude, 0.00001)
        assertEquals(620.0, parsed.trackPoints[1].altitude, 0.1)
        assertEquals(1, parsed.waypoints.size)
        assertEquals(WaypointCategory.SUMBER_AIR, parsed.waypoints[0].category)
        assertEquals("Debit deras & jernih", parsed.waypoints[0].notes)
    }
}
