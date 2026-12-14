package com.terrapath.app.ui.tracks

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terrapath.app.domain.gis.GeoMath
import com.terrapath.app.domain.model.Track
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackSummaryStats
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.repository.TrackRepository
import com.terrapath.app.domain.repository.WaypointRepository
import com.terrapath.app.service.RecordingSessionManager
import com.terrapath.app.util.GpxShareHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackDetailBreakdown(
    val track: Track,
    val points: List<TrackPoint>,
    val pointCount: Int,
    val waypoints: List<Waypoint>,
    val stats: TrackSummaryStats
)

@HiltViewModel
class TracksViewModel @Inject constructor(
    private val trackRepository: TrackRepository,
    private val waypointRepository: WaypointRepository,
    private val gpxShareHelper: GpxShareHelper,
    private val sessionManager: RecordingSessionManager
) : ViewModel() {

    val tracks: StateFlow<List<Track>> = trackRepository
        .observeAllTracks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedDetail = MutableStateFlow<TrackDetailBreakdown?>(null)
    val selectedDetail: StateFlow<TrackDetailBreakdown?> = _selectedDetail.asStateFlow()

    private val _shareIntent = MutableStateFlow<Intent?>(null)
    val shareIntent: StateFlow<Intent?> = _shareIntent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun loadTrackDetail(track: Track) {
        viewModelScope.launch {
            val points = trackRepository.getTrackPoints(track.id)
            val waypoints = waypointRepository.getWaypointsForTrack(track.id)
            val stats = GeoMath.computeStats(points)
            _selectedDetail.value = TrackDetailBreakdown(
                track = track,
                points = points,
                pointCount = points.size,
                waypoints = waypoints,
                stats = stats
            )
        }
    }

    fun dismissDetail() {
        _selectedDetail.value = null
    }

    fun exportAndShareGpx(track: Track) {
        viewModelScope.launch {
            runCatching {
                val points = trackRepository.getTrackPoints(track.id)
                val waypoints = waypointRepository.getWaypointsForTrack(track.id)
                val file = gpxShareHelper.exportTrackToGpxFile(track, points, waypoints)
                gpxShareHelper.buildShareGpxIntent(file, track.title)
            }.onSuccess { intent ->
                _shareIntent.value = intent
            }.onFailure { err ->
                _statusMessage.value = "Gagal mengekspor GPX: ${err.message}"
            }
        }
    }

    fun loadAsReferenceRoute(track: Track) {
        viewModelScope.launch {
            val points = trackRepository.getTrackPoints(track.id)
            val waypoints = waypointRepository.getWaypointsForTrack(track.id)
            val loaded = sessionManager.setReferenceRoute(
                name = track.title,
                points = points,
                waypoints = waypoints
            )
            _statusMessage.value = if (loaded) {
                "'${track.title}' dimuat ke Navigator di tab Peta."
            } else {
                "Jalur belum memiliki cukup titik GPS untuk dijadikan navigasi."
            }
        }
    }

    fun deleteTrack(trackId: Long) {
        viewModelScope.launch {
            trackRepository.deleteTrack(trackId)
            if (_selectedDetail.value?.track?.id == trackId) {
                _selectedDetail.value = null
            }
            _statusMessage.value = "Riwayat pendakian dihapus."
        }
    }

    fun clearShareIntent() {
        _shareIntent.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
