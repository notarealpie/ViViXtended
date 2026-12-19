/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.MessagePair
import com.music.vivi.ui.screens.wrapped.components.WrappedStatCounterPage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedMinutesScreen(
    messagePair: MessagePair?,
    totalMinutes: Long,
    isVisible: Boolean
) {
    WrappedStatCounterPage(
        value = totalMinutes,
        isVisible = isVisible,
        badgeShape = MaterialShapes.SoftBurst.toShape(),
        badgeIconRes = R.drawable.headphones,
        titleContent = {
            FormattedText(
                text = messagePair?.tease.orEmpty(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            )
        },
        subtitleContent = {
            FormattedText(
                text = messagePair?.reveal.orEmpty(),
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
            )
        }
    )
}

@Composable
fun FormattedText(text: String, modifier: Modifier = Modifier, style: TextStyle) {
    val annotatedString = buildAnnotatedString {
        val parts = text.split("(?=\\*\\*)|(?<=\\*\\*)".toRegex())
        var isBold = false
        for (part in parts) {
            if (part == "**") isBold = !isBold
            else if (isBold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) }
            else append(part)
        }
    }
    Text(annotatedString, modifier, style = style)
}
