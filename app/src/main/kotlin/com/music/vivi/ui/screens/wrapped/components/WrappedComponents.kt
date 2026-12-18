/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.vivi.R
import com.music.vivi.ui.component.rememberArtworkColorScheme

/** A second hue for the three content chapters, taken from the Material You scheme. */
enum class WrappedChapter {
    PRIMARY,
    SECONDARY,
    TERTIARY
}

data class WrappedChapterColors(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
    val onAccent: Color
)

@Composable
fun WrappedChapter.colors(): WrappedChapterColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        WrappedChapter.PRIMARY -> WrappedChapterColors(
            container = scheme.primaryContainer,
            onContainer = scheme.onPrimaryContainer,
            accent = scheme.primary,
            onAccent = scheme.onPrimary
        )
        WrappedChapter.SECONDARY -> WrappedChapterColors(
            container = scheme.secondaryContainer,
            onContainer = scheme.onSecondaryContainer,
            accent = scheme.secondary,
            onAccent = scheme.onSecondary
        )
        WrappedChapter.TERTIARY -> WrappedChapterColors(
            container = scheme.tertiaryContainer,
            onContainer = scheme.onTertiaryContainer,
            accent = scheme.tertiary,
            onAccent = scheme.onTertiary
        )
    }
}

/**
 * Scrollable page body that keeps clear of the story chrome above it and
 * stays readable when the system font size is enlarged.
 */
@Composable
fun WrappedPage(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = 24.dp, end = 24.dp, top = 112.dp, bottom = 32.dp),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/** Large stat figure that shrinks to fit the width, with tabular figures. */
@Composable
fun WrappedCountNumber(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = MaterialTheme.typography.displayLargeEmphasized.copy(
        color = color,
        fontFeatureSettings = "tnum"
    )
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val textStyle = remember(text, maxWidth, baseStyle) {
            var style = baseStyle
            var measuredWidth = textMeasurer.measure(text, style).size.width
            while (measuredWidth > constraints.maxWidth && style.fontSize.value > 24f) {
                style = style.copy(fontSize = style.fontSize * 0.9f)
                measuredWidth = textMeasurer.measure(text, style).size.width
            }
            style.copy(lineHeight = style.fontSize * 1.05f)
        }
        Text(
            text = text,
            style = textStyle,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun WrappedStatPage(
    title: String,
    count: Int,
    subtitle: String,
    chapter: WrappedChapter
) {
    val colors = chapter.colors()
    WrappedPage {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        WrappedCountNumber(text = count.toString(), color = colors.accent)
        Spacer(Modifier.height(24.dp))
        Surface(
            shape = CircleShape,
            color = colors.container,
            contentColor = colors.onContainer
        ) {
            Text(
                text = subtitle,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleMediumEmphasized,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WrappedHeroPage(
    label: String,
    title: String,
    listeningText: String,
    artworkUrl: String?,
    artworkDescription: String,
    artworkShape: Shape,
    modifier: Modifier = Modifier
) {
    val scheme = rememberArtworkColorScheme(
        imageUrl = artworkUrl,
        fallback = MaterialTheme.colorScheme
    )
    val badgeShape = MaterialShapes.Sunny.toShape()

    WrappedPage(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(artworkShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = artworkDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = 12.dp, y = (-12).dp)
                    .size(52.dp)
                    .clip(badgeShape)
                    .background(scheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#1",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = scheme.onPrimary
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listeningText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

data class WrappedRankItem(
    val title: String,
    val subtitle: String?,
    val artworkUrl: String?,
    val artworkDescription: String?
)

@Composable
fun WrappedRankListPage(
    title: String,
    items: List<WrappedRankItem>,
    artworkShape: Shape,
    chapter: WrappedChapter
) {
    val colors = chapter.colors()
    WrappedPage(horizontalAlignment = Alignment.Start) {
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.wrapped_no_data),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                WrappedRankRow(
                    rank = index + 1,
                    item = item,
                    artworkShape = artworkShape,
                    colors = colors,
                    isTop = index == 0
                )
            }
        }
    }
}

@Composable
private fun WrappedRankRow(
    rank: Int,
    item: WrappedRankItem,
    artworkShape: Shape,
    colors: WrappedChapterColors,
    isTop: Boolean
) {
    val contentColor = if (isTop) colors.onContainer else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (isTop) colors.onContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .padding(horizontal = if (isTop) 12.dp else 4.dp, vertical = 10.dp)

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = rank.toString(),
                modifier = Modifier.width(28.dp),
                style = MaterialTheme.typography.titleMediumEmphasized.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                color = secondaryColor,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(if (isTop) 56.dp else 48.dp)
                    .clip(artworkShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                AsyncImage(
                    model = item.artworkUrl,
                    contentDescription = item.artworkDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = if (isTop) {
                        MaterialTheme.typography.titleMediumEmphasized
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (isTop) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.container,
            contentColor = colors.onContainer
        ) {
            Box(modifier = rowModifier) { rowContent() }
        }
    } else {
        Box(modifier = rowModifier) { rowContent() }
    }
}
