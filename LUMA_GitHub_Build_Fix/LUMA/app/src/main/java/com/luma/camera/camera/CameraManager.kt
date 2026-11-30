package com.luma.camera.camera

import android.content.Context
import android.view.OrientationEventListener
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Owns everything CameraX: provider, use cases, zoom, focus, exposure, flash and capture.
 * Exposes a CameraX-free [CameraState] so the UI never touches CameraX types.
 */
class CameraManager(private val context: Context) {

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var previewView: PreviewView? = null
    private var zoomJob: Job? = null

    private var zoomLive: LiveData<ZoomState>? = null
    private val zoomObserver = Observer<ZoomState> { z ->
        _state.update {
            it.copy(zoomRatio = z.zoomRatio, minZoom = z.minZoomRatio, maxZoom = z.maxZoomRatio)
        }
    }

    private var evMin = 0
    private var evMax = 0
    private var evStep = 0f
    private var evIndex = 0

    /** Keeps captured photos upright even though the UI is locked to portrait. */
    private val orientationListener = object : OrientationEventListener(context) {
        override fun onOrientationChanged(orientation: Int) {
            if (orientation == ORIENTATION_UNKNOWN) return
            imageCapture?.targetRotation = when (orientation) {
                in 45..134 -> Surface.ROTATION_270
                in 135..224 -> Surface.ROTATION_180
                in 225..314 -> Surface.ROTATION_90
                else -> Surface.ROTATION_0
            }
        }
    }

    // ---------------------------------------------------------------- binding

