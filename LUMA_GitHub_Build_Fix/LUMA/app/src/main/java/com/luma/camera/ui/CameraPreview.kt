package com.luma.camera.ui

import android.graphics.Paint
import android.view.View
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.luma.camera.camera.CameraManager
import com.luma.camera.camera.LensFacing
import com.luma.camera.filters.FilterEngine
import com.luma.camera.filters.FilterPreset

/**
 * Real CameraX preview. Replaces the UI kit's CameraPreviewPlaceholder.
 *
 * PreviewView runs in COMPATIBLE mode (TextureView) because a SurfaceView cannot be
 * colour-filtered. The selected look is applied as a GPU layer paint with the same colour
 * matrix that is used when the photo is saved.
 */
@Composable
fun CameraPreview(
    manager: CameraManager,
    lens: LensFacing,
    filter: FilterPreset,
    intensity: Float,
    filterEngine: FilterEngine,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                previewView = this
            }
        },
        update = { view ->
            if (filter.isIdentity || intensity <= 0.01f) {
                view.setLayerType(View.LAYER_TYPE_NONE, null)
            } else {
                val paint = Paint().apply { colorFilter = filterEngine.colorFilter(filter, intensity) }
                view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
        }
    )

    // (Re)bind whenever the lens changes or the view becomes available.
    LaunchedEffect(previewView, lens) {
        val view = previewView ?: return@LaunchedEffect
        manager.bind(lifecycleOwner, view)
    }

    DisposableEffect(Unit) {
        onDispose { manager.unbind() }
    }
}
