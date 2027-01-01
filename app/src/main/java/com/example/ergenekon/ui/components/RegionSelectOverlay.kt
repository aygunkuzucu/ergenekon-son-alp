package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.MonetizationOn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import com.example.ergenekon.renderer.EnvironmentAtlas
import com.example.ergenekon.renderer.EnvironmentRenderCache
import com.example.ergenekon.renderer.RegionEnvironmentCatalog
import com.example.ergenekon.renderer.drawRegionPreviewDiorama
import com.example.ergenekon.engine.curses.RegionCurseCatalog
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionDefinition
import com.example.ergenekon.model.RegionId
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
 * Dark-fantasy Region Select modal showing all 8 ancient Turkic regions,
 * campaign progress, next objective, unlock status, difficulty stars, unique boss, and first-clear rewards.
 */
@Composable
fun RegionSelectOverlay(
    selectedRegionId: RegionId,
    unlockedRegionIds: Set<String>,
    completedRegionIds: Set<String>,
    claimedFirstClearIds: Set<String>,
    gold: Int,
    cursesEnabled: Boolean = false,
    envAtlas: EnvironmentAtlas = remember { EnvironmentAtlas() },
    onToggleCurses: (Boolean) -> Unit = {},
    onSelectAndEnter: (RegionId) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val previewCache = remember { EnvironmentRenderCache() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.91f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = com.example.ui.theme.CharcoalStone.copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.85f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .turkicCornerTicks(color = AntiqueGold, cornerLength = 10.dp)
                .testTag("regions_overlay"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.regionsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = AntiqueGold,
                        )
                        Text(
                            text = strings.regionsSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = AbyssNight.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.8f)),
                            modifier = Modifier.testTag("regions_gold_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                            modifier = Modifier.testTag("regions_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cdClose,
                                tint = ParchmentWhite,
                            )
                        }
                    }
                }

                // Campaign Completion Progress & Next Objective banner
                val totalRegions = RegionCatalog.regions.size
                val clearedCount = RegionCatalog.regions.count { completedRegionIds.contains(it.id.code) }
                val progressFraction = if (totalRegions > 0) (clearedCount.toFloat() / totalRegions).coerceIn(0f, 1f) else 0f
                val nextObjectiveRegion = RegionCatalog.regions.firstOrNull {
                    RegionCatalog.isRegionUnlocked(it.id, unlockedRegionIds) && !completedRegionIds.contains(it.id.code)
                }
                val progAccent = if (clearedCount >= totalRegions) Color(0xFF4ADE80) else AntiqueGold
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AbyssNight.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, progAccent.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("regions_campaign_progress"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.campaignProgressFormat.format(clearedCount, totalRegions),
                                style = MaterialTheme.typography.labelMedium,
                                color = progAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${(progressFraction * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(ElevatedStone, RoundedCornerShape(3.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (progressFraction.isFinite()) progressFraction.coerceIn(0f, 1f) else 0f)
                                    .height(6.dp)
                                    .background(progAccent, RoundedCornerShape(3.dp)),
                            )
                        }
                        Text(
                            text = if (nextObjectiveRegion != null) {
                                strings.campaignNextObjectiveFormat.format(
                                    nextObjectiveRegion.stageNumber,
                                    nextObjectiveRegion.displayName(strings.language),
                                )
                            } else {
                                strings.campaignCompleteObjective
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (nextObjectiveRegion != null) TurquoiseGlow else Color(0xFF4ADE80),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Optional Region Curse toggle (non-permanent challenge modifier)
                val isTr = strings.language == AppLanguage.TR
                val previewCurse = RegionCurseCatalog.forRegion(selectedRegionId)
                val curseAccent = Color(previewCurse.accentHex)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (cursesEnabled) curseAccent.copy(alpha = 0.14f) else ElevatedStone.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (cursesEnabled) curseAccent else BronzeBorder.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleCurses(!cursesEnabled) }
                        .testTag("regions_curse_toggle"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTr) "☠ BÖLGE LANETLERİ (İSTEĞE BAĞLI)" else "☠ REGION CURSES (OPTIONAL)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (cursesEnabled) curseAccent else ParchmentWhite,
                            )
                            Text(
                                text = "${previewCurse.displayName(strings.language)}: ${previewCurse.displayDesc(strings.language)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (cursesEnabled) curseAccent else AbyssNight,
                            border = BorderStroke(1.dp, if (cursesEnabled) curseAccent else BronzeBorder),
                        ) {
                            Text(
                                text = if (cursesEnabled) {
                                    if (isTr) "AÇIK" else "ON"
                                } else {
                                    if (isTr) "KAPALI" else "OFF"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cursesEnabled) AbyssNight else MutedSteel,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(RegionCatalog.regions, key = { it.id.code }) { region ->
                        val isUnlocked = RegionCatalog.isRegionUnlocked(region.id, unlockedRegionIds)
                        val isCompleted = completedRegionIds.contains(region.id.code)
                        val isRewardClaimed = claimedFirstClearIds.contains(region.id.code)
                        val isSelected = selectedRegionId == region.id
                        val isNextObjective = nextObjectiveRegion?.id == region.id

                        RegionCard(
                            region = region,
                            envAtlas = envAtlas,
                            previewCache = previewCache,
                            isUnlocked = isUnlocked,
                            isCompleted = isCompleted,
                            isRewardClaimed = isRewardClaimed,
                            isSelected = isSelected,
                            isNextObjective = isNextObjective,
                            onEnter = {
                                if (isUnlocked) onSelectAndEnter(region.id)
                            },
                        )
                    }
                }

                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElevatedStone,
                        contentColor = ParchmentWhite,
                    ),
                    border = BorderStroke(1.dp, BronzeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("regions_done_button"),
                ) {
                    Text(
                        text = strings.closeButton,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RegionCard(
    region: RegionDefinition,
    envAtlas: EnvironmentAtlas,
    previewCache: EnvironmentRenderCache,
    isUnlocked: Boolean,
    isCompleted: Boolean,
    isRewardClaimed: Boolean,
    isSelected: Boolean,
    isNextObjective: Boolean = false,
    onEnter: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val envConfig = remember(region.id) { RegionEnvironmentCatalog.forRegion(region.id) }
    val envSprites = remember(region.id, envAtlas) { envAtlas.forRegion(region.id) }
    val accent = Color(region.palette.runeAccentHex)
    val secondary = Color(region.palette.secondaryAccentHex)
    val statusGreen = Color(0xFF4ADE80)

    val borderColor = when {
        !isUnlocked -> BronzeBorder.copy(alpha = 0.35f)
        isSelected -> AntiqueGold
        isNextObjective -> TurquoiseGlow
        isCompleted -> statusGreen.copy(alpha = 0.85f)
        else -> accent.copy(alpha = 0.85f)
    }

    val statusText = when {
        !isUnlocked -> strings.regionLockedLabel
        isCompleted -> strings.regionCompletedLabel
        isNextObjective -> strings.campaignNextObjectiveTag
        else -> strings.regionUnlockedLabel
    }

    val statusColor = when {
        !isUnlocked -> MutedSteel
        isCompleted -> statusGreen
        else -> accent
    }

    val rewardItemName = GearCatalog.findById(region.firstClearReward.itemId)
        ?.displayName(strings.language)
        ?: region.firstClearReward.displayTitle(strings.language)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isUnlocked) {
            Color(region.palette.tileAltHex).copy(alpha = 0.94f)
        } else {
            SlateBlue.copy(alpha = 0.48f)
        },
        border = BorderStroke(if (isSelected && isUnlocked) 2.dp else 1.25.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isUnlocked, onClick = onEnter)
            .testTag("region_card_${region.id.code}"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Crisp pixel-art mini-diorama showcasing the region's real sky, silhouette, tiles & props
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRegionPreviewDiorama(envConfig, envSprites, previewCache)
                }
                if (!isUnlocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AbyssNight.copy(alpha = 0.56f)),
                    )
                }
                if (isSelected && isUnlocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AntiqueGold.copy(alpha = 0.08f)),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
            // Top Row: stage pill + title + status badge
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
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AbyssNight.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, if (isUnlocked) accent else MutedSteel.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = "${region.stageNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isUnlocked) accent else MutedSteel,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = region.displayName(strings.language),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isUnlocked) ParchmentWhite else MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = region.displaySubtitle(strings.language),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUnlocked) MutedSteel else MutedSteel.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.8f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                !isUnlocked -> Icons.Filled.Lock
                                isCompleted -> Icons.Filled.CheckCircle
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                        )
                    }
                }
            }

            // Middle Row: Boss name + difficulty stars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "♛ ${region.displayBossName(strings.language)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUnlocked) secondary else MutedSteel.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (region.id == RegionId.ERLIKIN_TAHTI) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(0xFFBE123C).copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = strings.endgameTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        Spacer(modifier = Modifier.size(3.dp))
                    }
                    Text(
                        text = strings.regionDifficultyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                    )
                    Spacer(modifier = Modifier.size(2.dp))
                    val starCount = RegionCatalog.regions.maxOf { it.difficultyStars }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        repeat(starCount) { idx ->
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (idx < region.difficultyStars) {
                                    if (isUnlocked) AntiqueGold else MutedSteel.copy(alpha = 0.55f)
                                } else {
                                    AbyssNight.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(10.dp),
                            )
                        }
                    }
                }
            }

            // Bottom Row: reward / prerequisite + Enter button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    if (!isUnlocked) {
                        Text(
                            text = strings.regionRequiresFormat.format(region.displayUnlockReq(strings.language)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF87171).copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = if (isRewardClaimed) {
                                "${strings.regionFirstClearLabel}: ${strings.regionRewardClaimedLabel}"
                            } else {
                                "${strings.regionFirstClearLabel}: $rewardItemName + ${region.firstClearReward.goldAmount} G"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRewardClaimed) MutedSteel else AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Button(
                    onClick = onEnter,
                    enabled = isUnlocked,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isUnlocked) accent else ElevatedStone,
                        contentColor = AbyssNight,
                        disabledContainerColor = AbyssNight.copy(alpha = 0.55f),
                        disabledContentColor = MutedSteel.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("region_enter_${region.id.code}"),
                ) {
                    Icon(
                        imageVector = if (isUnlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = if (isUnlocked) strings.regionEnterButton else strings.regionLockedLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            }
        }
    }
}
