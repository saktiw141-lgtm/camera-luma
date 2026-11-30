package com.luma.camera.filters

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.ExifInterface

/**
 * Applies a [FilterPreset] to bitmaps. The same colour matrices drive the live preview
 * (see ui/CameraPreview.kt), so what is shown is what is saved.
 */
class FilterEngine {

    fun colorFilter(preset: FilterPreset, intensity: Float): ColorMatrixColorFilter =
        ColorMatrixColorFilter(preset.matrix(intensity))

    /**
     * Returns a new, upright bitmap with the look applied in a single draw call
     * (rotation + colour transform together, so only one extra full-size bitmap is allocated).
     */
    fun apply(
        src: Bitmap,
        preset: FilterPreset,
        intensity: Float,
        exifOrientation: Int = ExifInterface.ORIENTATION_NORMAL
    ): Bitmap {
        val t = BitmapUtils.orientedTransform(src.width, src.height, exifOrientation)
        val out = Bitmap.createBitmap(t.width, t.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = colorFilter(preset, intensity)
        }
        Canvas(out).drawBitmap(src, t.matrix, paint)
        return out
    }
}
