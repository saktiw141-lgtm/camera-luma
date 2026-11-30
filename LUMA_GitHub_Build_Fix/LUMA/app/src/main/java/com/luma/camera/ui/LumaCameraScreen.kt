package com.luma.camera.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.luma.camera.camera.CameraState
import com.luma.camera.filters.FilterPreset
import kotlinx.coroutines.delay

/**
 * LUMA camera screen: the supplied UI kit layout, now driven entirely by hoisted state.
 * No CameraX types appear here; the real preview is injected through [preview].
 */
@Composable
fun LumaCameraScreen(
    state: CameraState,
    selectedFilter: FilterPreset,
    filterIntensity: Float,
    gridEnabled: Boolean,
    lastPhoto: ImageBitmap?,
    preview: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onCaptureClick: () -> Unit = {},
    onGalleryClick: () -> Unit = {},
    onSwitchCameraClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onFlashClick: () -> Unit = {},
    onGridClick: () -> Unit = {},
    onZoomSelected: (Float) -> Unit = {},
    onZoomSliderChanged: (Float) -> Unit = {},
    onPinchZoom: (Float) -> Unit = {},
    onTapToFocus: (Offset) -> Unit = {},
    onExposureDrag: (Float) -> Unit = {},
    onFilterSelected: (FilterPreset) -> Unit = {},
    onIntensityChanged: (Float) -> Unit = {}
) {
    var shutterFlash by remember { mutableStateOf(false) }
    val flashAlpha by animateFloatAsState(if (shutterFlash) 0.45f else 0f, label = "shutterFlash")
    LaunchedEffect(shutterFlash) {
        if (shutterFlash) {
            delay(90)
            shutterFlash = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Ink)
    ) {
        // 1. Fullscreen live preview
        preview(Modifier.fillMaxSize())

        // 2. Grid + legibility scrim
        if (gridEnabled) GridOverlay(Modifier.fillMaxSize())
        BottomScrim(Modifier.align(Alignment.BottomCenter))

        // 3. Gestures (focus / pinch zoom / exposure) + focus ring
        PreviewGestures(
            exposureSupported = state.exposureSupported,
            exposureEv = state.exposureEv,
            onTapToFocus = onTapToFocus,
            onPinchZoom = onPinchZoom,
            onExposureDrag = onExposureDrag,
            modifier = Modifier.fillMaxSize()
        )

        // 4. Shutter flash feedback
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flashAlpha)))

        // 5. Glass controls (unchanged placement)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TopControls(
                flash = state.flash,
                hasFlash = state.hasFlash,
                gridEnabled = gridEnabled,
                onFlash = onFlashClick,
                onGrid = onGridClick,
                onSettings = onSettingsClick
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZoomControl(
                    zoomRatio = state.zoomRatio,
                    minZoom = state.minZoom,
                    maxZoom = state.maxZoom,
                    onZoomSelected = onZoomSelected,
                    onSliderChanged = onZoomSliderChanged
                )

                Spacer(Modifier.height(16.dp))

                FilterPanel(
                    selected = selectedFilter,
                    intensity = filterIntensity,
                    onSelect = onFilterSelected,
                    onIntensityChanged = onIntensityChanged
                )

                Spacer(Modifier.height(20.dp))

                BottomControls(
                    lastPhoto = lastPhoto,
                    shutterEnabled = state.isBound && !state.isCapturing,
                    canSwitchCamera = state.canSwitchCamera,
                    onGallery = onGalleryClick,
                    onCapture = {
                        shutterFlash = true
                        onCaptureClick()
                    },
                    onSwitch = onSwitchCameraClick
                )
            }
        }
    }
}
