package com.luma.camera.camera

import android.content.Context
import android.net.Uri
import com.luma.camera.filters.BitmapUtils
import com.luma.camera.filters.FilterEngine
import com.luma.camera.filters.FilterPreset
import com.luma.camera.gallery.GalleryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * Capture pipeline: CameraX JPEG -> (optional filter) -> MediaStore.
 *
 * With the Original look the camera's JPEG is stored untouched (no re-encode, EXIF kept).
 * With any other look the JPEG is decoded, colour-processed, and saved as a new JPEG
 * (quality 95); the untouched original can be kept privately for later intensity editing.
 */
class CameraCapture(
    private val context: Context,
    private val manager: CameraManager,
    private val engine: FilterEngine,
    private val gallery: GalleryManager
) {
    suspend fun captureAndSave(
        filter: FilterPreset,
        intensity: Float,
        keepOriginal: Boolean
    ): Uri? {
        val temp = File(context.cacheDir, "capture_${System.nanoTime()}.jpg")
        try {
            manager.takePicture(temp)
            return withContext(Dispatchers.IO) {
                if (filter.isIdentity || intensity <= 0.01f) {
                    gallery.saveFile(temp)
                } else {
                    val decoded = BitmapUtils.decode(
                        { FileInputStream(temp) },
                        BitmapUtils.MAX_PROCESSING_SIDE
                    ) ?: return@withContext null
                    val out = engine.apply(decoded.bitmap, filter, intensity, decoded.orientation)
                    decoded.bitmap.recycle()
                    val uri = gallery.saveBitmap(out)
                    out.recycle()
                    if (uri != null && keepOriginal) {
                        gallery.keepOriginal(uri, temp, filter, intensity)
                    }
                    uri
                }
            }
        } finally {
            temp.delete()
        }
    }
}
