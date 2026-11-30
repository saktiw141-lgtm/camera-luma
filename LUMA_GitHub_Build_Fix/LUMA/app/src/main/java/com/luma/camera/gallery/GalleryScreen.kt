package com.luma.camera.gallery

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luma.camera.filters.FilterEngine
import com.luma.camera.ui.GlassIconButton
import com.luma.camera.ui.Ink
import com.luma.camera.ui.MutedWhite
import com.luma.camera.ui.SoftWhite
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun GalleryScreen(
    gallery: GalleryManager,
    filterEngine: FilterEngine,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var rev by remember { mutableIntStateOf(0) }

    suspend fun reload() {
        photos = gallery.listPhotos()
        loaded = true
    }
    LaunchedEffect(Unit) { reload() }

    Box(Modifier.fillMaxSize().background(Ink)) {
        val index = viewerIndex
        if (index == null) {
            GalleryGrid(
                photos = photos,
                loaded = loaded,
                rev = rev,
                onClose = onClose,
                onOpen = { viewerIndex = it }
            )
        } else {
            PhotoViewer(
                photos = photos,
                startIndex = index.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
                rev = rev,
                gallery = gallery,
                filterEngine = filterEngine,
                onBack = { viewerIndex = null },
                onDeleted = {
                    scope.launch {
                        reload()
                        if (photos.isEmpty()) viewerIndex = null
                    }
                },
                onEdited = {
                    rev++
                    scope.launch { reload() }
                }
            )
        }
    }
}

@Composable
private fun GalleryGrid(
    photos: List<GalleryPhoto>,
    loaded: Boolean,
    rev: Int,
    onClose: () -> Unit,
    onOpen: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Back to camera",
                onClick = onClose
            )
            Text("LUMA", color = SoftWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
        }

        if (loaded && photos.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No photos yet", color = MutedWhite, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(photos.size, key = { photos[it].id }) { i ->
                    val bmp by rememberPhotoBitmap(photos[i].uri, 360, rev)
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .background(Color(0xFF1B1D1A))
                            .clickable { onOpen(i) }
                    ) {
                        bmp?.let {
                            Image(
                                bitmap = it,
                                contentDescription = "Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoViewer(
    photos: List<GalleryPhoto>,
    startIndex: Int,
    rev: Int,
    gallery: GalleryManager,
    filterEngine: FilterEngine,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onEdited: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = startIndex, pageCount = { photos.size })
    var confirmDelete by remember { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf(false) }
    var adjustIntensity by remember { mutableFloatStateOf(1f) }
    var saving by remember { mutableStateOf(false) }

    val current = photos.getOrNull(pager.currentPage)
    val edit = current?.edit

    // Leave adjust mode when swiping to another photo.
    LaunchedEffect(pager.currentPage) { adjusting = false }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val photo = photos[page]
            val isAdjustingThis = adjusting && page == pager.currentPage && photo.edit != null
            if (isAdjustingThis) {
                // Live preview: kept original + the same colour matrix used when saving.
                val original by rememberFileBitmap(photo.edit?.originalPath, 2048)
                original?.let {
                    val matrix = photo.edit!!.filter.matrix(adjustIntensity)
                    Image(
                        bitmap = it,
                        contentDescription = "Photo",
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix.array)),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                val bmp by rememberPhotoBitmap(photo.uri, 2048, rev)
                bmp?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Back",
                onClick = onBack
            )
            Text(
                "${pager.currentPage + 1} / ${photos.size}",
                color = SoftWhite,
                fontSize = 14.sp
            )
        }

        // Bottom bar
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (adjusting && edit != null) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xAA171916), androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${edit.filter.label} ${(adjustIntensity * 100).roundToInt()}", color = SoftWhite, fontSize = 12.sp)
                    Slider(
                        value = adjustIntensity,
                        onValueChange = { adjustIntensity = it },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = SoftWhite,
                            activeTrackColor = SoftWhite,
                            inactiveTrackColor = Color(0x66FFFFFF)
                        )
                    )
                    TextButton(
                        enabled = !saving,
                        onClick = {
                            val photo = current ?: return@TextButton
                            saving = true
                            scope.launch {
                                val ok = gallery.reapply(photo, adjustIntensity, filterEngine)
                                saving = false
                                if (ok) {
                                    adjusting = false
                                    onEdited()
                                } else {
                                    toast(context, "Could not update photo")
                                }
                            }
                        }
                    ) { Text(if (saving) "Saving…" else "Save", color = SoftWhite) }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    icon = Icons.Outlined.Share,
                    description = "Share",
                    onClick = {
                        current?.let { context.startActivity(gallery.shareIntent(it)) }
                    },
                    modifier = Modifier.size(54.dp)
                )
                if (edit != null) {
                    GlassIconButton(
                        icon = Icons.Outlined.Tune,
                        description = "Adjust filter intensity",
                        selected = adjusting,
                        onClick = {
                            adjusting = !adjusting
                            if (adjusting) adjustIntensity = edit.intensity
                        },
                        modifier = Modifier.size(54.dp)
                    )
                }
                GlassIconButton(
                    icon = Icons.Outlined.Delete,
                    description = "Delete",
                    onClick = { confirmDelete = true },
                    modifier = Modifier.size(54.dp)
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete photo?") },
            text = { Text("This removes the photo from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val photo = current ?: return@TextButton
                    scope.launch {
                        if (gallery.delete(photo)) onDeleted()
                        else toast(context, "Could not delete this photo")
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun toast(context: Context, message: String) =
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
