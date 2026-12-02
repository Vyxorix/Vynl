# VYNL — DESIGN SYSTEM SPECIFICATION (`docs/DESIGN.md`)

> *"Analogue sleeve precision meets dark-room acoustics."*

## 1. Visual Concept & Aesthetic Identity
Vynl is a tactile, editorial, dark-first music instrument. Rather than generic streaming rows or stock Material You bubbles, Vynl borrows from physical 12-inch vinyl sleeves, brushed-anodized turntable decks, and high-contrast liner-note typography:
- **Large, confident artwork** with crisp sleeve corners (`8dp`–`16dp`) or spinning disc silhouettes for artists (`CircleShape`).
- **Vinyl groove motifs**: subtle concentric `0.75dp`–`1dp` ring strokes around active artwork, progress tracks styled like stylus grooves, and a geometric turntable-spindle wordmark.
- **One confident accent at a time**, used strictly for primary play triggers, active progress, active tab indicators, and focal callouts—never flooded across every card.
- **Atmospheric depth**: tonal surface layering + radial ambient glow derived from the active track's artwork via `androidx.palette.graphics.Palette`.

---

## 2. Color System, Surface Modes & 20 Switchable Palettes

### 2.1 Surface Modes
Every palette dynamically adapts across four user-selectable surface modes:
1. **Dark (Default — Obsidian Turntable)**:
   - `background`: `#0B0B0E`
   - `surface`: `#131318`
   - `surfaceContainerLow`: `#17171D`
   - `surfaceContainer`: `#1D1D25`
   - `surfaceContainerHigh`: `#25252F`
   - `onSurface`: `#F4F2EE`
   - `onSurfaceVariant`: `#A3A09A`
   - `outlineVariant`: `#2C2B34`
2. **AMOLED (Pure Zero-Light)**:
   - `background`: `#000000`
   - `surface`: `#050507`
   - `surfaceContainerLow`: `#0B0B0E`
   - `surfaceContainer`: `#121216`
   - `surfaceContainerHigh`: `#1A1A20`
   - `outlineVariant`: `#24242B`
3. **Light (Warm Cotton Sleeve)**:
   - `background`: `#F7F5F0`
   - `surface`: `#FFFFFF`
   - `surfaceContainerLow`: `#F1EEE8`
   - `surfaceContainer`: `#EAE6DF`
   - `surfaceContainerHigh`: `#E1DDD4`
   - `onSurface`: `#161513`
   - `onSurfaceVariant`: `#5E5B55`
   - `outlineVariant`: `#D5D0C6`
4. **System**: Follows `isSystemInDarkTheme()` (with an AMOLED override toggle when system is dark).

### 2.2 Curated Switchable Palettes (20 Built-In Palettes)
All 20 palettes derive `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer`, `secondary`, `tertiary`, and gradient glow stops from a single `VynlPaletteSpec` token contract:

| # | ID | Name | Primary (Dark) | Primary (Light) | Character |
|---|---|---|---|---|---|
| 1 | `VINYL_AMBER` | Warm Vinyl Amber *(Default)* | `#E5A93C` | `#A66D07` | Vintage brass & gold needle |
| 2 | `WAX_CRIMSON` | Wax Crimson | `#E63946` | `#B71C2B` | Classic red pressing |
| 3 | `COBALT_SAPPHIRE` | Cobalt Sapphire | `#4F8EF7` | `#1E56C5` | Midnight studio LED |
| 4 | `PHOSPHOR_EMERALD` | Phosphor Emerald | `#10B981` | `#057A55` | Oscilloscope phosphor |
| 5 | `COPPER_TAPE` | Copper Tape | `#D97757` | `#A3482B` | Reel-to-reel ferric oxide |
| 6 | `JADE_PRESSING` | Jade Pressing | `#2DD4BF` | `#0F766E` | Translucent seafoam vinyl |
| 7 | `SOLAR_OCHRE` | Solar Ochre | `#F59E0B` | `#B45309` | Warm tube amp filament |
| 8 | `ELECTRIC_VIOLET` | Velvet Indigo | `#818CF8` | `#4338CA` | Deep synth indigo |
| 9 | `ROSE_QUARTZ` | Rose Acetate | `#F472B6` | `#BE185D` | Editorial magenta tint |
| 10 | `ACID_CITRUS` | Acid Citrus | `#A3E635` | `#4D7C0F` | Club strobe lime |
| 11 | `ICE_CYAN` | Cryo Cyan | `#38BDF8` | `#0369A1` | Clean studio glass |
| 12 | `TERRACOTTA` | Kiln Terracotta | `#E07A5F` | `#9E3E26` | Earthy acoustic wood |
| 13 | `SUNBURST_CORAL` | Sunburst Coral | `#FB7185` | `#BE123C` | Fender sunburst edge |
| 14 | `OLIVE_STUDIO` | Studio Olive | `#84CC16` | `#3F6212` | Analog console olive |
| 15 | `PLUM_NOIR` | Plum Noir | `#C084FC` | `#7E22CE` | Late-night jazz velvet |
| 16 | `SILVER_CHROME` | Brushed Chrome | `#D4D4D8` | `#3F3F46` | Monochrome hi-fi deck |
| 17 | `GOLD_LEAF` | Gold Leaf | `#FBBF24` | `#92400E` | Archival master disc |
| 18 | `OCEAN_TEAL` | Deep Fathom | `#06B6D4` | `#0E7490` | Sonar teal |
| 19 | `CRIMSON_EMBER` | Ember Orange | `#F97316` | `#C2410C` | Glowing vacuum tube |
| 20 | `MINT_CONSOLE` | Mint Console | `#34D399` | `#047857` | Crisp outboard gear |

