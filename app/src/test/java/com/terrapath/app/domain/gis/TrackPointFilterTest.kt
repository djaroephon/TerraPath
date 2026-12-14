package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackPointFilterTest {

    private val filter = TrackPointFilter(
        maxAccuracyMeters = 25f,
        minDisplacementMeters = 3.5
    )

    @Test
    fun rejectsPointWithPoorAccuracy() {
        val candidate = TrackPoint(
            trackId = 1,
            latitude = 5.4480,
            longitude = 95.6580,
            altitude = 1200.0,
            accuracy = 28.5f,
            speed = 1.0f,
            timestamp = 1000L
        )
        val decision = filter.evaluate(candidate, lastAccepted = null)
        assertTrue(decision is FilterDecision.Rejected)
    }

    @Test
    fun rejectsDuplicatePointArrivingTooQuickly() {
        val last = TrackPoint(
            trackId = 1,
            latitude = 5.448000,
            longitude = 95.658000,
            altitude = 1200.0,
            accuracy = 8f,
            speed = 1.0f,
            timestamp = 10_000L
        )
        val duplicate = last.copy(latitude = 5.448100, timestamp = 10_500L)
        assertTrue(filter.evaluate(duplicate, lastAccepted = last) is FilterDecision.Rejected)
    }

    @Test
    fun rejectsPointWithDisplacementBelowMinimum() {
        val last = TrackPoint(
            trackId = 1,
            latitude = 5.448000,
            longitude = 95.658000,
            altitude = 1200.0,
            accuracy = 8f,
            speed = 1.0f,
            timestamp = 1000L
        )
        val tooClose = last.copy(latitude = 5.448015, timestamp = 5000L)
        val decision = filter.evaluate(tooClose, lastAccepted = last)
        assertTrue(decision is FilterDecision.Rejected)
    }

    @Test
    fun acceptsAccuratePointMovedEnough() {
        val last = TrackPoint(
            trackId = 1,
            latitude = 5.448000,
            longitude = 95.658000,
            altitude = 1200.0,
            accuracy = 8f,
            speed = 1.2f,
            timestamp = 1000L
        )
        val moved = last.copy(latitude = 5.448100, accuracy = 7.5f, timestamp = 5000L)
        val decision = filter.evaluate(moved, lastAccepted = last)
        assertTrue(decision is FilterDecision.Accepted)
    }
}
