/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.WrappedScreenType
import com.music.vivi.ui.theme.LocalActiveThemeColor
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.theme.pureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

object WrappedSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 16.dp
    val Lg = 24.dp
    val Xl = 32.dp
    val Xxl = 48.dp
}

internal val WrappedEmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private val WrappedMinutesSeed = Color(0xFFE11D48)
private val WrappedSongsSeed = Color(0xFF22C55E)
private val WrappedAlbumsSeed = Color(0xFF2563EB)
private val WrappedArtistsSeed = Color(0xFFF97316)
private val WrappedPlaylistSeed = Color(0xFF06B6D4)

@Composable
fun rememberWrappedChapterColorScheme(screen: WrappedScreenType): ColorScheme {
    val activeThemeColor = LocalActiveThemeColor.current
    val isPureBlack = LocalPureBlack.current

    val seed = when (screen) {
        WrappedScreenType.Welcome,
        WrappedScreenType.Conclusion -> activeThemeColor
        WrappedScreenType.MinutesTease,
        WrappedScreenType.MinutesReveal -> WrappedMinutesSeed
        WrappedScreenType.TotalSongs,
        WrappedScreenType.TopSongReveal,
        WrappedScreenType.Top5Songs -> WrappedSongsSeed
        WrappedScreenType.TotalAlbums,
        WrappedScreenType.TopAlbumReveal,
        WrappedScreenType.Top5Albums -> WrappedAlbumsSeed
        WrappedScreenType.TotalArtists,
        WrappedScreenType.TopArtistReveal,
        WrappedScreenType.Top5Artists -> WrappedArtistsSeed
        WrappedScreenType.Playlist -> WrappedPlaylistSeed
    }

    val style = if (seed.toArgb() == 0xFF000000.toInt()) {
        PaletteStyle.Monochrome
    } else {
        PaletteStyle.Expressive
    }

    val baseScheme = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = true,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        style = style
    )

    return remember(baseScheme, isPureBlack) {
        baseScheme.pureBlack(isPureBlack)
    }
}

@Composable
fun WrappedPageContainer(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = WrappedSpacing.Lg, vertical = WrappedSpacing.Xl),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

