package com.terrapath.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Compresses CameraX captured waypoint photos to save storage space in offline mountain trips.
 */
@Singleton
class PhotoCompressionHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun createTempCaptureFile(): File {
        val dir = File(context.getExternalFilesDir("waypoints") ?: context.filesDir, "")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "wpt_${System.currentTimeMillis()}.jpg")
    }

    suspend fun compressInPlace(
        file: File,
        maxDimensionPx: Int = 1280,
        jpegQuality: Int = 75
    ): File = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext file

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val rawMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (rawMax / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@withContext file

        val scaled = if (max(bitmap.width, bitmap.height) > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / max(bitmap.width, bitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            ).also {
                if (it != bitmap) bitmap.recycle()
            }
        } else {
            bitmap
        }

        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        }
        scaled.recycle()
        file
    }
}
