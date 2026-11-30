package com.luma.camera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

private val QuickZooms = listOf(0.5f, 1f, 2f, 3f)

/** The slider never exceeds this ratio even on 30x+ devices, to keep it usable. */
private const val SliderMaxZoom = 10f

private fun zoomLabel(zoom: Float): String =
    if (zoom == zoom.toInt().toFloat()) "${zoom.toInt()}x" else "${zoom}x"

/**
 * Quick-zoom chips + slider. Ranges come from the real camera: chips outside the device's
 * zoom range are dimmed and disabled (e.g. 0.5x on phones without an ultrawide lens).
 * The slider is logarithmic so each part of the range gets a comfortable amount of travel.
 */
@Composable
internal fun ZoomControl(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomSelected: (Float) -> Unit,
    onSliderChanged: (Float) -> Unit
) {
    val sliderMax = minOf(maxZoom, SliderMaxZoom)
    val sliderUsable = sliderMax / minZoom > 1.05f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Glass)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            QuickZooms.forEach { zoom ->
                val selected = abs(zoomRatio - zoom) < 0.06f
                val available = zoom >= minZoom - 0.01f && zoom <= maxZoom + 0.01f
                Box(
                    modifier = Modifier
                        .alpha(if (available) 1f else 0.35f)
                        .clip(CircleShape)
                        .background(if (selected) Color(0xCCFFFFFF) else Color.Transparent)
                        .clickable(enabled = available) { onZoomSelected(zoom) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        zoomLabel(zoom),
                        color = if (selected) Ink else SoftWhite,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))

        // Log-domain slider position (0..1) <-> real zoom ratio.
        val span = if (sliderUsable) ln(sliderMax / minZoom) else 1f
        val position = if (sliderUsable) {
            (ln(zoomRatio.coerceIn(minZoom, sliderMax) / minZoom) / span).coerceIn(0f, 1f)
        } else 0f

        Slider(
            value = position,
            onValueChange = { t -> onSliderChanged(minZoom * exp(t * span)) },
            enabled = sliderUsable,
            valueRange = 0f..1f,
            modifier = Modifier.width(220.dp),
            colors = SliderDefaults.colors(
                thumbColor = SoftWhite,
                activeTrackColor = SoftWhite,
                inactiveTrackColor = Color(0x66FFFFFF),
                disabledThumbColor = SoftWhite.copy(alpha = 0.5f),
                disabledActiveTrackColor = SoftWhite.copy(alpha = 0.5f),
                disabledInactiveTrackColor = Color(0x33FFFFFF)
            )
        )
    }
}
