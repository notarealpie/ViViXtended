---
RequestFeedback: true
title: Stop video loading while audio plays and fix intermittent innertubex playback failures
---

# Video loading during audio playback & `innertubex` playback reliability — implementation plan

Status: awaiting user approval before editing source files. Base: `vivialpha` (`e0a0d5d6`, keeping existing uncommitted lyrics fixes intact).
Constraints honored: no Gradle build/compile, no version bump, no Python edits, no non-English `values-*` resource edits, no README/AGENTS edits.

## Root causes

### 1. Video loads while audio plays
1. **Stale `currentFormatMode` & `LaunchedEffect` race on track transitions (`Player.kt:1027, 1054–1100, 1318`)**
   - `currentFormatMode` is `rememberSaveable` and updated asynchronously in `LaunchedEffect(mediaMetadata?.id, isAudioVideoFeatureEnabled, pendingVideoRedirectId)` (which suspends on `AudioVideoMatchCache.getKnownMode`).
   - On the first composition pass after switching from a video track to a song (or when `pendingVideoRedirectId` activates), `isVideoModeActive` is still `true` for the new `mediaMetadata`.
   - As a result, `LaunchedEffect(mediaMetadata?.id, isVideoModeActive, ...)` fires `VideoStreamResolver.resolveStreams` for the audio track and `rememberMusicVideoPlayerController` stays active / keeps loading the previous video stream while the audio track plays.
2. **Video stream extraction & `ExoPlayer` / SABR preparation run when no video surface is visible (`Player.kt:1067–1100, 1318–1329`; `MusicVideoPlayerSurface.kt:401–459`)**
   - `Player.kt` resolves video streams whenever `isVideoModeActive && state.isExpanded && meta != null`, even when `showInlineLyrics == true` or `isFullScreen == true` (where `isAnySurfaceVisible` is `false`), or when `RedirectVideosToMusicKey` is enabled and `currentMediaMetadata` updates outside `onMediaItemTransition` (`MusicService.kt:2557, 2588, 3354`).
   - `MusicVideoPlayerSurface.kt` immediately starts `SabrVideoInputStream` (`startImmediately = true`) and calls `exoPlayer.prepare()` inside `LaunchedEffect(stream)` even when `isAnySurfaceVisible == false`, fetching and buffering video chunks over the network while only audio/lyrics are playing.
3. **Sync behavior when video buffers behind playing audio (`MusicService.kt:2962–3016`)**
   - Under `RedirectVideosToMusicKey`, if `AudioVideoMatchCache` has not finished loading or misses, `MusicService` immediately plays the video track's audio before redirecting, and `Player.kt` does not check `redirectVideosToMusic` directly as a fallback guard while a redirect is pending or resolving.

### 2. Intermittent playback failures & `innertubex` update
1. **`innertubex` pinned to `v0.14.0` (`gradle/libs.versions.toml:38`)**
   - Upstream `MetrolistGroup/innertubex` has two key post-`v0.14.0` fixes already built on JitPack at commit `96a4731632` (verified HTTP 200 `.pom`; newer `c68e6aada6` returns 502 on JitPack):
     - `#56` (`35e9d159`): fixes `WEB_REMIX_SABR` video ranking, avoids blocking mid-song SABR startup past 80s on WebView PO token generation, splits ART JIT-heavy `SabrMediaStream`, and adds `TokenProvider.peekCachedPoToken` + `SabrVideoStream(..., tokenSupplier)`.
     - `#57` (`96a4731632`): raises `SabrMediaStream` transient retry budget from 2 to 5 with capped backoff.
2. **403 / client-failure tracking wiped before it is read (`MusicService.kt:3668–3706, 3940–3998`)**
   - `onPlayerError` calls `performAggressiveCacheClear(mediaId)` (which calls `songUrlCache.remove(mediaId)`) **before** line 3702 reads `songUrlCache[it]?.clientName`.
   - `failedClient` is therefore always `null`, `InnerTubeXPlayer.markStreamClientFailed(mediaId, client)` is never called on 403/HTTP failures, and retries repeatedly pick the same failing client until `MAX_RETRY_PER_SONG` is exhausted.
   - `handleGenericIOError` (used for `ERROR_CODE_IO_BAD_HTTP_STATUS` / `ERROR_CODE_IO_UNSPECIFIED`) also never marks the failing client.
3. **Unawaited cipher/config refresh race & missing player-state guards (`MusicService.kt:3955–3997`)**
   - `handleExpiredUrlError` runs `InnerTubeXPlayer.refreshAfterStreamRejection()` in a separate unawaited `scope.launch`, so `retryJob` delays 1s and calls `player.prepare()` before the refreshed cipher/player config is ready.
   - `handleExpiredUrlError` and `handleGenericIOError` lack `playerInitialized.value` and `currentIndex != C.INDEX_UNSET` checks before `player.seekTo(currentIndex, ...)`.