### 2.3 Gradients & Dynamic Album-Art Color Approach
- **No generic rainbow banners**: Gradients are strictly radial ambient glows behind active artwork, player headers, and featured hero sleeves (`Brush.radialGradient` fading from `accent.copy(alpha = 0.24f)` to `Color.Transparent`).
- **Dynamic Artwork Color (`Palette` Engine)**:
  1. When dynamic artwork color is enabled, `AlbumArtColorExtractor` runs `Palette.from(bitmap).maximumColorCount(16).generate()` off the main thread.
  2. Candidate swatches are prioritized: `vibrantSwatch ?: lightVibrantSwatch ?: mutedSwatch ?: dominantSwatch`.
  3. **WCAG Contrast Guard**: Extracted colors are converted to HSL and clamped (`lightness` in `0.58f..0.76f` for dark/AMOLED; `0.30f..0.46f` for light mode; `saturation` capped at `0.85f`) so primary buttons, icons, and text always remain crisp and legible.
  4. **Animated Theme Switching**: All `ColorScheme` tokens animate smoothly via `animateColorAsState(animationSpec = tween(durationMillis = VynlMotion.ThemeCrossfadeMs))` whenever the user switches palette, surface mode, or active track art.

---

## 3. Bundled Typography & Type Scale
Zero system Roboto-only defaults. Three open-licensed Google Font families are bundled locally in `res/font/` via `font-util`:
- **Display (`Syne`)**: Expressive, wide geometric editorial headings, screen titles, and player track titles (`displayLarge`, `displayMedium`, `headlineLarge`, `headlineMedium`).
- **UI & Body (`Plus Jakarta Sans`)**: Clean, high-legibility humanist sans for body copy, artists, buttons, chips, and navigation labels (`titleMedium`, `bodyLarge`, `bodyMedium`, `labelLarge`).
- **Technical / Tabular (`JetBrains Mono`)**: Crisp monospace with tabular numerals for track timestamps (`03:42 / 05:18`), bitrate/codec badges (`FLAC · 96kHz`), queue numbers, and source latency (`labelSmall`, `VynlTextStyles.tabularMono`).

All sizes use `sp` for full accessibility scaling up to 200%.

---

## 4. Shape, Radius & Spacing Grid
### 4.1 Spacing Grid (4dp micro / 8dp base)
- `xxs = 4.dp` (micro badge gap)
- `xs = 8.dp` (inline icon-to-label, compact row spacing)
- `sm = 12.dp` (card internal spacing, tile gap)
- `md = 16.dp` (standard screen horizontal margin, list vertical padding)
- `lg = 24.dp` (section separation)
- `xl = 32.dp` (major hero separation)
- `xxl = 48.dp` (minimum interactive touch target size)

### 4.2 Shape & Radius System (`VynlShapes`)
- `extraSmall = RoundedCornerShape(6.dp)` — micro badges, source quality tags
- `small = RoundedCornerShape(10.dp)` — compact album thumbnails, track rows, search chips
- `medium = RoundedCornerShape(14.dp)` — standard media cards, mini-player container, dialogs
- `large = RoundedCornerShape(20.dp)` — featured hero sleeves, full-player artwork frame, bottom sheets
- `extraLarge = RoundedCornerShape(28.dp)` — persistent floating navigation pill / expanded sheets
- `pill = CircleShape` — filter chips, play/pause FABs, artist avatars, vinyl disc cutouts

