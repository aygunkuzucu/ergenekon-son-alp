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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.AchievementProgressSnapshot
import com.example.ergenekon.meta.AchievementStatus
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.PermanentModifiers
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RelicDefinition
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.TalentBranch
import com.example.ergenekon.meta.TalentCatalog
import com.example.ergenekon.meta.TalentDefinition
import com.example.ergenekon.meta.TalentId
import com.example.ergenekon.model.AppLanguage
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoiseGlow
import kotlin.math.roundToInt

private enum class HallTab {
    OVERVIEW,
    TALENTS,
    RELICS,
    ACHIEVEMENTS,
}

private val AncestralViolet = Color(0xFFB388EB)
private val EmeraldSuccess = Color(0xFF34D399)

/**
 * Hall of Ancestors / Atalar Salonu — Permanent Meta-Progression destination.
 * Styled in dark fantasy stone, bronze, antique gold, turquoise runes, and muted violet.
 */
@Composable
fun HallOfAncestorsOverlay(
    meta: MetaProgressionState,
    gold: Int,
    completedRegionIds: Set<String>,
    onPurchaseTalent: (TalentId) -> Boolean,
    onToggleRelicEquip: (RelicId) -> Boolean,
    onClaimAchievement: (AchievementId) -> Int,
    onClose: () -> Unit,
) {
    val language = LocalGameStrings.current.language
    val isTr = language == AppLanguage.TR
    var selectedTab by rememberSaveable { mutableStateOf(HallTab.OVERVIEW) }
    var pendingPurchaseTalent by remember { mutableStateOf<TalentDefinition?>(null) }

    val achievements = remember(meta, completedRegionIds) {
        MetaProgressionEngine.evaluateAchievements(meta, completedRegionIds)
    }
    val completedCount = remember(achievements) {
        achievements.count {
            it.status == AchievementStatus.COMPLETED_UNCLAIMED || it.status == AchievementStatus.CLAIMED
        }
    }
    val unclaimedCount = remember(achievements) {
        achievements.count { it.status == AchievementStatus.COMPLETED_UNCLAIMED }
    }
    val activeModifiers = remember(meta) {
        MetaProgressionEngine.computeModifiers(meta, PermanentModifiers())
    }
    val progressionLevel = meta.progressionLevel(completedCount)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.98f),
                    0.5f to com.example.ui.theme.CharcoalStone.copy(alpha = 0.99f),
                    1f to com.example.ui.theme.ObsidianVoid.copy(alpha = 0.99f),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("hall_of_ancestors_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header with rune crest, gold badge, and close button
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
                        border = BorderStroke(1.5.dp, AntiqueGold),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalance,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTr) "ATALAR SALONU" else "HALL OF ANCESTORS",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isTr) "Seviye $progressionLevel • Kalıcı İlerleme" else "Level $progressionLevel • Permanent Progress",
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
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.85f)),
                        modifier = Modifier.testTag("hall_gold_badge"),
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
                                modifier = Modifier.size(16.dp),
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
                        modifier = Modifier.testTag("hall_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = if (isTr) "Kapat" else "Close",
                            tint = ParchmentWhite,
                        )
                    }
                }
            }

            // Tab Strip (48dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HallTabButton(
                    label = if (isTr) "Özet" else "Overview",
                    selected = selectedTab == HallTab.OVERVIEW,
                    badgeCount = 0,
                    onClick = { selectedTab = HallTab.OVERVIEW },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hall_tab_overview"),
                )
                HallTabButton(
                    label = if (isTr) "Yetenek" else "Talents",
                    selected = selectedTab == HallTab.TALENTS,
                    badgeCount = 0,
                    onClick = { selectedTab = HallTab.TALENTS },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hall_tab_talents"),
                )
                HallTabButton(
                    label = if (isTr) "Yadigâr" else "Relics",
                    selected = selectedTab == HallTab.RELICS,
                    badgeCount = 0,
                    onClick = { selectedTab = HallTab.RELICS },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hall_tab_relics"),
                )
                HallTabButton(
                    label = if (isTr) "Başarım" else "Quests",
                    selected = selectedTab == HallTab.ACHIEVEMENTS,
                    badgeCount = unclaimedCount,
                    onClick = { selectedTab = HallTab.ACHIEVEMENTS },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hall_tab_achievements"),
                )
            }

            // Active Tab Content
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    HallTab.OVERVIEW -> OverviewTabContent(
                        meta = meta,
                        progressionLevel = progressionLevel,
                        completedCount = completedCount,
                        totalAchievements = achievements.size,
                        modifiers = activeModifiers,
                        language = language,
                        onOpenTalents = { selectedTab = HallTab.TALENTS },
                        onOpenRelics = { selectedTab = HallTab.RELICS },
                        onOpenAchievements = { selectedTab = HallTab.ACHIEVEMENTS },
                    )
                    HallTab.TALENTS -> TalentsTabContent(
                        meta = meta,
                        gold = gold,
                        language = language,
                        onRequestPurchase = { pendingPurchaseTalent = it },
                    )
                    HallTab.RELICS -> RelicsTabContent(
                        meta = meta,
                        language = language,
                        onToggleEquip = onToggleRelicEquip,
                    )
                    HallTab.ACHIEVEMENTS -> AchievementsTabContent(
                        snapshots = achievements,
                        language = language,
                        onClaim = onClaimAchievement,
                    )
                }
            }
        }
    }

    // Purchase Confirmation Dialog for Permanent Talents
    pendingPurchaseTalent?.let { talent ->
        val currentRank = meta.rankOf(talent.id)
        val cost = talent.id.costForNextRank(currentRank)
        if (cost != null && gold >= cost) {
            AlertDialog(
                onDismissRequest = { pendingPurchaseTalent = null },
                containerColor = MidnightStone,
                titleContentColor = AntiqueGold,
                textContentColor = ParchmentWhite,
                title = {
                    Text(
                        text = if (isTr) "Yetenek Satın Al" else "Confirm Talent Upgrade",
                        style = MaterialTheme.typography.titleLarge,
                        color = AntiqueGold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${talent.displayName(language)} (${currentRank} → ${currentRank + 1}/${talent.id.maxRank})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TurquoiseGlow,
                        )
                        Text(
                            text = "${talent.formatRankEffect(currentRank, language)}  →  ${talent.formatRankEffect(currentRank + 1, language)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentWhite,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ElevatedStone,
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (isTr) "Maliyet" else "Cost",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedSteel,
                                )
                                Text(
                                    text = "$cost G (${if (isTr) "Kalan" else "After"}: ${gold - cost} G)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AntiqueGold,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onPurchaseTalent(talent.id)
                            pendingPurchaseTalent = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = AbyssNight,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("talent_confirm_buy_button"),
                    ) {
                        Text(
                            text = if (isTr) "SATIN AL" else "PURCHASE",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingPurchaseTalent = null },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(
                            text = if (isTr) "İPTAL" else "CANCEL",
                            color = MutedSteel,
                        )
                    }
                },
            )
        } else {
            pendingPurchaseTalent = null
        }
    }
}

