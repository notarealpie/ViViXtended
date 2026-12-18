---
RequestFeedback: true
title: Lyrics sources port (Morphe), type prioritization, fetch accuracy
---

# Lyrics sources port (Morphe) — implementation plan

Status: awaiting owner feedback. Base: `vivialpha` (separate branch
`feat/lyrics-morphe-sources` after the sync-branch merge decision).
No version bump, no local Gradle build (CI/human verifies), no
non-English `values-*` edits (new strings only in default
`values/vivi_strings.xml`). Morphe code is GPLv3 + NOTICE §7 terms;
ViViX is GPL-3.0. Providers/scoring are written as fresh Kotlin
implementations against the public APIs with ViViX headers only —
no Morphe code is copied verbatim; any substantially derived snippet
would retain its Morphe notice as the license requires.

## Diagnosis (current ViViX)

- Prioritization bug: `LyricsHelper` races providers against a shrinking
  deadline (a plain result cuts waiting to now+2.2s, a line result to
  now+2.5s), so slow word-synced providers get cancelled and the inferior
  result is cached. Type must be decided from collected candidates, not
  arrival order.
- Accuracy: each provider matches ad-hoc (different title cleanup and
  duration tolerances), with no shared cross-provider match scoring, no
  candidate metadata (source title/artist/duration), and video-length
  durations compared against song-length lyrics.

## Morphe findings (extensions/music/.../lyrics, Java)

- Scoring core worth porting (rewritten in Kotlin): `syncRank`
  word=2/line=1/plain=0; match evidence for title/artist/duration/album
  (duration ≤2s full, ≤5s partial, >15s mismatch); composite variants;
  MusicBrainz title suggestions; metadata cleanup; variant penalties
  (live/remix/sped-up/...). Morphe's composite is match-first
  (`matchScore*10 + syncRank`); owner requirement is type-first —
  decision Q1 below.
- Providers already in ViViX (exclude): bLyrics = our BetterLyrics
  (same boidu API), Spotify, LRCLIB, KuGou, Unison, Genius, LrcRed,
  LyricsPlus ≈ YouLyPlus, YTMusic ≈ our YouTubeMusic provider,
  Apple ≈ Paxsenix (lyrically backend).
- Excluded by owner: Musixmatch (cannot be added; already removed here).
- New public-API candidates: AMLL (`api.amll.dev`), PetitLyrics,
  Kuwo, Luna/Qishui, LunaBeat (ttml-hub), Lyricify, SimpMusic
  (`api-lyrics.simpmusic.org`), RMM (`lyrics.rmmreviv.al`, no token),
  QQ direct (Paxsenix already proxies QQ — optional), NetEase (Morphe
  embeds an EAPI app key — decision Q3).
- Excluded by owner: Deezer (do not add).

## Implementation phases

0. Core fix (independent): rework `LyricsHelper` selection — collect
   candidates under a fixed bounded timeout (no type-based deadline
   shrinking), rank by (type, matchScore, provider order) per Q1,
   cache only the winner. Extend the provider interface with optional
   scored candidates carrying source title/artist/duration; existing
   providers keep working via defaults. Add unit tests for the pure
   ranking function.
1. New no-auth sources: AMLL, PetitLyrics, Kuwo, Luna, RMM, SimpMusic
   (+ LunaBeat / Lyricify if their flows confirm simple) as Kotlin
   providers in `lyricsProvider` (OkHttp engine), app wrappers,
   registry entries, English strings, appended to default provider
   order.
2. Also included (owner decisions): NetEase (EAPI approach, fresh
   Kotlin implementation), QQ direct. Deezer excluded by owner.
- Accuracy extras: shared title cleanup, unified duration tolerance via
  match score, MusicBrainz title-suggestion fallback (throttled,
  cached), version-variant penalty.

Verification: unit tests (ranking, parsers), CI GMS beta build,
on-device matrix (word-synced / line-only / plain-only songs, live and
sped-up variants, CJK song for Kuwo/QQ/NetEase/PetitLyrics).

## Decisions (owner, 2026-12-13)

- Ranking: **hybrid** — discard bad matches (Morphe evidence
  thresholds), then word-synced > line-synced > plain, then match
  score, then provider order.
