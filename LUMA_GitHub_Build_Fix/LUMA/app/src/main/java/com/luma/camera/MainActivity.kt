package com.luma.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luma.camera.camera.CameraController
import com.luma.camera.gallery.GalleryScreen
import com.luma.camera.gallery.rememberPhotoBitmap
import com.luma.camera.ui.CameraPreview
import com.luma.camera.ui.LumaCameraScreen
import com.luma.camera.ui.PermissionScreen
import com.luma.camera.ui.SettingsDialog
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LumaApp()
            }
        }
    }
}

private enum class Screen { Camera, Gallery }

@Composable
private fun LumaApp() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()
    val controller = remember { CameraController(context.applicationContext) }

    fun cameraGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    var hasCamera by remember { mutableStateOf(cameraGranted()) }
    var askedOnce by remember { mutableStateOf(false) }

    // Legacy storage permission is only needed to write to Pictures/ on Android 9 and below.
    val permissions = buildList {
        add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }.toTypedArray()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasCamera = cameraGranted()
        askedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCamera) launcher.launch(permissions)
    }
    // Re-check when returning from system Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasCamera = cameraGranted() }

    if (!hasCamera) {
        val permanentlyDenied = askedOnce &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        PermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onRequest = { launcher.launch(permissions) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            }
        )
        return
    }

    var screen by remember { mutableStateOf(Screen.Camera) }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { controller.refreshLastPhoto() }

    fun closeGallery() {
        screen = Screen.Camera
        scope.launch { controller.refreshLastPhoto() }
    }
    BackHandler(enabled = screen == Screen.Gallery) { closeGallery() }

    when (screen) {
        Screen.Gallery -> GalleryScreen(
            gallery = controller.gallery,
            filterEngine = controller.filterEngine,
            onClose = ::closeGallery
        )

        Screen.Camera -> {
            val cameraState by controller.cameraState.collectAsStateWithLifecycle()
            val filter by controller.selectedFilter.collectAsStateWithLifecycle()
            val intensity by controller.filterIntensity.collectAsStateWithLifecycle()
            val grid by controller.gridEnabled.collectAsStateWithLifecycle()
            val keepOriginals by controller.settings.keepOriginals.collectAsStateWithLifecycle()
            val lastUri by controller.lastPhotoUri.collectAsStateWithLifecycle()
            val thumbnail by rememberPhotoBitmap(lastUri, 160)

            LumaCameraScreen(
                state = cameraState,
                selectedFilter = filter,
                filterIntensity = intensity,
                gridEnabled = grid,
                lastPhoto = thumbnail,
                preview = { modifier ->
                    CameraPreview(
                        manager = controller.manager,
                        lens = cameraState.lens,
                        filter = filter,
                        intensity = intensity,
                        filterEngine = controller.filterEngine,
                        modifier = modifier
                    )
                },
                onCaptureClick = {
                    scope.launch {
                        if (!controller.capturePhoto()) {
                            Toast.makeText(context, "Couldn't save photo", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onGalleryClick = { screen = Screen.Gallery },
                onSwitchCameraClick = controller::switchCamera,
                onSettingsClick = { showSettings = true },
                onFlashClick = controller::cycleFlash,
                onGridClick = controller::toggleGrid,
                onZoomSelected = { controller.quickZoom(scope, it) },
                onZoomSliderChanged = controller::sliderZoom,
                onPinchZoom = controller::pinchZoom,
                onTapToFocus = { controller.tapToFocus(it.x, it.y) },
                onExposureDrag = controller::dragExposure,
                onFilterSelected = controller::selectFilter,
                onIntensityChanged = controller::setFilterIntensity
            )

            if (showSettings) {
                SettingsDialog(
                    gridEnabled = grid,
                    keepOriginals = keepOriginals,
                    onGridChanged = { controller.settings.setGridEnabled(it) },
                    onKeepOriginalsChanged = { controller.settings.setKeepOriginals(it) },
                    onDismiss = { showSettings = false }
                )
            }
        }
    }
}
