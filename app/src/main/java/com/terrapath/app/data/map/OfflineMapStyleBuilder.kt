package com.terrapath.app.data.map

import android.content.Context
import com.terrapath.app.domain.model.OfflineMapPack
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class BaseMapMode(val label: String) {
    VECTOR("Vektor"),
    TOPO("Topografi"),
    DARK("AMOLED Gelap")
}

sealed class MapStyleSpec {
    data class StyleUrl(val url: String) : MapStyleSpec()
    data class StyleJson(val json: String) : MapStyleSpec()
}

@Singleton
class OfflineMapStyleBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mbTilesLocalServer: MbTilesLocalServer
) {

    fun resolveStyleUrlForOfflineCache(mode: BaseMapMode): String = when (mode) {
        BaseMapMode.VECTOR -> STYLE_URL_OPENFREEMAP_LIBERTY
        BaseMapMode.DARK -> STYLE_URL_OPENFREEMAP_DARK
        BaseMapMode.TOPO -> ensureLocalTopoStyleFileUri()
    }

    fun buildOfflineFallbackStyleJson(): String = """
        {
          "version": 8,
          "name": "TerraPath Local Offline Canvas",
          "sources": {},
          "layers": [
            {
              "id": "offline-fallback-bg",
              "type": "background",
              "paint": {
                "background-color": "#0C1210"
              }
            }
          ]
        }
    """.trimIndent()

    fun buildStyle(
        activePack: OfflineMapPack?,
        baseMapMode: BaseMapMode = BaseMapMode.VECTOR
    ): MapStyleSpec {
        if (activePack != null && activePack.isCachedMapRegion) {
            val cachedMode = activePack.cachedStyleModeName
                ?.let { name -> BaseMapMode.entries.firstOrNull { it.name == name } }
                ?: baseMapMode
            return buildDefaultBaseStyle(cachedMode)
        }

        if (activePack != null && !activePack.isGpxTrail) {
            return when {
                activePack.isPmTiles -> MapStyleSpec.StyleJson(
                    buildVectorTopoStyleJson(
                        sourceJson = """
                            "topo_offline": {
                              "type": "vector",
                              "url": "pmtiles://file://${escapeJson(activePack.filePath)}"
                            }
                        """.trimIndent()
                    )
                )

                activePack.isMbTiles -> {
                    val started = mbTilesLocalServer.startForFile(activePack.filePath)
                    if (started == null) {
                        buildDefaultBaseStyle(baseMapMode)
                    } else {
                        val (port, meta) = started
                        val isRaster = meta.format in setOf("png", "jpg", "jpeg", "webp")
                        if (isRaster) {
                            MapStyleSpec.StyleJson(
                                buildRasterTopoStyleJson(
                                    tileUrl = "http://127.0.0.1:$port/tiles/{z}/{x}/{y}.${meta.format}",
                                    minZoom = meta.minZoom,
                                    maxZoom = meta.maxZoom
                                )
                            )
                        } else {
                            MapStyleSpec.StyleJson(
                                buildVectorTopoStyleJson(
                                    sourceJson = """
                                        "topo_offline": {
                                          "type": "vector",
                                          "tiles": ["http://127.0.0.1:$port/tiles/{z}/{x}/{y}.pbf"],
                                          "minzoom": ${meta.minZoom},
                                          "maxzoom": ${meta.maxZoom}
                                        }
                                    """.trimIndent()
                                )
                            )
                        }
                    }
                }

                else -> buildDefaultBaseStyle(baseMapMode)
            }
        }

        return buildDefaultBaseStyle(baseMapMode)
    }

    private fun buildDefaultBaseStyle(mode: BaseMapMode): MapStyleSpec = when (mode) {
        BaseMapMode.VECTOR -> MapStyleSpec.StyleUrl(STYLE_URL_OPENFREEMAP_LIBERTY)
        BaseMapMode.DARK -> MapStyleSpec.StyleUrl(STYLE_URL_OPENFREEMAP_DARK)
        BaseMapMode.TOPO -> MapStyleSpec.StyleUrl(ensureLocalTopoStyleFileUri())
    }

    private fun ensureLocalTopoStyleFileUri(): String {
        val dir = File(context.filesDir, "styles")
        if (!dir.exists()) dir.mkdirs()
        val styleFile = File(dir, "opentopomap_style.json")
        if (!styleFile.exists()) {
            styleFile.writeText(buildOpenTopoMapStyleJson(), Charsets.UTF_8)
        }
        return "file://${styleFile.absolutePath}"
    }

    private fun buildOpenTopoMapStyleJson(): String = """
        {
          "version": 8,
          "name": "TerraPath OpenTopoMap Contours",
          "sources": {
            "opentopomap": {
              "type": "raster",
              "tiles": [
                "https://a.tile.opentopomap.org/{z}/{x}/{y}.png",
                "https://b.tile.opentopomap.org/{z}/{x}/{y}.png",
                "https://c.tile.opentopomap.org/{z}/{x}/{y}.png"
              ],
              "tileSize": 256,
              "minzoom": 0,
              "maxzoom": 17
            }
          },
          "layers": [
            {
              "id": "amoled-bg",
              "type": "background",
              "paint": { "background-color": "#0A100D" }
            },
            {
              "id": "opentopomap-layer",
              "type": "raster",
              "source": "opentopomap",
              "minzoom": 0,
              "maxzoom": 18
            }
          ]
        }
    """.trimIndent()

    private fun buildRasterTopoStyleJson(
        tileUrl: String,
        minZoom: Int,
        maxZoom: Int
    ): String = """
        {
          "version": 8,
          "name": "TerraPath Offline Raster Topo",
          "sources": {
            "topo_raster": {
              "type": "raster",
              "tiles": ["$tileUrl"],
              "tileSize": 256,
              "minzoom": $minZoom,
              "maxzoom": $maxZoom
            }
          },
          "layers": [
            {
              "id": "amoled-bg",
              "type": "background",
              "paint": { "background-color": "#000000" }
            },
            {
              "id": "topo-raster-layer",
              "type": "raster",
              "source": "topo_raster",
              "paint": {
                "raster-brightness-max": 0.85,
                "raster-contrast": 0.15
              }
            }
          ]
        }
    """.trimIndent()

    private fun buildVectorTopoStyleJson(sourceJson: String): String = """
        {
          "version": 8,
          "name": "TerraPath Offline Vector Contours",
          "sources": {
            $sourceJson
          },
          "layers": [
            {
              "id": "amoled-bg",
              "type": "background",
              "paint": { "background-color": "#040806" }
            },
            {
              "id": "landcover-forest",
              "type": "fill",
              "source": "topo_offline",
              "source-layer": "landcover",
              "paint": {
                "fill-color": "#0B1E14",
                "fill-opacity": 0.7
              }
            },
            {
              "id": "water-bodies",
              "type": "fill",
              "source": "topo_offline",
              "source-layer": "water",
              "paint": {
                "fill-color": "#0C2D48"
              }
            },
            {
              "id": "waterway-rivers",
              "type": "line",
              "source": "topo_offline",
              "source-layer": "waterway",
              "paint": {
                "line-color": "#1E88E5",
                "line-width": 1.4
              }
            },
            {
              "id": "elevation-contours-minor",
              "type": "line",
              "source": "topo_offline",
              "source-layer": "contour",
              "paint": {
                "line-color": "#2E4738",
                "line-width": 0.8
              }
            },
            {
              "id": "elevation-contours-index",
              "type": "line",
              "source": "topo_offline",
              "source-layer": "contour",
              "filter": ["==", ["%", ["get", "ele"], 100], 0],
              "paint": {
                "line-color": "#4E7A61",
                "line-width": 1.6
              }
            },
            {
              "id": "hiking-paths",
              "type": "line",
              "source": "topo_offline",
              "source-layer": "transportation",
              "paint": {
                "line-color": "#A1887F",
                "line-width": 1.5,
                "line-dasharray": [2, 2]
              }
            }
          ]
        }
    """.trimIndent()

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    companion object {
        const val STYLE_URL_OPENFREEMAP_LIBERTY = "https://tiles.openfreemap.org/styles/liberty"
        const val STYLE_URL_OPENFREEMAP_DARK = "https://tiles.openfreemap.org/styles/dark"
    }
}