4. **Video client rotation & SABR late-token wiring (`InnerTubeXPlayer.kt:311–340, 402–413, 654–688`; `PoTokenGenerator.kt`)**
   - `InnerTubeXPlayer.extractVideoStream` ignores `failedStreamClients(videoId)` and `disabledStreamClients`, so video error retries hit the same broken client.
   - `InnerTubeXPlayer.openSabrVideoChunks` does not pass `tokenSupplier` to `SabrVideoStream`, and `tokenProvider` does not implement `peekCachedPoToken` using `PoTokenGenerator`'s cached tokens.

## Planned changes

1. **`gradle/libs.versions.toml`**
   - Update `innertubex` from `"v0.14.0"` to `"96a4731632"` (verified available on JitPack and binary/source-compatible).

2. **`app/src/main/kotlin/com/music/vivi/ui/player/Player.kt` & `app/src/main/kotlin/com/music/vivi/ui/player/MusicVideoPlayerSurface.kt`**
   - Gate video stream resolution and `rememberMusicVideoPlayerController` cleanly on:
     - `isVideoModeActive` for the **current** `mediaMetadata.id` (track-keyed format resolution state so a departing video track never triggers `VideoStreamResolver` or keeps a video `ExoPlayer` alive for an incoming audio track on the transition frame),
     - `pendingVideoRedirectId != meta.id`, and
     - an active visible video surface (`isAnyVideoSurfaceVisible = state.isExpanded && (showFullscreenVideo || (!showInlineLyrics && !isFullScreen))`), clearing/stopping video loading when switching to lyrics or audio-only.
   - In `MusicVideoPlayerSurface.kt`, avoid starting SABR/HTTP `exoPlayer.prepare()` while `!isAnySurfaceVisible`, and prepare/resume cleanly when a surface becomes visible.

3. **`app/src/main/kotlin/com/music/vivi/playback/MusicService.kt`**
   - Read `val failedClient = mediaId?.let { songUrlCache[it]?.clientName }` **before** `performAggressiveCacheClear(mediaId)` in `onPlayerError`, and pass it into `handleExpiredUrlError`, `handlePageReloadError`, and `handleGenericIOError` (marking the client failed on HTTP/403/rejection errors so retries fall through to the next InnerTubeX client).
   - Await `InnerTubeXPlayer.refreshAfterStreamRejection()` (bounded by a short timeout) inside `retryJob` in `handleExpiredUrlError` before `player.prepare()`.
   - Add `playerInitialized.value` and `currentIndex != C.INDEX_UNSET` guards in `handleExpiredUrlError`, `handleGenericIOError`, and `handlePageReloadError`.

4. **`app/src/main/kotlin/com/music/vivi/utils/InnerTubeXPlayer.kt` & `app/src/main/kotlin/com/music/vivi/utils/potoken/PoTokenGenerator.kt`**
   - Respect `failedStreamClients(videoId) + disabledStreamClients` in `extractVideoStream` (and mark failed video client on `handleVideoStreamError` in `Player.kt` / `VideoStreamResolver.kt`).
   - Implement non-blocking `PoTokenGenerator.peekCachedWebClientPoToken` + `TokenProvider.peekCachedPoToken`, and pass `tokenSupplier` into `SabrVideoStream` inside `InnerTubeXPlayer.openSabrVideoChunks` so late SABR segments past 80s receive a PO token without blocking startup.

## Verification plan
- Keep existing uncommitted lyrics edits untouched.
- Review `git diff` across all modified files for correctness, edge cases, and minimal scope.
- Ask the user to build and verify on device (per `AGENTS.md`: AI agent must not run Gradle build/compile commands).

---

# Wrapped (Material 3 Expressive) redesign — implementation plan

Status: implemented on branch `arena/af0887ae-vivixtended`; awaiting owner feedback and a CI build.
No local Gradle run, no version bump, no `values-*/` edits (copy only in `values/vivi_strings.xml`).
Follows the `material-3` skill (M3 Expressive) and the `unslop-anything` `material-you` style; chart in `.unslop-anything/chart.md`.

## Diagnosis (before)

- 25 wrapped files, 3.8k lines: a dark "story" skin with hardcoded Tailwind hex pairs
  (`#38BDF8`, `#FB7185`, `#4ADE80`, `#FB923C`, `#F59E0B`…), white-on-black chrome,
  infinite blurred radial blobs + dot grid, and a 5s auto-advance.
- Every page hand-rolled its own typography (`rememberDownloadedOrDefaultFont(AppFont.OUTFIT)`
  per page, raw 28–112sp sizes, `FontWeight.Bold`/`Black`), duplicated `AutoResizingText`,
  and a count-up animation that ignored reduced motion.
- Wrapped chrome: 38dp `IconButton`s inside bordered pills (below the 48dp target), hardcoded
  `"Mute"`/`"Close"` content descriptions, an untracked uppercase label set on the share card.
