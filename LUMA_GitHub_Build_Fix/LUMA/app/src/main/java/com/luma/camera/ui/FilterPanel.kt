package com.luma.camera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luma.camera.filters.FilterPreset
import kotlin.math.roundToInt

/** Thumbnail tint per look (values from the supplied UI kit). */
private fun tintFor(preset: FilterPreset): Color = when (preset) {
    FilterPreset.ORIGINAL -> Color(0x00FFFFFF)
    FilterPreset.CINEMA -> Color(0xFFB78B65)
    FilterPreset.PORTRA -> Color(0xFFE4B98B)
    FilterPreset.CHROME -> Color(0xFF6F8CA8)
    FilterPreset.VINTAGE -> Color(0xFFB78A55)
    FilterPreset.MONO -> Color(0xFF777777)
    FilterPreset.FADE -> Color(0xFFB6B4A7)
}

/**
 * Horizontal filter carousel (layout identical to the UI kit). When a look other than
 * Original is selected, a slim intensity slider appears inside the same glass capsule.
 */
@Composable
internal fun FilterPanel(
    selected: FilterPreset,
    intensity: Float,
    onSelect: (FilterPreset) -> Unit,
    onIntensityChanged: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Glass)
            .animateContentSize()
    ) {
        LazyRow(
            modifier = Modifier.padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            contentPadding = PaddingValues(horizontal = 9.dp)
        ) {
            items(FilterPreset.entries) { preset ->
                val isSelected = preset == selected
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (isSelected) Color(0x33FFFFFF) else Color.Transparent)
                        .clickable { onSelect(preset) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(57.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        tintFor(preset).copy(
                                            alpha = if (preset == FilterPreset.ORIGINAL) 0.08f else 0.62f
                                        ),
                                        Color(0xFF46505A),
                                        Color(0xFF202A25)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            when (preset) {
                                FilterPreset.MONO -> "B&W"
                                FilterPreset.ORIGINAL -> "O"
                                else -> "L"
                            },
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        preset.label,
                        color = if (isSelected) Color.White else MutedWhite,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedVisibility(visible = !selected.isIdentity) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("INTENSITY", color = MutedWhite, fontSize = 10.sp, letterSpacing = 1.sp)
                Slider(
                    value = intensity,
                    onValueChange = onIntensityChanged,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = SoftWhite,
                        activeTrackColor = SoftWhite,
                        inactiveTrackColor = Color(0x66FFFFFF)
                    )
                )
                Text(
                    "${(intensity * 100).roundToInt()}",
                    color = SoftWhite,
                    fontSize = 11.sp,
                    modifier = Modifier.width(26.dp)
                )
            }
        }
    }
}