@Composable
private fun HallTabButton(
    label: String,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) TurquoiseContainer else MidnightStone.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AntiqueGold else BronzeBorder.copy(alpha = 0.55f),
        ),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) AntiqueGold else MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badgeCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AntiqueGold,
                    ) {
                        Text(
                            text = "$badgeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = AbyssNight,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTabContent(
    meta: MetaProgressionState,
    progressionLevel: Int,
    completedCount: Int,
    totalAchievements: Int,
    modifiers: PermanentModifiers,
    language: AppLanguage,
    onOpenTalents: () -> Unit,
    onOpenRelics: () -> Unit,
    onOpenAchievements: () -> Unit,
) {
    val isTr = language == AppLanguage.TR
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MidnightStone.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (isTr) "ATALARIN MİRASI" else "ANCESTRAL LEGACY",
                        style = MaterialTheme.typography.labelMedium,
                        color = TurquoiseGlow,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OverviewStatBox(
                            label = if (isTr) "Seviye" else "Level",
                            value = "$progressionLevel",
                            accent = AntiqueGold,
                            modifier = Modifier.weight(1f),
                        )
                        OverviewStatBox(
                            label = if (isTr) "Zafer" else "Victories",
                            value = "${meta.totalVictories}",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f),
                        )
                        OverviewStatBox(
                            label = if (isTr) "Boss" else "Bosses",
                            value = "${meta.bossVictories}",
                            accent = TurquoiseGlow,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OverviewStatBox(
                            label = if (isTr) "Yadigâr" else "Relics",
                            value = "${meta.unlockedRelicIds.size}/${RelicId.entries.size}",
                            accent = AncestralViolet,
                            modifier = Modifier.weight(1f),
                        )
                        OverviewStatBox(
                            label = if (isTr) "Başarım" else "Quests",
                            value = "$completedCount/$totalAchievements",
                            accent = AntiqueGold,
                            modifier = Modifier.weight(1f),
                        )
                        OverviewStatBox(
                            label = if (isTr) "Toplam Leş" else "Slain",
                            value = "${meta.lifetimeKills}",
                            accent = ParchmentWhite,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Active Permanent Bonuses card
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElevatedStone.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, BronzeBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = TurquoiseGlow,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isTr) "AKTİF KALICI BONUSLAR" else "ACTIVE PERMANENT BONUSES",
                            style = MaterialTheme.typography.labelMedium,
                            color = TurquoiseGlow,
                        )
                    }
                    BonusLine(
                        if (isTr) "Hasar / Kritik" else "Damage / Crit",
                        "+${pct(modifiers.globalDamageBonusPct)}% / +${pct(modifiers.critChanceBonusPct)}%",
                        AntiqueGold,
                    )
                    BonusLine(
                        if (isTr) "Can / Zırh" else "Max HP / Armor",
                        "+${pct(modifiers.maxHpBonusPct)}% / +${modifiers.flatArmor.roundToInt()}",
                        EmeraldSuccess,
                    )
                    BonusLine(
                        if (isTr) "Hız / Yenilenme" else "Speed / Regen",
                        "+${pct(modifiers.moveSpeedBonusPct)}% / +${"%.2f".format(modifiers.regenPerSec)}/s",
                        TurquoiseGlow,
                    )
                    BonusLine(
                        if (isTr) "XP / Altın" else "XP / Gold",
                        "+${pct(modifiers.xpBonusPct)}% / +${pct(modifiers.goldBonusPct)}%",
                        AntiqueGold,
                    )
                    BonusLine(
                        if (isTr) "Evrim Hasarı / Kalkan" else "Evolved DMG / Shield",
                        "+${pct(modifiers.evolvedDamageBonusPct)}% / +${pct(modifiers.shieldEfficiencyPct)}%",
                        AncestralViolet,
                    )
                    if (modifiers.lastStandRatio > 0f) {
                        BonusLine(
                            if (isTr) "Son Direniş" else "Last Stand",
                            "${pct(modifiers.lastStandRatio)}% ${if (isTr) "Canla Kurtar" else "HP Save"}",
                            Color(0xFFFB7185),
                        )
                    }
                    Text(
                        text = if (isTr) {
                            "Yadigâr yuvaları: ${meta.equippedRelicIds.size}/${meta.maxRelicSlots} • Harcanan: ${meta.totalGoldSpent} G"
                        } else {
                            "Relic slots: ${meta.equippedRelicIds.size}/${meta.maxRelicSlots} • Gold spent: ${meta.totalGoldSpent} G"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                }
            }
        }

        // Quick navigation cards so Overview never feels static
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenTalents,
                    border = BorderStroke(1.dp, AntiqueGold),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hall_quick_talents"),
                ) {
                    Text(
                        text = if (isTr) "YETENEK AĞACI" else "TALENT TREE",
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueGold,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = onOpenRelics,
                    border = BorderStroke(1.dp, AncestralViolet),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hall_quick_relics"),
                ) {
                    Text(
                        text = if (isTr) "YADİGÂRLAR" else "RELICS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AncestralViolet,
                        maxLines = 1,
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenAchievements,
                border = BorderStroke(1.dp, TurquoiseGlow),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("hall_quick_achievements"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = TurquoiseGlow,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (isTr) "BAŞARIMLAR ($completedCount/$totalAchievements)" else "ACHIEVEMENTS ($completedCount/$totalAchievements)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TurquoiseGlow,
                )
            }
        }
    }
}

