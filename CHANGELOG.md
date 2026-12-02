# Changelog

## [0.4.0-phase3] — 2026-12-01
### Added
- **Library Persistence, Smart Playlists & Duplicates (`:core:data`)**: Extended `VynlDatabase` and `LibraryRepository` with full playlist CRUD, folder grouping, pin-to-home, custom drag-and-drop ordering, saved albums, followed artists, listening history buckets, cross-source duplicate detection & merge (`DuplicateDetector`), rule-based smart playlists & auto-playlists (`SmartPlaylistEvaluator` for Recently Played, On Repeat, Forgotten Favorites), and `LocalScannerPreferencesRepository`.
- **Playlist Import & Export (`:core:data`)**: Added `PlaylistParserSerializer` supporting M3U/M3U8, PLS, CSV, and JSON playlist imports plus JSON and M3U8 export via Storage Access Framework (`OpenDocument` / `CreateDocument`).
- **Local Library Scanner & Batch Tag Editor (`:source:local`, `:feature:library`)**: Added SAF folder include/exclude rules (`OpenDocumentTree`), `MediaStore.Audio` content observer change watching, minimum duration filtering, and `LocalAudioTagUpdater` batch tag updates persisted across Room and `MediaStore`.
- **Library Tab, Builders & Collapsing Detail Screens (`:feature:library`)**: Implemented Library filters (`All`, `Playlists`, `Albums`, `Artists`, `Songs`), sorting (`Recently Added`, `Recently Played`, `Alphabetical`, `Custom Order`), quick search, folder chips, drag-and-drop playlist & track reordering, multi-select batch action bar, Create/Edit Playlist screen (`PickVisualMedia` custom cover or 2x2 artwork collage), Smart Playlist rule builder, and collapsing parallax hero detail screens for Playlists, Auto-Playlists, Albums, and Artists.
- **Verification**: Added unit and Robolectric tests in `LibraryEngineTest`, `LocalLibraryScannerTest`, and `VynlPhase3Test` (including 5,200-track scroll verification).

## [0.3.0-phase2] — 2026-11-29
### Added
- **Multi-Source Engine & Plugin IPC (`:core:source`, `:core:data`)**: Upgraded `MusicSourceRegistry` for priority-ordered concurrent search, cross-source deduplication, partial-failure isolation, live health snapshots, and error logging. Added `VynlEncryptedSecretStore` (Android Keystore AES-256-GCM), `SourceSettingsRepository`, and `PluginDiscoveryManager` / `InstalledPluginMusicSource` (`com.vynl.source.PLUGIN` `ContentProvider` IPC).
- **Standalone YouTube Plugin (`plugins/vynl-source-youtube/`, `com.vynl.plugin.youtube`)**: Built as a separate installable APK (excluded from main Vynl APK) using `NewPipeExtractor` with multi-client fallbacks, bounded retries, error classification, in-app resolver refresh, and streaming-only enforcement.
- **Jamendo (`:source:jamendo`)**: API v3.0 search, lookup, quality-aware stream resolution, Creative Commons license metadata, trending, and encrypted user Client ID configuration.
- **Internet Archive (`:source:archive`)**: AdvancedSearch and item Metadata parsing with quality-ranked FLAC/Ogg/MP3/M4A stream resolution.
- **Subsonic / Navidrome / Airsonic (`:source:subsonic`)**: Salted MD5 token (`t` + `s`) and legacy hex authentication, `ping.view`, `search3.view`, playlists, random songs, and raw/transcoded stream resolution.
- **Local Device Audio (`:source:local`)**: `MediaStore.Audio` + `MediaMetadataRetriever` tag reading with `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` (API <= 32) runtime permission support.
- **Settings > Sources & Search Integration (`:feature:sources`, `:feature:search`, `:app`)**: Wired `SourcesSettingsScreen` from Profile Hub with enable/disable toggles, one-time YouTube Terms of Service notice dialog, priority up/down, default source picker, per-source quality presets, encrypted credential dialogs, Source Health Dashboard (status, latency, error log, Test Connection / Test All, YouTube Resolver Refresh), and source filter chips + non-blocking partial-error banners in Search.
- **Docs & Tests**: Added `docs/PLUGIN_GUIDE.md` and recorded-response / Robolectric tests across `:core:source`, `:source:*`, `:app` (`VynlPhase2Test`), and `plugins/vynl-source-youtube`.

