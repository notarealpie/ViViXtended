# Chart

Stack: Kotlin / Jetpack Compose (Compose 1.11.4, androidx.compose.material3 1.5.0-alpha27, Material 3 Expressive)
Platforms: Android (phones, tablets, foldables)
Visits: on

## Top tasks
1. Listen to a specific song or album now — Home and Library.
2. Find and play music from history, stats and downloads — Stats and Library.
3. See the yearly listening recap and share or create its playlist — Wrapped (opened from the Home card and the Stats entry).

## Users and context
Music listeners on Android who already use the app daily; one-handed, often offline, frequently in a dark room or commute. Wrapped is a once-a-year, lean-back, full-screen story.

## Brand
- Color: `#ED5564` default theme seed (`DefaultThemeColor` in `ui/theme/Theme.kt`), expanded by materialkolor / system dynamic color; every wrapped surface must come from `MaterialTheme.colorScheme`.
- Type: user-selected brand font via `SelectedFontKey`, exposed through `getTypography` plus 15 `*Emphasized` tokens; no per-screen font loading.
- Keep: the playlist "Your 2026 Wrapped" and the share card (generated image with QR + stats) are the product's shareable artifacts.
- Style: material-you on Android, 2026-12-17

## Accepted
- none

## Off limits
- `values-*/` non-English resources: string edits only in `values/vivi_strings.xml`.
- Wrapped audio playback service and its mute default (`WrappedAudioService`, muted by default): behaviour unchanged.
