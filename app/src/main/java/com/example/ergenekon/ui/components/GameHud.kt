package com.example.ergenekon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ergenekon.engine.blessings.BlessingBadgeSnapshot
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.engine.curses.CursePhase
import com.example.ergenekon.engine.emanet.RegionalRelicBadgeSnapshot
import com.example.ergenekon.engine.modes.GameMode
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.MapChestLootSnapshot
import com.example.ergenekon.model.PassiveBadgeSnapshot
import com.example.ergenekon.model.StageCatalog
import com.example.ergenekon.model.TutorialHighlightTarget
import com.example.ergenekon.model.WeaponBadgeSnapshot
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BossBloodDark
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.GildedRim
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseDeep
import com.example.ui.theme.TurquoiseGlow
import kotlin.math.roundToInt

import androidx.compose.material.icons.outlined.Whatshot
import com.example.ergenekon.model.RegionId

/**
 * Safely clamps a progress ratio into [0f, 1f] while mapping NaN/Infinity to 0f.
 * Prevents Compose IllegalArgumentException from Modifier.fillMaxWidth(NaN).
 */
internal fun Float.safeFraction(): Float = if (isFinite()) coerceIn(0f, 1f) else 0f

private fun Float.safeRoundToInt(): Int = if (isFinite()) roundToInt() else 0

