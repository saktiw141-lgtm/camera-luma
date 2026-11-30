package com.luma.camera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Rule-of-thirds lines (same drawing as the UI kit's placeholder). */
@Composable
internal fun GridOverlay(modifier: Modifier = Modifier) {
    Box(modifier) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
            repeat(2) { Box(Modifier.fillMaxHeight().width(0.5.dp).background(Color.White.copy(alpha = 0.25f))) }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            repeat(2) { Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.25f))) }
        }
    }
}

/** Bottom scrim from the UI kit; keeps the controls legible over bright scenes. */
@Composable
internal fun BottomScrim(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(270.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA080A08))))
    )
}

/**
 * Transparent gesture layer over the preview:
 *  - tap            -> focus + metering at the tapped point
 *  - two-finger pinch -> real camera zoom
 *  - vertical drag while the focus ring is visible -> exposure compensation
 * Also draws the focus ring at the tapped point.
 */
@Composable
internal fun PreviewGestures(
    exposureSupported: Boolean,
    exposureEv: Float,
    onTapToFocus: (Offset) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onExposureDrag: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFocus by remember { mutableStateOf(false) }
    var focusPos by remember { mutableStateOf(Offset.Zero) }
    var focusTick by remember { mutableIntStateOf(0) }

    val tap by rememberUpdatedState(onTapToFocus)
    val pinch by rememberUpdatedState(onPinchZoom)
    val exposure by rememberUpdatedState(onExposureDrag)
    val exposureOn by rememberUpdatedState(exposureSupported)

    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            delay(1600)
            showFocus = false
        }
    }

    val ringSize = 86.dp
    val ringPx = with(LocalDensity.current) { ringSize.toPx() }

    Box(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    focusPos = offset
                    showFocus = true
                    focusTick++
                    tap(offset)
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (abs(zoom - 1f) > 0.001f) {
                        pinch(zoom)
                    } else if (showFocus && exposureOn && abs(pan.y) > 0f) {
                        focusTick++ // keep the ring alive while adjusting
                        exposure(-pan.y / 600f)
                    }
                }
            }
    ) {
        if (showFocus) {
            Box(
                Modifier
                    .offset { IntOffset((focusPos.x - ringPx / 2).roundToInt(), (focusPos.y - ringPx / 2).roundToInt()) }
                    .size(ringSize)
                    .border(1.5.dp, Color(0xCCFFFFFF), RoundedCornerShape(18.dp))
                    .padding(2.dp)
            ) {
                Text("＋", color = Color.White, fontSize = 30.sp, modifier = Modifier.align(Alignment.Center))
                if (exposureSupported && exposureEv != 0f) {
                    Text(
                        String.format("%+.1f EV", exposureEv),
                        color = Color(0xFFFFE08A),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                    )
                }
            }
        }
    }
}
