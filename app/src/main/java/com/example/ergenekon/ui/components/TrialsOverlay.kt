package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.engine.modes.TrialDefinition
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.modes.TrialResultSnapshot
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TurquoiseGlow

private val TrialEmerald = Color(0xFF34D399)

@Composable
fun TrialsOverlay(
    completedTrialIds: Set<String>,
    claimedTrialRewardIds: Set<String>,
    trialBestTimes: Map<String, Int>,
    gold: Int,
    onStartTrial: (TrialId, TrialDifficulty) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current
    var selectedDifficulty by rememberSaveable { mutableStateOf(TrialDifficulty.STANDARD) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.97f),
                    0.5f to com.example.ui.theme.CharcoalStone.copy(alpha = 0.99f),
                    1f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.99f),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("trials_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = com.example.ui.theme.CarvedIron,
                        border = BorderStroke(1.5.dp, Color(0xFFA855F7)),
                        modifier = Modifier
                            .size(44.dp)
                            .turkicCornerTicks(color = Color(0xFFD8B4FE), cornerLength = 5.dp, strokeWidth = 1.dp, rivetSize = 1.5.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Whatshot,
                                contentDescription = null,
                                tint = Color(0xFFD8B4FE),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.trialsTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${strings.trialsSubtitle} • ${completedTrialIds.size}/${TrialCatalog.trials.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MidnightStone,
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.8f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MonetizationOn,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "$gold",
                                style = MaterialTheme.typography.labelMedium,
                                color = AntiqueGold,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("trials_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cdClose,
                            tint = ParchmentWhite,
                        )
                    }
                }
            }

            // Difficulty Tier Selector (48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TrialDifficulty.entries.forEach { tier ->
                    val selected = tier == selectedDifficulty
                    val accent = Color(tier.accentHex)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) accent.copy(alpha = 0.22f) else MidnightStone.copy(alpha = 0.86f),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else BronzeBorder.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { selectedDifficulty = tier }
                            .testTag("trial_tier_${tier.name.lowercase()}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tier.displayLabel(strings.language),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) accent else MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(TrialCatalog.trials, key = { it.id.name }) { trial ->
                    val rewardKey = TrialCatalog.rewardKey(trial.id, selectedDifficulty)
                    TrialCard(
                        trial = trial,
                        difficulty = selectedDifficulty,
                        isCompleted = completedTrialIds.contains(trial.id.name),
                        rewardClaimed = claimedTrialRewardIds.contains(rewardKey),
                        bestTimeSec = trialBestTimes[rewardKey],
                        onStart = { onStartTrial(trial.id, selectedDifficulty) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrialCard(
    trial: TrialDefinition,
    difficulty: TrialDifficulty,
    isCompleted: Boolean,
    rewardClaimed: Boolean,
    bestTimeSec: Int?,
    onStart: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = Color(trial.accentHex)
    val rewardGold = if (rewardClaimed) trial.replayGoldFor(difficulty) else trial.firstClearGoldFor(difficulty)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MidnightStone.copy(alpha = 0.94f),
        border = BorderStroke(if (isCompleted) 1.5.dp else 1.2.dp, if (isCompleted) TrialEmerald else accent.copy(alpha = 0.85f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trial_card_${trial.id.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (trial.id == TrialId.FIRTINA_SINAVI) Icons.Filled.Bolt else Icons.Filled.Shield,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = trial.displayName(strings.language),
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isCompleted) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = TrialEmerald.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, TrialEmerald),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = TrialEmerald,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = strings.trialClearedBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = TrialEmerald,
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = trial.displayRestrictionBadge(strings.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Text(
                text = trial.displayRules(strings.language),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel,
            )

            Text(
                text = trial.displayObjective(strings.language),
                style = MaterialTheme.typography.labelMedium,
                color = ParchmentWhite,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (rewardClaimed) {
                            strings.trialReplayRewardFormat.format(rewardGold)
                        } else {
                            strings.trialFirstRewardFormat.format(rewardGold)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (rewardClaimed) TurquoiseGlow else AntiqueGold,
                    )
                    if (bestTimeSec != null && bestTimeSec > 0) {
                        Text(
                            text = strings.trialBestTimeFormat.format(formatTime(bestTimeSec)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                        )
                    }
                }

                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = AbyssNight,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("trial_start_${trial.id.name.lowercase()}"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = strings.trialEnterButton,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
fun TrialResultSummaryBox(
    result: TrialResultSnapshot,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val def = TrialCatalog.get(result.trialId)
    val accent = if (result.succeeded) TrialEmerald else CrimsonHealth

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateBlue.copy(alpha = 0.72f),
        border = BorderStroke(1.2.dp, accent),
        modifier = modifier
            .fillMaxWidth()
            .testTag("trial_result_box"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${def.displayName(strings.language)} • ${result.difficulty.displayLabel(strings.language)}",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite,
            )
            if (result.succeeded) {
                if (result.isNewBestTime) {
                    Text(
                        text = "★ ${strings.trialNewBestTime}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueGold,
                    )
                }
                Text(
                    text = "+${result.grantedGold} G",
                    style = MaterialTheme.typography.titleLarge,
                    color = AntiqueGold,
                )
            } else {
                Text(
                    text = strings.trialNoRewardOnFail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonHealth,
                )
            }
        }
    }
}
