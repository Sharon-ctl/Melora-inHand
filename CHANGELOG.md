# Changelog

## 0.2.0

### Added

- Applied a subtle glass treatment to search, song rows, Library, Settings, and the listening-history entry point.
- Changed bottom navigation to icon-only controls with accessible names.
- Added persisted playback speed controls (0.75× to 2×).
- Strengthened autoplay duplicate avoidance across a playback session and normalized common title variants.
- Selects the highest-bitrate compatible AAC stream returned by the source.
- Confirmed Android Auto Backup includes the saved library, history, playback position, and settings; added clearer uninstall backup guidance.
- Added a download safety guide and release assets with APK SHA-256 and signing-certificate details.

### Fixed

- Corrected the Gradle version metadata, which still reported 0.1.8 after the repository moved to 0.1.9.
- Kept song titles and metadata legible on the new translucent card surfaces.

Android controls the uninstall flow, so apps cannot display a custom “keep data?” prompt there. Android backup restores data on reinstall when enabled and available; the in-app JSON export remains the user-controlled copy.

Play Protect is controlled by Google. A new APK distributed outside Google Play can still prompt users to scan it; the app cannot disable that warning. See [Download safety](README.md#download-safety) for release verification steps and the publisher-verification route.

## 0.1.8 Preview 1 (2026-12-11)

### Changed

- Redesigned Now Playing, the mini player, and navigation with floating Material controls and glass surfaces.
- Added a full-screen backdrop and accent colors drawn from the current album cover. Android 13 and newer use artwork refraction, and older versions use a frosted fallback.
- Updated the lyrics view with animated emphasis, automatic scrolling, and tap-to-seek. Enhanced LRC highlights individual words when timestamps are available. Standard LRC highlights each line, and plain text is shown when timing is unavailable.

### Added

- Added Waveform and Levels visualizers to Now Playing. Both respond to audio decoded by Media3.

### Testing and installation

Install `Melora-preview.apk` on Android 8 or newer. It appears as **Melora Preview** (`app.melora.inhand.preview`) and installs alongside the regular release.

The signed debug APK includes `arm64-v8a`, `armeabi-v7a`, and `x86_64`. It uses the unchanged Rust libraries from [v0.1.8](https://github.com/Sharon-ctl/Melora-inHand/releases/tag/v0.1.8).

The Android build, APK signature, native library checks, 16 Rust tests, and LRC parser fixtures passed. On-device launch, playback, and visual checks are pending.

SHA-256 `89d4b638709e6945db5eac9e507373ab7d61da70626d82e52b9571e5746d9352`
