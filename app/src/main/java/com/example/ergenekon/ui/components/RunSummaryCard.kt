package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RunSummarySnapshot
import com.example.ergenekon.model.AppLanguage
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TurquoiseGlow

/**
 * Compact dark-fantasy run summary displayed on Game Over and Stage Clear screens.
 * Separates gold earned during the run from achievement rewards and permanent spending.
 */
@Composable
fun RunSummaryCard(
    summary: RunSummarySnapshot,
    modifier: Modifier = Modifier,
) {
    val language = LocalGameStrings.current.language
    val isTr = language == AppLanguage.TR
    val accent = if (summary.isVictory) AntiqueGold else TurquoiseGlow

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = com.example.ui.theme.CharcoalStone.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.78f)),
        modifier = modifier
            .fillMaxWidth()
            .turkicCornerTicks(color = accent.copy(alpha = 0.85f), cornerLength = 7.dp, strokeWidth = 1.2.dp)
            .testTag("run_summary_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = LocalGameStrings.current.summaryThisRunHeader,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )
                }
                Text(
                    text = formatTime(summary.survivalSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                )
            }

            // Combat & progression stats grid (3 columns x 3 rows)
            val strings = LocalGameStrings.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryMiniCell(
                    label = if (isTr) "Düşman" else "Kills",
                    value = "${summary.totalKills}",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = strings.summaryElites,
                    value = "${summary.eliteKills}",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = if (isTr) "Boss" else "Bosses",
                    value = "${summary.bossesDefeated}",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryMiniCell(
                    label = if (isTr) "Seviye" else "Level",
                    value = "${summary.highestLevel}",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = strings.summaryXpGained,
                    value = "${summary.xpGained}",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = if (isTr) "Evrim" else "Evolved",
                    value = "${summary.weaponsEvolved}",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryMiniCell(
                    label = if (isTr) "Bölge" else "Regions",
                    value = "${summary.regionsCleared}",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = strings.summaryMasteryXp,
                    value = if (summary.classMasteryXpGained > 0) "+${summary.classMasteryXpGained}" else "0",
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniCell(
                    label = if (isTr) "Başarım" else "Quests",
                    value = "${summary.achievementsProgressedCount}",
                    modifier = Modifier.weight(1f),
                )
            }

            // Gold accounting clearly separated
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MidnightStone.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GoldLineRow(
                        label = if (isTr) "Koşu Altını" else "Run Gold",
                        value = "+${summary.runGoldEarned} G",
                        valueColor = AntiqueGold,
                    )
                    GoldLineRow(
                        label = if (isTr) "Başarım Altını" else "Achievement Gold",
                        value = "${summary.achievementGoldAvailableOrClaimed} G",
                        valueColor = TurquoiseGlow,
                    )
                    GoldLineRow(
                        label = if (isTr) "Geliştirmelere Harcanan" else "Spent on Upgrades",
                        value = "${summary.totalGoldSpentOnUpgrades} G",
                        valueColor = MutedSteel,
                    )
                }
            }

            // Newly unlocked Ancient Relics banner
            if (summary.newlyUnlockedRelicIds.isNotEmpty()) {
                val violet = Color(0xFFC084FC)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = violet.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, violet.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("run_summary_new_relics"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = violet,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isTr) "YENİ YADİGÂR AÇILDI" else "NEW RELIC UNLOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = violet,
                            )
                        }
                        summary.newlyUnlockedRelicIds.forEach { relicId ->
                            val relic = RelicCatalog.get(relicId)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(Color(relic.accentHex), RoundedCornerShape(2.dp)),
                                )
                                Text(
                                    text = "${relic.displayName(language)} — ${relic.displayEffect(language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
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
private fun SummaryMiniCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = SlateBlue.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GoldLineRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.MonetizationOn,
                contentDescription = null,
                tint = valueColor.copy(alpha = 0.85f),
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            shape = RoundedCornerShape(3.dp),
            color = AbyssNight.copy(alpha = 0.72f),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = valueColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}