- Scope: **all Phase 1** — AMLL, PetitLyrics, Kuwo, Luna, RMM,
  SimpMusic, plus LunaBeat and Lyricify if their flows confirm simple.
- NetEase: **include** (EAPI approach, fresh Kotlin implementation).
- QQ direct: **include** as its own provider.
- Deezer: **exclude**. Musixmatch: **exclude** (already absent).
  bLyrics/Spotify: already in ViViX, no port.
- Headers: fresh ViViX headers on new Kotlin code; no Morphe
  headers/credit (no verbatim copying — see license note above).

## APK size ≤ 10 MB (from 15.12 MB in r42)

Measured r42 APK breakdown (compressed-in-APK bytes): DEX files
7.64 MB (51%), `resources.arsc` 3.58 MB (stored, ~35 locales),
`res/` 3.22 MB (incl. variable font 1.81 MB), META-INF/signing
0.18 MB, assets 0.13 MB, native libs ~0.03 MB total (all ABIs).

Techniques (estimated savings on the universal GMS APK):

- **T1 Font subset (est. −1.2 to −1.5 MB):** subset
  `google_sans_flex.ttf` (3.91 MB raw) to agreed scripts; optionally
  instance static weights actually used (Light 300 ×1 use, Normal
  400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800) instead of
  the full 100–900 variable font registered in `Type.kt`.
- **T2 Locales / `resources.arsc` (decided: keep all locales):**
  no splits, no dropped locales — `resources.arsc` stays ~3.58 MB.
  This caps the achievable reduction (see gap analysis).
- **T3 DEX trims (est. −1 to −2 MB):** remove NewPipeExtractor
  entirely (verified dead code: `YouTube.newPipePlayer` /
  `getNewPipeStreamUrls` have zero callers in app+innertube;
  innertubex extraction is the only live path); AppCompat, UCrop,
  and Vico retained (owner: no feature trims); exclude
  Rhino `Messages_*.properties` locales and duplicate proto
  descriptors via packaging rules (verify runtime need, ~0.1 MB);
  sign v2-only (drops v1 META-INF ~0.18 MB; minSdk 26 supports v2);
  tighten remaining blanket keeps where safe.
- **T4 Resources (est. −0.3 MB):** launcher mipmaps PNG → WebP,
  downscale oversized display images (`dev.webp` 147 KB etc.).
- **T5 Distribution note:** per-ABI APKs save only ~25 KB compressed
  (native libs are tiny after legacy packaging) — not a lever.

Decisions (owner): keep all locales; subset font glyphs only
(variable font kept); no feature/dependency trims (dead-code-only
NewPipe removal retained — zero callers, no behavior change; object
if unwanted).

Gap analysis: with all locales kept and no feature trims, T1+T3+T4
est. −3 to −4 MB → ~11–12 MB. ≤10 MB is only reachable if the
NewPipe+Rhino DEX share proves ≥3 MB when measured, or if the locale
decision is revisited. Verification: compare CI release asset sizes
against the r42 baseline (15,122,976 bytes), one technique at a
time where practical.

---

# APK size reduction — implementation plan

Approved scope: items 1, 2, 3 only. No version bump, no commits, no push,
no local Gradle build (AGENTS.md rule 9 — human/CI builds and verifies).

## 1. Dependency & code trims

- `shazamkit/Shazam.kt`: `HttpClient(CIO)` -> `HttpClient(OkHttp)`. CIO-only
  `engine { requestTimeout = 8000 }` replaced with the engine-agnostic
  `HttpTimeout` plugin (`requestTimeoutMillis = 8_000`), same behavior.
- `jiosaavn/SaavnClient.kt`: both `HttpClient(CIO)` -> `OkHttp`. CIO-only
  `engine { endpoint { ... } }` block dropped; existing `HttpTimeout`
  plugin below it is unchanged (OkHttp defaults are sufficient).
- `lyricsProvider` (`Paxsenix.kt`, `LrcLib.kt`, `BetterLyrics.kt`,
  `Unison.kt`): `CIO` -> `OkHttp` import + client. No engine blocks there.
- `lyricsProvider/KuGou.kt`: `HttpClient {}` (engine picked from classpath)
  -> explicit `HttpClient(OkHttp)`, so it cannot silently break when CIO
  leaves the classpath. Same house style as `YouLyPlus.kt`.
