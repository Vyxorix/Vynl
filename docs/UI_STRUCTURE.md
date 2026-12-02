# VYNL — APPLICATION UI STRUCTURE (v2)

## 1. Primary navigation
Exactly four persistent bottom-nav destinations: Home, Search, Discover, Library. Selected tab clearly indicated. Each tab preserves its scroll position and state. Settings is NOT a tab. The mini-player sits above the bottom nav whenever a track is loaded. On tablet/desktop the bottom nav becomes a persistent sidebar.

## 2. Header rules
- **Home**: Vynl wordmark/logo on the left, profile avatar button on the right. No greeting text anywhere.
- **Search**: search field as primary focus, NO avatar, no clutter, search history and filters easily reachable.
- **Discover**: "Discover" heading, avatar button (right).
- **Library**: "Your Library" heading, avatar button (right), plus sort, filter and create-playlist controls.

The avatar button appears on Home, Discover and Library, NEVER on Search. Notification bell is shown only if local notifications are enabled.

## 3. Home (about YOUR music)
recently played; quick-access playlists; continue listening; made for you; personalized mixes; favorite artists; recommended albums. Dynamic order, no excessive repetitive horizontal rows.

**Discovery OFF**: hide "Made for you", mixes and recommendations; Home shows only recents, continue listening, quick-access playlists and favorites.

## 4. Search
Prominent field; instant results; search history with clear-all; browse by genre/category; optional trending searches (only from enabled sources). Filters: All, Songs, Albums, Artists, Playlists. A source selector chip row (All sources / each enabled source). Each result type has its own visual treatment (round artist images, square album art, etc.).

## 5. Discover (about NEW music; visually distinct from Home)
Discover Weekly-style personalized mix; new releases; music radio; browse genres; browse moods; deep cuts; recommended artists; trending/charts from enabled sources. Must feel exploratory.

**Discovery OFF**: the tab remains but becomes browse-only (genres, moods, charts, new releases); all personalized sections and radios are hidden and no recommendation requests are made.

## 6. Library
Liked Songs; Downloaded Music; Playlists; Saved Albums; Followed Artists; Listening History. Filters: All, Playlists, Albums, Artists, Songs. Sorting: Recently Added, Recently Played, Alphabetical, Custom Order. Playlist creation, editing, reordering, deletion, folders, import (M3U/CSV/JSON/Spotify) and export.

## 7. Profile Hub (dedicated page, never a dropdown)
Opened by the avatar button. LOCAL profile only: display name, username, avatar, stored on-device, no account or sign-in.
- **Personal music**: Listening Statistics, Listening History, Favorite Artists, Favorite Genres, Music Personality (computed on-device from stats).
- **Application**: Personalization, Settings, Sources, Downloads, Backup & Restore, Privacy, Help & Feedback, About Vynl.

## 8. Settings
- **Appearance**: Light/Dark/AMOLED/System, accent colors, dynamic artwork color, palettes, interface density, animations.
- **Playback**: autoplay, crossfade, gapless, skip silence, volume normalization, speed, tempo/pitch, sleep timer defaults.
- **Audio**: equalizer, audio quality, audio output, enhancements.
- **Sources**: enable/disable, priority, default source, per-source quality, health dashboard, YouTube notice, Jamendo client ID, Subsonic servers.
- **Discovery**: ON/OFF toggle, tuning, reset taste profile.
- **Downloads & Storage**: quality, location, Wi-Fi only, auto-download liked, storage usage, clear cache.
- **Notifications (local, opt-in)**: listening goals/streaks, download complete.
- **Privacy**: history controls, recommendation data, private session, app lock, clear personal data, "nothing is collected" statement.
- **Backup & Restore**. Import (Spotify, M3U, CSV, Last.fm/ListenBrainz).
- **Application**: language, version, About, Licenses, feedback/report issue.

## 9. About & Licenses
- **About**: logo, version/build, description, developer link https://github.com/Vyxorix, repository, report issue, GPL-3.0 notice, acknowledgements.
- **Licenses**: custom searchable screen listing Vynl's GPL-3.0, every dependency (name, version, license text, link), fonts, icons, assets, and data/API attributions. Auto-generated at build time.

## 10. Global mini-player
Artwork, title, artist, play/pause, optional next, progress. Tap opens the full player. Playback continues across navigation.

## 11. Full-screen player
- **Top**: minimize, current source, more options.
- **Main**: large artwork, title, artist, like.
- **Controls**: shuffle, previous, play/pause, next, repeat.
- **Bottom**: seek bar, times, queue, lyrics, audio output.
- **Panels**: queue, lyrics, song info, sleep timer, audio settings.

## 12. Secondary screens (contextual, not tabs)
Album, Artist, Playlist details; search results; listening history; listening statistics; lyrics; queue; equalizer; download manager; create/edit playlist; edit profile; sources & health; Spotify import with match review; backup/restore; about; licenses; notifications.

## 13. Global interaction requirements
Consistent navigation, persistent playback, loading/skeleton, empty, error and offline states for every screen, meaningful transitions, accessible touch targets, consistent type and spacing, responsive layouts, no clutter.

## 14. Design principle
ONE design system for every screen: palette, typography, radii, spacing, iconography, cards, navigation, player components. Never invent per-screen styles. Vynl must feel like one cohesive, premium, original product.
