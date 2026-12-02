# VYNL — MASTER BRIEF (read fully before every phase)

## Mission
Vynl is an open-source (GPL-3.0), adless, tracker-free music app. Native Android, written in Kotlin with Jetpack Compose. It must look and feel like a real, shipped, premium product, never a mockup or an AI demo. Spiritual reference: Musify (gokadzev/Musify); also study Metrolist, AuraMusic, Namida, Spotube, Nuclear and Subsonic clients. Never copy their code, assets, branding or UI.

## Non-negotiable rules
- NO mocks, stubs, fake data, placeholder screens, lorem ipsum or "TODO" features. Everything shipped works against real services and real storage. If something can't be built honestly, say so and propose an alternative.
- NO ads, trackers, analytics, telemetry, crash-reporting SDKs or mandatory accounts. Local-first. Network calls only for what the user explicitly uses.
- NO hardcoded secrets. User keys live in encrypted storage.
- NO DRM circumvention, NO ripping Spotify audio (playlist metadata only).
- Never claim something is done unless you ran it on the emulator/device and saw it work.

## Tech stack
Kotlin, Jetpack Compose (Material 3 as a base only, fully customized), Navigation Compose (type-safe), Media3 (ExoPlayer + MediaLibraryService/MediaSession for background playback, notification, Bluetooth/car controls and Android Auto), Hilt, Room, DataStore (+ encrypted storage for secrets), Coil, OkHttp + Ktor/Retrofit, kotlinx.serialization, WorkManager (downloads, backups), Palette (art-derived color), Glance (widgets), AboutLibraries (auto-generated licenses), Baseline Profiles + Macrobenchmark, JankStats.
Quality: ktlint + detekt (zero warnings), unit tests (engines, matching, queue), Compose UI tests, screenshot tests (Roborazzi or Paparazzi), instrumented tests for playback/download/import. minSdk 26, targetSdk latest.
Product flavors: `foss` (no Google Play Services, F-Droid compatible) and `full` (Cast, voice). CI: GitHub Actions.

## Architecture
Multi-module, clean layers (data/domain/presentation), feature-first. The player core knows NOTHING about specific sources. A `MusicSource` interface (search, suggestions, lookups, stream resolution, capabilities, health check, rate-limit/error handling). Every source is its own Gradle module, independently testable. YouTube lives in its own isolated module (use NewPipeExtractor). Document a plugin guide for community providers.

## DESIGN DIRECTION & QUALITY BAR (applies to every screen)
Vynl must look like a premium, shipped product from a top design team.
- Identity: dark-first, editorial and expressive. Large artwork, bold typography with strong hierarchy, one confident accent color used sparingly, soft layered surfaces, album-art color glows, subtle vinyl/groove motifs tied to the name. Choose and bundle distinctive fonts (open licenses only). Define a custom shape system, elevation/blur system and iconography style. Light, AMOLED and 19+ palette themes derive from the same tokens.
- FORBIDDEN looks: default Material purple, stock M3 cards, default Roboto-only typography, flat unstyled lists, emoji as icons, generic gradient banners, inconsistent corner radii, anything that reads as a template or AI mockup.
- Motion: spring-based physics, 60fps minimum (90/120Hz capable). Shared-element transitions (artwork morphs between tile, mini-player and full player), predictive back, fluid player expand/collapse driven by gesture, press/hover feedback on every interactive element, staggered list entry, animated tab and theme switching, haptics tuned per action, skeleton loaders with shimmer, crossfading artwork. Never abrupt, never janky.
- Craft: edge-to-edge, correct insets, consistent 4/8dp spacing grid, zero layout shift, optimistic UI, every empty/error/offline/first-run state designed, 48dp touch targets, TalkBack labels, text scaling to 200%, reduced-motion support, tablet/foldable adaptive layouts.
- ONE design system for every screen. No per-screen styles.
- You choose all visual details yourself, but document them in `docs/DESIGN.md` BEFORE building screens, and stick to them.

## UI structure
`docs/UI_STRUCTURE.md` defines screens, navigation and behavior (4 bottom tabs: Home, Search, Discover, Library; avatar on Home/Discover/Library but never Search; no greeting text anywhere; dedicated profile hub; global mini-player; full-screen player). Follow it exactly. Real copy comes from there.

## Self-review loop (mandatory for every screen)
Build, run on the emulator/device, take screenshots (adb exec-out screencap and screenshot tests), critique them against `docs/DESIGN.md` and the quality bar above, list every flaw (alignment, spacing, contrast, hierarchy, motion, jank), fix them, repeat until nothing looks like a mockup. Attach the final screenshots to your report. Record a short screen capture of key animations and check frame timing with JankStats. Never say "polished" without doing this.

## Licensing & ownership
App: GPL-3.0. Listen Together server: AGPL-3.0. Every source file carries a license header with copyright "Vyxorix". Add `TRADEMARK.md`: the "Vynl" name and logo are reserved; forks must rename and rebrand. Contributions require DCO sign-off.

## About & Licenses (see UI_STRUCTURE.md section 9)
About: developer link https://github.com/Vyxorix. Licenses: custom-designed, searchable, auto-generated at build time via AboutLibraries (Vynl's GPL-3.0, all dependencies, fonts, icons, assets, and data/API attributions such as MusicBrainz, ListenBrainz, LRCLIB, Audius, Jamendo with per-track CC license, Internet Archive).

## Phase protocol
Work ONLY on the current phase. Per phase: plan briefly, implement, run lint + all tests, run on emulator/device, run the self-review loop, commit with clear messages, update CHANGELOG and KNOWN_LIMITATIONS, then report what was built, how you verified it (with screenshots for UI), and what's left. Stop and wait for the next phase.
