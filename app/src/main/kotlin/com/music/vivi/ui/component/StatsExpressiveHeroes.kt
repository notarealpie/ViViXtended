/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.music.vivi.R
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.SongWithStats
import com.music.vivi.ui.screens.OptionStats
import com.music.vivi.ui.theme.extractThemeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val statsArtworkSeedCache = ConcurrentHashMap<String, Color>()

fun formatExpressiveDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0m"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        minutes > 0L && seconds > 0L -> "${minutes}m ${seconds}s"
        minutes > 0L -> "${minutes}m"
        else -> "${seconds}s"
    }
}

@Composable
fun rememberArtworkColorScheme(
    imageUrl: String?,
    fallback: ColorScheme = MaterialTheme.colorScheme,
): ColorScheme {
    val context = LocalContext.current
    val isDark = fallback.surface.luminance() < 0.5f
    var seedColor by remember(imageUrl) {
        mutableStateOf(imageUrl?.let { statsArtworkSeedCache[it] })
    }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            seedColor = null
            return@LaunchedEffect
        }
        statsArtworkSeedCache[imageUrl]?.let { cached ->
            seedColor = cached
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .size(100, 100)
                .allowHardware(false)
                .build()
            val bitmap = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
                ?: return@withContext null
            withContext(Dispatchers.Default) {
                runCatching { bitmap.extractThemeColor() }.getOrNull()
            }
        }
        if (extracted != null) {
            if (statsArtworkSeedCache.size > 64) statsArtworkSeedCache.clear()
            statsArtworkSeedCache[imageUrl] = extracted
            seedColor = extracted
        }
    }

    val dynamicScheme = rememberDynamicColorScheme(
        seedColor = seedColor ?: fallback.primary,
        isDark = isDark,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        style = PaletteStyle.Expressive,
    )
    return if (seedColor != null) dynamicScheme else fallback
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveStatsPeriodFilter(
    options: List<Pair<OptionStats, String>>,
    selectedOption: OptionStats,
    onOptionSelected: (OptionStats) -> Unit,
    chips: List<Pair<Int, String>>,
    currentChipValue: Int,
    onChipSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, (option, label) ->
                val isSelected = selectedOption == option
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = {
                        if (!isSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOptionSelected(option)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("stats_option_${option.name.lowercase()}"),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (chips.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = chips,
                    key = { (value, label) -> "$selectedOption-$value-$label" },
                ) { (value, label) ->
                    val selected = currentChipValue == value
                    val cornerRadius by animateDpAsState(
                        targetValue = if (selected) 20.dp else 12.dp,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "statsChipCorner",
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "statsChipContainer",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "statsChipContent",
                    )

                    Surface(
                        onClick = {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onChipSelected(value)
                            }
                        },
                        shape = RoundedCornerShape(cornerRadius),
                        color = containerColor,
                        contentColor = contentColor,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("stats_period_chip_$value"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TotalListeningTimeHeroCard(
    totalPlayTimeMs: Long,
    uniqueSongsCount: Int,
    uniqueArtistsCount: Int,
    uniqueAlbumsCount: Int,
    modifier: Modifier = Modifier,
) {
    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val cookie12Shape = MaterialShapes.Cookie12Sided.toShape()
    val cookie4Shape = MaterialShapes.Cookie4Sided.toShape()

    val formattedDuration = remember(totalPlayTimeMs) { formatExpressiveDuration(totalPlayTimeMs) }

    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val onContainerColor = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        contentColor = onContainerColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_listening_time_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle expressive geometric watermark in the trailing corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 26.dp, y = (-26).dp)
                    .size(136.dp)
                    .clip(cookie12Shape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(cookie9Shape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.headphones),
                            contentDescription = stringResource(R.string.total_listening_time),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.total_listening_time),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = onContainerColor,
                    )
                }

                val durationMotionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = formattedDuration,
                    transitionSpec = {
                        (fadeIn(durationMotionScheme.defaultEffectsSpec()) +
                            slideInVertically(durationMotionScheme.defaultSpatialSpec()) { it / 3 })
                            .togetherWith(
                                fadeOut(durationMotionScheme.fastEffectsSpec()) +
                                    slideOutVertically(durationMotionScheme.fastSpatialSpec()) { -it / 3 }
                            )
                    },
                    label = "statsTotalDuration",
                ) { durationText ->
                    Text(
                        text = durationText,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.2).sp,
                        ),
                        color = onContainerColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Compact unique counts pills (Songs, Artists, Albums)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactCountPill(
                        iconRes = R.drawable.music_note,
                        count = uniqueSongsCount,
                        label = stringResource(R.string.songs),
                        badgeShape = cookie4Shape,
                        modifier = Modifier.weight(1f),
                    )
                    CompactCountPill(
                        iconRes = R.drawable.artist,
                        count = uniqueArtistsCount,
                        label = stringResource(R.string.artists),
                        badgeShape = cookie4Shape,
                        modifier = Modifier.weight(1f),
                    )
                    CompactCountPill(
                        iconRes = R.drawable.album,
                        count = uniqueAlbumsCount,
                        label = stringResource(R.string.albums),
                        badgeShape = cookie4Shape,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCountPill(
    @DrawableRes iconRes: Int,
    count: Int,
    label: String,
    badgeShape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.09f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun MostPlayedSongHeroCard(
    song: SongWithStats,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artScheme = rememberArtworkColorScheme(song.thumbnailUrl)
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()

    val containerColor by animateColorAsState(artScheme.primaryContainer, effectsSpec, label = "songCardBg")
    val onContainerColor by animateColorAsState(artScheme.onPrimaryContainer, effectsSpec, label = "songCardFg")
    val accentColor by animateColorAsState(artScheme.primary, effectsSpec, label = "songCardAccent")
    val onAccentColor by animateColorAsState(artScheme.onPrimary, effectsSpec, label = "songCardOnAccent")
    val pillBg by animateColorAsState(artScheme.surface.copy(alpha = 0.55f), effectsSpec, label = "songPillBg")

    val sunnyShape = MaterialShapes.Sunny.toShape()
    val playButtonCorner by animateDpAsState(
        targetValue = if (isActive && isPlaying) 16.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "songPlayBtnCorner",
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        contentColor = onContainerColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("stats_most_played_song_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 28.dp, y = 28.dp)
                    .size(124.dp)
                    .clip(sunnyShape)
                    .background(accentColor.copy(alpha = 0.14f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(sunnyShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.crown),
                            contentDescription = stringResource(R.string.stats_most_played_song),
                            tint = onAccentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        contentColor = onContainerColor,
                    ) {
                        Text(
                            text = stringResource(R.string.stats_most_played_song),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(accentColor.copy(alpha = 0.18f)),
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(song.thumbnailUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        PlayingIndicatorBox(
                            isActive = isActive,
                            playWhenReady = isPlaying,
                            color = Color.White,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = ActiveBoxAlpha)),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = onContainerColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!song.artistName.isNullOrBlank()) {
                            Text(
                                text = song.artistName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = onContainerColor.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            contentColor = onContainerColor,
                        ) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.n_time,
                                    song.songCountListened,
                                    song.songCountListened,
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        val songTime = song.timeListened
                            ?.takeIf { it > 0L }
                            ?.let { formatExpressiveDuration(it) }
                        if (!songTime.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                contentColor = onContainerColor,
                            ) {
                                Text(
                                    text = songTime,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = onClick,
                        shape = RoundedCornerShape(playButtonCorner),
                        color = accentColor,
                        contentColor = onAccentColor,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("stats_top_song_play_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                                ),
                                contentDescription = stringResource(
                                    if (isActive && isPlaying) R.string.stats_pause_song else R.string.stats_play_song
                                ),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (isActive && isPlaying) R.string.stats_pause_song else R.string.stats_play_song
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun MostPlayedArtistHeroCard(
    artist: Artist,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artScheme = rememberArtworkColorScheme(artist.artist.thumbnailUrl)
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()

    val containerColor by animateColorAsState(artScheme.secondaryContainer, effectsSpec, label = "artistCardBg")
    val onContainerColor by animateColorAsState(artScheme.onSecondaryContainer, effectsSpec, label = "artistCardFg")
    val accentColor by animateColorAsState(artScheme.secondary, effectsSpec, label = "artistCardAccent")
    val onAccentColor by animateColorAsState(artScheme.onSecondary, effectsSpec, label = "artistCardOnAccent")
    val pillBg by animateColorAsState(artScheme.surface.copy(alpha = 0.55f), effectsSpec, label = "artistPillBg")

    val cloverShape = MaterialShapes.Clover4Leaf.toShape()
    val cookie7Shape = MaterialShapes.Cookie7Sided.toShape()

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        contentColor = onContainerColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("stats_most_played_artist_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 26.dp, y = (-26).dp)
                    .size(128.dp)
                    .clip(cloverShape)
                    .background(accentColor.copy(alpha = 0.13f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(cookie7Shape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "#1",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = onAccentColor,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        contentColor = onContainerColor,
                    ) {
                        Text(
                            text = stringResource(R.string.stats_most_played_artist),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(cloverShape)
                            .background(accentColor.copy(alpha = 0.22f))
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(artist.artist.thumbnailUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = artist.artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(cloverShape),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = artist.artist.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = onContainerColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                contentColor = onContainerColor,
                            ) {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.n_time,
                                        artist.songCount,
                                        artist.songCount,
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            val artistTime = artist.timeListened?.toLong()
                                ?.takeIf { it > 0L }
                                ?.let { formatExpressiveDuration(it) }
                            if (!artistTime.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = pillBg,
                                    contentColor = onContainerColor,
                                ) {
                                    Text(
                                        text = artistTime,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = onClick,
                        shape = cookie7Shape,
                        color = accentColor,
                        contentColor = onAccentColor,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stats_top_artist_open_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_forward),
                                contentDescription = stringResource(R.string.stats_open_artist),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
