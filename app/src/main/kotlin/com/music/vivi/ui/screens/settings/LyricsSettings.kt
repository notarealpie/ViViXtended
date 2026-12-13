/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.settings

import com.music.vivi.ui.theme.LocalPureBlack
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.EnableBetterLyricsKey
import com.music.vivi.constants.EnableBetterLyricsPortatoKey
import com.music.vivi.constants.EnableBiniLyricsKey
import com.music.vivi.constants.EnableAMLLKey
import com.music.vivi.constants.EnableKuwoKey
import com.music.vivi.constants.EnableLunaBeatKey
import com.music.vivi.constants.EnableLunaKey
import com.music.vivi.constants.EnableLyricifyKey
import com.music.vivi.constants.EnableNetEaseKey
import com.music.vivi.constants.EnablePetitLyricsKey
import com.music.vivi.constants.EnableQQMusicKey
import com.music.vivi.constants.EnableRMMKey
import com.music.vivi.constants.EnableSimpMusicKey
import com.music.vivi.constants.EnableGeniusLyricsKey
import com.music.vivi.constants.EnableKugouKey
import com.music.vivi.constants.EnableLrcCxKey
import com.music.vivi.constants.EnableLrcLibKey
import com.music.vivi.constants.EnableLrcRedKey
import com.music.vivi.constants.EnableLyricsThumbnailPlayPauseKey
import com.music.vivi.constants.EnablePaxsenixKey
import com.music.vivi.constants.EnableSpotifyLyricsKey
import com.music.vivi.constants.EnableUnisonKey
import com.music.vivi.constants.EnableYouLyPlusKey
import com.music.vivi.constants.EnableYouTubeLyricsKey
import com.music.vivi.constants.LyricsAccentColorKey
import com.music.vivi.constants.LyricsAnimationStyle
import com.music.vivi.constants.LyricsAnimationStyleKey
import com.music.vivi.constants.LyricsBoldKey
import com.music.vivi.constants.LyricsClickKey
import com.music.vivi.constants.LyricsPieGlowKey
import com.music.vivi.constants.LyricsPrioritizeSyncAccuracyKey
import com.music.vivi.constants.LyricsProviderOrderKey
import com.music.vivi.constants.LyricsScrollKey
import com.music.vivi.constants.LyricsTextPositionKey
import com.music.vivi.constants.PureBlackKey
import com.music.vivi.constants.SpotifySessionKey
import com.music.vivi.constants.SwipeLyricsKey
import com.music.vivi.constants.ViViXDefaults
import com.music.vivi.lyrics.LyricsProviderRegistry
import com.music.vivi.ui.component.DraggableLyricsProviderItem
import com.music.vivi.ui.component.DraggableLyricsProviderList
import com.music.vivi.ui.component.EnumDialog
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.rememberEnumPreference
import com.music.vivi.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LyricsSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val pureBlack by rememberPreference(PureBlackKey, defaultValue = false)

    // Display & behavior preferences (migrated from AppearanceSettings)
    val (lyricsPosition, onLyricsPositionChange) = rememberEnumPreference(
        LyricsTextPositionKey,
        defaultValue = LyricsPosition.LEFT,
    )
    val (lyricsAnimationStyle, onLyricsAnimationStyleChange) = rememberEnumPreference(
        LyricsAnimationStyleKey,
        defaultValue = ViViXDefaults.LYRICS_ANIMATION_STYLE,
    )
    val (lyricsBold, onLyricsBoldChange) = rememberPreference(LyricsBoldKey, defaultValue = ViViXDefaults.LYRICS_BOLD)
    val (lyricsPieGlow, onLyricsPieGlowChange) = rememberPreference(LyricsPieGlowKey, defaultValue = ViViXDefaults.LYRICS_PIE_GLOW)
    val (lyricsAccentColor, onLyricsAccentColorChange) = rememberPreference(LyricsAccentColorKey, defaultValue = ViViXDefaults.LYRICS_ACCENT_COLOR)
    val (lyricsClick, onLyricsClickChange) = rememberPreference(LyricsClickKey, defaultValue = true)
    val (lyricsScroll, onLyricsScrollChange) = rememberPreference(LyricsScrollKey, defaultValue = true)
    val (swipeLyrics, onSwipeLyricsChange) = rememberPreference(SwipeLyricsKey, defaultValue = ViViXDefaults.LYRICS_SWIPE)
    val (enableLyricsThumbnailPlayPause, onEnableLyricsThumbnailPlayPauseChange) = rememberPreference(
        EnableLyricsThumbnailPlayPauseKey,
        defaultValue = false,
    )

    // Provider preferences (migrated from ContentSettings)
    val (enableKugou, onEnableKugouChange) = rememberPreference(key = EnableKugouKey, defaultValue = true)
    val (enableLrclib, onEnableLrclibChange) = rememberPreference(key = EnableLrcLibKey, defaultValue = true)
    val (enableLrcRed, onEnableLrcRedChange) = rememberPreference(key = EnableLrcRedKey, defaultValue = true)
    val (enableLrcCx, onEnableLrcCxChange) = rememberPreference(key = EnableLrcCxKey, defaultValue = true)
    val (enableBetterLyrics, onEnableBetterLyricsChange) = rememberPreference(key = EnableBetterLyricsKey, defaultValue = true)
    val (enableBetterLyricsPortato, onEnableBetterLyricsPortatoChange) = rememberPreference(key = EnableBetterLyricsPortatoKey, defaultValue = true)
    val (enableGenius, onEnableGeniusChange) = rememberPreference(key = EnableGeniusLyricsKey, defaultValue = true)
    val (enableYouTubeLyrics, onEnableYouTubeLyricsChange) = rememberPreference(key = EnableYouTubeLyricsKey, defaultValue = true)
    val (enableYouLyPlus, onEnableYouLyPlusChange) = rememberPreference(key = EnableYouLyPlusKey, defaultValue = true)
    val (enablePaxsenix, onEnablePaxsenixChange) = rememberPreference(key = EnablePaxsenixKey, defaultValue = true)
    val (enableUnison, onEnableUnisonChange) = rememberPreference(key = EnableUnisonKey, defaultValue = true)
    val (enableBiniLyrics, onEnableBiniLyricsChange) = rememberPreference(key = EnableBiniLyricsKey, defaultValue = true)
    val (enableSpotifyLyrics, onEnableSpotifyLyricsChange) = rememberPreference(key = EnableSpotifyLyricsKey, defaultValue = false)
    val (enableAMLL, onEnableAMLLChange) = rememberPreference(key = EnableAMLLKey, defaultValue = true)
    val (enablePetitLyrics, onEnablePetitLyricsChange) = rememberPreference(key = EnablePetitLyricsKey, defaultValue = true)
    val (enableKuwo, onEnableKuwoChange) = rememberPreference(key = EnableKuwoKey, defaultValue = true)
    val (enableLuna, onEnableLunaChange) = rememberPreference(key = EnableLunaKey, defaultValue = true)
    val (enableRMM, onEnableRMMChange) = rememberPreference(key = EnableRMMKey, defaultValue = true)
    val (enableSimpMusic, onEnableSimpMusicChange) = rememberPreference(key = EnableSimpMusicKey, defaultValue = true)
    val (enableLunaBeat, onEnableLunaBeatChange) = rememberPreference(key = EnableLunaBeatKey, defaultValue = true)
    val (enableLyricify, onEnableLyricifyChange) = rememberPreference(key = EnableLyricifyKey, defaultValue = true)
    val (enableNetEase, onEnableNetEaseChange) = rememberPreference(key = EnableNetEaseKey, defaultValue = true)
    val (enableQQMusic, onEnableQQMusicChange) = rememberPreference(key = EnableQQMusicKey, defaultValue = true)
    val (spotifySessionJson, _) = rememberPreference(key = SpotifySessionKey, defaultValue = "")
    val isSpotifySignedIn = spotifySessionJson.isNotBlank()
    val (lyricsProviderOrder, onLyricsProviderOrderChange) = rememberPreference(
        key = LyricsProviderOrderKey,
        defaultValue = "",
    )
    val (lyricsPrioritizeSyncAccuracy, onLyricsPrioritizeSyncAccuracyChange) = rememberPreference(
        key = LyricsPrioritizeSyncAccuracyKey,
        defaultValue = true,
    )

    var showLyricsPositionDialog by rememberSaveable { mutableStateOf(false) }
    var showLyricsAnimationStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showProviderPrioritySheet by rememberSaveable { mutableStateOf(false) }

    if (showLyricsPositionDialog) {
        EnumDialog(
            onDismiss = { showLyricsPositionDialog = false },
            onSelect = {
                onLyricsPositionChange(it)
                showLyricsPositionDialog = false
            },
            title = stringResource(R.string.lyrics_text_position),
            current = lyricsPosition,
            values = LyricsPosition.entries,
            valueText = {
                when (it) {
                    LyricsPosition.LEFT -> stringResource(R.string.left)
                    LyricsPosition.CENTER -> stringResource(R.string.center)
                    LyricsPosition.RIGHT -> stringResource(R.string.right)
                }
            },
        )
    }

    if (showLyricsAnimationStyleDialog) {
        EnumDialog(
            onDismiss = { showLyricsAnimationStyleDialog = false },
            onSelect = {
                onLyricsAnimationStyleChange(it)
                showLyricsAnimationStyleDialog = false
            },
            title = stringResource(R.string.lyrics_animation_style),
            current = lyricsAnimationStyle,
            values = LyricsAnimationStyle.entries,
            valueText = {
                when (it) {
                    LyricsAnimationStyle.VIVIMUSIC_1 -> stringResource(R.string.vivimusic_1)
                    LyricsAnimationStyle.METRO_LYRICS -> stringResource(R.string.lyrics_animation_metro)
                    LyricsAnimationStyle.PIE_BOUNCY -> stringResource(R.string.lyrics_animation_pie_bouncy)
                    LyricsAnimationStyle.PIE_SWIPE -> stringResource(R.string.lyrics_animation_pie_swipe)
                    LyricsAnimationStyle.PIE_SIGNATURE -> stringResource(R.string.lyrics_animation_pie_signature)
                    LyricsAnimationStyle.PIEXPRESSIVE -> stringResource(R.string.lyrics_animation_piexpressive)
                }
            },
        )
    }

    if (showProviderPrioritySheet && !lyricsPrioritizeSyncAccuracy) {
        val defaultOrder = LyricsProviderRegistry.getDefaultProviderOrder()
        val enabledProviders = setOfNotNull(
            "YouTubeMusic".takeIf { enableYouTubeLyrics },
            "LrcLib".takeIf { enableLrclib },
            "LrcRed".takeIf { enableLrcRed },
            "LrcCx".takeIf { enableLrcCx },
            "Kugou".takeIf { enableKugou },
            "BetterLyrics".takeIf { enableBetterLyrics },
            "BetterLyricsPortato".takeIf { enableBetterLyricsPortato },
            "YouLyPlus".takeIf { enableYouLyPlus },
            "Paxsenix".takeIf { enablePaxsenix },
            "Unison".takeIf { enableUnison },
            "BiniLyrics".takeIf { enableBiniLyrics },
            "Spotify".takeIf { enableSpotifyLyrics },
            "Genius".takeIf { enableGenius },
            "AMLL".takeIf { enableAMLL },
            "PetitLyrics".takeIf { enablePetitLyrics },
            "Kuwo".takeIf { enableKuwo },
            "Luna".takeIf { enableLuna },
            "RMM".takeIf { enableRMM },
            "SimpMusic".takeIf { enableSimpMusic },
            "LunaBeat".takeIf { enableLunaBeat },
            "Lyricify".takeIf { enableLyricify },
            "NetEase".takeIf { enableNetEase },
            "QQ".takeIf { enableQQMusic },
        )
        val savedOrder = LyricsProviderRegistry.deserializeProviderOrder(lyricsProviderOrder)
        val normalizedOrder = savedOrder + defaultOrder.filter { it !in savedOrder }
        val lyricsIcon = painterResource(R.drawable.lyrics)
        val draggableItems = remember { mutableStateListOf<DraggableLyricsProviderItem>() }

        LaunchedEffect(normalizedOrder, enabledProviders) {
            val orderedEnabled = normalizedOrder.filter { it in enabledProviders }
            draggableItems.clear()
            draggableItems.addAll(
                orderedEnabled.map { name ->
                    DraggableLyricsProviderItem(
                        id = name,
                        name = LyricsProviderRegistry.getDisplayName(name),
                        icon = lyricsIcon,
                    )
                }
            )
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProviderPrioritySheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = if (LocalPureBlack.current) Color.Black else MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.lyrics_provider_priority),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.lyrics_provider_priority_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                ) {
                    DraggableLyricsProviderList(
                        items = draggableItems,
                        enabled = !lyricsPrioritizeSyncAccuracy,
                        onItemsReordered = { reordered ->
                            if (!lyricsPrioritizeSyncAccuracy) {
                                val enabledOrder = reordered.map { it.id }
                                val rest = normalizedOrder.filter { it !in enabledProviders }
                                onLyricsProviderOrderChange(
                                    LyricsProviderRegistry.serializeProviderOrder(enabledOrder + rest)
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { showProviderPrioritySheet = false },
                        shape = CircleShape,
                    ) {
                        Text(text = stringResource(R.string.close))
                    }
                }
            }
        }
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ExpressiveSettingGroup(
            title = stringResource(R.string.lyrics_display_section),
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.lyrics_text_position)) },
                    searchKey = R.string.lyrics_text_position,
                    description = {
                        Text(
                            when (lyricsPosition) {
                                LyricsPosition.LEFT -> stringResource(R.string.left)
                                LyricsPosition.CENTER -> stringResource(R.string.center)
                                LyricsPosition.RIGHT -> stringResource(R.string.right)
                            }
                        )
                    },
                    onClick = { showLyricsPositionDialog = true },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.lyrics_animation_style)) },
                    searchKey = R.string.lyrics_animation_style,
                    description = {
                        Text(
                            when (lyricsAnimationStyle) {
                                LyricsAnimationStyle.VIVIMUSIC_1 -> stringResource(R.string.vivimusic_1)
                                LyricsAnimationStyle.METRO_LYRICS -> stringResource(R.string.lyrics_animation_metro)
                                LyricsAnimationStyle.PIE_BOUNCY -> stringResource(R.string.lyrics_animation_pie_bouncy)
                                LyricsAnimationStyle.PIE_SWIPE -> stringResource(R.string.lyrics_animation_pie_swipe)
                                LyricsAnimationStyle.PIE_SIGNATURE -> stringResource(R.string.lyrics_animation_pie_signature)
                                LyricsAnimationStyle.PIEXPRESSIVE -> stringResource(R.string.lyrics_animation_piexpressive)
                            }
                        )
                    },
                    onClick = { showLyricsAnimationStyleDialog = true },
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.lyrics_bold,
                    descRes = R.string.lyrics_bold_desc,
                    checked = lyricsBold,
                    onCheckedChange = onLyricsBoldChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.lyrics_pie_glow,
                    descRes = R.string.lyrics_pie_glow_desc,
                    checked = lyricsPieGlow,
                    onCheckedChange = onLyricsPieGlowChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.palette,
                    titleRes = R.string.accent_color_lyrics,
                    descRes = R.string.accent_color_lyrics_desc,
                    checked = lyricsAccentColor,
                    onCheckedChange = onLyricsAccentColorChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.lyrics_click_change,
                    descRes = null,
                    checked = lyricsClick,
                    onCheckedChange = onLyricsClickChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.lyrics_auto_scroll,
                    descRes = null,
                    checked = lyricsScroll,
                    onCheckedChange = onLyricsScrollChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.swipe,
                    titleRes = R.string.lyrics_swipe_to_change_song,
                    descRes = R.string.lyrics_swipe_to_change_song_desc,
                    checked = swipeLyrics,
                    onCheckedChange = onSwipeLyricsChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.play,
                    titleRes = R.string.lyrics_thumbnail_play_pause,
                    descRes = R.string.lyrics_thumbnail_play_pause_desc,
                    checked = enableLyricsThumbnailPlayPause,
                    onCheckedChange = onEnableLyricsThumbnailPlayPauseChange,
                ),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.lyrics_tools_section),
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.language_korean_latin),
                    title = { Text(stringResource(R.string.lyrics_romanization)) },
                    searchKey = R.string.lyrics_romanization,
                    onClick = { navController.navigate("settings/content/romanization") },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.translate),
                    title = { Text(stringResource(R.string.ai_integration_settings)) },
                    description = { Text(stringResource(R.string.setting_ai_lyrics_translation_desc)) },
                    onClick = { navController.navigate("settings/ai") },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.tune),
                    title = { Text(stringResource(R.string.lyrics_provider_priority)) },
                    searchKey = R.string.lyrics_provider_priority,
                    description = { Text(stringResource(R.string.lyrics_provider_priority_desc)) },
                    enabled = !lyricsPrioritizeSyncAccuracy,
                    onClick = if (!lyricsPrioritizeSyncAccuracy) {
                        { showProviderPrioritySheet = true }
                    } else null,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.lyrics_prioritize_sync_accuracy,
                    descRes = R.string.lyrics_prioritize_sync_accuracy_desc,
                    checked = lyricsPrioritizeSyncAccuracy,
                    onCheckedChange = { enabled ->
                        onLyricsPrioritizeSyncAccuracyChange(enabled)
                        if (enabled) showProviderPrioritySheet = false
                    },
                ),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.lyrics_providers_section),
            items = listOf(
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_lrclib,
                    descRes = null,
                    checked = enableLrclib,
                    onCheckedChange = onEnableLrclibChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_lrcred,
                    descRes = R.string.enable_lrcred_desc,
                    checked = enableLrcRed,
                    onCheckedChange = onEnableLrcRedChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_lrccx,
                    descRes = R.string.enable_lrccx_desc,
                    checked = enableLrcCx,
                    onCheckedChange = onEnableLrcCxChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_kugou,
                    descRes = null,
                    checked = enableKugou,
                    onCheckedChange = onEnableKugouChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_better_lyrics,
                    descRes = R.string.enable_better_lyrics_desc,
                    checked = enableBetterLyrics,
                    onCheckedChange = onEnableBetterLyricsChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_better_lyrics_portato,
                    descRes = R.string.enable_better_lyrics_portato_desc,
                    checked = enableBetterLyricsPortato,
                    onCheckedChange = onEnableBetterLyricsPortatoChange,
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.spotify),
                    title = { Text(stringResource(R.string.enable_spotify_lyrics)) },
                    searchKey = R.string.enable_spotify_lyrics,
                    description = { Text(stringResource(R.string.enable_spotify_lyrics_desc)) },
                    enabled = isSpotifySignedIn,
                    trailingContent = {
                        Switch(
                            checked = enableSpotifyLyrics && isSpotifySignedIn,
                            onCheckedChange = onEnableSpotifyLyricsChange,
                            enabled = isSpotifySignedIn,
                            thumbContent = {
                                Icon(
                                    painter = painterResource(
                                        id = if (enableSpotifyLyrics && isSpotifySignedIn) R.drawable.check else R.drawable.close
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize),
                                )
                            },
                        )
                    },
                    onClick = { if (isSpotifySignedIn) onEnableSpotifyLyricsChange(!enableSpotifyLyrics) },
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_youlyplus,
                    descRes = R.string.enable_youlyplus_desc,
                    checked = enableYouLyPlus,
                    onCheckedChange = onEnableYouLyPlusChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_paxsenix,
                    descRes = R.string.enable_paxsenix_desc,
                    checked = enablePaxsenix,
                    onCheckedChange = onEnablePaxsenixChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_unison,
                    descRes = R.string.enable_unison_desc,
                    checked = enableUnison,
                    onCheckedChange = onEnableUnisonChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_bini_lyrics,
                    descRes = R.string.enable_bini_lyrics_desc,
                    checked = enableBiniLyrics,
                    onCheckedChange = onEnableBiniLyricsChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_genius_lyrics,
                    descRes = R.string.enable_genius_lyrics_desc,
                    checked = enableGenius,
                    onCheckedChange = onEnableGeniusChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_youtube_lyrics,
                    descRes = R.string.enable_youtube_lyrics_desc,
                    checked = enableYouTubeLyrics,
                    onCheckedChange = onEnableYouTubeLyricsChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_amll,
                    descRes = R.string.enable_amll_desc,
                    checked = enableAMLL,
                    onCheckedChange = onEnableAMLLChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_petit_lyrics,
                    descRes = R.string.enable_petit_lyrics_desc,
                    checked = enablePetitLyrics,
                    onCheckedChange = onEnablePetitLyricsChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_kuwo,
                    descRes = R.string.enable_kuwo_desc,
                    checked = enableKuwo,
                    onCheckedChange = onEnableKuwoChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_luna,
                    descRes = R.string.enable_luna_desc,
                    checked = enableLuna,
                    onCheckedChange = onEnableLunaChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_rmm,
                    descRes = R.string.enable_rmm_desc,
                    checked = enableRMM,
                    onCheckedChange = onEnableRMMChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_simp_music,
                    descRes = R.string.enable_simp_music_desc,
                    checked = enableSimpMusic,
                    onCheckedChange = onEnableSimpMusicChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_luna_beat,
                    descRes = R.string.enable_luna_beat_desc,
                    checked = enableLunaBeat,
                    onCheckedChange = onEnableLunaBeatChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_lyricify,
                    descRes = R.string.enable_lyricify_desc,
                    checked = enableLyricify,
                    onCheckedChange = onEnableLyricifyChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_netease,
                    descRes = R.string.enable_netease_desc,
                    checked = enableNetEase,
                    onCheckedChange = onEnableNetEaseChange,
                ),
                lyricsSwitchItem(
                    iconRes = R.drawable.lyrics,
                    titleRes = R.string.enable_qq_music,
                    descRes = R.string.enable_qq_music_desc,
                    checked = enableQQMusic,
                    onCheckedChange = onEnableQQMusicChange,
                ),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    TopAppBar(
        title = { Text(stringResource(R.string.lyrics)) },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun lyricsSwitchItem(
    iconRes: Int,
    titleRes: Int,
    descRes: Int?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
): Material3SettingsItem = Material3SettingsItem(
    icon = painterResource(iconRes),
    title = { Text(stringResource(titleRes)) },
    searchKey = titleRes,
    description = descRes?.let { { Text(stringResource(it)) } },
    trailingContent = {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = {
                Icon(
                    painter = painterResource(id = if (checked) R.drawable.check else R.drawable.close),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
        )
    },
    onClick = { onCheckedChange(!checked) },
)
