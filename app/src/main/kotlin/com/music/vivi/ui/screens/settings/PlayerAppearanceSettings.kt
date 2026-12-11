/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.settings

import com.music.vivi.ui.theme.LocalPureBlack
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.AudioVideoSwitchEnabledKey
import com.music.vivi.constants.CropAlbumArtKey
import com.music.vivi.constants.HidePlayerStatusBarKey
import com.music.vivi.constants.HidePlayerThumbnailKey
import com.music.vivi.constants.PlayerBackgroundStyle
import com.music.vivi.constants.AppleMusicFitImageKey
import com.music.vivi.constants.PlayerBackgroundStyleKey
import com.music.vivi.constants.PlayerButtonsStyle
import com.music.vivi.constants.PlayerButtonsStyleKey
import com.music.vivi.constants.PlayerSliderThicknessKey
import com.music.vivi.constants.PlayerThumbnailShadowElevationKey
import com.music.vivi.constants.PureBlackKey
import com.music.vivi.constants.RotatingThumbnailKey
import com.music.vivi.constants.ShowCommentButtonKey
import com.music.vivi.constants.ShowPlayerThumbnailShadowKey
import com.music.vivi.constants.SliderStyle
import com.music.vivi.constants.SliderStyleKey
import com.music.vivi.constants.SquigglySliderKey
import com.music.vivi.constants.SwipeSensitivityKey
import com.music.vivi.constants.SwipeThumbnailKey
import com.music.vivi.constants.ThumbnailCornerRadiusKey
import com.music.vivi.constants.UseNewPlayerDesignKey
import com.music.vivi.constants.ViViXDefaults
import com.music.vivi.ui.component.DEFAULT_PLAYER_SLIDER_THICKNESS
import com.music.vivi.ui.component.EnumDialog
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.MAX_PLAYER_SLIDER_THICKNESS
import com.music.vivi.ui.component.MIN_PLAYER_SLIDER_THICKNESS
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.component.PlayerBackgroundStyleSheet
import com.music.vivi.ui.component.SliderStyleSheet
import com.music.vivi.ui.component.ThumbnailCornerRadiusModal
import com.music.vivi.ui.component.isDefaultPlayerSliderThickness
import com.music.vivi.ui.component.playerBackgroundStyleLabel
import com.music.vivi.ui.component.sanitizePlayerSliderThickness
import com.music.vivi.ui.component.sliderStyleLabel
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.rememberEnumPreference
import com.music.vivi.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerAppearanceSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val pureBlack by rememberPreference(PureBlackKey, defaultValue = false)

    val (useNewPlayerDesign, onUseNewPlayerDesignChange) = rememberPreference(
        UseNewPlayerDesignKey,
        defaultValue = false,
    )
    val currentPlayerDesign = remember(useNewPlayerDesign) {
        if (useNewPlayerDesign) PlayerDesignOption.NEW else PlayerDesignOption.CLASSIC
    }
    val (playerBackground, onPlayerBackgroundChange) = rememberEnumPreference(
        PlayerBackgroundStyleKey,
        defaultValue = ViViXDefaults.PLAYER_BACKGROUND_STYLE,
    )
    val (appleMusicFitImage, onAppleMusicFitImageChange) = rememberPreference(
        AppleMusicFitImageKey,
        defaultValue = false,
    )
    val (playerButtonsStyle, onPlayerButtonsStyleChange) = rememberEnumPreference(
        PlayerButtonsStyleKey,
        defaultValue = ViViXDefaults.PLAYER_BUTTONS_STYLE,
    )
    val (sliderStyle, onSliderStyleChange) = rememberEnumPreference(
        SliderStyleKey,
        defaultValue = ViViXDefaults.SLIDER_STYLE,
    )
    val (squigglySlider, onSquigglySliderChange) = rememberPreference(
        SquigglySliderKey,
        defaultValue = ViViXDefaults.SQUIGGLY_SLIDER,
    )
    val (playerSliderThicknessRaw, onPlayerSliderThicknessChange) = rememberPreference(
        PlayerSliderThicknessKey,
        defaultValue = DEFAULT_PLAYER_SLIDER_THICKNESS,
    )
    val playerSliderThickness = sanitizePlayerSliderThickness(playerSliderThicknessRaw)
    val (hidePlayerThumbnail, onHidePlayerThumbnailChange) = rememberPreference(HidePlayerThumbnailKey, defaultValue = false)
    val (hidePlayerStatusBar, onHidePlayerStatusBarChange) = rememberPreference(HidePlayerStatusBarKey, defaultValue = false)
    val (showPlayerThumbnailShadow, onShowPlayerThumbnailShadowChange) = rememberPreference(ShowPlayerThumbnailShadowKey, defaultValue = false)
    val (playerThumbnailShadowElevation, onPlayerThumbnailShadowElevationChange) = rememberPreference(PlayerThumbnailShadowElevationKey, defaultValue = 8f)
    val (thumbnailCornerRadius, onThumbnailCornerRadiusChange) = rememberPreference(
        ThumbnailCornerRadiusKey,
        defaultValue = ViViXDefaults.THUMBNAIL_CORNER_RADIUS,
    )
    val (cropAlbumArt, onCropAlbumArtChange) = rememberPreference(CropAlbumArtKey, defaultValue = false)
    val (swipeThumbnail, onSwipeThumbnailChange) = rememberPreference(SwipeThumbnailKey, defaultValue = true)
    val (swipeSensitivity, onSwipeSensitivityChange) = rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
    val (rotatingThumbnail, onRotatingThumbnailChange) = rememberPreference(RotatingThumbnailKey, defaultValue = false)
    val (showCommentButton, onShowCommentButtonChange) = rememberPreference(ShowCommentButtonKey, defaultValue = true)
    val (audioVideoSwitchEnabled, onAudioVideoSwitchEnabledChange) = rememberPreference(
        AudioVideoSwitchEnabledKey,
        defaultValue = true,
    )

    var showPlayerDesignDialog by rememberSaveable { mutableStateOf(false) }
    var showPlayerBackgroundSheet by rememberSaveable { mutableStateOf(false) }
    var showPlayerButtonsStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showSliderStyleSheet by rememberSaveable { mutableStateOf(false) }
    var showSensitivitySheet by rememberSaveable { mutableStateOf(false) }
    var showThumbnailCornerRadiusDialog by rememberSaveable { mutableStateOf(false) }

    if (showPlayerDesignDialog) {
        EnumDialog(
            onDismiss = { showPlayerDesignDialog = false },
            onSelect = { option ->
                onUseNewPlayerDesignChange(option == PlayerDesignOption.NEW)
                showPlayerDesignDialog = false
            },
            title = stringResource(R.string.player_design),
            current = currentPlayerDesign,
            values = PlayerDesignOption.entries,
            valueText = {
                when (it) {
                    PlayerDesignOption.CLASSIC -> stringResource(R.string.classic_player)
                    PlayerDesignOption.NEW -> stringResource(R.string.new_player_design)
                }
            },
        )
    }

    if (showPlayerBackgroundSheet) {
        PlayerBackgroundStyleSheet(
            current = playerBackground,
            values = PlayerBackgroundStyle.entries,
            onSelect = {
                onPlayerBackgroundChange(it)
                showPlayerBackgroundSheet = false
            },
            onDismiss = { showPlayerBackgroundSheet = false },
        )
    }

    if (showPlayerButtonsStyleDialog) {
        EnumDialog(
            onDismiss = { showPlayerButtonsStyleDialog = false },
            onSelect = {
                onPlayerButtonsStyleChange(it)
                showPlayerButtonsStyleDialog = false
            },
            title = stringResource(R.string.player_buttons_style),
            current = playerButtonsStyle,
            values = PlayerButtonsStyle.entries,
            valueText = {
                when (it) {
                    PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
                    PlayerButtonsStyle.PRIMARY -> stringResource(R.string.primary_color_style)
                    PlayerButtonsStyle.TERTIARY -> stringResource(R.string.tertiary_color_style)
                }
            },
        )
    }

    if (showSliderStyleSheet) {
        SliderStyleSheet(
            current = sliderStyle,
            squigglySlider = squigglySlider,
            thicknessScale = playerSliderThickness,
            onSelect = { style, squiggly ->
                onSliderStyleChange(style)
                onSquigglySliderChange(squiggly)
                showSliderStyleSheet = false
            },
            onDismiss = { showSliderStyleSheet = false },
        )
    }

    if (showSensitivitySheet) {
        var tempSensitivity by remember { mutableFloatStateOf(swipeSensitivity) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSensitivitySheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = if (LocalPureBlack.current) Color.Black else MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.swipe_sensitivity),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.sensitivity_percentage,
                            (tempSensitivity * 100).roundToInt(),
                        ),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Slider(
                    value = tempSensitivity,
                    onValueChange = { tempSensitivity = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = { tempSensitivity = 0.73f }) {
                        Text(stringResource(R.string.reset))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { showSensitivitySheet = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    Button(
                        onClick = {
                            onSwipeSensitivityChange(tempSensitivity)
                            showSensitivitySheet = false
                        },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }

    if (showThumbnailCornerRadiusDialog) {
        ThumbnailCornerRadiusModal(
            initialRadius = thumbnailCornerRadius,
            onDismiss = { showThumbnailCornerRadiusDialog = false },
            onRadiusSelected = { radius ->
                onThumbnailCornerRadiusChange(radius)
                showThumbnailCornerRadiusDialog = false
            },
        )
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ExpressiveSettingGroup(
            title = stringResource(R.string.player),
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.palette),
                    title = { Text(stringResource(R.string.player_design)) },
                    searchKey = R.string.player_design,
                    description = {
                        Text(
                            when (currentPlayerDesign) {
                                PlayerDesignOption.CLASSIC -> stringResource(R.string.classic_player)
                                PlayerDesignOption.NEW -> stringResource(R.string.new_player_design)
                            }
                        )
                    },
                    onClick = { showPlayerDesignDialog = true },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.gradient),
                    title = { Text(stringResource(R.string.player_background_style)) },
                    searchKey = R.string.player_background_style,
                    description = { Text(playerBackgroundStyleLabel(playerBackground)) },
                    onClick = { showPlayerBackgroundSheet = true },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.image),
                    title = { Text(stringResource(R.string.apple_music_fit_image)) },
                    searchKey = R.string.apple_music_fit_image,
                    description = { Text(stringResource(R.string.apple_music_fit_image_desc)) },
                    enabled = !useNewPlayerDesign && playerBackground == PlayerBackgroundStyle.APPLE_MUSIC,
                    trailingContent = {
                        Switch(
                            checked = appleMusicFitImage,
                            onCheckedChange = onAppleMusicFitImageChange,
                            enabled = !useNewPlayerDesign && playerBackground == PlayerBackgroundStyle.APPLE_MUSIC,
                            thumbContent = {
                                Icon(
                                    painter = painterResource(
                                        id = if (appleMusicFitImage) R.drawable.check else R.drawable.close
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize)
                                )
                            }
                        )
                    },
                    onClick = if (!useNewPlayerDesign && playerBackground == PlayerBackgroundStyle.APPLE_MUSIC) {
                        { onAppleMusicFitImageChange(!appleMusicFitImage) }
                    } else null
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.palette),
                    title = { Text(stringResource(R.string.player_buttons_style)) },
                    searchKey = R.string.player_buttons_style,
                    description = {
                        Text(
                            when (playerButtonsStyle) {
                                PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
                                PlayerButtonsStyle.PRIMARY -> stringResource(R.string.primary_color_style)
                                PlayerButtonsStyle.TERTIARY -> stringResource(R.string.tertiary_color_style)
                            }
                        )
                    },
                    onClick = { showPlayerButtonsStyleDialog = true },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.sliders),
                    title = { Text(stringResource(R.string.player_slider_style)) },
                    searchKey = R.string.player_slider_style,
                    description = {
                        Text(
                            if (useNewPlayerDesign) {
                                sliderStyleLabel(sliderStyle, squigglySlider)
                            } else {
                                stringResource(R.string.thin_slider)
                            }
                        )
                    },
                    enabled = useNewPlayerDesign,
                    onClick = if (useNewPlayerDesign) ({ showSliderStyleSheet = true }) else null,
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.sliders),
                    title = { Text(stringResource(R.string.player_slider_thickness)) },
                    searchKey = R.string.player_slider_thickness,
                    description = {
                        Column {
                            Text(stringResource(R.string.player_slider_thickness_desc))
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = playerSliderThickness,
                                onValueChange = {
                                    onPlayerSliderThicknessChange(sanitizePlayerSliderThickness(it))
                                },
                                valueRange = MIN_PLAYER_SLIDER_THICKNESS..MAX_PLAYER_SLIDER_THICKNESS,
                                steps = 15,
                            )
                        }
                    },
                    trailingContent = {
                        Text(
                            text = "${(playerSliderThickness * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isDefaultPlayerSliderThickness(playerSliderThickness)) {
                                    onPlayerSliderThicknessChange(DEFAULT_PLAYER_SLIDER_THICKNESS)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    },
                ),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        ExpressiveSettingGroup(
            items = listOfNotNull(
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.hide_image,
                    titleRes = R.string.hide_player_thumbnail,
                    descRes = R.string.hide_player_thumbnail_desc,
                    checked = hidePlayerThumbnail,
                    onCheckedChange = onHidePlayerThumbnailChange,
                ),
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.hide_image,
                    titleRes = R.string.hide_player_status_bar,
                    descRes = R.string.hide_player_status_bar_desc,
                    checked = hidePlayerStatusBar,
                    onCheckedChange = onHidePlayerStatusBarChange,
                ),
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.contrast,
                    titleRes = R.string.show_player_thumbnail_shadow,
                    descRes = R.string.show_player_thumbnail_shadow_desc,
                    checked = showPlayerThumbnailShadow,
                    onCheckedChange = onShowPlayerThumbnailShadowChange,
                ),
                if (showPlayerThumbnailShadow) {
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.sliders),
                        title = { Text(stringResource(R.string.player_thumbnail_shadow_depth)) },
                        searchKey = R.string.player_thumbnail_shadow_depth,
                        description = {
                            Column {
                                Text(stringResource(R.string.player_thumbnail_shadow_depth_desc))
                                Text("${playerThumbnailShadowElevation.roundToInt()}dp")
                                Slider(
                                    value = playerThumbnailShadowElevation,
                                    onValueChange = onPlayerThumbnailShadowElevationChange,
                                    valueRange = 2f..24f,
                                    steps = 10,
                                )
                            }
                        },
                    )
                } else null,
                Material3SettingsItem(
                    icon = painterResource(R.drawable.image),
                    title = { Text(stringResource(R.string.thumbnail_corner_radius)) },
                    searchKey = R.string.thumbnail_corner_radius,
                    description = { Text(stringResource(R.string.thumbnail_corner_radius_desc)) },
                    trailingContent = {
                        Text(
                            text = "${thumbnailCornerRadius.roundToInt()}dp",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = { showThumbnailCornerRadiusDialog = true },
                ),
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.crop,
                    titleRes = R.string.crop_album_art,
                    descRes = R.string.crop_album_art_desc,
                    checked = cropAlbumArt,
                    onCheckedChange = onCropAlbumArtChange,
                ),
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.swipe,
                    titleRes = R.string.enable_swipe_thumbnail,
                    descRes = null,
                    checked = swipeThumbnail,
                    onCheckedChange = onSwipeThumbnailChange,
                ),
                if (swipeThumbnail) {
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.tune),
                        title = { Text(stringResource(R.string.swipe_sensitivity)) },
                        searchKey = R.string.swipe_sensitivity,
                        description = {
                            Text(
                                stringResource(
                                    R.string.sensitivity_percentage,
                                    (swipeSensitivity * 100).roundToInt(),
                                )
                            )
                        },
                        onClick = { showSensitivitySheet = true },
                    )
                } else null,
                if (useNewPlayerDesign) {
                    playerAppearanceSwitchItem(
                        iconRes = R.drawable.image,
                        titleRes = R.string.rotating_thumbnail,
                        descRes = R.string.rotating_thumbnail_desc,
                        checked = rotatingThumbnail,
                        onCheckedChange = onRotatingThumbnailChange,
                    )
                } else null,
                playerAppearanceSwitchItem(
                    iconRes = R.drawable.chat_msg,
                    titleRes = R.string.show_comment_button,
                    descRes = R.string.show_comment_button_description,
                    checked = showCommentButton,
                    onCheckedChange = onShowCommentButtonChange,
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.ic_music_video),
                    title = { Text(stringResource(R.string.audio_video_switch_title)) },
                    searchKey = R.string.audio_video_switch_title,
                    description = {
                        Text(
                            if (useNewPlayerDesign) {
                                stringResource(R.string.audio_video_switch_desc)
                            } else {
                                stringResource(R.string.audio_video_switch_m3e_only)
                            }
                        )
                    },
                    enabled = useNewPlayerDesign,
                    trailingContent = {
                        Switch(
                            checked = audioVideoSwitchEnabled,
                            onCheckedChange = { if (useNewPlayerDesign) onAudioVideoSwitchEnabledChange(it) },
                            enabled = useNewPlayerDesign,
                            thumbContent = {
                                Icon(
                                    painter = painterResource(
                                        id = if (audioVideoSwitchEnabled) R.drawable.check else R.drawable.close
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize),
                                )
                            },
                        )
                    },
                    onClick = if (useNewPlayerDesign) {
                        { onAudioVideoSwitchEnabledChange(!audioVideoSwitchEnabled) }
                    } else null,
                ),
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    TopAppBar(
        title = { Text(stringResource(R.string.player)) },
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
private fun playerAppearanceSwitchItem(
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
