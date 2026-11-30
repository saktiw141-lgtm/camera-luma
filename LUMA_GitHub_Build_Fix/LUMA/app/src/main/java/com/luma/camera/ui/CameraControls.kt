package com.luma.camera.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwitchCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luma.camera.camera.FlashSetting

@Composable
internal fun TopControls(
    flash: FlashSetting,
    hasFlash: Boolean,
    gridEnabled: Boolean,
    onFlash: () -> Unit,
    onGrid: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        GlassPill(onClick = onFlash, enabled = hasFlash) {
            val shown = if (hasFlash) flash else FlashSetting.OFF
            Icon(
                when (shown) {
                    FlashSetting.AUTO -> Icons.Outlined.FlashAuto
                    FlashSetting.ON -> Icons.Outlined.FlashOn
                    FlashSetting.OFF -> Icons.Outlined.FlashOff
                },
                contentDescription = "Flash",
                tint = SoftWhite
            )
            Spacer(Modifier.size(7.dp))
            Text(
                shown.name,
                color = SoftWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LUMA", color = SoftWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
            Text("⌄", color = MutedWhite, fontSize = 20.sp, lineHeight = 16.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassIconButton(
                icon = Icons.Outlined.GridOn,
                description = "Grid",
                selected = gridEnabled,
                onClick = onGrid
            )
            GlassIconButton(
                icon = Icons.Outlined.Settings,
                description = "Settings",
                onClick = onSettings
            )
        }
    }
}

@Composable
internal fun BottomControls(
    lastPhoto: ImageBitmap?,
    shutterEnabled: Boolean,
    canSwitchCamera: Boolean,
    onGallery: () -> Unit,
    onCapture: () -> Unit,
    onSwitch: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (lastPhoto != null) {
                GlassCircleBox(onClick = onGallery, modifier = Modifier.size(58.dp)) {
                    Image(
                        bitmap = lastPhoto,
                        contentDescription = "Gallery",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .clip(CircleShape)
                    )
                }
            } else {
                GlassIconButton(
                    icon = Icons.Outlined.PhotoLibrary,
                    description = "Gallery",
                    onClick = onGallery,
                    modifier = Modifier.size(58.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(82.dp)
                    .alpha(if (shutterEnabled) 1f else 0.6f)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFDFDFB))
                    .clickable(enabled = shutterEnabled, onClick = onCapture),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }

            GlassIconButton(
                icon = Icons.Outlined.SwitchCamera,
                description = "Switch camera",
                onClick = onSwitch,
                enabled = canSwitchCamera,
                modifier = Modifier.size(58.dp)
            )
        }

        Spacer(Modifier.height(17.dp))

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x99101210))
                .padding(horizontal = 24.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("FILTER", color = MutedWhite, fontSize = 11.sp, letterSpacing = 1.sp)
            Text("PHOTO", color = SoftWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(
                "GALLERY",
                color = MutedWhite,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.clickable(onClick = onGallery)
            )
        }
    }
}