fun wrappedGroupItemShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedStatCounterPage(
    value: Long,
    isVisible: Boolean,
    badgeShape: Shape,
    badgeIconRes: Int,
    titleContent: @Composable () -> Unit,
    subtitleContent: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val animatedValue = remember { Animatable(0f) }
    val textMeasurer = rememberTextMeasurer()
    var revealed by remember { mutableStateOf(false) }

    val countSpec = if (reducedMotion) snap<Float>() else tween(durationMillis = 850, easing = WrappedEmphasizedEasing)
    val enterSpatial = if (reducedMotion) snap<IntOffset>() else tween(durationMillis = 360, easing = WrappedEmphasizedEasing)
    val enterScale = if (reducedMotion) snap<Float>() else tween(durationMillis = 380, easing = WrappedEmphasizedEasing)
    val enterEffects = if (reducedMotion) snap<Float>() else tween(durationMillis = 280, easing = WrappedEmphasizedEasing)

    LaunchedEffect(isVisible, value, reducedMotion) {
        if (isVisible) {
            revealed = true
            if (reducedMotion || value <= 0L) {
                animatedValue.snapTo(value.toFloat())
            } else {
                animatedValue.animateTo(
                    targetValue = value.toFloat(),
                    animationSpec = countSpec
                )
            }
        }
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.88f, animationSpec = enterScale)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(badgeIconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -16 }
        ) {
            titleContent()
        }

        Spacer(Modifier.height(WrappedSpacing.Md))

        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.94f, animationSpec = enterScale)
        ) {
            val baseStyle = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                fontFeatureSettings = "tnum"
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val maxWidthPx = constraints.maxWidth
                val textStyle = remember(value, maxWidthPx, baseStyle) {
                    val finalText = value.toString()
                    var style = baseStyle.copy(fontSize = 72.sp, letterSpacing = (-2).sp)
                    var measuredWidth = textMeasurer.measure(finalText, style).size.width
                    while (measuredWidth > maxWidthPx && style.fontSize > 36.sp) {
                        style = style.copy(fontSize = style.fontSize * 0.92f)
                        measuredWidth = textMeasurer.measure(finalText, style).size.width
                    }
                    style.copy(lineHeight = style.fontSize * 1.04f)
                }
                val displayValue = animatedValue.value.roundToLong().coerceIn(0L, value.coerceAtLeast(0L))
                Text(
                    text = displayValue.toString(),
                    style = textStyle,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 18 }
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = WrappedSpacing.Lg, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    subtitleContent()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedSpotlightPage(
    title: String,
    imageUrl: String?,
    imageContentDescription: String,
    artworkShape: Shape,
    sealShape: Shape,
    fallbackIconRes: Int,
    heading: String,
    detail: String,
    isVisible: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    var revealed by remember { mutableStateOf(false) }

    val enterSpatial = if (reducedMotion) snap<IntOffset>() else tween(durationMillis = 360, easing = WrappedEmphasizedEasing)
    val enterScale = if (reducedMotion) snap<Float>() else tween(durationMillis = 380, easing = WrappedEmphasizedEasing)
    val enterEffects = if (reducedMotion) snap<Float>() else tween(durationMillis = 280, easing = WrappedEmphasizedEasing)

    LaunchedEffect(isVisible) {
        if (isVisible) {
            revealed = true
        }
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -16 }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            )
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.92f, animationSpec = enterScale)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Box(
                    modifier = Modifier
                        .size(236.dp)
                        .clip(artworkShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(fallbackIconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    if (!imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = imageContentDescription,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(x = 8.dp, y = (-8).dp)
                        .size(56.dp)
                        .clip(sealShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#1",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 18 }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = WrappedSpacing.Lg, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        }
    }
}

data class WrappedTop5Item(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val imageContentDescription: String
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTop5Page(
    title: String,
    items: List<WrappedTop5Item>,
    artworkShape: Shape,
    sealShape: Shape,
    fallbackIconRes: Int,
    isVisible: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    var revealed by remember { mutableStateOf(false) }
    var visibleCount by remember { mutableStateOf(0) }

    val enterSpatial = if (reducedMotion) snap<IntOffset>() else tween(durationMillis = 320, easing = WrappedEmphasizedEasing)
    val enterEffects = if (reducedMotion) snap<Float>() else tween(durationMillis = 250, easing = WrappedEmphasizedEasing)

    LaunchedEffect(isVisible, items.size, reducedMotion) {
        if (isVisible) {
            revealed = true
            if (reducedMotion) {
                visibleCount = items.size
            } else {
                for (i in 1..items.size) {
                    if (visibleCount < i) {
                        visibleCount = i
                        delay(45)
                    }
                }
            }
        }
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealed,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -16 }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            )
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        if (items.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = stringResource(R.string.wrapped_no_data),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.padding(WrappedSpacing.Lg)
                )
            }
            return@WrappedPageContainer
        }

        val firstItem = items.first()
        val remaining = items.drop(1)

        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(
                visible = visibleCount >= 1,
                enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 18 }
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WrappedSpacing.Md, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(sealShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#1",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        WrappedThumbnail(
                            imageUrl = firstItem.imageUrl,
                            contentDescription = firstItem.imageContentDescription,
                            shape = artworkShape,
                            fallbackIconRes = fallbackIconRes,
                            size = 60.dp,
                            placeholderContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            placeholderIconTint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = firstItem.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = firstItem.subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (remaining.isNotEmpty()) {
                Spacer(modifier = Modifier.height(WrappedSpacing.Sm))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    remaining.forEachIndexed { idx, item ->
                        key(item.key) {
                            val rank = idx + 2
                            AnimatedVisibility(
                                visible = visibleCount >= rank,
                                enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 14 }
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = wrappedGroupItemShape(idx, remaining.size),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = WrappedSpacing.Md, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$rank",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            modifier = Modifier.width(36.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        WrappedThumbnail(
                                            imageUrl = item.imageUrl,
                                            contentDescription = item.imageContentDescription,
                                            shape = artworkShape,
                                            fallbackIconRes = fallbackIconRes,
                                            size = 48.dp,
                                            placeholderContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            placeholderIconTint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedThumbnail(
    imageUrl: String?,
    contentDescription: String,
    shape: Shape,
    fallbackIconRes: Int,
    size: androidx.compose.ui.unit.Dp,
    placeholderContainerColor: Color,
    placeholderIconTint: Color
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(placeholderContainerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = placeholderIconTint.copy(alpha = 0.6f),
            modifier = Modifier.size(size * 0.44f)
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
