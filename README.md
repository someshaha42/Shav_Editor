# Shav Editor

A 100% offline native Android Video & Photo Editor built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, and WorkManager.

## Features

- **Project Hub & Setup**: Recent projects with quick rename, duplicate, and delete, plus Empty Canvas (aspect ratio, frame rate, resolution, orientation) and Photo Editor setup sheets.
- **Media Import & Validation**: Zero-permission Android Photo Picker (`PickVisualMedia`), SAF audio/font/file import, and system `ACTION_SEND` / `ACTION_SEND_MULTIPLE` / `ACTION_VIEW` intents with automatic MediaCodec/MediaExtractor pre-flight validation.
- **Interactive Preview Canvas**: Media3 ExoPlayer synchronized preview, aspect-ratio canvas framing, center snap guidelines, drag/scale/rotate gestures, corner-pin perspective handles, silhouette backdrop, and fullscreen landscape preview.
- **Multi-Track Timeline**: Linked video, image, overlay, text, color, sticker, audio, and voiceover tracks with trim handles, drag-reorder, split/duplicate/cutout/delete, track locking, solo/mute, waveforms, and pinch/button timeline zoom.
- **Creative Editing Tools**:
  - **Text & Font Studio**: Multi-line styling, fills, strokes, shadows, backgrounds, spacing, text animations, and offline `.ttf`/`.otf` discovery from `assets/fonts/` and app storage.
  - **Color Generator**: Solid, linear/radial gradient, and pattern clips.
  - **Blend, Opacity & Group Masking**: Hardware blend modes, silhouette backdrops, precision opacity ruler, and compound mask grouping.
  - **Crop & Eraser Mask**: Aspect presets, feathering, inner/outer mask inversion, and interactive freehand eraser/restore brush paths.
  - **Speed & Curve Editor**: Constant speed (`0.25x`–`5x`) and interactive Cubic Bezier speed curves.
  - **Canvas Background**: Color, gradient, pattern, texture, and frame blur presets.
- **Audio Production Suite**: Music import, on-device MP4-to-M4A audio extraction, voiceover recorder with 3-second countdown and live mic levels, 10-band equalizer, and audio FX presets (Noise Gate, Low-pass, High-pass, Reverb, Echo, Hall).
- **Offline Export Pipeline**: WorkManager `mediaProcessing` foreground service powered by Media3 `Transformer` with progress notification, pause/cancel controls, battery/thermal safety pause, and atomic `MediaStore` (`IS_PENDING`) publishing to Movies/Pictures/Music.

## Requirements

- Android 12+ (`minSdk = 31`, `targetSdk = 36`, `arm64-v8a`)
- 100% offline execution (`INTERNET` permission intentionally omitted)
