package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.classes.ClassBestRecord
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.ClassSkillId
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.engine.classes.HeroClassDefinition
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialCatalog
import com.example.ergenekon.engine.classes.MasteryTrialDefinition
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.engine.classes.MasteryUpgradeOption
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.meta.RelicCatalog
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.renderer.PixelSpriteAtlas
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite

@Composable
fun ClassSelectOverlay(
    atlas: PixelSpriteAtlas,
    selectedClassId: HeroClassId,
    unlockedClassIds: Set<HeroClassId>,
    classMasteryMap: Map<HeroClassId, ClassMasteryProgress>,
    classBestRecords: Map<HeroClassId, ClassBestRecord>,
    selectedLegendaryMods: Map<HeroClassId, LegendarySkillModId> = emptyMap(),
    completedMasteryTrialIds: Set<String> = emptySet(),
    claimedMasteryRewardIds: Set<String> = emptySet(),
    masteryTrialBestTimes: Map<String, Int> = emptyMap(),
    unlockedRelicIds: Set<RelicId> = emptySet(),
    onSelectClass: (HeroClassId) -> Unit,
    onSelectMasteryUpgrade: (HeroClassId, Int, String) -> Unit,
    onSelectLegendaryMod: (HeroClassId, LegendarySkillModId?) -> Unit = { _, _ -> },
    onStartMasteryTrial: (MasteryTrialId, TrialDifficulty) -> Unit = { _, _ -> },
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Classes, 1 = Mastery, 2 = Trials
    var masteryClassName by rememberSaveable { mutableStateOf(selectedClassId.name) }
    val masteryClassId = HeroClassId.fromName(masteryClassName) ?: selectedClassId

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.96f))
            .clickable(enabled = false) {}
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = strings.classSelectTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AntiqueGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("class_select_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.closeButton,
                        tint = ParchmentWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tab switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClassOverlayTabButton(
                    label = strings.classSelectTabClasses,
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("class_tab_classes"),
                )
                ClassOverlayTabButton(
                    label = strings.classSelectTabMastery,
                    selected = activeTab == 1,
                    onClick = {
                        masteryClassName = selectedClassId.name
                        activeTab = 1
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("class_tab_mastery"),
                )
                ClassOverlayTabButton(
                    label = strings.classSelectTabTrials,
                    selected = activeTab == 2,
                    onClick = {
                        masteryClassName = selectedClassId.name
                        activeTab = 2
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("class_tab_trials"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            TamgaDivider(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                lineWidth = 52.dp,
            )
            Spacer(modifier = Modifier.height(10.dp))

            when (activeTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        items(HeroClassCatalog.classes, key = { it.id.name }) { def ->
                            val isUnlocked = unlockedClassIds.contains(def.id) || def.id == HeroClassId.WARRIOR
                            val isSelected = selectedClassId == def.id
                            val mastery = classMasteryMap[def.id] ?: ClassMasteryProgress()
                            val record = classBestRecords[def.id] ?: ClassBestRecord()
                            HeroClassCard(
                                def = def,
                                atlas = atlas,
                                isUnlocked = isUnlocked,
                                isSelected = isSelected,
                                mastery = mastery,
                                record = record,
                                selectedLegendaryMod = selectedLegendaryMods[def.id],
                                onSelect = { onSelectClass(def.id) },
                                onOpenMastery = {
                                    masteryClassName = def.id.name
                                    activeTab = 1
                                },
                            )
                        }
                    }
                }
                1 -> {
                    MasteryTabContent(
                        atlas = atlas,
                        activeClassId = masteryClassId,
                        unlockedClassIds = unlockedClassIds,
                        classMasteryMap = classMasteryMap,
                        selectedLegendaryMod = selectedLegendaryMods[masteryClassId],
                        completedMasteryTrialIds = completedMasteryTrialIds,
                        unlockedRelicIds = unlockedRelicIds,
                        onPickClass = { masteryClassName = it.name },
                        onSelectUpgrade = onSelectMasteryUpgrade,
                        onSelectLegendaryMod = onSelectLegendaryMod,
                    )
                }
                else -> {
                    MasteryTrialsTabContent(
                        atlas = atlas,
                        activeClassId = masteryClassId,
                        unlockedClassIds = unlockedClassIds,
                        selectedLegendaryMod = selectedLegendaryMods[masteryClassId],
                        completedMasteryTrialIds = completedMasteryTrialIds,
                        claimedMasteryRewardIds = claimedMasteryRewardIds,
                        masteryTrialBestTimes = masteryTrialBestTimes,
                        unlockedRelicIds = unlockedRelicIds,
                        onPickClass = { masteryClassName = it.name },
                        onStartTrial = onStartMasteryTrial,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassOverlayTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) AntiqueGold.copy(alpha = 0.22f) else ElevatedStone.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AntiqueGold else BronzeBorder.copy(alpha = 0.55f),
        ),
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) AntiqueGold else ParchmentWhite.copy(alpha = 0.78f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeroClassCard(
    def: HeroClassDefinition,
    atlas: PixelSpriteAtlas,
    isUnlocked: Boolean,
    isSelected: Boolean,
    mastery: ClassMasteryProgress,
    record: ClassBestRecord,
    selectedLegendaryMod: LegendarySkillModId?,
    onSelect: () -> Unit,
    onOpenMastery: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = Color(def.id.accentHex)
    val skillAccent = Color(def.id.skillAccentHex)
    val sprites = atlas.heroSprites(def.id)
    var animFrame by remember(def.id) { mutableIntStateOf(0) }
    LaunchedEffect(def.id, isSelected, isUnlocked) {
        if (!isUnlocked) return@LaunchedEffect
        while (true) {
            delay(if (isSelected) 320L else 520L)
            animFrame = (animFrame + 1) % 3
        }
    }
    val previewSprite = when {
        !isUnlocked -> sprites.idle
        isSelected && animFrame == 1 -> sprites.walkA
        isSelected && animFrame == 2 -> sprites.walkB
        animFrame == 2 -> sprites.walkA
        else -> sprites.idle
    }
    val styleLabel = when (def.id) {
        HeroClassId.WARRIOR -> strings.classStyleWarrior
        HeroClassId.ARCHER -> strings.classStyleArcher
        HeroClassId.SHAMAN -> strings.classStyleShaman
        HeroClassId.BERSERKER -> strings.classStyleBerserker
    }
    val masteryRatio = if (mastery.isMastered) {
        1f
    } else {
        val thresholds = ClassMasterySystem.LEVEL_XP_THRESHOLDS
        val prevThreshold = if (mastery.level <= 0) 0 else thresholds[(mastery.level - 1).coerceIn(0, thresholds.lastIndex)]
        val nextThreshold = thresholds[mastery.level.coerceIn(0, thresholds.lastIndex)]
        val span = (nextThreshold - prevThreshold).coerceAtLeast(1)
        ((mastery.xp - prevThreshold).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) {
            CarvedIron.copy(alpha = 0.98f)
        } else {
            CharcoalStone.copy(alpha = if (isUnlocked) 0.96f else 0.78f)
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.2.dp,
            color = when {
                isSelected -> accent
                isUnlocked -> BronzeBorder.copy(alpha = 0.85f)
                else -> MutedSteel.copy(alpha = 0.45f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .turkicCornerTicks(
                color = when {
                    isSelected -> accent
                    isUnlocked -> GildedRim.copy(alpha = 0.65f)
                    else -> MutedSteel.copy(alpha = 0.35f)
                },
                cornerLength = 8.dp,
                strokeWidth = 1.4.dp,
            )
            .testTag("class_card_${def.id.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Animated pixel-art portrait preview
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AbyssNight.copy(alpha = 0.88f))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (isSelected) {
                            drawCircle(
                                color = accent.copy(alpha = 0.16f),
                                radius = size.minDimension * 0.48f,
                            )
                        }
                        drawImage(
                            image = previewSprite,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            filterQuality = FilterQuality.None,
                            alpha = if (isUnlocked) 1f else 0.45f,
                        )
                    }
                    if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = strings.classSelectLocked,
                            tint = ParchmentWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = def.displayName(strings.language),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isUnlocked) accent else MutedSteel,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.classSelectEquipped,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = def.displayRole(strings.language),
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentWhite.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = styleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.90f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.classMasteryLevelFormat.format(mastery.level) +
                            if (mastery.isMastered) " (${strings.classMasteryMax})" else " • ${mastery.xp} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueGold.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AbyssNight.copy(alpha = 0.85f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (masteryRatio.isFinite()) masteryRatio.coerceIn(0f, 1f) else 0f)
                                .fillMaxHeight()
                                .background(AntiqueGold),
                        )
                    }
                    if (selectedLegendaryMod != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.masteryTrialActiveModFormat.format(selectedLegendaryMod.displayName(strings.language)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(selectedLegendaryMod.accentHex),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = def.displayDesc(strings.language),
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentWhite.copy(alpha = 0.85f),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Base stat bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatBarMini(
                    label = strings.classStatHp,
                    ratio = (def.stats.maxHpMult / 1.35f).coerceIn(0.25f, 1f),
                    color = Color(0xFFEF4444),
                    modifier = Modifier.weight(1f),
                )
                StatBarMini(
                    label = strings.classStatArmor,
                    ratio = ((def.stats.armorBonus + 1f) / 4.5f).coerceIn(0.2f, 1f),
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.weight(1f),
                )
                val dmgStat = maxOf(def.stats.meleeDamageMult, def.stats.projectileDamageMult, def.stats.areaDamageMult)
                StatBarMini(
                    label = strings.classStatDamage,
                    ratio = (dmgStat / 1.35f).coerceIn(0.25f, 1f),
                    color = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f),
                )
                StatBarMini(
                    label = strings.classStatSpeed,
                    ratio = (def.stats.moveSpeedMult / 1.25f).coerceIn(0.25f, 1f),
                    color = Color(0xFF22D3EE),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Skill + Passive info box
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = AbyssNight.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, skillAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = classSkillIcon(def.skill.id),
                            contentDescription = null,
                            tint = skillAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.classSkillLabel}: ${def.skill.displayName(strings.language)} (${def.skill.cooldownSec.toInt()}s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = skillAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = def.skill.displayDesc(strings.language),
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentWhite.copy(alpha = 0.82f),
                    )
                    Text(
                        text = "${strings.classPassiveLabel}: ${def.displayPassiveName(strings.language)} — ${def.displayPassiveDesc(strings.language)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AntiqueGold.copy(alpha = 0.86f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Per-class best record strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${strings.classBestVictoriesLabel}: ${record.victories}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
                Text(
                    text = "${strings.classBestWaveLabel}: ${record.bestWave}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
                Text(
                    text = "${strings.classBestElitesLabel}: ${record.elitesKilled}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
                Text(
                    text = "${strings.classBestTrialsLabel}: ${record.trialsCompleted}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!isUnlocked) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AbyssNight.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MutedSteel.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MutedSteel,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = def.displayUnlockCondition(strings.language),
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite.copy(alpha = 0.75f),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSelect,
                        enabled = !isSelected,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = AbyssNight,
                            disabledContainerColor = accent.copy(alpha = 0.25f),
                            disabledContentColor = accent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("class_select_button_${def.id.name.lowercase()}"),
                    ) {
                        Text(
                            text = if (isSelected) strings.classSelectEquipped else strings.classSelectEquip,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenMastery,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("class_open_mastery_${def.id.name.lowercase()}"),
                    ) {
                        Text(
                            text = strings.classSelectTabMastery,
                            style = MaterialTheme.typography.labelMedium,
                            color = AntiqueGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBarMini(
    label: String,
    ratio: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSteel,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(AbyssNight.copy(alpha = 0.85f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (ratio.isFinite()) ratio.coerceIn(0.05f, 1f) else 0.05f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun MasteryTabContent(
    atlas: PixelSpriteAtlas,
    activeClassId: HeroClassId,
    unlockedClassIds: Set<HeroClassId>,
    classMasteryMap: Map<HeroClassId, ClassMasteryProgress>,
    selectedLegendaryMod: LegendarySkillModId?,
    completedMasteryTrialIds: Set<String>,
    unlockedRelicIds: Set<RelicId>,
    onPickClass: (HeroClassId) -> Unit,
    onSelectUpgrade: (HeroClassId, Int, String) -> Unit,
    onSelectLegendaryMod: (HeroClassId, LegendarySkillModId?) -> Unit,
) {
    val strings = LocalGameStrings.current
    val def = HeroClassCatalog.get(activeClassId)
    val mastery = classMasteryMap[activeClassId] ?: ClassMasteryProgress()
    val accent = Color(activeClassId.accentHex)
    val currentFloor = if (mastery.level <= 0) 0 else ClassMasterySystem.LEVEL_XP_THRESHOLDS[(mastery.level - 1).coerceAtMost(4)]
    val nextCeil = ClassMasterySystem.nextLevelXp(mastery.level)
    val progressRatio = if (mastery.isMastered) {
        1f
    } else {
        ((mastery.xp - currentFloor).toFloat() / (nextCeil - currentFloor).coerceAtLeast(1).toFloat())
            .coerceIn(0f, 1f)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(HeroClassCatalog.classes, key = { "m_${it.id.name}" }) { item ->
                val unlocked = unlockedClassIds.contains(item.id) || item.id == HeroClassId.WARRIOR
                val selected = item.id == activeClassId
                val itemAccent = Color(item.id.accentHex)
                val sprite = atlas.heroSprites(item.id).idle
                Surface(
                    onClick = { onPickClass(item.id) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) itemAccent.copy(alpha = 0.2f) else ElevatedStone.copy(alpha = 0.7f),
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) itemAccent else BronzeBorder.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mastery_class_chip_${item.id.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Canvas(modifier = Modifier.size(22.dp)) {
                            drawImage(
                                image = sprite,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                filterQuality = FilterQuality.None,
                                alpha = if (unlocked) 1f else 0.45f,
                            )
                        }
                        Text(
                            text = item.displayName(strings.language),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) itemAccent else ParchmentWhite.copy(alpha = 0.8f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Mastery XP bar summary card
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ElevatedStone.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${def.displayName(strings.language)} • ${strings.classMasteryLevelFormat.format(mastery.level)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (mastery.isMastered) {
                            "${mastery.xp} XP (${strings.classMasteryMax})"
                        } else {
                            "${mastery.xp} / $nextCeil XP"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueGold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(AbyssNight),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (progressRatio.isFinite()) progressRatio.coerceIn(0f, 1f) else 0f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "legendary_mod_picker") {
                LegendaryModSelectorCard(
                    classId = activeClassId,
                    selectedMod = selectedLegendaryMod,
                    accent = accent,
                    onSelectMod = { mod -> onSelectLegendaryMod(activeClassId, mod) },
                )
            }
            item(key = "class_relic_status") {
                ClassRelicStatusCard(
                    classId = activeClassId,
                    completedMasteryTrialIds = completedMasteryTrialIds,
                    unlockedRelicIds = unlockedRelicIds,
                    accent = accent,
                )
            }
            items((1..5).toList(), key = { "lvl_$it" }) { lvl ->
                val options = def.upgradesForLevel(lvl)
                val levelUnlocked = mastery.level >= lvl
                val chosenId = mastery.selectedUpgrades[lvl]
                val threshold = ClassMasterySystem.LEVEL_XP_THRESHOLDS[lvl - 1]
                MasteryLevelRow(
                    level = lvl,
                    thresholdXp = threshold,
                    levelUnlocked = levelUnlocked,
                    options = options,
                    chosenOptionId = chosenId,
                    accent = accent,
                    onPickOption = { optId -> onSelectUpgrade(activeClassId, lvl, optId) },
                )
            }
        }
    }
}

@Composable
private fun LegendaryModSelectorCard(
    classId: HeroClassId,
    selectedMod: LegendarySkillModId?,
    accent: Color,
    onSelectMod: (LegendarySkillModId?) -> Unit,
) {
    val strings = LocalGameStrings.current
    val mods = LegendarySkillModId.forClass(classId)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ElevatedStone.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("legendary_mod_card_${classId.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.legendaryModHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = AntiqueGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = { onSelectMod(null) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selectedMod == null) accent.copy(alpha = 0.25f) else AbyssNight.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, if (selectedMod == null) accent else BronzeBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("legendary_mod_none"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.legendaryModNone,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedMod == null) accent else MutedSteel,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            mods.forEach { mod ->
                val isSelected = selectedMod == mod
                val modAccent = Color(mod.accentHex)
                Surface(
                    onClick = { onSelectMod(if (isSelected) null else mod) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) modAccent.copy(alpha = 0.24f) else AbyssNight.copy(alpha = 0.72f),
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) modAccent else BronzeBorder.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("legendary_mod_${mod.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = if (isSelected) modAccent else MutedSteel,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mod.displayName(strings.language),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) modAccent else ParchmentWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = mod.displayDesc(strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassRelicStatusCard(
    classId: HeroClassId,
    completedMasteryTrialIds: Set<String>,
    unlockedRelicIds: Set<RelicId>,
    accent: Color,
) {
    val strings = LocalGameStrings.current
    val relicId = MasteryTrialId.relicForClass(classId)
    val relicDef = RelicCatalog.get(relicId)
    val unlocked = unlockedRelicIds.contains(relicId)
    val clearedCount = MasteryTrialId.forClass(classId).count { completedMasteryTrialIds.contains(it.name) }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (unlocked) AntiqueGold.copy(alpha = 0.16f) else ElevatedStone.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (unlocked) AntiqueGold else BronzeBorder.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_relic_card_${classId.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                contentDescription = null,
                tint = if (unlocked) AntiqueGold else MutedSteel,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${strings.classRelicHeader}: ${relicDef.displayName(strings.language)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (unlocked) AntiqueGold else accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = relicDef.displayEffect(strings.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (unlocked) strings.classRelicUnlocked else strings.classRelicLockedProgressFormat.format(clearedCount),
                style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) AntiqueGold else MutedSteel,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MasteryTrialsTabContent(
    atlas: PixelSpriteAtlas,
    activeClassId: HeroClassId,
    unlockedClassIds: Set<HeroClassId>,
    selectedLegendaryMod: LegendarySkillModId?,
    completedMasteryTrialIds: Set<String>,
    claimedMasteryRewardIds: Set<String>,
    masteryTrialBestTimes: Map<String, Int>,
    unlockedRelicIds: Set<RelicId>,
    onPickClass: (HeroClassId) -> Unit,
    onStartTrial: (MasteryTrialId, TrialDifficulty) -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = Color(activeClassId.accentHex)
    var diffIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedDifficulty = TrialDifficulty.entries[diffIndex.coerceIn(0, TrialDifficulty.entries.lastIndex)]
    val classUnlocked = unlockedClassIds.contains(activeClassId) || activeClassId == HeroClassId.WARRIOR
    val classTrials = MasteryTrialCatalog.forClass(activeClassId)

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(HeroClassCatalog.classes, key = { "mt_${it.id.name}" }) { item ->
                val unlocked = unlockedClassIds.contains(item.id) || item.id == HeroClassId.WARRIOR
                val selected = item.id == activeClassId
                val itemAccent = Color(item.id.accentHex)
                val sprite = atlas.heroSprites(item.id).idle
                Surface(
                    onClick = { onPickClass(item.id) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) itemAccent.copy(alpha = 0.2f) else ElevatedStone.copy(alpha = 0.7f),
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) itemAccent else BronzeBorder.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mastery_trial_class_chip_${item.id.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Canvas(modifier = Modifier.size(22.dp)) {
                            drawImage(
                                image = sprite,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                filterQuality = FilterQuality.None,
                                alpha = if (unlocked) 1f else 0.45f,
                            )
                        }
                        Text(
                            text = item.displayName(strings.language),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) itemAccent else ParchmentWhite.copy(alpha = 0.8f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Difficulty tier selector (STANDARD / VETERAN / MYTHIC)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrialDifficulty.entries.forEachIndexed { idx, diff ->
                val isSelected = idx == diffIndex
                Surface(
                    onClick = { diffIndex = idx },
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) AntiqueGold.copy(alpha = 0.24f) else ElevatedStone.copy(alpha = 0.72f),
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) AntiqueGold else BronzeBorder.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mastery_diff_${diff.name.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = diff.displayLabel(strings.language),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) AntiqueGold else ParchmentWhite.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "mt_relic_banner") {
                ClassRelicStatusCard(
                    classId = activeClassId,
                    completedMasteryTrialIds = completedMasteryTrialIds,
                    unlockedRelicIds = unlockedRelicIds,
                    accent = accent,
                )
            }
            item(key = "mt_active_mod_chip") {
                val modColor = if (selectedLegendaryMod != null) Color(selectedLegendaryMod.accentHex) else MutedSteel
                val modLabel = selectedLegendaryMod?.displayName(strings.language) ?: strings.legendaryModNone
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AbyssNight.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, modColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mastery_trial_active_mod_chip"),
                ) {
                    Text(
                        text = strings.masteryTrialActiveModFormat.format(modLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedLegendaryMod != null) modColor else ParchmentWhite.copy(alpha = 0.75f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            items(classTrials, key = { it.id.name }) { def ->
                MasteryTrialChallengeCard(
                    def = def,
                    difficulty = selectedDifficulty,
                    classUnlocked = classUnlocked,
                    isClearedTier = completedMasteryTrialIds.contains(def.id.rewardKey(selectedDifficulty)),
                    rewardClaimed = claimedMasteryRewardIds.contains(def.id.rewardKey(selectedDifficulty)),
                    bestTimeSeconds = masteryTrialBestTimes[def.id.rewardKey(selectedDifficulty)],
                    onStart = { onStartTrial(def.id, selectedDifficulty) },
                )
            }
        }
    }
}

@Composable
private fun MasteryTrialChallengeCard(
    def: MasteryTrialDefinition,
    difficulty: TrialDifficulty,
    classUnlocked: Boolean,
    isClearedTier: Boolean,
    rewardClaimed: Boolean,
    bestTimeSeconds: Int?,
    onStart: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = Color(def.id.accentHex)
    val rewardGold = def.goldRewardFor(difficulty)
    val target = def.targetFor(difficulty)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ElevatedStone.copy(alpha = if (classUnlocked) 0.94f else 0.65f),
        border = BorderStroke(
            width = if (isClearedTier) 1.5.dp else 1.dp,
            color = if (isClearedTier) Color(0xFF34D399) else accent.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mastery_trial_card_${def.id.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = def.displayName(strings.language),
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isClearedTier) {
                    Text(
                        text = strings.masteryTrialClearedBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF34D399),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = def.displayDesc(strings.language),
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentWhite.copy(alpha = 0.84f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = def.formatProgress(0, target, strings.language) +
                        " • " + strings.masteryTrialTimeLimitFormat.format(def.timeLimitSec.toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (!rewardClaimed) {
                        strings.masteryTrialRewardFormat.format(rewardGold)
                    } else {
                        strings.masteryTrialRewardClaimed
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!rewardClaimed) AntiqueGold else Color(0xFF34D399),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            if (bestTimeSeconds != null && bestTimeSeconds > 0) {
                Text(
                    text = strings.masteryTrialBestTimeSecFormat.format(bestTimeSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF34D399).copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onStart,
                enabled = classUnlocked,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = AbyssNight,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("mastery_trial_start_${def.id.name.lowercase()}"),
            ) {
                Text(
                    text = if (classUnlocked) strings.masteryTrialStartButton else strings.classSelectLocked,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun MasteryLevelRow(
    level: Int,
    thresholdXp: Int,
    levelUnlocked: Boolean,
    options: List<MasteryUpgradeOption>,
    chosenOptionId: String?,
    accent: Color,
    onPickOption: (String) -> Unit,
) {
    val strings = LocalGameStrings.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ElevatedStone.copy(alpha = if (levelUnlocked) 0.9f else 0.55f),
        border = BorderStroke(
            1.dp,
            if (levelUnlocked) BronzeBorder.copy(alpha = 0.7f) else MutedSteel.copy(alpha = 0.35f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LV $level",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (levelUnlocked) accent else MutedSteel,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (levelUnlocked) "$thresholdXp XP ✓" else "${strings.classMasteryLockedLevelFormat.format(level)} ($thresholdXp XP)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (levelUnlocked) AntiqueGold else MutedSteel,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEach { opt ->
                    val isPicked = chosenOptionId == opt.id
                    Surface(
                        onClick = { if (levelUnlocked) onPickOption(opt.id) },
                        enabled = levelUnlocked,
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isPicked -> accent.copy(alpha = 0.28f)
                            levelUnlocked -> AbyssNight.copy(alpha = 0.75f)
                            else -> AbyssNight.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isPicked) 1.5.dp else 1.dp,
                            color = when {
                                isPicked -> accent
                                levelUnlocked -> BronzeBorder.copy(alpha = 0.45f)
                                else -> MutedSteel.copy(alpha = 0.25f)
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .testTag("mastery_upgrade_${opt.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = opt.displayName(strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPicked) accent else ParchmentWhite.copy(alpha = if (levelUnlocked) 0.92f else 0.48f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = opt.displayDesc(strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel.copy(alpha = if (levelUnlocked) 0.95f else 0.55f),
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

fun classSkillIcon(skillId: ClassSkillId): ImageVector = when (skillId) {
    ClassSkillId.SHIELD_STRIKE -> Icons.Filled.Shield
    ClassSkillId.EAGLE_SHOT -> Icons.Outlined.MyLocation
    ClassSkillId.SPIRIT_CIRCLE -> Icons.Outlined.AutoAwesome
    ClassSkillId.BLOOD_RUSH -> Icons.Outlined.FlashOn
}
