# 《云朵小镇 · Cloud Town》 (`cloud_town`)

## Project Overview
- **Application ID**: `com.example.cloudtown.p62c0a1b`
- **SDK**: PICO Spatial SDK BOM `6.2.8` (`gradle/libs.versions.toml`), Kotlin `2.1.20`, Jetpack Compose, `PicoTheme`, `DefaultWindowContainer`, `Augment`, and `Stage(StageStyle.Full)`.
- **UI Policy (Hard Constraint)**: All 2D UI uses native SpatialUI (`com.pico.spatial.ui.design.*`) wrapped in `PicoTheme`. `androidx.compose.material` and `androidx.compose.material3` are strictly forbidden.
- **Procedural Assets**: All 3D `.usdz` models, `.png` textures, and `.wav` audio files under `app/src/main/assets/` are procedurally generated via `tools/generate_cloud_town_assets.py` (Python stdlib only).

## Architecture
- `state/CloudTownModels.kt` & `state/CloudTownStateHolder.kt`: Single shared `StateFlow<CloudTownUiState>` driving the 3D town, 3 floating windows, theme palette, audio ambience, 5-wish loop, stamps, decorations, and celebration/restart.
- `audio/CloudTownAudioManager.kt`: `MediaPlayer` weather ambience loops + `SoundPool` tap/wish chimes.
- `spatial/CloudTownBackdropStage.kt`: Clean `StageStyle.Full` sky dome + gentle motes + night moon/stars (no bedroom backdrop).
- `spatial/CloudTown3DViewport.kt`: Interactive floating miniature island + expressive 3D cloud (`CollisionComponent` + `InteractableComponent` + `HoverEffectComponent` + `AccessibilityComponent`).
- `ui/WeatherControlWindow.kt`, `ui/WishCenterWindow.kt`, `ui/SeasonAtlasWindow.kt`: Three independent floating SpatialUI windows.

## Build, Test & Run
```powershell
$env:JAVA_HOME = "E:\pico_sdk\.pico\primer-cli\jdk\jdk-21.0.13.1+2"
.\gradlew.bat assembleDebug testDebugUnitTest
pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace --device emulator-5554
pico-cli app launch com.example.cloudtown.p62c0a1b --activity .platform.LaunchActivity --device emulator-5554
```
