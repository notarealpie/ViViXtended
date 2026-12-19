/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

@Composable
fun AutoResizingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle
) {
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = constraints.maxWidth
        val resolvedStyle = remember(text, style, maxWidthPx) {
            if (maxWidthPx <= 0 || maxWidthPx == Int.MAX_VALUE) {
                style
            } else {
                var candidate = style
                var width = textMeasurer.measure(text, candidate).size.width
                while (width > maxWidthPx && candidate.fontSize > 12.sp) {
                    val nextSize = (candidate.fontSize * 0.92f).let { if (it < 12.sp) 12.sp else it }
                    val nextLineHeight = candidate.lineHeight.takeIf { it.isSp }?.let { it * (nextSize.value / candidate.fontSize.value) } ?: nextSize * 1.15f
                    candidate = candidate.copy(fontSize = nextSize, lineHeight = nextLineHeight)
                    width = textMeasurer.measure(text, candidate).size.width
                }
                candidate
            }
        }

        Text(
            text = text,
            style = resolvedStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
