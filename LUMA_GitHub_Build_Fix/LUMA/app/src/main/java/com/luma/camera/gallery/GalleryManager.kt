package com.luma.camera.gallery

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.luma.camera.filters.BitmapUtils
import com.luma.camera.filters.FilterEngine
import com.luma.camera.filters.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A filter applied to a saved photo, with the untouched original kept for re-editing. */
data class PhotoEdit(val filter: FilterPreset, val intensity: Float, val originalPath: String)

data class GalleryPhoto(val id: Long, val uri: Uri, val dateAdded: Long, val edit: PhotoEdit?)

/** Saves to / reads from MediaStore (Pictures/LUMA) and tracks editable originals. */
class GalleryManager(private val context: Context) {

    private val resolver = context.contentResolver
    private val editPrefs = context.getSharedPreferences("luma_edits", Context.MODE_PRIVATE)
    private val originalsDir = File(context.filesDir, "originals").apply { mkdirs() }

    // ---------------------------------------------------------------- saving

    /** Stores the JPEG [source] as-is (no re-encode). */
    fun saveFile(source: File): Uri? =
        insert { out -> FileInputStream(source).use { it.copyTo(out) } }

    fun saveBitmap(bitmap: Bitmap, quality: Int = 95): Uri? =
        insert { out -> check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) }

    /** Keeps the unfiltered JPEG privately so the filter intensity can be changed later. */
    fun keepOriginal(savedUri: Uri, original: File, filter: FilterPreset, intensity: Float) {
        runCatching {
            val id = ContentUris.parseId(savedUri)
            val target = File(originalsDir, "$id.jpg")
            original.copyTo(target, overwrite = true)
            putEdit(id, PhotoEdit(filter, intensity, target.absolutePath))
        }
    }

    @Suppress("DEPRECATION")
    private fun insert(writer: (OutputStream) -> Unit): Uri? {
        val name = "LUMA_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/$ALBUM")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    ALBUM
                ).apply { mkdirs() }
                put(MediaStore.Images.Media.DATA, File(dir, name).absolutePath)
            }
        }
        val uri: Uri = (try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (e: Exception) {
            null
        }) ?: return null

        return try {
            val stream = resolver.openOutputStream(uri) ?: error("No output stream")
            stream.use(writer)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    // ---------------------------------------------------------------- reading

    suspend fun listPhotos(): List<GalleryPhoto> = withContext(Dispatchers.IO) {
        val result = mutableListOf<GalleryPhoto>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED
        )
        try {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?",
                arrayOf(ALBUM),
                "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    result += GalleryPhoto(id, uri, c.getLong(dateCol), getEdit(id))
                }
            }
        } catch (e: Exception) {
            // Missing storage permission on legacy devices: show an empty gallery.
        }
        result
    }

    // ---------------------------------------------------------------- delete / share / edit

    suspend fun delete(photo: GalleryPhoto): Boolean = withContext(Dispatchers.IO) {
        val ok = try {
            resolver.delete(photo.uri, null, null) > 0
        } catch (e: Exception) {
            false // e.g. SecurityException for items owned by a previous install
        }
        if (ok) {
            photo.edit?.let { File(it.originalPath).delete() }
            editPrefs.edit().remove(photo.id.toString()).apply()
        }
        ok
    }

    fun shareIntent(photo: GalleryPhoto): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, photo.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Share photo")
    }

    /** Re-renders the saved photo from its kept original at a new filter [intensity]. */
    suspend fun reapply(photo: GalleryPhoto, intensity: Float, engine: FilterEngine): Boolean =
        withContext(Dispatchers.IO) {
            val edit = photo.edit ?: return@withContext false
            val file = File(edit.originalPath)
            if (!file.exists()) return@withContext false
            val decoded = BitmapUtils.decode(
                { FileInputStream(file) },
                BitmapUtils.MAX_PROCESSING_SIDE
            ) ?: return@withContext false
            val out = engine.apply(decoded.bitmap, edit.filter, intensity, decoded.orientation)
            decoded.bitmap.recycle()
            val ok = try {
                resolver.openOutputStream(photo.uri, "wt")?.use {
                    out.compress(Bitmap.CompressFormat.JPEG, 95, it)
                } ?: false
            } catch (e: Exception) {
                false
            }
            out.recycle()
            if (ok) putEdit(photo.id, edit.copy(intensity = intensity))
            ok
        }

    // ---------------------------------------------------------------- edit metadata

    private fun putEdit(id: Long, edit: PhotoEdit) {
        editPrefs.edit()
            .putString(id.toString(), "${edit.filter.name}|${edit.intensity}|${edit.originalPath}")
            .apply()
    }

    private fun getEdit(id: Long): PhotoEdit? {
        val raw = editPrefs.getString(id.toString(), null) ?: return null
        val parts = raw.split("|", limit = 3)
        if (parts.size < 3) return null
        val intensity = parts[1].toFloatOrNull() ?: return null
        if (!File(parts[2]).exists()) return null
        return PhotoEdit(FilterPreset.fromName(parts[0]), intensity, parts[2])
    }

    private companion object {
        const val ALBUM = "LUMA"
    }
}