@Composable
private fun OverviewStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = SlateBlue.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
            )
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
private fun BonusLine(
    label: String,
    value: String,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedSteel)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = accent)
    }
}

@Composable
private fun TalentsTabContent(
    meta: MetaProgressionState,
    gold: Int,
    language: AppLanguage,
    onRequestPurchase: (TalentDefinition) -> Unit,
) {
    val isTr = language == AppLanguage.TR
    val grouped = remember {
        TalentBranch.entries.map { branch ->
            branch to TalentCatalog.talents.filter { it.id.branch == branch }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        grouped.forEach { (branch, branchTalents) ->
            item(key = "branch_${branch.name}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 16.dp)
                            .background(Color(branch.accentHex), RoundedCornerShape(2.dp)),
                    )
                    Text(
                        text = branch.displayName(language).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(branch.accentHex),
                    )
                }
            }
            items(branchTalents, key = { it.id.name }) { talent ->
                val rank = meta.rankOf(talent.id)
                val cost = talent.id.costForNextRank(rank)
                val isMax = cost == null
                val canAfford = cost != null && gold >= cost
                val accent = Color(talent.id.accentHex)

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MidnightStone.copy(alpha = 0.94f),
                    border = BorderStroke(
                        width = if (isMax) 1.5.dp else 1.dp,
                        color = if (isMax) AntiqueGold else accent.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("talent_card_${talent.id.name}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = talent.displayName(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isMax) AntiqueGold else ParchmentWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = ElevatedStone,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                                ) {
                                    Text(
                                        text = "$rank/${talent.id.maxRank}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMax) AntiqueGold else accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Text(
                                text = talent.displayDesc(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel,
                            )
                            Text(
                                text = if (isMax) {
                                    "${if (isTr) "Maks" else "Max"}: ${talent.formatRankEffect(rank, language)}"
                                } else {
                                    "${talent.formatRankEffect(rank, language)} → ${talent.formatRankEffect(rank + 1, language)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMax) EmeraldSuccess else TurquoiseGlow,
                            )
                        }

                        if (isMax) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldSuccess.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, EmeraldSuccess),
                            ) {
                                Text(
                                    text = if (isTr) "MAKS" else "MAX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        } else {
                            Button(
                                onClick = { onRequestPurchase(talent) },
                                enabled = canAfford,
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AntiqueGold,
                                    contentColor = AbyssNight,
                                    disabledContainerColor = ElevatedStone,
                                    disabledContentColor = MutedSteel,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("talent_buy_${talent.id.name}"),
                            ) {
                                Text(
                                    text = "$cost G",
                                    style = MaterialTheme.typography.labelLarge,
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
private fun RelicsTabContent(
    meta: MetaProgressionState,
    language: AppLanguage,
    onToggleEquip: (RelicId) -> Boolean,
) {
    val isTr = language == AppLanguage.TR
    val maxSlots = meta.maxRelicSlots
    val equippedCount = meta.equippedRelicIds.size

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElevatedStone.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, AncestralViolet.copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("relic_slot_header"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Diamond,
                            contentDescription = null,
                            tint = AncestralViolet,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isTr) "KUŞANILAN YUVALAR" else "EQUIPPED SLOTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = AncestralViolet,
                        )
                    }
                    Text(
                        text = "$equippedCount / $maxSlots",
                        style = MaterialTheme.typography.titleMedium,
                        color = AntiqueGold,
                    )
                }
            }
        }

        items(RelicCatalog.relics, key = { it.id.name }) { relic ->
            val unlocked = meta.unlockedRelicIds.contains(relic.id)
            val equipped = meta.equippedRelicIds.contains(relic.id)
            val slotsFull = equippedCount >= maxSlots
            val accent = Color(relic.accentHex)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (unlocked) MidnightStone.copy(alpha = 0.95f) else AbyssNight.copy(alpha = 0.78f),
                border = BorderStroke(
                    width = if (equipped) 2.dp else 1.dp,
                    color = when {
                        equipped -> AntiqueGold
                        unlocked -> accent.copy(alpha = 0.65f)
                        else -> BronzeBorder.copy(alpha = 0.35f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("relic_card_${relic.id.name}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ElevatedStone,
                        border = BorderStroke(1.dp, if (unlocked) accent else MutedSteel.copy(alpha = 0.4f)),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (unlocked) Icons.Outlined.AutoAwesome else Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = if (unlocked) accent else MutedSteel,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = relic.displayName(language),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (unlocked) ParchmentWhite else MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = relic.displayEffect(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unlocked) TurquoiseGlow else MutedSteel.copy(alpha = 0.8f),
                        )
                        if (!unlocked) {
                            Text(
                                text = "${if (isTr) "Açmak için" else "Unlock"}: ${relic.displayUnlockHint(language)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold.copy(alpha = 0.85f),
                            )
                        }
                    }

                    if (unlocked) {
                        val canClick = equipped || !slotsFull
                        OutlinedButton(
                            onClick = { onToggleEquip(relic.id) },
                            enabled = canClick,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    equipped -> AntiqueGold
                                    canClick -> TurquoiseGlow
                                    else -> MutedSteel.copy(alpha = 0.4f)
                                },
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("relic_toggle_${relic.id.name}"),
                        ) {
                            Text(
                                text = when {
                                    equipped -> if (isTr) "ÇIKAR" else "REMOVE"
                                    slotsFull -> if (isTr) "DOLU" else "FULL"
                                    else -> if (isTr) "KUŞAN" else "EQUIP"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    equipped -> AntiqueGold
                                    canClick -> TurquoiseGlow
                                    else -> MutedSteel
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementsTabContent(
    snapshots: List<AchievementProgressSnapshot>,
    language: AppLanguage,
    onClaim: (AchievementId) -> Int,
) {
    val isTr = language == AppLanguage.TR
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(snapshots, key = { it.definition.id.name }) { snap ->
            val accent = Color(snap.definition.id.accentHex)
            val statusColor = when (snap.status) {
                AchievementStatus.CLAIMED -> EmeraldSuccess
                AchievementStatus.COMPLETED_UNCLAIMED -> AntiqueGold
                AchievementStatus.IN_PROGRESS -> TurquoiseGlow
                AchievementStatus.LOCKED -> MutedSteel
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MidnightStone.copy(alpha = 0.94f),
                border = BorderStroke(
                    width = if (snap.status == AchievementStatus.COMPLETED_UNCLAIMED) 2.dp else 1.dp,
                    color = if (snap.status == AchievementStatus.COMPLETED_UNCLAIMED) {
                        AntiqueGold
                    } else {
                        statusColor.copy(alpha = 0.45f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("achievement_card_${snap.definition.id.name}"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = snap.definition.displayTitle(language),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (snap.status == AchievementStatus.LOCKED) MutedSteel else ParchmentWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = snap.definition.displayDesc(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel,
                            )
                            snap.unlockRelicId?.let { relicId ->
                                val relic = RelicCatalog.get(relicId)
                                Text(
                                    text = "${if (isTr) "Yadigâr" else "Relic"}: ${relic.displayName(language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AncestralViolet,
                                )
                            }
                        }

                        when (snap.status) {
                            AchievementStatus.COMPLETED_UNCLAIMED -> {
                                Button(
                                    onClick = { onClaim(snap.definition.id) },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AntiqueGold,
                                        contentColor = AbyssNight,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("achievement_claim_${snap.definition.id.name}"),
                                ) {
                                    Text(
                                        text = "+${snap.goldReward} G",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            AchievementStatus.CLAIMED -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (isTr) "ALINDI" else "CLAIMED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSuccess,
                                    )
                                }
                            }
                            else -> {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = ElevatedStone,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                ) {
                                    Text(
                                        text = "${snap.goldReward} G",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AntiqueGold.copy(alpha = 0.85f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { snap.progressRatio },
                            color = statusColor,
                            trackColor = SlateBlue.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = "${snap.current}/${snap.target}",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                        )
                    }
                }
            }
        }
    }
}

private fun pct(ratio: Float): Int = (ratio * 100f).roundToInt()