/**
 * Crisp dark-fantasy pixel-styled HUD displaying XP bar, Level medallion,
 * Timer, HP bar, kills, wave, sound toggle, and pause button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameHud(
    state: GameUiState,
    onPauseClick: () -> Unit,
    onSoundToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onSummonBossClick: () -> Unit = {},
    onInspectRelic: (RegionalRelicBadgeSnapshot) -> Unit = {},
) {
    val strings = LocalGameStrings.current
    val hpTarget = if (state.maxHp > 0f) (state.hp / state.maxHp).safeFraction() else 0f
    val xpTarget = if (state.xpToNextLevel > 0) (state.xp.toFloat() / state.xpToNextLevel).safeFraction() else 0f
    val animatedHp by animateFloatAsState(hpTarget, tween(140), label = "hp")
    val animatedXp by animateFloatAsState(xpTarget, tween(180), label = "xp")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val isCompactHud = maxWidth < 360.dp
        val hudHorizontalPad = if (isCompactHud) 8.dp else 12.dp
        val timerHorizontalPad = if (isCompactHud) 8.dp else 12.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hudHorizontalPad, vertical = 8.dp),
    ) {
        // Full-width top XP bar with metallic bronze border
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Level Medallion with carved gold border
            Surface(
                shape = RoundedCornerShape(3.dp),
                color = CharcoalStone.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, AntiqueGold),
                modifier = Modifier
                    .turkicCornerTicks(color = AntiqueGold, cornerLength = 4.dp, strokeWidth = 1.dp, rivetSize = 1.5.dp)
                    .testTag("hud_level_badge"),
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
                        maxLines = 1,
                    )
                }
            }

            // XP Progress Track with specular pixel glint & font-scaling height safety
            val xpFillBrush = remember {
                Brush.horizontalGradient(
                    listOf(TurquoiseDeep, TurquoiseGlow, Color(0xFFA5F3FC)),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ObsidianVoid.copy(alpha = 0.92f))
                    .border(
                        width = if (state.tutorialState.highlightTarget == TutorialHighlightTarget.XP_BAR) 2.dp else 1.dp,
                        color = if (state.tutorialState.highlightTarget == TutorialHighlightTarget.XP_BAR) GildedRim else BronzeBorder,
                        shape = RoundedCornerShape(2.dp),
                    )
                    .drawBehind {
                        val fillW = size.width * animatedXp.safeFraction()
                        if (fillW > 0.5f) {
                            drawRect(brush = xpFillBrush, size = Size(fillW, size.height))
                            drawRect(color = Color.White.copy(alpha = 0.28f), size = Size(fillW, 1.5.dp.toPx()))
                        }
                    }
                    .semantics {
                        contentDescription = "${strings.xpSuffix} ${state.xp}/${state.xpToNextLevel}"
                    }
                    .testTag("hud_xp_bar"),
            ) {
                Text(
                    text = "${state.xp}/${state.xpToNextLevel} ${strings.xpSuffix}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main HUD row: HP bar | Timer & Kills | Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHud) 6.dp else 8.dp),
        ) {
            // Left: Health bar + Wave chip
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val hpFillBrush = remember {
                    Brush.horizontalGradient(
                        listOf(BossBloodDark, CrimsonHealth, Color(0xFFFB7185)),
                    )
                }
                Box(
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 148.dp)
                        .fillMaxWidth()
                        .heightIn(min = 20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ObsidianVoid.copy(alpha = 0.92f))
                        .border(1.dp, Color(0xFF881337), RoundedCornerShape(2.dp))
                        .drawBehind {
                            val fillW = size.width * animatedHp.safeFraction()
                            if (fillW > 0.5f) {
                                drawRect(brush = hpFillBrush, size = Size(fillW, size.height))
                                drawRect(color = Color.White.copy(alpha = 0.25f), size = Size(fillW, 1.5.dp.toPx()))
                            }
                        }
                        .semantics {
                            contentDescription = "HP ${state.hp.safeRoundToInt()}/${state.maxHp.safeRoundToInt()}"
                        }
                        .testTag("hud_hp_bar"),
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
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
                            text = "${state.hp.safeRoundToInt()}/${state.maxHp.safeRoundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Kill & Wave compact FlowRow (prevents collision when Shield/Speed chips show)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    if (state.spiritShieldMaxHp > 0f) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(0xFF0C4A6E).copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                            modifier = Modifier.testTag("hud_spirit_shield"),
                        ) {
                            Text(
                                text = "⛨ ${state.spiritShieldHp.safeRoundToInt()}/${state.spiritShieldMaxHp.safeRoundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE0F2FE),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (state.wolfInstinctActive) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(0xFF064E3B).copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, Color(0xFF34D399)),
                            modifier = Modifier.testTag("hud_wolf_instinct"),
                        ) {
                            Text(
                                text = if (strings.language == AppLanguage.TR) "HIZ+" else "SPD+",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF34D399),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }

            // Center: Survival Timer & Region Stage Badge
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = CharcoalStone.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, BronzeBorder),
                    modifier = Modifier
                        .turkicCornerTicks(color = GildedRim.copy(alpha = 0.78f), cornerLength = 4.dp, strokeWidth = 1.dp, rivetSize = 1.5.dp)
                        .testTag("hud_timer"),
                ) {
                    Text(
                        text = formatTime(state.elapsedSeconds.toInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = timerHorizontalPad, vertical = 5.dp),
                    )
                }
            }

            // Right: Sound & Pause buttons (48.dp min touch targets)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSoundToggle,
                    modifier = Modifier.testTag("hud_sound_button"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = CharcoalStone.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.85f)),
                    ) {
                        Icon(
                            imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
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
                        shape = RoundedCornerShape(4.dp),
                        color = CharcoalStone.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.90f)),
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

        // Action combo counter + loadout row
        if (state.weapons.isNotEmpty() || state.passives.isNotEmpty() || state.activeRegionalRelics.isNotEmpty() || state.comboCount >= 2) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hud_loadout_row"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (state.weapons.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            state.weapons.forEach { badge ->
                                WeaponBadgeChip(badge)
                            }
                        }
                    }
                    if (state.passives.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            state.passives.forEach { badge ->
                                PassiveBadgeChip(badge)
                            }
                        }
                    }
                    if (state.activeBlessings.isNotEmpty() || state.activeSynergies.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            state.activeBlessings.forEach { badge ->
                                BlessingBadgeChip(badge)
                            }
                            if (state.activeSynergies.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = AntiqueGold.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, AntiqueGold),
                                    modifier = Modifier.testTag("hud_synergy_count"),
                                ) {
                                    Text(
                                        text = "✦ ${state.activeSynergies.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AntiqueGold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (state.activeRegionalRelics.isNotEmpty()) {
                        RegionalRelicInventoryStrip(
                            relics = state.activeRegionalRelics,
                            onInspect = onInspectRelic,
                        )
                    }
                }
                if (state.comboCount >= 2) {
                    ComboCounterBadge(
                        count = state.comboCount,
                        tier = state.comboTier,
                        timerRatio = state.comboTimerRatio,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Stage kill quota bar OR active Stage Boss HP bar
        val stageDef = StageCatalog.forStage(state.stageNumber)
        val bossSpec = BossPresentationCatalog.forProfile(state.bossProfile)
        val bossPrimaryColor = Color(bossSpec.primaryColorHex)
        val bossSecondaryColor = Color(bossSpec.secondaryColorHex)
        if (state.bossActive && state.bossMaxHp > 0f) {
            val bossTarget = (state.bossHp / state.bossMaxHp).safeFraction()
            val animatedBossHp by animateFloatAsState(bossTarget, tween(140), label = "bossHp")
            val bossLowHealth = bossTarget <= 0.25f
            val shieldBrokenFlashActive = state.bossShieldBrokenFlash > 0f
            val phaseAccent = when {
                shieldBrokenFlashActive -> Color(0xFF7DD3FC)
                state.bossPhase >= 3 -> AntiqueGold
                state.bossPhase == 2 -> bossPrimaryColor
                else -> bossSecondaryColor
            }
            val borderColor = when {
                state.tutorialState.highlightTarget == TutorialHighlightTarget.BOSS_BAR -> AntiqueGold
                shieldBrokenFlashActive -> Color(0xFF7DD3FC)
                state.bossRecovering -> AntiqueGold
                bossLowHealth -> Color(0xFFEF4444)
                else -> bossPrimaryColor
            }
            val barGradient = when {
                state.bossPhase >= 3 -> listOf(bossSecondaryColor, bossPrimaryColor, AntiqueGold)
                state.bossPhase == 2 -> listOf(bossPrimaryColor.copy(alpha = 0.85f), bossPrimaryColor, bossSecondaryColor)
                else -> listOf(Color(bossSpec.flashColorHex), bossPrimaryColor, bossSecondaryColor)
            }
            val bossDisplayName = bossSpec.displayName(strings.language)
            val bossDisplayTitle = bossSpec.displayTitle(strings.language)
            val bossPhaseLabel = bossSpec.displayPhaseName(state.bossPhase, strings.language)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = ObsidianVoid.copy(alpha = 0.96f),
                border = BorderStroke(
                    if (state.tutorialState.highlightTarget == TutorialHighlightTarget.BOSS_BAR || shieldBrokenFlashActive) 2.5.dp else 1.8.dp,
                    borderColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .turkicCornerTicks(
                        color = if (state.bossRecovering) AntiqueGold else phaseAccent,
                        innerShadow = BossBloodDark,
                        cornerLength = 7.dp,
                        strokeWidth = 1.4.dp,
                    )
                    .semantics {
                        contentDescription = "$bossDisplayName, $bossDisplayTitle, HP ${state.bossHp.safeRoundToInt()}/${state.bossMaxHp.safeRoundToInt()}, $bossPhaseLabel"
                    }
                    .testTag("hud_boss_bar"),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "♛ $bossDisplayName",
                                style = MaterialTheme.typography.labelMedium,
                                color = AntiqueGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = phaseAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.85f)),
                                modifier = Modifier.testTag("hud_boss_phase_badge"),
                            ) {
                                Text(
                                    text = "${strings.bossPhaseBadgeFormat.format(state.bossPhase)} • $bossPhaseLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = phaseAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            if (state.bossBurrowed) {
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFFF59E0B).copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.testTag("hud_boss_burrowed_tag"),
                                ) {
                                    Text(
                                        text = strings.bossBurrowedTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF59E0B),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            } else if (state.bossInvulnerable) {
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFFC084FC).copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, Color(0xFFC084FC)),
                                    modifier = Modifier.testTag("hud_boss_invuln_tag"),
                                ) {
                                    Text(
                                        text = if (state.bossEchoCount > 0) {
                                            strings.bossEchoesFormat.format(state.bossEchoCount)
                                        } else {
                                            strings.bossInvulnerableTag
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE9D5FF),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            } else if (state.bossRecovering) {
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = AntiqueGold.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, AntiqueGold),
                                    modifier = Modifier.testTag("hud_boss_vulnerable_tag"),
                                ) {
                                    Text(
                                        text = strings.bossVulnerableTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AntiqueGold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            if (bossLowHealth && !state.bossBurrowed && !state.bossInvulnerable) {
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                    modifier = Modifier.testTag("hud_boss_low_hp_tag"),
                                ) {
                                    Text(
                                        text = if (strings.language == AppLanguage.TR) "SON NEFES" else "LOW HP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFCA5A5),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${state.bossHp.safeRoundToInt()}/${state.bossMaxHp.safeRoundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bossLowHealth) Color(0xFFFCA5A5) else ParchmentWhite,
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF1A0B12)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedBossHp.safeFraction())
                                .background(Brush.horizontalGradient(barGradient)),
                        )
                        // Phase threshold ticks at 35% and 70% for all region bosses
                        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                            Spacer(modifier = Modifier.weight(0.35f))
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(AbyssNight.copy(alpha = 0.9f)),
                            )
                            Spacer(modifier = Modifier.weight(0.35f))
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(AbyssNight.copy(alpha = 0.9f)),
                            )
                            Spacer(modifier = Modifier.weight(0.30f))
                        }
                    }
                    // Breakable boss shield bar (Frost Witch ice shield / Shadow echo ward)
                    if (state.bossShieldActive && state.bossShieldMaxHp > 0f) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val shieldRatio = (state.bossShieldHp / state.bossShieldMaxHp).safeFraction()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hud_boss_shield_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = strings.bossShieldLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7DD3FC),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(AbyssNight),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(shieldRatio)
                                        .background(Color(0xFF7DD3FC)),
                                )
                            }
                            Text(
                                text = "${state.bossShieldHp.safeRoundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE0F2FE),
                            )
                        }
                    }
                }
            }
        } else if (state.gameMode == GameMode.TRIAL && state.activeTrialProgress != null) {
            val prog = state.activeTrialProgress
            val trialDef = TrialCatalog.get(prog.trialId)
            val accent = Color(trialDef.accentHex)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = CharcoalStone.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .turkicCornerTicks(color = accent.copy(alpha = 0.72f), cornerLength = 5.dp, strokeWidth = 1.1.dp)
                    .testTag("hud_trial_bar"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${trialDef.displayName(strings.language)} • ${trialDef.displayRestrictionBadge(strings.language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = buildString {
                                if (prog.killTarget > 0) append("${prog.kills.coerceAtMost(prog.killTarget)}/${prog.killTarget}")
                                if (prog.eliteTarget > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("★${prog.elites.coerceAtMost(prog.eliteTarget)}/${prog.eliteTarget}")
                                }
                                if (prog.surviveTargetSeconds > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("${prog.elapsedSeconds.coerceAtMost(prog.surviveTargetSeconds)}s/${prog.surviveTargetSeconds}s")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AbyssNight),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(prog.progressRatio.safeFraction())
                                .background(accent),
                        )
                    }
                }
            }
        } else if (state.gameMode == GameMode.MASTERY_TRIAL && state.activeMasteryTrialProgress != null) {
            val prog = state.activeMasteryTrialProgress
            val mtDef = com.example.ergenekon.engine.classes.MasteryTrialCatalog.get(prog.trialId)
            val accent = Color(mtDef.id.accentHex)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = CharcoalStone.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .turkicCornerTicks(color = accent.copy(alpha = 0.72f), cornerLength = 5.dp, strokeWidth = 1.1.dp)
                    .testTag("hud_mastery_trial_bar"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${mtDef.displayName(strings.language)} • ${prog.difficulty.displayLabel(strings.language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = mtDef.formatProgress(prog.currentValue, prog.targetValue, strings.language) +
                                " • " + strings.masteryTrialRemainingTimeFormat.format(
                                    ((prog.timeLimitSeconds - prog.elapsedSeconds).coerceAtLeast(0f)).toInt(),
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AbyssNight),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(prog.ratio.safeFraction())
                                .background(accent),
                        )
                    }
                }
            }
        } else if (state.gameMode == GameMode.ENDLESS) {
            val end = state.endlessHud
            val accent = if (end.eliteWaveActive) Color(0xFFF59E0B) else Color(0xFF38BDF8)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = CharcoalStone.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .turkicCornerTicks(color = accent.copy(alpha = 0.72f), cornerLength = 5.dp, strokeWidth = 1.1.dp)
                    .testTag("hud_endless_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${strings.endlessWaveLabelFormat.format(end.currentWave)} • ${strings.endlessScaleLabelFormat.format(end.difficultyScale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.3f),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AbyssNight),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(end.waveProgress.safeFraction())
                                .background(accent),
                        )
                    }
                    Text(
                        text = strings.endlessNextBossFormat.format(end.nextBossWave),
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueGold,
                        maxLines = 1,
                    )
                }
            }
            if (end.eliteWarningTimer > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xEE451A03),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.testTag("hud_endless_elite_warning"),
                ) {
                    Text(
                        text = strings.endlessEliteWarning,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            if (end.bossMilestoneBannerTimer > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xEE4C0519),
                    border = BorderStroke(1.2.dp, AntiqueGold),
                    modifier = Modifier.testTag("hud_endless_boss_banner"),
                ) {
                    Text(
                        text = strings.endlessBossMilestone,
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            if (end.recoveryBannerTimer > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xEE064E3B),
                    border = BorderStroke(1.2.dp, Color(0xFF34D399)),
                    modifier = Modifier.testTag("hud_endless_recovery_banner"),
                ) {
                    Text(
                        text = strings.endlessRecoveryPulse,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA7F3D0),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            val quotaTarget = state.stageKillTarget.coerceAtLeast(1)
            val quotaRatio = (state.stageKills.toFloat() / quotaTarget).safeFraction()
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = CharcoalStone.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color(stageDef.runeAccentHex).copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .turkicCornerTicks(
                        color = Color(stageDef.runeAccentHex).copy(alpha = 0.65f),
                        cornerLength = 4.dp,
                        strokeWidth = 1.dp,
                    )
                    .testTag("hud_stage_quota"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${strings.stageLabelFormat.format(state.stageNumber)} • ${stageDef.displayName(strings.language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(stageDef.runeAccentHex),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AbyssNight),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(quotaRatio)
                                .background(Color(stageDef.runeAccentHex)),
                        )
                    }
                    Text(
                        text = "${state.stageKills.coerceAtMost(quotaTarget)}/$quotaTarget",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentWhite,
                        maxLines = 1,
                    )
                }
            }

            if (state.bossSummonAvailable && !state.bossActive && !state.bossConfirmPromptVisible) {
                val summonSpec = BossPresentationCatalog.forRegion(RegionId.fromStage(state.stageNumber))
                val summonAccent = Color(summonSpec.primaryColorHex)
                val summonName = summonSpec.displayName(strings.language)
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    onClick = onSummonBossClick,
                    shape = RoundedCornerShape(6.dp),
                    color = ObsidianVoid.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, AntiqueGold),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .turkicCornerTicks(
                            color = summonAccent,
                            cornerLength = 6.dp,
                            strokeWidth = 1.3.dp,
                        )
                        .semantics {
                            contentDescription = strings.bossSummonCdFormat.format(summonName)
                        }
                        .testTag("hud_summon_boss_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Whatshot,
                            contentDescription = null,
                            tint = summonAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${strings.bossSummonButton} • $summonName",
                            style = MaterialTheme.typography.labelLarge,
                            color = AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Dramatic Boss Incoming / Phase Transition banner
        if (state.bossBannerTimer > 0f) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ObsidianVoid.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, bossPrimaryColor),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .semantics(mergeDescendants = true) {}
                    .turkicCornerTicks(
                        color = AntiqueGold,
                        innerShadow = Color(bossSpec.flashColorHex),
                        cornerLength = 8.dp,
                        strokeWidth = 1.5.dp,
                    )
                    .testTag("hud_boss_banner"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "♛ ${bossSpec.displayName(strings.language).uppercase()} ♛",
                        style = MaterialTheme.typography.titleMedium,
                        color = AntiqueGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = bossSpec.displayTitle(strings.language),
                        style = MaterialTheme.typography.labelSmall,
                        color = bossSecondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else if (state.bossActive && state.bossPhaseBannerTimer > 0f && state.bossPhase >= 2) {
            Spacer(modifier = Modifier.height(8.dp))
            val bannerAccent = if (state.bossPhase >= 3) AntiqueGold else bossPrimaryColor
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ObsidianVoid.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, bannerAccent),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .semantics(mergeDescendants = true) {}
                    .turkicCornerTicks(
                        color = bannerAccent,
                        innerShadow = Color(bossSpec.flashColorHex),
                        cornerLength = 7.dp,
                        strokeWidth = 1.3.dp,
                    )
                    .testTag("hud_boss_phase_banner"),
            ) {
                val shiftName = bossSpec.displayPhaseName(state.bossPhase, strings.language)
                Text(
                    text = "⚔ ${strings.bossPhaseShiftFormat.format(state.bossPhase, shiftName)} ⚔",
                    style = MaterialTheme.typography.titleMedium,
                    color = bannerAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // Region Curse warning banner or active compact indicator
        val activeCurse = state.activeCurse
        if (activeCurse != null && state.cursePhase == CursePhase.WARNING) {
            Spacer(modifier = Modifier.height(6.dp))
            val curseColor = Color(activeCurse.accentHex)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = AbyssNight.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, curseColor),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("hud_curse_warning_banner"),
            ) {
                Text(
                    text = "⚠ ${activeCurse.displayWarning(strings.language)} • %.1fs".format(state.curseWarningTimer),
                    style = MaterialTheme.typography.labelMedium,
                    color = curseColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        } else if (activeCurse != null && state.cursePhase == CursePhase.ACTIVE) {
            Spacer(modifier = Modifier.height(4.dp))
            val curseColor = Color(activeCurse.accentHex)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = AbyssNight.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, curseColor.copy(alpha = 0.78f)),
                modifier = Modifier
                    .align(Alignment.Start)
                    .testTag("hud_curse_active_badge"),
            ) {
                Text(
                    text = "☠ ${activeCurse.displayName(strings.language)}: ${activeCurse.displayDesc(strings.language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = curseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        // Non-blocking toast banner when a random map supply chest is opened
        val mapChestToast = state.mapChestToast
        if (mapChestToast != null) {
            Spacer(modifier = Modifier.height(8.dp))
            MapChestToastCard(
                loot = mapChestToast,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapChestToastCard(
    loot: MapChestLootSnapshot,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val item = loot.item
    val accent = if (item != null) Color(item.rarity.accentHex) else Color(0xFF34D399)
    val scale = remember { Animatable(0.86f) }
    LaunchedEffect(loot.chestId) {
        scale.snapTo(0.86f)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MidnightStone.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, accent),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .testTag("hud_map_chest_toast"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Inventory2,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.mapChestOpenedTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF34D399),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (loot.healAmount > 0) {
                        Text(
                            text = "+${loot.healAmount} HP",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF4ADE80),
                        )
                    }
                    if (loot.xpAmount > 0) {
                        Text(
                            text = "+${loot.xpAmount} XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = TurquoiseGlow,
                        )
                    }
                    if (loot.goldAmount > 0) {
                        Text(
                            text = "+${loot.goldAmount} G",
                            style = MaterialTheme.typography.labelMedium,
                            color = AntiqueGold,
                        )
                    }
                    if (item != null) {
                        Text(
                            text = item.displayName(strings.language),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(item.rarity.accentHex),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (loot.autoEquipped) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = Color(0xFF34D399).copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, Color(0xFF34D399)),
                            ) {
                                Text(
                                    text = "▲ ${strings.mapChestEquippedTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF34D399),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        } else if (loot.isNewItem) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = AntiqueGold.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, AntiqueGold),
                            ) {
                                Text(
                                    text = strings.mapChestNewItemTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AntiqueGold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComboCounterBadge(
    count: Int,
    tier: Int,
    timerRatio: Float,
) {
    val strings = LocalGameStrings.current
    val accent = when {
        tier >= 4 -> Color(0xFFFF4D6D)
        tier == 3 -> AntiqueGold
        tier == 2 -> Color(0xFFF59E0B)
        tier == 1 -> TurquoiseGlow
        else -> ParchmentWhite
    }
    val punch = remember { Animatable(1f) }
    LaunchedEffect(count) {
        punch.snapTo(1.24f)
        punch.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MidnightStone.copy(alpha = 0.92f),
        border = BorderStroke(if (tier >= 1) 1.5.dp else 1.dp, accent),
        modifier = Modifier
            .graphicsLayer {
                scaleX = punch.value
                scaleY = punch.value
            }
            .testTag("hud_combo_badge"),
    ) {
        Column(
            modifier = Modifier
                .width(88.dp)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${count}x",
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
            Text(
                text = strings.comboTierTitle(tier),
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentWhite,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AbyssNight),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(timerRatio.safeFraction())
                        .background(accent),
                )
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

@Composable
private fun BlessingBadgeChip(badge: BlessingBadgeSnapshot) {
    val accent = Color(badge.accentHex)
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MidnightStone.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, Color(badge.rarity.accentHex)),
        modifier = Modifier.testTag("hud_blessing_${badge.id.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = blessingIcon(badge.id),
                contentDescription = badge.shortCode,
                tint = accent,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = "${badge.rank}",
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentWhite,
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
