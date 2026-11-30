package com.luma.camera.camera

enum class LensFacing { BACK, FRONT }

enum class FlashSetting { AUTO, ON, OFF }

/** Plain, CameraX-free snapshot of the camera for the UI layer. */
data class CameraState(
    val lens: LensFacing = LensFacing.BACK,
    val flash: FlashSetting = FlashSetting.AUTO,
    val hasFlash: Boolean = false,
    val zoomRatio: Float = 1f,
    val minZoom: Float = 1f,
    val maxZoom: Float = 1f,
    val exposureSupported: Boolean = false,
    /** -1..1 across the device's exposure compensation range. */
    val exposureFraction: Float = 0f,
    val exposureEv: Float = 0f,
    val canSwitchCamera: Boolean = false,
    val isBound: Boolean = false,
    val isCapturing: Boolean = false
)
