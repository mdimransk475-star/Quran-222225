# Sakinah — App Source & Download Guide

## 1. Installable Android APK
- The compiled Android debug package is located at `.build-outputs/app-debug.apk`.
- You can also generate a release APK/AAB or export the entire project as a ZIP from the AI Studio **Settings / Export** menu.

## 2. Full Kotlin & Jetpack Compose Source Code
All Android source files are organized under `app/src/main/java/com/example/`:
- `MainActivity.kt` — App entry point, auth-gated shell, adaptive NavigationRail / NavigationBar, MiniPlayer, NowPlaying, and VideoPlayer
- `config/FirebaseConfig.kt` — `ADMIN_EMAIL` and Firestore database configuration
- `data/Models.kt`, `SurahCatalog.kt`, `DefaultReciters.kt`, `SakinahRepository.kt` — All 114 Surahs, 14 MP3Quran.net reciters, Firestore sync, and JSON backup builder
- `audio/AmbientSoundEngine.kt`, `SakinahPlayerController.kt` — Simultaneous real-time AudioTrack ambient mixer, continuous Surah queue, and DownloadManager MP3 downloader
- `ui/screens/` — `AuthScreen.kt`, `HomeScreen.kt`, `RecitersScreen.kt`, `ReciterProfileScreen.kt`, `StoriesScreen.kt`, `FavoritesScreen.kt`, `AdminPortalScreen.kt`
- `ui/components/` — `GlassComponents.kt`, `SakinahLogo.kt`, `MiniPlayerBar.kt`, `NowPlayingScreen.kt`
- `ui/theme/` — `Color.kt`, `Type.kt`, `Theme.kt`

## 3. Release Manifests in `releases/`
- `releases/sakinah-source-v1.1.0.json` — Downloadable Sakinah app configuration & reciter catalog manifest
- `releases/versions.json` — App version tracker
- `releases/CHANGELOG.md` — Release notes
