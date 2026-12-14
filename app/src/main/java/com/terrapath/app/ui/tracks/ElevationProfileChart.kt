package com.terrapath.app.ui.tracks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.terrapath.app.domain.gis.GeoMath
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.ui.theme.ObsidianBorder
import com.terrapath.app.ui.theme.ObsidianSurface
import com.terrapath.app.ui.theme.TextMuted
import com.terrapath.app.ui.theme.TextSecondary
import com.terrapath.app.ui.theme.TopoEmerald
import com.terrapath.app.ui.theme.TrailAmber
import java.util.Locale

private data class ElevationSample(
    val distanceMeters: Double,
    val altitudeMeters: Double
)

@Composable
fun ElevationProfileChart(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier
) {
    val samples = remember(points) {
        if (points.isEmpty()) {
            emptyList()
        } else {
            val list = ArrayList<ElevationSample>(points.size)
            var cumDist = 0.0
            list.add(ElevationSample(0.0, points.first().altitude))
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                cumDist += GeoMath.haversineDistanceMeters(
                    prev.latitude, prev.longitude,
                    curr.latitude, curr.longitude
                )
                list.add(ElevationSample(cumDist, curr.altitude))
            }
            list
        }
    }

    if (samples.size < 2) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "Grafik profil elevasi membutuhkan minimal 2 titik GPS.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.padding(12.dp)
            )
        }
        return
    }

    val minAlt = samples.minOf { it.altitudeMeters }
    val maxAlt = samples.maxOf { it.altitudeMeters }
    val altRange = (maxAlt - minAlt).coerceAtLeast(10.0)
    val totalDist = samples.last().distanceMeters.coerceAtLeast(1.0)
    val peakIndex = samples.indices.maxByOrNull { samples[it].altitudeMeters } ?: 0

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Profil Elevasi",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Puncak ${maxAlt.toInt()} mdpl",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TrailAmber
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val padTop = 10.dp.toPx()
                val padBottom = 8.dp.toPx()
                val chartHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val chartWidth = size.width.coerceAtLeast(1f)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (step in 0..2) {
                    val y = padTop + chartHeight * (step / 2f)
                    drawLine(
                        color = Color(0xFF2B4036),
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                val linePath = Path()
                val fillPath = Path()
                var peakOffset = Offset.Zero

                samples.forEachIndexed { index, sample ->
                    val x = ((sample.distanceMeters / totalDist).toFloat() * chartWidth)
                        .coerceIn(0f, chartWidth)
                    val normalizedAlt = ((sample.altitudeMeters - minAlt) / altRange).toFloat()
                        .coerceIn(0f, 1f)
                    val y = padTop + chartHeight * (1f - normalizedAlt)

                    if (index == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, padTop + chartHeight)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }

                    if (index == peakIndex) {
                        peakOffset = Offset(x, y)
                    }
                }

                fillPath.lineTo(chartWidth, padTop + chartHeight)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            TopoEmerald.copy(alpha = 0.35f),
                            TopoEmerald.copy(alpha = 0.02f)
                        ),
                        startY = padTop,
                        endY = padTop + chartHeight
                    )
                )

                drawPath(
                    path = linePath,
                    color = TopoEmerald,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = peakOffset
                )
                drawCircle(
                    color = TrailAmber,
                    radius = 3.5.dp.toPx(),
                    center = peakOffset
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0 km • ${minAlt.toInt()} mdpl",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = String.format(Locale.US, "%.2f km", totalDist / 1000.0),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}
