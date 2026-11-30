package com.luma.camera.camera

import android.content.Context
import android.net.Uri
import com.luma.camera.filters.FilterEngine
import com.luma.camera.filters.FilterPreset
import com.luma.camera.gallery.GalleryManager
import com.luma.camera.settings.CameraSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Facade between the Compose UI and the camera/filter/gallery layers.
 * The UI observes the exposed StateFlows and calls the intent functions below.
 */
class CameraController(appContext: Context) {

    val settings = CameraSettings(appContext)
    val filterEngine = FilterEngine()
    val gallery = GalleryManager(appContext)
    val manager = CameraManager(appContext)
    private val capture = CameraCapture(appContext, manager, filterEngine, gallery)

    val cameraState: StateFlow<CameraState> = manager.state
    val selectedFilter: StateFlow<FilterPreset> = settings.filter
    val filterIntensity: StateFlow<Float> = settings.intensity
    val gridEnabled: StateFlow<Boolean> = settings.gridEnabled

    private val _lastPhotoUri = MutableStateFlow<Uri?>(null)
    val lastPhotoUri: StateFlow<Uri?> = _lastPhotoUri.asStateFlow()

    suspend fun refreshLastPhoto() {
        _lastPhotoUri.value = gallery.listPhotos().firstOrNull()?.uri
    }

    // --- UI intents
    fun selectFilter(preset: FilterPreset) = settings.setFilter(preset)
    fun setFilterIntensity(value: Float) = settings.setIntensity(value)
    fun toggleGrid() = settings.setGridEnabled(!settings.gridEnabled.value)
    fun cycleFlash() = manager.cycleFlash()
    fun switchCamera() = manager.switchLens()

    fun quickZoom(scope: CoroutineScope, target: Float) = manager.animateZoomTo(scope, target)
    fun sliderZoom(ratio: Float) = manager.setZoomImmediate(ratio)
    fun pinchZoom(factor: Float) = manager.setZoomImmediate(cameraState.value.zoomRatio * factor)

    fun tapToFocus(x: Float, y: Float) = manager.focusAt(x, y)
    fun dragExposure(delta: Float) = manager.adjustExposure(delta)

    /** Returns true when a photo was written to MediaStore. */
    suspend fun capturePhoto(): Boolean {
        val s = cameraState.value
        if (s.isCapturing || !s.isBound) return false
        manager.setCapturing(true)
        return try {
            val uri = capture.captureAndSave(
                filter = selectedFilter.value,
                intensity = filterIntensity.value,
                keepOriginal = settings.keepOriginals.value
            )
            if (uri != null) _lastPhotoUri.value = uri
            uri != null
        } catch (e: Exception) {
            false
        } finally {
            manager.setCapturing(false)
        }
    }
}