    suspend fun bind(owner: LifecycleOwner, view: PreviewView) {
        previewView = view
        val p = provider ?: ProcessCameraProvider.getInstance(context).await().also { provider = it }

        val hasBack = safeHasCamera(p, CameraSelector.DEFAULT_BACK_CAMERA)
        val hasFront = safeHasCamera(p, CameraSelector.DEFAULT_FRONT_CAMERA)
        var lens = _state.value.lens
        if (lens == LensFacing.BACK && !hasBack && hasFront) lens = LensFacing.FRONT
        if (lens == LensFacing.FRONT && !hasFront && hasBack) lens = LensFacing.BACK
        if (!hasBack && !hasFront) return

        val selector = CameraSelector.Builder()
            .requireLensFacing(
                if (lens == LensFacing.FRONT) CameraSelector.LENS_FACING_FRONT
                else CameraSelector.LENS_FACING_BACK
            )
            .build()

        val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(_state.value.flash.toCameraX())
            .build()

        zoomJob?.cancel()
        zoomLive?.removeObserver(zoomObserver)
        p.unbindAll()
        val cam = p.bindToLifecycle(owner, selector, preview, capture)

        camera = cam
        imageCapture = capture
        orientationListener.enable()

        zoomLive = cam.cameraInfo.zoomState.also { it.observe(owner, zoomObserver) }

        val exposure = cam.cameraInfo.exposureState
        evMin = exposure.exposureCompensationRange.lower
        evMax = exposure.exposureCompensationRange.upper
        evStep = exposure.exposureCompensationStep.toFloat()
        evIndex = 0

        _state.update {
            it.copy(
                lens = lens,
                hasFlash = cam.cameraInfo.hasFlashUnit(),
                exposureSupported = exposure.isExposureCompensationSupported && evMax > evMin,
                exposureFraction = 0f,
                exposureEv = 0f,
                canSwitchCamera = hasBack && hasFront,
                isBound = true
            )
        }

        // Always start at 1x (multi-lens devices may report a minimum below 1).
        val zoom = cam.cameraInfo.zoomState.value
        if (zoom != null) {
            val start = 1f.coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio)
            cam.cameraControl.setZoomRatio(start)
        }
    }

    fun unbind() {
        zoomJob?.cancel()
        zoomLive?.removeObserver(zoomObserver)
        zoomLive = null
        orientationListener.disable()
        provider?.unbindAll()
        camera = null
        imageCapture = null
        previewView = null
        _state.update { it.copy(isBound = false) }
    }

    private fun safeHasCamera(p: ProcessCameraProvider, selector: CameraSelector): Boolean =
        try { p.hasCamera(selector) } catch (e: Exception) { false }

    // ---------------------------------------------------------------- lens / flash

    fun switchLens() {
        if (!_state.value.canSwitchCamera) return
        _state.update {
            it.copy(lens = if (it.lens == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK)
        }
    }

    fun cycleFlash() {
        val s = _state.value
        if (!s.hasFlash) return
        val next = when (s.flash) {
            FlashSetting.AUTO -> FlashSetting.ON
            FlashSetting.ON -> FlashSetting.OFF
            FlashSetting.OFF -> FlashSetting.AUTO
        }
        imageCapture?.flashMode = next.toCameraX()
        _state.update { it.copy(flash = next) }
    }

    private fun FlashSetting.toCameraX(): Int = when (this) {
        FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
        FlashSetting.OFF -> ImageCapture.FLASH_MODE_OFF
    }

    // ---------------------------------------------------------------- zoom

    /** Direct (un-animated) zoom for slider dragging and pinch. Controls the real camera. */
    fun setZoomImmediate(ratio: Float) {
        val cam = camera ?: return
        zoomJob?.cancel()
        val s = _state.value
        cam.cameraControl.setZoomRatio(ratio.coerceIn(s.minZoom, s.maxZoom))
    }

    /**
     * Animated zoom for the quick-zoom chips. Interpolates in the log domain so 0.5x→1x and
     * 1x→2x feel equally fast. [scope] must carry a MonotonicFrameClock (a Compose scope).
     */
    fun animateZoomTo(scope: CoroutineScope, target: Float) {
        val cam = camera ?: return
        val s = _state.value
        val to = target.coerceIn(s.minZoom, s.maxZoom)
        val from = s.zoomRatio.coerceAtLeast(0.01f)
        zoomJob?.cancel()
        zoomJob = scope.launch {
            animate(
                initialValue = ln(from),
                targetValue = ln(to),
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            ) { value, _ ->
                cam.cameraControl.setZoomRatio(exp(value).coerceIn(s.minZoom, s.maxZoom))
            }
        }
    }

    // ---------------------------------------------------------------- focus / exposure

    fun focusAt(x: Float, y: Float) {
        val cam = camera ?: return
        val view = previewView ?: return
        val point = view.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).setAutoCancelDuration(4, TimeUnit.SECONDS).build()
        if (cam.cameraInfo.isFocusMeteringSupported(action)) {
            cam.cameraControl.startFocusAndMetering(action)
        }
        resetExposure()
    }

    /** Adds [delta] (fraction of the EV range, -1..1) to the current exposure compensation. */
    fun adjustExposure(delta: Float) {
        setExposureFraction(_state.value.exposureFraction + delta)
    }

    private fun resetExposure() {
        if (evIndex != 0) setExposureFraction(0f)
    }

    private fun setExposureFraction(fraction: Float) {
        val cam = camera ?: return
        if (!_state.value.exposureSupported) return
        val f = fraction.coerceIn(-1f, 1f)
        val index = (if (f >= 0f) f * evMax else f * -evMin).roundToInt().coerceIn(evMin, evMax)
        if (index != evIndex) {
            evIndex = index
            cam.cameraControl.setExposureCompensationIndex(index)
        }
        _state.update { it.copy(exposureFraction = f, exposureEv = index * evStep) }
    }

    // ---------------------------------------------------------------- capture

    fun setCapturing(value: Boolean) = _state.update { it.copy(isCapturing = value) }

    /** Captures a full-resolution JPEG into [file]. Front shots are mirrored to match the preview. */
    suspend fun takePicture(file: File) {
        val capture = imageCapture ?: throw IllegalStateException("Camera is not ready")
        val metadata = ImageCapture.Metadata().apply {
            isReversedHorizontal = _state.value.lens == LensFacing.FRONT
        }
        val options = ImageCapture.OutputFileOptions.Builder(file).setMetadata(metadata).build()
        suspendCancellableCoroutine<Unit> { cont ->
            capture.takePicture(
                options,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        cont.resume(Unit)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        cont.resumeWithException(exception)
                    }
                }
            )
        }
    }
}
