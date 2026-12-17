/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.menu

import android.app.SearchManager
import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.music.vivi.LocalDatabase
import com.music.vivi.R
import com.music.vivi.db.entities.LyricsEntity
import com.music.vivi.db.entities.SongEntity
import com.music.vivi.models.MediaMetadata
import com.music.vivi.ui.component.DefaultDialog
import com.music.vivi.ui.component.ExpressiveMenuBadge
import com.music.vivi.ui.component.ExpressiveMenuHeaderCard
import com.music.vivi.ui.component.ExpressiveMenuSectionLabel
import com.music.vivi.ui.component.ExpressiveQuickAction
import com.music.vivi.ui.component.ExpressiveQuickActionRow
import com.music.vivi.ui.component.ListDialog
import com.music.vivi.ui.component.Material3MenuGroup
import com.music.vivi.ui.component.Material3MenuItemData
import com.music.vivi.ui.component.TextFieldDialog
import com.music.vivi.viewmodels.LyricsMenuViewModel
import com.music.vivi.constants.OpenRouterApiKey
import com.music.vivi.constants.ViViXDefaults
import com.music.vivi.constants.DeeplApiKey
import com.music.vivi.constants.AiProviderKey
import com.music.vivi.constants.AiTranscriptionActiveSongIdKey
import com.music.vivi.constants.AiTranscriptionPersistentKey
import com.music.vivi.constants.AiTranslationActiveSongIdKey
import com.music.vivi.constants.AiTranslationPersistentKey
import com.music.vivi.constants.EnableAiTranslationKey
import com.music.vivi.constants.EnableAiTranscriptionKey
import com.music.vivi.constants.TranslateLanguageKey
import com.music.vivi.constants.TranslateLyricsKey
import com.music.vivi.constants.LyricsRomanizeKey
import com.music.vivi.constants.OpenRouterBaseUrlKey
import com.music.vivi.constants.OpenRouterModelKey
import com.music.vivi.constants.DeeplFormalityKey
import com.music.vivi.lyrics.LyricsRomanizationHelper
import com.music.vivi.lyrics.LyricsTranslationHelper
import androidx.datastore.preferences.core.edit
import com.music.vivi.lyrics.LyricsUtils
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.listItemShape
import com.music.vivi.utils.rememberPreference
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LyricsMenu(
    lyricsProvider: () -> LyricsEntity?,
    songProvider: () -> SongEntity?,
    mediaMetadataProvider: () -> MediaMetadata,
    onDismiss: () -> Unit,
    onShowOffsetDialog: () -> Unit = {},
    viewModel: LyricsMenuViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    
    val openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
    val deeplApiKey by rememberPreference(DeeplApiKey, "")
    val aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
    val openRouterBaseUrl by rememberPreference(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
    val openRouterModel by rememberPreference(OpenRouterModelKey, "google/gemini-2.5-flash-lite")
    val deeplFormality by rememberPreference(DeeplFormalityKey, "default")
    val coroutineScope = rememberCoroutineScope()
    val enableAiTranslationPref by rememberPreference(EnableAiTranslationKey, false)
    val enableAiTranscriptionPref by rememberPreference(EnableAiTranscriptionKey, false)
    val aiTranslationPersistent by rememberPreference(AiTranslationPersistentKey, true)
    val aiTranscriptionPersistent by rememberPreference(AiTranscriptionPersistentKey, true)
    val aiTranslationActiveSongId by rememberPreference(AiTranslationActiveSongIdKey, "")
    val aiTranscriptionActiveSongId by rememberPreference(AiTranscriptionActiveSongIdKey, "")
    val translateLyricsEnabled by rememberPreference(TranslateLyricsKey, defaultValue = false)
    val translateLanguage by rememberPreference(TranslateLanguageKey, "en")

    val currentSongId = mediaMetadataProvider().id
    val enableAiTranslation = LyricsTranslationHelper.isModeActiveForSong(
        masterEnabled = translateLyricsEnabled,
        modeEnabled = enableAiTranslationPref,
        isPersistent = aiTranslationPersistent,
        activeSongId = aiTranslationActiveSongId,
        currentSongId = currentSongId,
    )
    val enableAiTranscription = LyricsTranslationHelper.isModeActiveForSong(
        masterEnabled = translateLyricsEnabled,
        modeEnabled = enableAiTranscriptionPref,
        isPersistent = aiTranscriptionPersistent,
        activeSongId = aiTranscriptionActiveSongId,
        currentSongId = currentSongId,
    )

    val isAiConfigured = LyricsTranslationHelper.isAiConfigured(
        provider = aiProvider,
        openRouterApiKey = openRouterApiKey,
        deeplApiKey = deeplApiKey,
        baseUrl = openRouterBaseUrl,
        model = openRouterModel,
    )
    val supportsAiTranscription = aiProvider != "DeepL"
    val hasActiveLocalRomanization by LyricsRomanizationHelper.hasActiveLocalRomanization.collectAsState()

    var showTranscriptionWarningDialog by rememberSaveable { mutableStateOf(false) }

    var showEditDialog by rememberSaveable {
        mutableStateOf(false)
    }

    if (showEditDialog) {
        TextFieldDialog(
            onDismiss = { showEditDialog = false },
            icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
            title = { Text(text = mediaMetadataProvider().title) },
            initialTextFieldValue = TextFieldValue(lyricsProvider()?.lyrics.orEmpty()),
            singleLine = false,
            onDone = {
                val existing = lyricsProvider()
                val unchanged = existing != null && existing.lyrics == it
                database.query {
                    upsert(
                        LyricsEntity(
                            id = mediaMetadataProvider().id,
                            lyrics = it,
                            provider = existing?.provider ?: "Manual",
                            translatedLyrics = if (unchanged) existing!!.translatedLyrics else "",
                            translationLanguage = if (unchanged) existing!!.translationLanguage else "",
                            translationMode = if (unchanged) existing!!.translationMode else "",
                        ),
                    )
                }
            },
        )
    }

    var showSearchDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var showSearchResultDialog by rememberSaveable {
        mutableStateOf(false)
    }

    val searchMediaMetadata =
        remember(showSearchDialog) {
            mediaMetadataProvider()
        }
    val (titleField, onTitleFieldChange) =
        rememberSaveable(showSearchDialog, stateSaver = TextFieldValue.Saver) {
            mutableStateOf(
                TextFieldValue(
                    text = mediaMetadataProvider().title,
                ),
            )
        }
    val (artistField, onArtistFieldChange) =
        rememberSaveable(showSearchDialog, stateSaver = TextFieldValue.Saver) {
            mutableStateOf(
                TextFieldValue(
                    text = mediaMetadataProvider().artists.joinToString { it.name },
                ),
            )
        }

    val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsState()

    if (showSearchDialog) {
        DefaultDialog(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            onDismiss = { showSearchDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.search),
                    contentDescription = null
                )
            },
            title = { Text(stringResource(R.string.search_lyrics)) },
            buttons = {
                TextButton(
                    onClick = { showSearchDialog = false },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }

                Spacer(Modifier.width(8.dp))

                TextButton(
                    onClick = {
                        showSearchDialog = false
                        onDismiss()
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_WEB_SEARCH).apply {
                                    putExtra(
                                        SearchManager.QUERY,
                                        "${artistField.text} ${titleField.text} lyrics"
                                    )
                                },
                            )
                        } catch (_: Exception) {
                        }
                    },
                ) {
                    Text(stringResource(R.string.search_online))
                }

                Spacer(Modifier.width(8.dp))

                TextButton(
                    onClick = {
                        // Try search regardless of network status indicator
                        // as it might be a false negative
                        viewModel.search(
                            searchMediaMetadata.id,
                            titleField.text,
                            artistField.text,
                            searchMediaMetadata.duration,
                            searchMediaMetadata.album?.title
                        )
                        showSearchResultDialog = true
                        
                        // Show warning only if network is definitely unavailable
                        if (!isNetworkAvailable) {
                            Toast.makeText(context, context.getString(R.string.error_no_internet), Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        ) {
            OutlinedTextField(
                value = titleField,
                onValueChange = onTitleFieldChange,
                singleLine = true,
                label = { Text(stringResource(R.string.song_title)) },
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = artistField,
                onValueChange = onArtistFieldChange,
                singleLine = true,
                label = { Text(stringResource(R.string.song_artists)) },
            )
        }
    }

    if (showSearchResultDialog) {
        val results by viewModel.results.collectAsState()
        val isLoading by viewModel.isLoading.collectAsState()

        var expandedItemIndex by rememberSaveable {
            mutableIntStateOf(-1)
        }

        ListDialog(
            onDismiss = {
                showSearchResultDialog = false
                viewModel.cancelSearch()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 480.dp),
        ) {
            itemsIndexed(results) { index, result ->
                val resultShape = listItemShape(index, results.size, radius = 18.dp)
                val resultSyncType = remember(result.lyrics) {
                    LyricsUtils.getSyncType(result.lyrics)
                }
                Surface(
                    shape = resultShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(resultShape)
                        .clickable {
                            onDismiss()
                            viewModel.cancelSearch()
                            database.query {
                                upsert(
                                    LyricsEntity(
                                        id = searchMediaMetadata.id,
                                        lyrics = result.lyrics,
                                        provider = result.providerName,
                                    ),
                                )
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .animateContentSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = result.lyrics,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (index == expandedItemIndex) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExpressiveMenuBadge(
                                    text = result.providerName,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                when (resultSyncType) {
                                    LyricsUtils.SyncType.WORD -> ExpressiveMenuBadge(
                                        text = stringResource(R.string.lyrics_word_synced_badge),
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        leadingIcon = R.drawable.graphic_eq,
                                    )
                                    LyricsUtils.SyncType.LINE -> ExpressiveMenuBadge(
                                        text = stringResource(R.string.lyrics_synced_badge),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        leadingIcon = R.drawable.sync,
                                    )
                                    LyricsUtils.SyncType.NONE -> Unit
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                expandedItemIndex = if (expandedItemIndex == index) -1 else index
                            },
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (index == expandedItemIndex) R.drawable.expand_less else R.drawable.expand_more
                                ),
                                contentDescription = null,
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        CircularWavyProgressIndicator()
                    }
                }
            }

            if (!isLoading && results.isEmpty()) {
                item {
                    Text(
                        text = context.getString(R.string.lyrics_not_found),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                    )
                }
            }
        }
    }

    var showRomanizationDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var showRomanization by rememberSaveable { mutableStateOf(false) }
    val (romanizeLyrics, onRomanizeLyricsChange) = rememberPreference(LyricsRomanizeKey, defaultValue = ViViXDefaults.LYRICS_ROMANIZE)

    var lyricsOffset by rememberSaveable { mutableIntStateOf(songProvider()?.lyricsOffset ?: 0) }

    LaunchedEffect(songProvider()) {
        lyricsOffset = songProvider()?.lyricsOffset ?: 0
    }

    val updateAiModeToggle: (String, Boolean) -> Unit = { mode, enable ->
        coroutineScope.launch {
            context.dataStore.edit { preferences ->
                LyricsTranslationHelper.applyModeToggle(
                    preferences = preferences,
                    mode = mode,
                    enable = enable,
                    songId = mediaMetadataProvider().id,
                )
            }
        }
        if (!enable) {
            if (mode == LyricsTranslationHelper.MODE_TRANSCRIPTION) {
                LyricsTranslationHelper.triggerClearTranscriptionOnly()
            } else {
                LyricsTranslationHelper.triggerClearTranslationOnly()
            }
        }
    }

    val toggleAiTranslation: (Boolean) -> Unit = { enable ->
        updateAiModeToggle(LyricsTranslationHelper.MODE_TRANSLATION, enable)
    }

    val toggleAiTranscription: (Boolean) -> Unit = { enable ->
        if (enable && hasActiveLocalRomanization && romanizeLyrics) {
            showTranscriptionWarningDialog = true
        } else {
            updateAiModeToggle(LyricsTranslationHelper.MODE_TRANSCRIPTION, enable)
        }
    }

    if (showTranscriptionWarningDialog) {
        AlertDialog(
            onDismissRequest = { showTranscriptionWarningDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.ai_transcription_warning_title)) },
            text = { Text(stringResource(R.string.ai_transcription_warning_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTranscriptionWarningDialog = false
                        updateAiModeToggle(LyricsTranslationHelper.MODE_TRANSCRIPTION, true)
                    }
                ) {
                    Text(stringResource(R.string.ai_transcription_warning_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTranscriptionWarningDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    val currentMetadata = mediaMetadataProvider()
    val currentLyricsEntity = lyricsProvider()
    val lyricsSyncType = remember(currentLyricsEntity?.lyrics) {
        val rawLyrics = currentLyricsEntity?.lyrics
        if (rawLyrics.isNullOrBlank()) LyricsUtils.SyncType.NONE else LyricsUtils.getSyncType(rawLyrics)
    }

    val onNewAiTranslationClick: () -> Unit = {
        if (!isAiConfigured) {
            Toast.makeText(
                context,
                context.getString(R.string.ai_translation_configure_prompt),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            coroutineScope.launch {
                val songId = currentMetadata.id
                LyricsTranslationHelper.clearSavedTranslationOnly(
                    songId = songId,
                    targetLanguage = translateLanguage,
                    database = database,
                )
                LyricsTranslationHelper.markForceRetranslate(songId)
                context.dataStore.edit { preferences ->
                    preferences[TranslateLyricsKey] = true
                    LyricsTranslationHelper.applyModeToggle(
                        preferences = preferences,
                        mode = LyricsTranslationHelper.MODE_TRANSLATION,
                        enable = true,
                        songId = songId,
                    )
                }
                LyricsTranslationHelper.requestRetranslate(songId)
            }
            onDismiss()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 0.dp,
            top = 4.dp,
            end = 0.dp,
            bottom = 12.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item {
            val providerName = currentLyricsEntity?.provider?.takeIf {
                it.isNotBlank() && !it.equals("Unknown", ignoreCase = true)
            }
            ExpressiveMenuHeaderCard(
                artworkUrl = currentMetadata.thumbnailUrl,
                title = currentMetadata.title,
                subtitle = currentMetadata.artists.joinToString { it.name }.ifBlank { null },
                badges = if (providerName != null || lyricsSyncType != LyricsUtils.SyncType.NONE) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (providerName != null) {
                                ExpressiveMenuBadge(
                                    text = providerName,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            when (lyricsSyncType) {
                                LyricsUtils.SyncType.WORD -> ExpressiveMenuBadge(
                                    text = stringResource(R.string.lyrics_word_synced_badge),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    leadingIcon = R.drawable.graphic_eq,
                                )
                                LyricsUtils.SyncType.LINE -> ExpressiveMenuBadge(
                                    text = stringResource(R.string.lyrics_synced_badge),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    leadingIcon = R.drawable.sync,
                                )
                                LyricsUtils.SyncType.NONE -> Unit
                            }
                        }
                    }
                } else null,
            )
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
            ExpressiveQuickActionRow(
                actions = listOf(
                    ExpressiveQuickAction(
                        icon = R.drawable.edit,
                        label = stringResource(R.string.edit),
                        onClick = { showEditDialog = true }
                    ),
                    ExpressiveQuickAction(
                        icon = R.drawable.cached,
                        label = stringResource(R.string.refetch),
                        onClick = {
                            onDismiss()
                            viewModel.refetchLyrics(mediaMetadataProvider(), lyricsProvider())
                        }
                    ),
                    ExpressiveQuickAction(
                        icon = R.drawable.search,
                        label = stringResource(R.string.search),
                        onClick = { showSearchDialog = true }
                    )
                )
            )
        }

        item {
            ExpressiveMenuSectionLabel(stringResource(R.string.lyrics_menu_ai_section))
        }

        item {
            Material3MenuGroup(
                expressive = true,
                items = buildList {
                    add(
                        Material3MenuItemData(
                            title = { Text(stringResource(R.string.new_ai_translation)) },
                            description = {
                                Text(
                                    stringResource(
                                        if (isAiConfigured) {
                                            R.string.new_ai_translation_desc
                                        } else {
                                            R.string.ai_translation_configure_prompt
                                        }
                                    )
                                )
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.sparks),
                                    contentDescription = null,
                                )
                            },
                            isHighlighted = true,
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = translateLanguage.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.navigate_next),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            },
                            onClick = onNewAiTranslationClick,
                        )
                    )

                    if (isAiConfigured && translateLyricsEnabled) {
                        add(
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.enable_ai_translation)) },
                                description = { Text(stringResource(R.string.ai_translation_start_desc)) },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.translate),
                                        contentDescription = null,
                                    )
                                },
                                isSelected = enableAiTranslation,
                                onClick = { toggleAiTranslation(!enableAiTranslation) },
                                trailingContent = {
                                    Switch(
                                        checked = enableAiTranslation,
                                        onCheckedChange = toggleAiTranslation,
                                        thumbContent = {
                                            Icon(
                                                painter = painterResource(
                                                    id = if (enableAiTranslation) R.drawable.check else R.drawable.close
                                                ),
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    )
                                },
                            )
                        )

                        if (supportsAiTranscription) {
                            add(
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.enable_ai_transcription)) },
                                    icon = {
                                        Icon(
                                            painter = painterResource(R.drawable.language),
                                            contentDescription = null,
                                        )
                                    },
                                    isSelected = enableAiTranscription,
                                    onClick = { toggleAiTranscription(!enableAiTranscription) },
                                    trailingContent = {
                                        Switch(
                                            checked = enableAiTranscription,
                                            onCheckedChange = toggleAiTranscription,
                                            thumbContent = {
                                                Icon(
                                                    painter = painterResource(
                                                        id = if (enableAiTranscription) R.drawable.check else R.drawable.close
                                                    ),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(SwitchDefaults.IconSize)
                                                )
                                            }
                                        )
                                    },
                                )
                            )
                        }
                    }

                    add(
                        Material3MenuItemData(
                            title = { Text(text = stringResource(R.string.romanize_current_track)) },
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.language_korean_latin),
                                    contentDescription = null,
                                )
                            },
                            isSelected = romanizeLyrics,
                            onClick = {
                                onRomanizeLyricsChange(!romanizeLyrics)
                            },
                            trailingContent = {
                                Switch(
                                    checked = romanizeLyrics,
                                    onCheckedChange = onRomanizeLyricsChange,
                                    thumbContent = {
                                        Icon(
                                            painter = painterResource(
                                                id = if (romanizeLyrics) R.drawable.check else R.drawable.close
                                            ),
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize)
                                        )
                                    }
                                )
                            }
                        )
                    )
                }
            )
        }

        item {
            ExpressiveMenuSectionLabel(stringResource(R.string.lyrics_menu_timing_section))
        }

        item {
            Material3MenuGroup(
                expressive = true,
                items = listOf(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.lyrics_offset)) },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.fast_forward),
                                contentDescription = null,
                            )
                        },
                        isSelected = lyricsOffset != 0,
                        onClick = {
                            onDismiss()
                            onShowOffsetDialog()
                        },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${if (lyricsOffset > 0) "+" else ""}${lyricsOffset}ms",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (lyricsOffset != 0) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Icon(
                                    painter = painterResource(R.drawable.navigate_next),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                )
            )
        }
    }
    
    /* if (showRomanizationDialog) {
        var isChecked by remember { mutableStateOf(songProvider()?.romanizeLyrics ?: true) }

        // Sync with song changes
        LaunchedEffect(songProvider()) {
            isChecked = songProvider()?.romanizeLyrics ?: true
        }

        DefaultDialog(
            onDismiss = { showRomanizationDialog = false },
            title = { Text(stringResource(R.string.romanization)) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        // Toggle isChecked when the row is clicked
                        isChecked = !isChecked
                        songProvider()?.let { song ->
                            database.query {
                                upsert(song.copy(romanizeLyrics = isChecked))
                            }
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.romanize_current_track),
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = isChecked,
                    onCheckedChange = { newCheckedState ->
                        isChecked = newCheckedState
                        songProvider()?.let { song ->
                            database.query {
                                upsert(song.copy(romanizeLyrics = newCheckedState))
                            }
                        }
                    }
                )
            }
        }
    } */
}
