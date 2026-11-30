# Conan AF-35

A native Android app that simulates a cheap early-2000s point-and-shoot film camera.
You load a roll, wind before every shot, and commit to finishing it. The photos stay
hidden until you develop the roll.

| Camera back and roll shelf | Roll card |
|---|---|
| ![back](docs/conan_camera_back.png) | ![card](docs/conan_roll_card.png) |

## Download

A debug-signed test build is available on the [Releases page](https://github.com/cegahcemarb3-max/conan-analog/releases/tag/alpha). Android 10 or newer, landscape only. You need to allow installs from unknown sources. It has been tested on my Samsung phone running Android 16 with no issue, but I can't speak of compatibility on other phones or Android versions.

## Features

- Tiny optical viewfinder only, no big preview. Autofocus with a red LED when in focus.
- Wind lever, shutter lock, flash toggle, date back, convex-glass frame counter.
- Short rolls of 8 or 12 frames (panoramas fewer). Rewind and the back door stay locked until the roll is finished.
- 19 parody film stocks, including unusual formats (half frame, XPan-like pano, 6x17, 110, Holga).
- 3D roll shelf inside the camera back, plus a wooden shelf where you name, develop, view or delete rolls.
- Film look engine in pure Kotlin: tone curves, split toning, halation, grain, vignette, light leaks, barrel distortion.
- Selfie mode: once the camera is wound, turn it around to the front and frame yourself in the tiny convex mirror next to the lens (fed by the front camera). After one shot it turns back.
- Grain level (none, low, medium, high; low by default) is picked together with the film.
- INSTANT button swaps in an instant back without finishing the 35mm roll; each back keeps its own roll.
- Instant film (Instaks Mini and Wide) in one picker slot: no frame limit. Each shot comes out as a white-framed print that develops on screen and then goes straight to the shelf, where packs pile up as one stack.
- Home screen widget showing the loaded roll, frames left on the dot matrix, and a button into the camera.
- Settings (grip, above SHELF): realistic roll mode (door locked until the roll is done), new camera mode (no scuffs, whole stickers), and a save folder of your choice.
- First-run intro manual, reopenable from Settings.
- Red dot-matrix display for warnings (shutter locked, low film, steady, BW, low battery).
- Procedural sounds, no audio assets.

## Build

Requirements: JDK 17 and the Android SDK (platform 34).

```
echo "sdk.dir=/path/to/android/sdk" > local.properties
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. Minimum Android 10 (API 29), landscape only.

Screenshot tests (Robolectric) render the views to `app/build/shots`:

```
./gradlew testDebugUnitTest
```

## Project layout

| File | Role |
|---|---|
| `Films.kt` | Film stock definitions and look parameters. Add a roll here. |
| `FilmLook.kt` | Development pipeline applied to raw frames. |
| `CameraBodyView.kt` | Camera body, controls, stickers and wear. |
| `BackDoorView.kt` | Open back door with the 3D roll chooser. |
| `ShelfView.kt` | Wooden shelf of exposed rolls and the instant stack. |
| `CameraFrontView.kt` | Front of the camera for selfies, with the convex mirror. |
| `InstantPrintView.kt` | Instant print ejecting and developing. |
| `ConanWidget.kt` | Home screen widget. |
| `Settings.kt`, `SettingsView.kt`, `IntroView.kt` | Options store, settings card, first-run manual. |
| `Canister.kt` | Pseudo-3D film canister rendering. |
| `DotMatrix.kt` | 9x9 red dot-matrix display. |
| `Sfx.kt` | Generated sound effects. |
| `Lab.kt`, `Rolls.kt`, `CamState.kt` | Development, roll storage, persisted camera state. |

## Ideas for contributors

- Real panorama stitching instead of cropping.
- Free combination of format and film stock.
- Custom film stocks.
- Light meter and manual exposure quirks.
- Localization (the UI is English only).
- So far, no major bugs, but this app requires A LOT of polish.

## Notes

- Film names are parodies. This project is not affiliated with any camera or film maker.
- "Conan" and the stickers are original artwork drawn in code.

## License

GPL-3.0, see `LICENSE`.
