package com.luma.camera.gallery

import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.luma.camera.filters.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/** Memory-bounded bitmap cache shared by the thumbnail grid, viewer and camera thumbnail. */
internal object PhotoCache {
    private val cache = object : LruCache<String, ImageBitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            value.asAndroidBitmap().byteCount / 1024
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, value: ImageBitmap) { cache.put(key, value) }
}

/** Loads an upright, down-sampled bitmap for [uri] off the main thread. [rev] busts the cache. */
@Composable
fun rememberPhotoBitmap(uri: Uri?, maxSide: Int, rev: Int = 0): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, uri, maxSide, rev) {
        if (uri == null) {
            value = null
            return@produceState
        }
        val key = "$uri|$maxSide|$rev"
        val cached = PhotoCache.get(key)
        value = cached ?: withContext(Dispatchers.IO) {
            BitmapUtils.decodeUpright({ context.contentResolver.openInputStream(uri) }, maxSide)
                ?.asImageBitmap()
        }?.also { PhotoCache.put(key, it) }
    }
}

/** Same, for a private file (the kept original used by the intensity editor). */
@Composable
internal fun rememberFileBitmap(path: String?, maxSide: Int): State<ImageBitmap?> =
    produceState<ImageBitmap?>(null, path, maxSide) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            BitmapUtils.decodeUpright({ FileInputStream(File(path)) }, maxSide)?.asImageBitmap()
        }
    }