---

## 5. Elevation, Surface Borders & Blur
- **Tonal Layering Over Heavy Drop Shadows**: Dark & AMOLED modes avoid muddy black drop shadows. Hierarchy is established via surface container steps (`SurfaceContainerLow` → `SurfaceContainer` → `SurfaceContainerHigh`) paired with hairline `1.dp` borders (`outlineVariant.copy(alpha = 0.55f)`).
- **Blur & Glass Chrome**: On Android 12+ (`API 31+`), floating mini-player and header scrims apply subtle translucent surface tint (`surfaceContainer.copy(alpha = 0.88f)`) with optional `RenderEffect` backdrop polish where supported, falling back cleanly to high-opacity tonal surfaces on API 26–30.
- **Vinyl Groove Stroke**: Subtle `0.75.dp` concentric rings drawn with `Canvas` behind active vinyl avatars and full-player artwork.

---

## 6. Iconography Style
- **Unified Stroke & Fill Grammar**: Material Icons Rounded/Outlined paired consistently—**Filled** icons indicate active navigation tabs, active playback toggles, and liked hearts; **Outlined** icons indicate inactive tabs and secondary actions.
- **Custom Vector Marks**: Custom `VynlWordmark` & `VynlDiscLogo` Canvas/vector emblem featuring an asymmetric 33⅓ RPM vinyl groove + minimalist tonearm needle cut.
- **Zero Emoji Icons**: Emojis are strictly forbidden as UI icons.

---

## 7. Motion Tokens & Reduced-Motion Support (`VynlMotion`)
All motion degrades gracefully to instant crossfades (`tween(120)`) when `reducedMotionEnabled` or OS `ANIMATOR_DURATION_SCALE == 0` is active:
- **Snappy Press Scale (`SpringSnappy`)**: `spring(dampingRatio = 0.72f, stiffness = 600f)` — scale down to `0.96f` on press for cards, tiles, and transport buttons.
- **Player Expand / Tab Morph (`SpringFluid`)**: `spring(dampingRatio = 0.84f, stiffness = 360f)` — shared-element artwork expansion, mini-player ↔ full-player drag transition, and tab content reveals.
- **Bouncy Play Toggle (`SpringExpressive`)**: `spring(dampingRatio = 0.62f, stiffness = 420f)` — primary play/pause icon morph and like-heart pop.
- **Theme Crossfade**: `320ms` (`FastOutSlowInEasing`) animated color interpolation across every surface and accent token.
- **Staggered List Entry**: `45ms` per-item delay (capped at 6 items) with `220ms` alpha + `12.dp` vertical slide.
- **Shimmer Skeleton**: `1200ms` infinite diagonal tonal sweep (`LinearEasing`) matching exact tile/row geometry for zero layout shift.

---

## 8. Haptics Map (`VynlHaptics`)
Tuned per action using `HapticFeedbackType` / `View` haptic constants (with a user toggle in Settings):
- **Tab Switch / Filter Chip**: `TextHandleMove` (subtle tick)
- **Play / Pause / Next / Prev / Like**: `LongPress` or `Confirm` crisp pulse (`KEYBOARD_TAP` / `CONFIRM`)
- **Seekbar Snap / Detent**: `TextHandleMove` at chapter/0:00 boundaries
- **Destructive / Reset Action**: `Reject` double-tap warning feedback
- **Drag-to-Reorder Pick-Up**: `LongPress`

---

## 9. Adaptive Layout & Accessibility
- **Compact (`< 600dp`)**: 4-item persistent bottom `NavigationBar`, mini-player anchored directly above it respecting `WindowInsets.navigationBars`.
- **Medium / Expanded (`>= 600dp`)**: Persistent left `NavigationRail` with Vynl disc crest, multi-column responsive grids (`GridCells.Adaptive(minSize = 168.dp)`), and centered/split full-screen player layout (`widthIn(max = 1040.dp)`).
- **Accessibility**: `48.dp` minimum touch targets on every interactive control, full `contentDescription` on all icons/artwork, `Modifier.testTag(...)` on all primary controls, and zero clipped text up to 200% font scale.