## [0.2.0-phase1] — 2026-11-28
### Added
- **Source Architecture (`:core:source`)**: Defined the source-agnostic `MusicSource` interface, `SourceCapabilities`, `SourceHealth`, `StreamResolution`, `SourceSearchResult`, typed `SourceError` handling (network, rate-limit, unavailable, not-found, parse), and Hilt-backed `MusicSourceRegistry`.
- **Audius Source Module (`:source:audius`)**: Implemented real Audius Discovery Node selection/failover, track/artist/album/playlist search, track lookup, stream redirect resolution, trending tracks, suggestions, health checks, and MockWebServer unit tests.
- **Media3 Player Core (`:core:player`)**: Implemented `VynlMediaLibraryService` (`MediaLibraryService` + `ExoPlayer` + `MediaLibrarySession`), source-agnostic `VynlResolvingDataSourceFactory` for gapless stream resolution, configurable audio focus (Pause vs Duck), headphone-unplug noisy pause, Bluetooth/headset reconnect auto-resume, playback speed control, sleep timer, and `VynlPlaybackController`.
- **Room Queue & Session Persistence (`:core:data`)**: Upgraded `VynlDatabase` (v2) to persist ordered playback queue items, active index, playback position, shuffle, repeat, speed, liked tracks, and search history across app kills and restarts, with `onPlaybackResumption` support.
- **Real Search & Upgraded Player UX**: Wired `:feature:search` to `SearchViewModel` + live Audius search/trending + persisted Room search history + `Play Next` / `Add to Queue` actions. Upgraded `GlobalMiniPlayer` and `FullPlayerScreen` with `SharedTransitionLayout` artwork morphing, vertical drag expand/collapse, horizontal swipe-to-skip, double-tap `-10s`/`+10s` seek, crossfading Coil artwork, URL+drawable `Palette` extraction, reorderable/clearable Queue UI, and Audio Settings panel.
- **JankStats**: Wired `androidx.metrics:metrics-performance` (`JankStats`) + `PerformanceMetricsState` in `MainActivity` for debug frame timing diagnostics with zero external telemetry.

## [0.1.0-phase0] — 2026-11-26
### Added
- Saved project specifications: `AGENTS.md`, `UI_STRUCTURE.md`, `docs/UI_STRUCTURE.md`, and `docs/DESIGN.md`.
- Governance & CI: `LICENSE` (GPL-3.0), `TRADEMARK.md`, `CONTRIBUTING.md` (DCO), `README.md`, `KNOWN_LIMITATIONS.md`, and `.github/workflows/ci.yml`.
- Multi-module Gradle project (`com.vynl.app`, `minSdk = 26`) with Hilt, Room, DataStore, Navigation Compose, Palette, kotlinx.serialization, ktlint, and detekt.
- Custom adaptive launcher icon and bundled open-licensed fonts (`Syne`, `Plus Jakarta Sans`, `JetBrains Mono`) plus album sleeve and avatar artwork.
- Complete Vynl Design System (`:core:designsystem`): Light/Dark/AMOLED/System modes, 20 curated palettes, dynamic artwork color extraction via Palette, animated theme switching, motion tokens, haptics, and reusable components.
- Debug-only Design Gallery screen showcasing every reusable component across themes and surface modes, plus Loading, Empty, Error, and Offline states.
- App shell per `docs/UI_STRUCTURE.md`: 4 persistent tabs (`Home`, `Search`, `Discover`, `Library`) with preserved scroll/state, Search avatar exclusion rule, adaptive NavigationRail on expanded widths, predictive back, edge-to-edge insets, Global Mini-Player, and Full-Screen Player layout.