- Remove `implementation(libs.ktor.client.cio)` from `shazamkit`,
  `jiosaavn`, and `lyricsProvider` (verified by grep: these are the only
  modules declaring it; `innertube`, `Motionartwork`, and `artistvideo`
  already use OkHttp explicitly and never declared CIO).
- Remove the now-unused `ktor-client-cio` entry from `gradle/libs.versions.toml`.
- `commons-lang3`: only used for 8-char letter IDs in
  `PlaylistEntity.generatePlaylistId()` and `ArtistEntity.generateArtistId()`.
  Replace `RandomStringUtils.insecure().next(8, true, false)` with an inline
  `letters.random()` alphabet (same A-Z/a-z charset, same `LP`/`LA` prefixes).
  Remove `implementation(libs.apache.lang3)` from `app/build.gradle.kts` and
  the `apache-lang3`/`apacheLang3` entries from `libs.versions.toml`
  (verified: no other usages in the repo).

## 2. Gradle packaging, ABI filters & R8 rules

- `app/build.gradle.kts`: wire each ABI flavor's `ndk.abiFilters` —
  `universal` = all four (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`),
  `arm64` = `arm64-v8a`, `armeabi` = `armeabi-v7a`, `x86` = `x86`,
  `x86_64` = `x86_64`. Today every flavor packages every ABI's `.so`.
- `packaging.jniLibs.useLegacyPackaging = true`: `.so` files are compressed
  in the APK and extracted on install (smaller download, extracted at install).
- `vcsInfo { include = false }`: stop embedding VCS info in the APK.
- `app/proguard-rules.pro`: replace blanket `-keep class X.** { *; }` with
  member-preserving `-keepclassmembers` for `com.music.innertube.**`,
  `com.metrolist.innertubex.**`, `com.music.vivi.playback.queues.**`
  (members of reachable classes are preserved; only unreachable classes can
  now be shrunk/obfuscated — no `Class.forName` usage exists in `app/src`).
  For `com.music.shazamkit.models.**` and `com.music.vivi.listentogether.**`,
  delete the blanket keep and rely on the serializer `keepclassmembers`
  rules already directly below them. For UCrop, keep only
  `UCropActivity` explicitly (declared in the manifest; the rest is
  reachable from it).
- Untouched on purpose: Cast/Google keeps (GMS flavor only), Room keeps,
  Kotlin-serialization keeps, `PersistQueue`/`PersistPlayerState`/`QueueData`/
  `QueueType` full keeps — they are `java.io.Serializable`, so class names
  are part of the on-disk persisted-queue format.

## 3. Drawable WebP conversion

Convert the photographic PNG/JPG files >= ~20 KB in
`app/src/main/res/drawable/` to WebP with `cwebp` (installed via apt;
resource names are extension-agnostic, so no code/XML changes):
`dev`, `wrappedtwo`, `newwrapped`, `woman_4` (lossy q85, from JPG) and
`icon`, `man`, `man_1`..`man_6`, `woman`, `woman_1`..`woman_3`,
`luxury_women` (lossy q85, from PNG). The three `qrcode_link*` PNGs get
lossless WebP instead (sharp module edges must stay scannable).
Delete `collab.jpg` (84 KB) — its only reference is commented-out code in
`AboutScreen.kt`; recoverable from git history if ever re-enabled.
Untouched: launcher mipmaps, densities, already-WebP `weeknd.webp`,
small (<20 KB) icons, and all `values-*` localization files.

## Verification (human / GitHub Actions — no local build)

1. CI release build succeeds for `universalGms` + `universalFoss`
   (and one `arm64` flavor build), APK noticeably smaller than previous.
2. Runtime checks: Shazam recognition, Saavn fallback, lyrics providers
   (LRCLIB/BetterLyrics/Unison/Paxsenix/KuGou), queue restore after restart,
   UCrop playlist-art crop, Wrapped playlist artwork, ListenTogether
   avatars, QR-code sharing screens.

Skipped: font subsetting of `google_sans_flex.ttf` (3.8 MB, item 4 —
needs a glyph-coverage decision), APK splits, and deleting other unused
drawables (release `shrinkResources` already strips unused resources).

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
