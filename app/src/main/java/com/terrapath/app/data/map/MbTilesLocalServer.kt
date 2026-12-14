package com.terrapath.app.data.map

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import javax.inject.Inject
import javax.inject.Singleton

data class MbTilesMetadata(
    val format: String = "pbf",
    val minZoom: Int = 0,
    val maxZoom: Int = 15,
    val bounds: List<Double>? = null
)

/**
 * Lightweight zero-dependency loopback HTTP tile server (127.0.0.1) that reads
 * SQLite .mbtiles packages directly from offline storage and serves XYZ vector/raster
 * tiles to MapLibre Native Android SDK without needing network connectivity.
 */
@Singleton
class MbTilesLocalServer @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var database: SQLiteDatabase? = null
    private var currentFilePath: String? = null
    private var cachedMetadata: MbTilesMetadata = MbTilesMetadata()

    val port: Int
        get() = serverSocket?.localPort ?: -1

    @Synchronized
    fun startForFile(mbtilesPath: String): Pair<Int, MbTilesMetadata>? {
        val file = File(mbtilesPath)
        if (!file.exists()) return null

        if (currentFilePath == mbtilesPath && serverSocket != null && database?.isOpen == true) {
            return port to cachedMetadata
        }

        stop()

        return runCatching {
            val db = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            database = db
            currentFilePath = mbtilesPath
            cachedMetadata = readMetadata(db)

            val socket = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket

            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }
            socket.localPort to cachedMetadata
        }.getOrNull()
    }

    @Synchronized
    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { database?.close() }
        database = null
        currentFilePath = null
    }

    fun inspectBounds(mbtilesPath: String): List<Double>? {
        val file = File(mbtilesPath)
        if (!file.exists()) return null
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                readMetadata(db).bounds
            }
        }.getOrNull()
    }

    private fun readMetadata(db: SQLiteDatabase): MbTilesMetadata {
        val map = mutableMapOf<String, String>()
        runCatching {
            db.rawQuery("SELECT name, value FROM metadata", null).use { cursor ->
                while (cursor.moveToNext()) {
                    map[cursor.getString(0)] = cursor.getString(1)
                }
            }
        }
        val bounds = map["bounds"]
            ?.split(",")
            ?.mapNotNull { it.trim().toDoubleOrNull() }
            ?.takeIf { it.size == 4 }

        return MbTilesMetadata(
            format = map["format"]?.lowercase() ?: "pbf",
            minZoom = map["minzoom"]?.toIntOrNull() ?: 0,
            maxZoom = map["maxzoom"]?.toIntOrNull() ?: 15,
            bounds = bounds
        )
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val path = parts[1].substringBefore("?")

            val regex = Regex("^/tiles/(\\d+)/(\\d+)/(\\d+)\\.[a-zA-Z0-9]+$")
            val match = regex.matchEntire(path)
            val out = client.getOutputStream()

            if (match == null) {
                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                out.flush()
                return
            }

            val z = match.groupValues[1].toInt()
            val x = match.groupValues[2].toInt()
            val xyzY = match.groupValues[3].toInt()
            val tmsY = (1 shl z) - 1 - xyzY

            val tileBytes = queryTile(z, x, tmsY)
            if (tileBytes == null || tileBytes.isEmpty()) {
                out.write("HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                out.flush()
                return
            }

            val isGzip = tileBytes.size >= 2 &&
                tileBytes[0] == 0x1F.toByte() &&
                tileBytes[1] == 0x8B.toByte()

            val contentType = when (cachedMetadata.format) {
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                else -> "application/x-protobuf"
            }

            val headers = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: $contentType\r\n")
                if (isGzip) append("Content-Encoding: gzip\r\n")
                append("Content-Length: ${tileBytes.size}\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray())
            out.write(tileBytes)
            out.flush()
        }
    }

    private fun queryTile(z: Int, x: Int, tmsY: Int): ByteArray? {
        val db = database ?: return null
        if (!db.isOpen) return null
        return runCatching {
            db.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ? LIMIT 1",
                arrayOf(z.toString(), x.toString(), tmsY.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getBlob(0) else null
            }
        }.getOrNull()
    }
}
