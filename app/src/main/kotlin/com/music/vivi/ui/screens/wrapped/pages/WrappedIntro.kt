/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.vivi.R
import com.music.vivi.ui.component.rememberMorphingArtworkShape
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.components.AutoResizingText
import com.music.vivi.ui.screens.wrapped.components.WrappedSpacing
import com.music.vivi.ui.screens.wrapped.components.wrappedEffectsSpec
import com.music.vivi.ui.screens.wrapped.components.wrappedScaleSpec
import com.music.vivi.ui.screens.wrapped.components.wrappedSpatialSpec
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedIntro(
    isVisible: Boolean = true,
    isPaused: Boolean = false,
    onNext: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var revealStage by remember { mutableIntStateOf(0) }

    val enterSpatial = wrappedSpatialSpec(reducedMotion)
    val enterScale = wrappedScaleSpec(reducedMotion)
    val enterEffects = wrappedEffectsSpec(reducedMotion)

    LaunchedEffect(isVisible, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        if (reducedMotion) {
            revealStage = 3
        } else if (revealStage < 3) {
            delay(40)
            revealStage = 1
            delay(65)
            revealStage = 2
            delay(75)
            revealStage = 3
        }
    }

    val emblemShape = rememberMorphingArtworkShape(
        enabled = true,
        isPlaying = isVisible && !isPaused,
        fallbackShape = MaterialShapes.Cookie9Sided.toShape()
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = WrappedSpacing.Lg)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedVisibility(
                    visible = revealStage >= 1,
                    enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.90f, animationSpec = enterScale)
                ) {
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .clip(emblemShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.icon),
                            contentDescription = stringResource(id = R.string.wrapped_logo_content_description),
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

                AnimatedVisibility(
                    visible = revealStage >= 1,
                    enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 12 }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = "${WrappedConstants.YEAR} WRAPPED",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(WrappedSpacing.Md))

                AnimatedVisibility(
                    visible = revealStage >= 2,
                    enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 16 }
                ) {
                    AutoResizingText(
                        text = stringResource(id = R.string.wrapped_intro_title),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.5).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    )
                }

                Spacer(modifier = Modifier.height(WrappedSpacing.Sm))

                AnimatedVisibility(
                    visible = revealStage >= 2,
                    enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 14 }
                ) {
                    Text(
                        text = stringResource(id = R.string.wrapped_intro_subtitle),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }

            AnimatedVisibility(
                visible = revealStage >= 3,
                enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 20 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = WrappedSpacing.Xxl)
            ) {
                Button(
                    onClick = onNext,
                    shapes = ButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(16.dp)
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 0.dp),
                    modifier = Modifier.height(56.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.wrapped_intro_button),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(Modifier.width(WrappedSpacing.Sm))
                    Icon(
                        painter = painterResource(R.drawable.arrow_forward),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
