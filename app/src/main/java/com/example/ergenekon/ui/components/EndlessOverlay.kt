package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.modes.EndlessBestRecord
import com.example.ergenekon.engine.modes.EndlessMilestones
import com.example.ergenekon.engine.modes.EndlessSummarySnapshot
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

private val EndlessEmerald = Color(0xFF34D399)
private val EndlessCyan = Color(0xFF38BDF8)

@Composable
fun EndlessOverlay(
    isUnlocked: Boolean,
    bestRecord: EndlessBestRecord,
    onStartEndless: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.97f),
                    0.5f to com.example.ui.theme.CharcoalStone.copy(alpha = 0.98f),
                    1f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.99f),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
            .testTag("endless_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = com.example.ui.theme.CharcoalStone.copy(alpha = 0.98f),
            border = BorderStroke(1.8.dp, if (isUnlocked) EndlessCyan else BronzeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .turkicCornerTicks(color = if (isUnlocked) EndlessCyan else com.example.ui.theme.GildedRim, cornerLength = 10.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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
                            shape = RoundedCornerShape(8.dp),
                            color = ElevatedStone,
                            border = BorderStroke(1.5.dp, if (isUnlocked) EndlessCyan else MutedSteel),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isUnlocked) Icons.Filled.AllInclusive else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = if (isUnlocked) EndlessCyan else MutedSteel,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.endlessTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (isUnlocked) AntiqueGold else MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isUnlocked) strings.endlessSubtitle else strings.endlessLockedTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUnlocked) EndlessCyan else CrimsonHealth,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("endless_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cdClose,
                            tint = ParchmentWhite,
                        )
                    }
                }

                if (!isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBlue.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CrimsonHealth.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("endless_locked_banner"),
                    ) {
                        Text(
                            text = strings.endlessUnlockReq,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentWhite,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    // Personal best stats
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EndlessStatChip(strings.endlessBestWaveLabel, "${bestRecord.bestWave}", EndlessCyan, Modifier.weight(1f))
                        EndlessStatChip(strings.statBest, formatTime(bestRecord.bestTimeSeconds), AntiqueGold, Modifier.weight(1f))
                        EndlessStatChip(strings.statBestKills, "${bestRecord.bestKills}", ParchmentWhite, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EndlessStatChip(strings.endlessBestBossesLabel, "${bestRecord.bestBossesDefeated}", CrimsonHealth, Modifier.weight(1f))
                        EndlessStatChip(strings.statHighestLevel, "${bestRecord.highestLevel}", TurquoiseGlow, Modifier.weight(1f))
                        EndlessStatChip(strings.endlessRunsLabel, "${bestRecord.runsCount}", MutedSteel, Modifier.weight(1f))
                    }

                    // Wave Milestones
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateBlue.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = strings.endlessMilestonesTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                EndlessMilestones.waveRewards.forEach { (wave, gold) ->
                                    val claimed = bestRecord.claimedMilestones.contains(wave)
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = if (claimed) EndlessEmerald.copy(alpha = 0.2f) else AbyssNight.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, if (claimed) EndlessEmerald else BronzeBorder.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                if (claimed) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = EndlessEmerald,
                                                        modifier = Modifier.size(11.dp),
                                                    )
                                                }
                                                Text(
                                                    text = "W$wave",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (claimed) EndlessEmerald else ParchmentWhite,
                                                )
                                            }
                                            Text(
                                                text = "${gold}G",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (claimed) EndlessEmerald else AntiqueGold,
                                            )
                                        }
                                    }
                                }
                            }
                            val nextMilestone = EndlessMilestones.waveRewards.entries.firstOrNull { (wave, _) ->
                                !bestRecord.claimedMilestones.contains(wave)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (nextMilestone != null) {
                                        strings.endlessNextMilestoneFormat.format(nextMilestone.key, nextMilestone.value)
                                    } else {
                                        strings.endlessAllMilestonesClaimed
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (nextMilestone != null) AntiqueGold else EndlessEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = strings.endlessBossEveryFormat.format(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Button(
                        onClick = onStartEndless,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EndlessCyan,
                            contentColor = AbyssNight,
                        ),
                        border = BorderStroke(1.5.dp, AntiqueGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("endless_start_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.endlessEnterButton,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EndlessSummaryBox(
    summary: EndlessSummarySnapshot,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val hasRecord = summary.isNewBestTime || summary.isNewBestWave || summary.isNewBestKills || summary.isNewBestBosses

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateBlue.copy(alpha = 0.7f),
        border = BorderStroke(1.2.dp, if (hasRecord) AntiqueGold else EndlessCyan),
        modifier = modifier
            .fillMaxWidth()
            .testTag("endless_summary_box"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasRecord) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = AntiqueGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = strings.newRecordSaved,
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueGold,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EndlessStatChip("WAVE", "${summary.waveReached}", if (summary.isNewBestWave) AntiqueGold else EndlessCyan, Modifier.weight(1f))
                EndlessStatChip(strings.endlessBestBossesLabel, "${summary.bossesDefeated}", if (summary.isNewBestBosses) AntiqueGold else CrimsonHealth, Modifier.weight(1f))
                EndlessStatChip(strings.statEvolutions, "${summary.weaponsEvolved}/5", TurquoiseGlow, Modifier.weight(1f))
            }
            if (summary.milestoneGoldGranted > 0) {
                Text(
                    text = "+${summary.milestoneGoldGranted} G (${summary.newMilestonesClaimed.joinToString(", ") { "W$it" }})",
                    style = MaterialTheme.typography.labelMedium,
                    color = AntiqueGold,
                )
            }
            if (summary.runCompletionGoldGranted > 0) {
                Text(
                    text = strings.endlessRewardCappedNote.format(summary.runCompletionGoldGranted),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
            }
        }
    }
}

@Composable
private fun EndlessStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = AbyssNight.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
