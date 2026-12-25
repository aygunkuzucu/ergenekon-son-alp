package com.example.ergenekon.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.PassiveBadgeSnapshot
import com.example.ergenekon.model.WeaponBadgeSnapshot
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseDeep
import com.example.ui.theme.TurquoiseGlow
import kotlin.math.roundToInt

/**
 * Crisp dark-fantasy pixel-styled HUD displaying XP bar, Level medallion,
 * Timer, HP bar, kills, wave, sound toggle, and pause button.
 */
@Composable
fun GameHud(
    state: GameUiState,
    onPauseClick: () -> Unit,
    onSoundToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val hpTarget = if (state.maxHp > 0f) (state.hp / state.maxHp).coerceIn(0f, 1f) else 0f
    val xpTarget = if (state.xpToNextLevel > 0) (state.xp.toFloat() / state.xpToNextLevel).coerceIn(0f, 1f) else 0f
    val animatedHp by animateFloatAsState(hpTarget, tween(140), label = "hp")
    val animatedXp by animateFloatAsState(xpTarget, tween(180), label = "xp")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // Full-width top XP bar with metallic bronze border
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Level Medallion
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MidnightStone.copy(alpha = 0.92f),
                border = BorderStroke(1.5.dp, AntiqueGold),
                modifier = Modifier.testTag("hud_level_badge"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = AntiqueGold,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${strings.levelPrefix} ${state.level}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueGold,
                    )
                }
            }

            // XP Progress Track
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(AbyssNight.copy(alpha = 0.88f))
                    .border(1.dp, BronzeBorder, RoundedCornerShape(3.dp))
                    .testTag("hud_xp_bar"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedXp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(TurquoiseDeep, TurquoiseGlow, Color(0xFFA5F3FC)),
                            )
                        ),
                )
                Text(
                    text = "${state.xp}/${state.xpToNextLevel} ${strings.xpSuffix}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main HUD row: HP bar | Timer & Kills | Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Health bar + Wave chip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .width(138.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AbyssNight.copy(alpha = 0.9f))
                        .border(1.dp, Color(0xFF881337), RoundedCornerShape(3.dp))
                        .testTag("hud_hp_bar"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedHp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF9F1239), CrimsonHealth, Color(0xFFFB7185)),
                                )
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = ParchmentWhite,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "${state.hp.roundToInt()}/${state.maxHp.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                        )
                    }
                }

                // Kill & Wave compact row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = AntiqueGold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${state.kills}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite,
                            modifier = Modifier.testTag("hud_kills"),
                        )
                    }
                    Text(
                        text = "${strings.wavePrefix} ${state.wave}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                }
            }

            // Center: Survival Timer
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = MidnightStone.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, BronzeBorder),
                modifier = Modifier.testTag("hud_timer"),
            ) {
                Text(
                    text = formatTime(state.elapsedSeconds.toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    color = ParchmentWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Right: Sound & Pause buttons (48.dp min touch targets)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSoundToggle,
                    modifier = Modifier.testTag("hud_sound_button"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MidnightStone.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.8f)),
                    ) {
                        Icon(
                            imageVector = if (state.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = strings.cdSoundToggle,
                            tint = if (state.soundEnabled) TurquoiseGlow else MutedSteel,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onPauseClick,
                    modifier = Modifier.testTag("hud_pause_button"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MidnightStone.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.85f)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = strings.cdPause,
                            tint = AntiqueGold,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(20.dp),
                        )
                    }
                }
            }
        }

        // Compact weapon & passive relic loadout rows (separate rows avoid horizontal overflow on compact phones)
        if (state.weapons.isNotEmpty() || state.passives.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hud_loadout_row"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state.weapons.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.weapons.forEach { badge ->
                            WeaponBadgeChip(badge)
                        }
                    }
                }
                if (state.passives.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.passives.forEach { badge ->
                            PassiveBadgeChip(badge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeaponBadgeChip(badge: WeaponBadgeSnapshot) {
    val strings = LocalGameStrings.current
    val accent = Color(badge.accentHex)
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (badge.isEvolved) accent.copy(alpha = 0.22f) else MidnightStone.copy(alpha = 0.88f),
        border = BorderStroke(if (badge.isEvolved) 1.5.dp else 1.dp, accent),
        modifier = Modifier.testTag("hud_weapon_${badge.id.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = badge.shortCode,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
            Text(
                text = if (badge.isEvolved) strings.evolvedTag else "${badge.level}",
                style = MaterialTheme.typography.labelSmall,
                color = if (badge.isEvolved) AntiqueGold else ParchmentWhite,
            )
        }
    }
}

@Composable
private fun PassiveBadgeChip(badge: PassiveBadgeSnapshot) {
    val accent = Color(badge.accentHex)
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = AbyssNight.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.78f)),
        modifier = Modifier.testTag("hud_passive_${badge.id.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = badge.shortCode,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
            Text(
                text = "${badge.level}",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
            )
        }
    }
}

fun formatTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
