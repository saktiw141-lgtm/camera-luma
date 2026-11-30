# LUMA Camera — implementation report

## Build status (read this first)

**This project has NOT been compiled, built, or run.** It was written in a sandbox that has a JDK
but no Android SDK, no Gradle, and no network access. Consequently:

* No APK exists. `./gradlew assembleDebug` has never been executed.
* Nothing below is marked "tested". Everything is "implemented, untested".
* Expect to fix a few compile errors on the first sync; the code was reviewed by hand only.
* `gradlew` / `gradle-wrapper.jar` are not included (they cannot be downloaded offline).
  Android Studio resolves Gradle 8.9 from `gradle/wrapper/gradle-wrapper.properties`, or run
  `gradle wrapper --gradle-version 8.9` once.

## How to build

1. Android Studio (Ladybug or newer) → *Open* the `LUMA` folder, let Gradle sync.
2. Connect a real device (USB debugging) → *Run*. Or `./gradlew assembleDebug`
   → `app/build/outputs/apk/debug/app-debug.apk`.

Stack: Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, Compose BOM 2024.10.01, CameraX 1.4.1,
minSdk 26, targetSdk/compileSdk 35.

## Structure (package `com.luma.camera`)

| Package | Files |
|---|---|
| `ui/` | `LumaCameraScreen`, `CameraControls`, `ZoomControl`, `FilterPanel`, `GlassComponents`, `PreviewOverlay`, `CameraPreview`, `PermissionScreen`, `SettingsDialog` |
| `camera/` | `CameraManager` (all CameraX), `CameraController` (UI facade), `CameraState`, `CameraCapture` (capture→filter→save) |
| `filters/` | `FilterPreset` (7 colour matrices), `FilterEngine`, `BitmapUtils` |
| `gallery/` | `GalleryManager` (MediaStore), `GalleryScreen`, `PhotoImage` |
| `settings/` | `CameraSettings` |

The original UI kit file is kept at `docs/LumaCameraScreen.original.kt.txt` for diffing.

## What is implemented (all untested)

* CameraX preview (PreviewView, COMPATIBLE mode), front/rear switch, photo capture,
  flash AUTO/ON/OFF (disabled when the lens has no flash unit), tap-to-focus,
  exposure compensation (vertical drag after tapping), grid overlay, permission flow.
* Zoom via `CameraControl.setZoomRatio` only (no UI scaling): pinch, quick chips
  0.5x/1x/2x/3x with a log-domain animation, logarithmic slider. Range comes from
  `ZoomState`; chips outside the device range are dimmed and disabled.
* Seven filters with adjustable intensity. The preview uses a hardware layer paint with the
  same colour matrix that is used when saving.
* Saving: Original keeps the camera JPEG byte-for-byte; filtered photos are re-encoded at JPEG
  quality 95. Output goes to `Pictures/LUMA` via MediaStore.
* Gallery: grid, fullscreen pager, delete (with confirmation), share, and filter-intensity
  editing from a privately kept original.

## Deliberate deviations from the UI kit

* Flash pill cycles AUTO → ON → OFF (kit had AUTO/ON only) and its icon follows the mode.
* Zoom chips read "1x/2x/3x" (kit printed "1.0x"); slider is logarithmic over the real range.
* An "INTENSITY" slider appears inside the filter capsule when a non-Original look is selected.
  This grows the capsule by one row and pushes the zoom control up while active.
* Focus ring got a thin border (the kit's ring was fully transparent) and stays ~1.6 s.
* Gallery button shows the last photo as a thumbnail once one exists.
* The "GALLERY" label under the shutter is tappable; "FILTER" is still a plain label.

## Known limitations / risks to check on a device

1. **Preview filter**: relies on `setLayerType(HARDWARE, paint)` on a TextureView-backed
   PreviewView. This should work but is unverified; if the preview stays unfiltered the saved
   photo is still filtered.
2. **Preview vs. photo framing**: the preview fills the screen (FILL_CENTER, crops), the photo
   is the full 4:3 sensor frame.
3. **Memory/quality**: filtered shots from sensors above ~19 MP are decoded at half size
   (`BitmapUtils.MAX_PROCESSING_SIDE = 4608`). Original-look shots are never downsized.
4. Filtered saves drop the camera's EXIF metadata (orientation is baked in).
5. Front camera: no flash (no screen-flash fallback).
6. 0.5x only appears on devices whose logical camera exposes a zoom minimum below 1.0
   (typically Android 11+ phones with an ultrawide lens). Other devices get the dimmed chip.
7. Deleting photos created by a previous install can fail on Android 10+ (scoped storage);
   the app shows an error toast instead of asking for per-item consent.
8. Android 9 and below ask for the legacy storage permission to write to Pictures/.
9. No launcher icon asset is included (default icon is used).
10. Filter look values are hand-tuned approximations, not film-accurate profiles.
