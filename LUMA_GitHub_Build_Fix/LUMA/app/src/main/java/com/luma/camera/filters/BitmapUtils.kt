package com.luma.camera.filters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.media.ExifInterface
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

object BitmapUtils {

    /**
     * Longest side (px) used when decoding for filtering. Sensors above ~19 MP are decoded at
     * half size (inSampleSize) to keep peak memory bounded on low-RAM devices.
     */
    const val MAX_PROCESSING_SIDE = 4608

    class Decoded(val bitmap: Bitmap, val orientation: Int)

    class OrientedTransform(val matrix: Matrix, val width: Int, val height: Int)

    /** Decodes with a power-of-two sample size so the longest side is <= [maxSide]. */
    fun decode(open: () -> InputStream?, maxSide: Int): Decoded? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = open() ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = open()?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        val orientation = open()?.use {
            runCatching {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        return Decoded(bitmap, orientation)
    }

    /** Decodes and physically rotates/flips according to EXIF (for on-screen display). */
    fun decodeUpright(open: () -> InputStream?, maxSide: Int): Bitmap? {
        val decoded = decode(open, maxSide) ?: return null
        if (decoded.orientation == ExifInterface.ORIENTATION_NORMAL ||
            decoded.orientation == ExifInterface.ORIENTATION_UNDEFINED
        ) return decoded.bitmap
        val t = orientedTransform(decoded.bitmap.width, decoded.bitmap.height, decoded.orientation)
        val out = Bitmap.createBitmap(t.width, t.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(out).drawBitmap(decoded.bitmap, t.matrix, null)
        decoded.bitmap.recycle()
        return out
    }

    /** Matrix that maps a raw bitmap to its upright orientation, plus the resulting size. */
    fun orientedTransform(width: Int, height: Int, orientation: Int): OrientedTransform {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                m.setRotate(180f); m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.setRotate(90f); m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.setRotate(-90f); m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(-90f)
            else -> Unit
        }
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        m.mapRect(rect)
        m.postTranslate(-rect.left, -rect.top)
        return OrientedTransform(m, rect.width().roundToInt(), rect.height().roundToInt())
    }
}
