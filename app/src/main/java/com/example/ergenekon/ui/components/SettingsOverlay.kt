package com.example.ergenekon.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.i18n.OnboardingStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseGlow
import kotlin.math.roundToInt

/**
 * Premium Ancient Turkic Settings & Control Customization overlay.
 * Note: Background music remains permanently disabled and is intentionally not exposed as an enabled control.
 */
@Composable
fun SettingsOverlay(
    state: GameUiState,
    onClose: () -> Unit,
    onLanguageSelect: (AppLanguage) -> Unit,
    onSoundToggle: () -> Unit,
    onJoystickSizeChange: (JoystickSizePreset) -> Unit,
    onJoystickOpacityChange: (Float) -> Unit,
    onJoystickSideChange: (ControlSide) -> Unit,
    onSkillSideChange: (ControlSide) -> Unit,
    onResetControls: () -> Unit,
    onReplayTutorial: () -> Unit,
) {
    BackHandler { onClose() }

    val gameStrings = LocalGameStrings.current
    val strings = remember(gameStrings.language) { OnboardingStrings.forLanguage(gameStrings.language) }
    val prefs = state.controlPreferences.sanitized()
    var resetNoticeShown by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.86f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        TurkicPanel(
            borderColor = BronzeBorder,
            cornerAccent = GildedRim,
            containerColor = CharcoalStone.copy(alpha = 0.98f),
            cornerRadius = 8.dp,
            borderWidth = 1.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .testTag("settings_overlay"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.settingsTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = strings.settingsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ParchmentWhite.copy(alpha = 0.74f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = gameStrings.closeButton,
                            tint = ParchmentWhite,
                        )
                    }
                }

                TamgaDivider(
                    lineColor = AgedBronze,
                    gemColor = GildedRim,
                    lineWidth = 64.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                // Language
                SectionLabel(strings.settingsLanguageHeader)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsChoiceChip(
                        label = "TÜRKÇE",
                        selected = state.language == AppLanguage.TR,
                        onClick = { onLanguageSelect(AppLanguage.TR) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_lang_tr"),
                    )
                    SettingsChoiceChip(
                        label = "ENGLISH",
                        selected = state.language == AppLanguage.EN,
                        onClick = { onLanguageSelect(AppLanguage.EN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_lang_en"),
                    )
                }

                // Audio (SFX only — music permanently disabled)
                SectionLabel(strings.settingsAudioHeader)
                OutlinedButton(
                    onClick = onSoundToggle,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (state.soundEnabled) TurquoiseGlow else AgedBronze.copy(alpha = 0.7f),
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (state.soundEnabled) CarvedIron else ObsidianVoid.copy(alpha = 0.85f),
                        contentColor = if (state.soundEnabled) TurquoiseGlow else ParchmentWhite.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_sound_toggle"),
                ) {
                    Icon(
                        imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "${gameStrings.sfxLabel}: ${if (state.soundEnabled) "ON" else "OFF"}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Control Customization
                SectionLabel(strings.settingsControlsHeader)

                Text(
                    text = strings.settingsJoystickSizeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentWhite.copy(alpha = 0.9f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    JoystickSizePreset.entries.forEach { preset ->
                        SettingsChoiceChip(
                            label = strings.labelForSize(preset),
                            selected = prefs.joystickSize == preset,
                            onClick = {
                                resetNoticeShown = false
                                onJoystickSizeChange(preset)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_joy_size_${preset.code}"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = strings.settingsJoystickOpacityLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ParchmentWhite.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(prefs.joystickOpacity * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("settings_joy_opacity_value"),
                    )
                }
                Slider(
                    value = prefs.joystickOpacity,
                    onValueChange = {
                        resetNoticeShown = false
                        onJoystickOpacityChange(it)
                    },
                    valueRange = ControlPreferences.MIN_JOYSTICK_OPACITY..ControlPreferences.MAX_JOYSTICK_OPACITY,
                    colors = SliderDefaults.colors(
                        thumbColor = AntiqueGold,
                        activeTrackColor = TurquoiseGlow,
                        inactiveTrackColor = ObsidianVoid,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = strings.settingsJoystickOpacityLabel }
                        .testTag("settings_joy_opacity_slider"),
                )

                Text(
                    text = strings.settingsJoystickSideLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentWhite.copy(alpha = 0.9f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ControlSide.entries.forEach { side ->
                        SettingsChoiceChip(
                            label = strings.labelForSide(side),
                            selected = prefs.joystickSide == side,
                            onClick = {
                                resetNoticeShown = false
                                onJoystickSideChange(side)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_joy_side_${side.code}"),
                        )
                    }
                }

                Text(
                    text = strings.settingsSkillSideLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentWhite.copy(alpha = 0.9f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ControlSide.entries.forEach { side ->
                        SettingsChoiceChip(
                            label = strings.labelForSide(side),
                            selected = prefs.skillButtonSide == side,
                            onClick = {
                                resetNoticeShown = false
                                onSkillSideChange(side)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_skill_side_${side.code}"),
                        )
                    }
                }

                // Live compact layout preview
                ControlLayoutPreviewStrip(
                    preferences = prefs,
                    strings = strings,
                )

                OutlinedButton(
                    onClick = {
                        onResetControls()
                        resetNoticeShown = true
                    },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, AgedBronze),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = AbyssNight.copy(alpha = 0.85f),
                        contentColor = AntiqueGold,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_reset_controls_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = strings.settingsResetControls,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (resetNoticeShown) {
                    Text(
                        text = strings.settingsResetDoneNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = TurquoiseGlow,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }

                TamgaDivider(
                    lineColor = AgedBronze.copy(alpha = 0.7f),
                    gemColor = AntiqueGold,
                    lineWidth = 48.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                // Tutorial Replay
                SectionLabel(strings.settingsTutorialHeader)
                Button(
                    onClick = {
                        onClose()
                        onReplayTutorial()
                    },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.5.dp, GildedRim),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = ObsidianVoid,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_replay_tutorial_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = strings.settingsReplayTutorial,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = AntiqueGold,
        fontWeight = FontWeight.Bold,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
    )
}

@Composable
private fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = if (selected) CarvedIron else ObsidianVoid.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) GildedRim else AgedBronze.copy(alpha = 0.55f),
        ),
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) AntiqueGold else ParchmentWhite.copy(alpha = 0.78f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ControlLayoutPreviewStrip(
    preferences: ControlPreferences,
    strings: OnboardingStrings,
) {
    val sameSide = preferences.joystickSide == preferences.skillButtonSide
    val joyBadgeSize = when (preferences.joystickSize) {
        JoystickSizePreset.SMALL -> 36.dp
        JoystickSizePreset.NORMAL -> 44.dp
        JoystickSizePreset.LARGE -> 52.dp
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = strings.settingsPreviewLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentWhite.copy(alpha = 0.65f),
            )
            if (sameSide) {
                Text(
                    text = strings.settingsPreviewStackedNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = AntiqueGold,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (sameSide) 88.dp else 64.dp)
                .background(ObsidianVoid.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                .border(1.dp, AgedBronze.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("settings_control_preview"),
        ) {
            val joyAlign = if (preferences.joystickSide == ControlSide.LEFT) {
                Alignment.BottomStart
            } else {
                Alignment.BottomEnd
            }
            val skillAlign = when {
                sameSide && preferences.skillButtonSide == ControlSide.LEFT -> Alignment.TopStart
                sameSide && preferences.skillButtonSide == ControlSide.RIGHT -> Alignment.TopEnd
                preferences.skillButtonSide == ControlSide.LEFT -> Alignment.BottomStart
                else -> Alignment.BottomEnd
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(joyAlign)
                    .size(joyBadgeSize)
                    .alpha(preferences.joystickOpacity)
                    .background(CarvedIron, CircleShape)
                    .border(1.5.dp, TurquoiseGlow, CircleShape),
            ) {
                Text(
                    text = strings.previewJoystickShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = TurquoiseGlow,
                    maxLines = 1,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(skillAlign)
                    .size(28.dp)
                    .background(CharcoalStone, CircleShape)
                    .border(1.5.dp, GildedRim, CircleShape),
            ) {
                Text(
                    text = strings.previewSkillShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = AntiqueGold,
                    maxLines = 1,
                )
            }
        }
    }
}