- Copy: `let's go!` / `it's time to see what you've been listening to` / `Your top 5 album`
  (singular), `TOTAL LISTEN`, `TOP ARTIST`, `TOTAL ALBUM` uppercase eyebrows.
- States: `WrappedManager.prepare()` swallowed failures (screen showed zeros instead of an
  error), playlist creation failure reset silently to Idle with no message, share failure only
  logged; `generatePlaylistMap()` threw on fewer than 6 top songs (`subList(5, size)`,
  `subList(2, 5)`, `topSongs[2]`).
- No motion-scheme usage, no `MaterialTheme.motionScheme`, no reduced-motion handling except
  `ExpressivePagerIndicator`.

## Direction

Material 3 Expressive, theme-derived. One screen, one chapter.

- **Color**: drop every hardcoded hex. All surfaces/containers come from `MaterialTheme.colorScheme`
  so dynamic color and the `#ED5564` seed flow through. Three chapters map to the M3 roles:
  songs = primary, albums = secondary, artists = tertiary (`WrappedChapter` in
  `components/WrappedComponents.kt`). Top-item hero accents use `rememberArtworkColorScheme`
  (house component) for a per-artist/album/song tonal container. Background = `surface`.
- **Shape**: expressive shape vocabulary only — page containers 28dp, hero art 24dp,
  list art 12dp, artists `CircleShape`, hero badge `MaterialShapes.Sunny`, intro logo
  `MaterialShapes.Cookie9Sided`, share-card watermark `Cookie9Sided`, buttons via
  `ButtonDefaults.shapes()` (default expressive morph), icon buttons via `IconButtonDefaults.shapes()`.
- **Type**: theme typography only (`displayLargeEmphasized` with tabular figures,
  `headlineMediumEmphasized`/`headlineSmall`, `titleMediumEmphasized`, `bodyLarge`, `labelLargeEmphasized`).
  No per-page font download, no raw `sp`, no heavy weights, no tracked caps.
- **Motion**: the theme's `MotionScheme.expressive()` drives component motion; page
  transitions use one shared 520ms tween and a subtle scale/alpha via `graphicsLayer`
  (skipped when reduced motion is on). Auto-advance timer falls back to a plain 5s delay
  with no animation under reduced motion. No count-up animation. No blobs, no blur.
- **Layout**: shared `WrappedBackground` (a `Surface`) and `WrappedPage` (scrollable,
  `heightIn(min = maxHeight)`, 24dp gutters, 8dp grid, top inset for chrome) so large text
  and small screens never clip. Shared `WrappedStatPage`, `WrappedHeroPage`,
  `WrappedRankListPage` replace 12 hand-rolled pages.
- **Chrome**: story progress bars + year chip + 48dp `FilledTonalIconButton`s (mute/close)
  with string resources for labels; tap zones and pause-on-press kept.
- **States**: load error with retry (`loadFailed` + `wrapped_load_failed_*`), playlist
  creation failure message and retry (`PlaylistCreationState.Failed`), share failure toast.
- **Data safety**: `WrappedManager` index fixes (`drop(5)`, `drop(2).take(3)`) and a
  `played` try/catch around the load so short histories show no-data instead of crashing.
- **Kept handlers** (unslop wiring): tap zones, mute toggle, close, share, conclusion close,
  create playlist, intro next.

## Files

- Rewritten: `WrappedScreen.kt`, `WrappedState.kt`, `WrappedManager.kt`,
  `components/WrappedBackground.kt`, `components/WrappedAtmCard.kt`,
  `pages/{ConclusionPage,PlaylistPage,WrappedIntro,WrappedMinutesScreen,WrappedMinutesTease,
  WrappedTotalSongsScreen,WrappedTotalArtistsScreen,WrappedTopSongScreen,WrappedTopArtistScreen,
  WrappedTop5SongsScreen,WrappedTop5ArtistsScreen,AlbumPages}.kt`
- New: `components/WrappedComponents.kt`
- Deleted (unused after the rewrite; the house `ui/component/AutoResizeText.kt` remains the single
  auto-sizing text helper): `components/AnimatedBackground.kt`,
  `components/AnimatedDecorativeElement.kt`, `components/AutoResizingText.kt`
- Strings (`values/vivi_strings.xml`): fixed copy + 5 new keys (`wrapped_minutes_value`,
  `wrapped_playlist_failed`, `wrapped_share_failed`, `wrapped_load_failed_title`,
  `wrapped_load_failed_body`).

## Verification (human / CI)

1. Build passes (no local Gradle build in this session).
2. Walk all 14 Wrapped pages in dark + light and dynamic color; confirm top item, minutes,
   share card, playlist creation, mute and close.
3. Reduced motion on: page changes do not scale/auto-animate; stories still advance.
4. Large font 200% and narrow screens: no clipped numerals or buttons.
5. Short history (≤6 songs): no crash, "No data" shown where appropriate.
