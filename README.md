# Vynl

An open-source (**GPL-3.0**), adless, tracker-free native Android music app built
with Kotlin and Jetpack Compose by [Vyxorix](https://github.com/Vyxorix).

## Status
**Phase 3 — Library, Playlists & Local Tools**:
- Multi-module Android architecture (`:app`, `:core:*`, `:source:*`, `:feature:*`) with Media3 background playback and Room queue & library persistence
- Integrated sources: **Audius**, **Jamendo** (encrypted user Client ID), **Internet Archive**, **Navidrome/Subsonic/Airsonic** (encrypted credentials), and **Local Device Audio** (SAF folder scanner, `MediaStore` observer, batch tag editor)
- Standalone **YouTube** plugin repo in `plugins/vynl-source-youtube` (`com.vynl.plugin.youtube`, NewPipeExtractor, streaming-only, excluded from main APK) — see [docs/PLUGIN_GUIDE.md](docs/PLUGIN_GUIDE.md)
- **Settings > Sources & Health Dashboard** with priority ordering, quality presets, latency/error telemetry, and multi-source Search filtering
- **Library & Playlists (`:feature:library`)** with filters, custom drag-and-drop sorting, folders, pin-to-home, smart rule playlists, auto-playlists, cross-source duplicate merging, multi-select actions, collapsing parallax Album/Artist/Playlist detail views, and M3U/PLS/CSV/JSON import + JSON/M3U8 export

## Building
```bash
# Main Vynl app
gradle assembleDebug
gradle ktlintCheck detekt testDebugUnitTest

# Standalone YouTube plugin APK (installed separately)
gradle -p plugins/vynl-source-youtube assembleDebug testDebugUnitTest
```

## License & Trademark
- Code: [GPL-3.0](LICENSE)
- Brand & Logo: See [TRADEMARK.md](TRADEMARK.md)
- Contributions: DCO sign-off required — see [CONTRIBUTING.md](CONTRIBUTING.md)
