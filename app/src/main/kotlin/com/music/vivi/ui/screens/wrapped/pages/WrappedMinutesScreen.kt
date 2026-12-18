/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.screens.wrapped.MessagePair
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedCountNumber
import com.music.vivi.ui.screens.wrapped.components.WrappedPage
import com.music.vivi.ui.screens.wrapped.components.colors

@Composable
fun WrappedMinutesScreen(
    messagePair: MessagePair?,
    totalMinutes: Long,
    isVisible: Boolean
) {
    val colors = WrappedChapter.PRIMARY.colors()
    WrappedPage {
        Text(
            text = messagePair?.tease ?: "",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        WrappedCountNumber(
            text = totalMinutes.toString(),
            color = colors.accent
        )
        Spacer(Modifier.height(24.dp))
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.container,
            contentColor = colors.onContainer
        ) {
            FormattedText(
                text = messagePair?.reveal ?: "",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
fun FormattedText(text: String, modifier: Modifier = Modifier, style: TextStyle) {
    val annotatedString = buildAnnotatedString {
        val parts = text.split("(?=\\*\\*)|(?<=\\*\\*)".toRegex())
        var isBold = false
        for (part in parts) {
            if (part == "**") isBold = !isBold
            else withStyle(SpanStyle(fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal)) {
                append(part)
            }
        }
    }
    Text(
        text = annotatedString,
        modifier = modifier,
        style = style,
        textAlign = TextAlign.Center
    )
}
