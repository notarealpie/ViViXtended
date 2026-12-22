/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.music.vivi.R
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.SongWithStats
import com.music.vivi.ui.component.formatExpressiveDuration
import com.music.vivi.ui.component.rememberMorphingArtworkShape
import com.music.vivi.ui.screens.wrapped.PlaylistCreationState
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.WrappedMessages
import com.music.vivi.ui.screens.wrapped.WrappedState
import com.music.vivi.ui.screens.wrapped.components.WrappedArtwork
import com.music.vivi.ui.screens.wrapped.components.WrappedAtmCard
import com.music.vivi.ui.screens.wrapped.components.WrappedChapterPill
import com.music.vivi.ui.screens.wrapped.components.WrappedPageShell
import com.music.vivi.ui.screens.wrapped.components.WrappedProportionRow
import com.music.vivi.ui.screens.wrapped.components.WrappedSpacing
import com.music.vivi.ui.screens.wrapped.components.wrappedGroupShape
import com.music.vivi.ui.utils.rememberReducedMotion
import com.music.vivi.ui.utils.resize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import kotlin.math.roundToLong

private val CountEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedLoadingView() {
    WrappedPageShell {
        ContainedLoadingIndicator(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.height(WrappedSpacing.Lg))
        Text(
            text = stringResource(R.string.wrapped_preparing),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedEmptyView(onClose: () -> Unit) {
    WrappedPageShell {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.headphones),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(Modifier.height(WrappedSpacing.Lg))
        Text(
            text = stringResource(R.string.wrapped_empty_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(WrappedSpacing.Sm))
        Text(
            text = stringResource(R.string.wrapped_empty_subtitle, WrappedConstants.YEAR),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(WrappedSpacing.Xl))
        Button(
            onClick = onClose,
            shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = RoundedCornerShape(16.dp)),
            contentPadding = PaddingValues(horizontal = 28.dp),
            modifier = Modifier.height(52.dp),
        ) {
            Text(
                text = stringResource(R.string.wrapped_close),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedErrorView(
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = RoundedCornerShape(16.dp))
    WrappedPageShell {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(MaterialShapes.SoftBurst.toShape())
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.refresh),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(WrappedSpacing.Lg))
        Text(
            text = stringResource(R.string.wrapped_error_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(WrappedSpacing.Xl))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onRetry,
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.retry),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            FilledTonalButton(
                onClick = onClose,
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.close),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedIntroPage(
    isVisible: Boolean,
    isPaused: Boolean,
    onStart: () -> Unit,
) {
    val emblemShape = rememberMorphingArtworkShape(
        enabled = true,
        isPlaying = isVisible && !isPaused,
        fallbackShape = MaterialShapes.Cookie9Sided.toShape(),
    )

    WrappedPageShell(
        verticalArrangement = Arrangement.SpaceBetween,
        bottomPadding = 44.dp,
    ) {
        Spacer(Modifier.height(12.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .clip(emblemShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.icon),
                    contentDescription = stringResource(id = R.string.wrapped_logo_content_description),
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape),
                )
            }

            Spacer(Modifier.height(WrappedSpacing.Lg))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = "${WrappedConstants.YEAR} Wrapped",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }

            Spacer(Modifier.height(WrappedSpacing.Md))

            Text(
                text = stringResource(R.string.wrapped_intro_title),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.8).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(WrappedSpacing.Sm))

            Text(
                text = stringResource(R.string.wrapped_intro_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Button(
            onClick = onStart,
            shapes = ButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(16.dp),
            ),
            contentPadding = PaddingValues(horizontal = 32.dp),
            modifier = Modifier.height(56.dp),
        ) {
            Text(
                text = stringResource(R.string.wrapped_intro_button),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.width(WrappedSpacing.Sm))
            Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTimePage(
    state: WrappedState,
    quip: String,
    isVisible: Boolean,
) {
    val reducedMotion = rememberReducedMotion()
    val animatedMinutes = remember(state.totalMinutes) {
        Animatable(if (reducedMotion) state.totalMinutes.toFloat() else 0f)
    }
    val formatter = remember { NumberFormat.getIntegerInstance() }

    LaunchedEffect(isVisible, state.totalMinutes, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        if (reducedMotion || state.totalMinutes <= 0L) {
            animatedMinutes.snapTo(state.totalMinutes.toFloat())
        } else {
            animatedMinutes.animateTo(
                targetValue = state.totalMinutes.toFloat(),
                animationSpec = tween(durationMillis = 760, easing = CountEasing),
            )
        }
    }

    val durationText = remember(state.totalPlayTimeMs) {
        formatExpressiveDuration(state.totalPlayTimeMs.coerceAtLeast(state.totalMinutes * 60_000L))
    }
    val badgeShape = MaterialShapes.Cookie4Sided.toShape()

    WrappedPageShell {
        WrappedChapterPill(
            label = stringResource(R.string.total_listening_time),
            iconRes = R.drawable.headphones,
        )

        Spacer(Modifier.height(WrappedSpacing.Xl))

        Text(
            text = durationText,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 62.sp,
                lineHeight = 66.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2.2).sp,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        Spacer(Modifier.height(6.dp))

        val displayMinutes = animatedMinutes.value.roundToLong().coerceIn(0L, state.totalMinutes.coerceAtLeast(0L))
        Text(
            text = stringResource(R.string.wrapped_minutes_exact, formatter.format(displayMinutes)),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(WrappedSpacing.Lg))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                text = quip,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(WrappedSpacing.Lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TimeStatTile(
                iconRes = R.drawable.music_note,
                count = formatter.format(state.uniqueSongCount),
                label = stringResource(R.string.songs),
                badgeShape = badgeShape,
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                modifier = Modifier.weight(1f),
            )
            TimeStatTile(
                iconRes = R.drawable.artist,
                count = formatter.format(state.uniqueArtistCount),
                label = stringResource(R.string.artists),
                badgeShape = badgeShape,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
            )
            TimeStatTile(
                iconRes = R.drawable.album,
                count = formatter.format(state.uniqueAlbumCount),
                label = stringResource(R.string.albums),
                badgeShape = badgeShape,
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TimeStatTile(
    @DrawableRes iconRes: Int,
    count: String,
    label: String,
    badgeShape: Shape,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = count,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedSpotlightPage(
    eyebrow: String,
    @DrawableRes eyebrowIconRes: Int,
    title: String,
    subtitle: String?,
    durationMs: Long,
    playsCount: Int,
    imageUrl: String?,
    imageDescription: String,
    artworkShape: Shape,
    sealShape: Shape,
    @DrawableRes fallbackIconRes: Int,
) {
    val durationLabel = remember(durationMs) {
        durationMs.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }

    WrappedPageShell {
        WrappedChapterPill(label = eyebrow, iconRes = eyebrowIconRes)

        Spacer(Modifier.height(WrappedSpacing.Xl))

        Box(contentAlignment = Alignment.TopEnd) {
            WrappedArtwork(
                imageUrl = imageUrl,
                contentDescription = imageDescription,
                shape = artworkShape,
                fallbackIconRes = fallbackIconRes,
                size = 240.dp,
                placeholderContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
                placeholderTint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .offset(x = 12.dp, y = (-12).dp)
                    .size(58.dp)
                    .clip(sealShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#1",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Xl))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 28.dp, y = 28.dp)
                        .size(104.dp)
                        .clip(sealShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = WrappedSpacing.Lg, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (durationLabel != null || playsCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (durationLabel != null) {
                                StatBadge(text = durationLabel)
                            }
                            if (playsCount > 0) {
                                StatBadge(text = stringResource(R.string.wrapped_plays_count, playsCount))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.11f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

data class RankedEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val timeMs: Long,
    val imageUrl: String?,
    val imageDescription: String,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedRankedListPage(
    heading: String,
    @DrawableRes iconRes: Int,
    entries: List<RankedEntry>,
    artworkShape: Shape,
    sealShape: Shape,
    @DrawableRes fallbackIconRes: Int,
    isVisible: Boolean,
) {
    val maxTime = remember(entries) { entries.maxOfOrNull { it.timeMs }?.coerceAtLeast(1L) ?: 1L }

    WrappedPageShell {
        WrappedChapterPill(label = heading, iconRes = iconRes)

        Spacer(Modifier.height(WrappedSpacing.Lg))

        val lead = entries.firstOrNull() ?: return@WrappedPageShell
        val rest = entries.drop(1)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 24.dp, y = 24.dp)
                        .size(92.dp)
                        .clip(sealShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(sealShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "#1",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    WrappedArtwork(
                        imageUrl = lead.imageUrl,
                        contentDescription = lead.imageDescription,
                        shape = artworkShape,
                        fallbackIconRes = fallbackIconRes,
                        size = 62.dp,
                        placeholderContainer = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.10f),
                        placeholderTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = lead.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (lead.subtitle.isNotBlank()) {
                            Text(
                                text = lead.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (lead.timeMs > 0L) {
                            Text(
                                text = formatExpressiveDuration(lead.timeMs),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        if (rest.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                rest.forEachIndexed { idx, entry ->
                    WrappedProportionRow(
                        rank = idx + 2,
                        title = entry.title,
                        subtitle = entry.subtitle,
                        trailing = entry.timeMs.takeIf { it > 0L }?.let(::formatExpressiveDuration).orEmpty(),
                        fraction = entry.timeMs.toFloat() / maxTime.toFloat(),
                        imageUrl = entry.imageUrl,
                        imageDescription = entry.imageDescription,
                        artworkShape = artworkShape,
                        fallbackIconRes = fallbackIconRes,
                        shape = wrappedGroupShape(idx, rest.size),
                        isVisible = isVisible,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTopSongsPage(songs: List<SongWithStats>, isVisible: Boolean) {
    val artDesc = stringResource(R.string.wrapped_top_song_album_art_content_description)
    WrappedRankedListPage(
        heading = stringResource(R.string.wrapped_top_songs_heading),
        iconRes = R.drawable.music_note,
        entries = songs.take(5).map { song ->
            RankedEntry(
                key = song.id,
                title = song.title,
                subtitle = song.artistName.orEmpty(),
                timeMs = song.timeListened ?: 0L,
                imageUrl = song.thumbnailUrl.resize(256, 256),
                imageDescription = artDesc,
            )
        },
        artworkShape = RoundedCornerShape(14.dp),
        sealShape = MaterialShapes.Sunny.toShape(),
        fallbackIconRes = R.drawable.music_note,
        isVisible = isVisible,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTopArtistsPage(artists: List<Artist>, isVisible: Boolean) {
    val artistDesc = stringResource(R.string.wrapped_artist_image_content_description)
    val resources = LocalContext.current.resources
    WrappedRankedListPage(
        heading = stringResource(R.string.wrapped_top_artists_heading),
        iconRes = R.drawable.artist,
        entries = artists.take(5).map { artist ->
            RankedEntry(
                key = artist.id,
                title = artist.artist.name,
                subtitle = if (artist.songCount > 0) resources.getString(R.string.wrapped_plays_count, artist.songCount) else "",
                timeMs = (artist.timeListened ?: 0).toLong(),
                imageUrl = artist.artist.thumbnailUrl?.resize(256, 256),
                imageDescription = artistDesc,
            )
        },
        artworkShape = CircleShape,
        sealShape = MaterialShapes.Clover8Leaf.toShape(),
        fallbackIconRes = R.drawable.person,
        isVisible = isVisible,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedAlbumsPage(albums: List<Album>, isVisible: Boolean) {
    val noData = stringResource(R.string.wrapped_no_data)
    WrappedRankedListPage(
        heading = stringResource(R.string.wrapped_top_albums_heading),
        iconRes = R.drawable.album,
        entries = albums.take(5).map { album ->
            val title = album.title.ifBlank { noData }
            RankedEntry(
                key = album.id,
                title = title,
                subtitle = album.artists.joinToString(", ") { it.name },
                timeMs = album.timeListened ?: 0L,
                imageUrl = album.thumbnailUrl?.resize(256, 256),
                imageDescription = stringResource(R.string.album_art_for, title),
            )
        },
        artworkShape = RoundedCornerShape(14.dp),
        sealShape = MaterialShapes.Arch.toShape(),
        fallbackIconRes = R.drawable.album,
        isVisible = isVisible,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedPlaylistPage(
    playlistState: PlaylistCreationState,
    onCreatePlaylist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val effectSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.fastEffectsSpec()
    val scaleSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec()
    val (imageRes, imageName) = remember {
        if (WrappedConstants.YEAR % 2 == 0) R.drawable.wrappedtwo to "wrappedtwo"
        else R.drawable.newwrapped to "newwrapped"
    }

    WrappedPageShell {
        WrappedChapterPill(
            label = stringResource(R.string.wrapped_playlist_title, WrappedConstants.YEAR.toString()),
            iconRes = R.drawable.playlist_library,
        )

        Spacer(Modifier.height(WrappedSpacing.Lg))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 28.dp, y = 24.dp)
                        .size(124.dp)
                        .clip(MaterialShapes.Puffy.toShape())
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WrappedSpacing.Lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = stringResource(R.string.album_cover_desc),
                        modifier = Modifier
                            .size(216.dp)
                            .clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = stringResource(R.string.wrapped_playlist_ready),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Xl))

        Button(
            onClick = {
                when (playlistState) {
                    is PlaylistCreationState.Idle,
                    is PlaylistCreationState.Error -> onCreatePlaylist(imageName)
                    is PlaylistCreationState.Success -> onOpenPlaylist(playlistState.playlistId)
                    is PlaylistCreationState.Creating -> Unit
                }
            },
            enabled = playlistState !is PlaylistCreationState.Creating,
            shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = RoundedCornerShape(16.dp)),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                disabledContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 28.dp),
            modifier = Modifier.height(56.dp),
        ) {
            AnimatedContent(
                targetState = playlistState,
                transitionSpec = {
                    (fadeIn(effectSpec) + scaleIn(initialScale = 0.88f, animationSpec = scaleSpec))
                        .togetherWith(fadeOut(effectSpec))
                },
                label = "wrappedPlaylistCta",
            ) { state ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (state) {
                        is PlaylistCreationState.Idle -> {
                            Icon(painterResource(R.drawable.playlist_add), null, Modifier.size(20.dp))
                            Text(stringResource(R.string.wrapped_create_playlist), fontWeight = FontWeight.SemiBold)
                        }
                        is PlaylistCreationState.Creating -> {
                            LoadingIndicator(
                                modifier = Modifier.size(26.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        is PlaylistCreationState.Success -> {
                            Icon(painterResource(R.drawable.check), null, Modifier.size(20.dp))
                            Text(stringResource(R.string.wrapped_open_playlist), fontWeight = FontWeight.SemiBold)
                        }
                        is PlaylistCreationState.Error -> {
                            Icon(painterResource(R.drawable.refresh), null, Modifier.size(20.dp))
                            Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun WrappedRecapPage(
    state: WrappedState,
    onOpenPlaylist: (String) -> Unit,
    onShareError: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSharing by remember { mutableStateOf(false) }
    val shareErrorText = stringResource(R.string.wrapped_share_error)
    val actionShapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = RoundedCornerShape(16.dp))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = WrappedSpacing.Md,
                    end = WrappedSpacing.Md,
                    top = 80.dp,
                    bottom = WrappedSpacing.Lg,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.wrapped_thank_you),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.wrapped_special_thanks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(WrappedSpacing.Md))

            Box(
                modifier = Modifier.drawWithContent {
                    graphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(graphicsLayer)
                },
            ) {
                WrappedAtmCard(state = state)
            }

            Spacer(Modifier.height(WrappedSpacing.Lg))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        if (isSharing) return@Button
                        isSharing = true
                        scope.launch {
                            try {
                                val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                shareWrappedBitmap(context, bitmap)
                            } catch (e: Exception) {
                                Timber.tag("WrappedRecapPage").e(e, "Failed to share Wrapped card")
                                onShareError(shareErrorText)
                            } finally {
                                isSharing = false
                            }
                        }
                    },
                    enabled = !isSharing,
                    shapes = actionShapes,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    if (isSharing) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(painterResource(R.drawable.share), null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(WrappedSpacing.Sm))
                    Text(stringResource(R.string.wrapped_share_card), fontWeight = FontWeight.SemiBold)
                }

                val savedPlaylistId = (state.playlistCreationState as? PlaylistCreationState.Success)?.playlistId
                if (savedPlaylistId != null) {
                    FilledTonalButton(
                        onClick = { onOpenPlaylist(savedPlaylistId) },
                        shapes = actionShapes,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.playlist_library), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(WrappedSpacing.Sm))
                        Text(stringResource(R.string.wrapped_open_playlist), fontWeight = FontWeight.SemiBold)
                    }
                }

                FilledTonalButton(
                    onClick = onClose,
                    shapes = actionShapes,
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Icon(painterResource(R.drawable.close), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(WrappedSpacing.Sm))
                    Text(stringResource(R.string.wrapped_close), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private suspend fun shareWrappedBitmap(context: Context, bitmap: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        val softwareBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        val outFile = File(context.cacheDir, "wrapped_card.png")
        try {
            FileOutputStream(outFile).use { stream ->
                softwareBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        } finally {
            if (softwareBitmap !== bitmap) softwareBitmap.recycle()
        }
        outFile
    }
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.FileProvider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
