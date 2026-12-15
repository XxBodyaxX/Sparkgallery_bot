# SPARK MUSIC — Android

Native Android companion player for the SPARK MUSIC project.

## What works in this first build
- Background playback through AndroidX Media3 `MediaSessionService`.
- System media notification, lock-screen and headset/Bluetooth controls.
- Multi-select local audio files.
- Direct HTTP/HTTPS audio stream URLs (MP3, M4A, AAC, OGG and compatible streams).
- Queue, previous/next, seek, shuffle and repeat modes.
- Playback continues when the activity is minimized or the screen is locked, as long as Android does not force-stop the app.

## Build
The GitHub Actions workflow builds a debug APK on pushes to `android-native-player`.
Open **Actions → Build SPARK MUSIC Android APK → latest successful run → Artifacts → spark-music-debug**.

## Important provider limitations
This app does not extract audio from YouTube videos or bypass Spotify/SoundCloud playback restrictions. Search/catalog integrations and provider-authorized playback are separate work. A normal web page or YouTube watch URL is not a direct audio stream; paste a direct audio file/stream URL into the stream field.

## Requirements
- Android 8.0 (API 26) or newer.
- Internet access for network streams.
- Notification permission on Android 13+ is requested so playback controls can appear in the notification shade.
