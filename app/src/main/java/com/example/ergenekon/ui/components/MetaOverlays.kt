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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.GameStrings
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GearBonuses
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.GearItemDef
import com.example.ergenekon.model.GearSlot
import com.example.ergenekon.renderer.PixelSpriteAtlas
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

/**
 * Compact hero + equipped gear showcase rendered directly on the Main Menu,
 * with quick actions to open the Equipment Wardrobe and the Bestiary ("Anı Defteri").
 */
@Composable
fun MainMenuHeroGearCard(
    atlas: PixelSpriteAtlas,
    equippedGear: EquippedGear,
    ownedItemIds: Set<String>,
    ownedCount: Int,
    totalCount: Int,
    totalSlain: Int,
    onOpenGear: () -> Unit,
    onOpenBestiary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val hasUpgrade = equippedGear.hasAnyUpgrade(ownedItemIds)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MidnightStone.copy(alpha = 0.86f),
        border = BorderStroke(1.5.dp, BronzeBorder),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .testTag("menu_hero_gear_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Crisp pixel-art Alp preview pedestal
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AbyssNight.copy(alpha = 0.85f),
                    border = BorderStroke(1.5.dp, TurquoiseGlow.copy(alpha = 0.8f)),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PixelSpriteBox(
                            bitmap = atlas.alpIdle,
                            modifier = Modifier.size(58.dp),
                        )
                    }
                }

                // 3 equipped gear slot pills side by side
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.heroGearTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = AntiqueGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = strings.formatOwnedCount(ownedCount, totalCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GearSlot.entries.forEach { slot ->
                            val item = GearCatalog.findById(equippedGear.idFor(slot))
                            MiniGearSlotChip(
                                slot = slot,
                                item = item,
                                hasUpgrade = equippedGear.hasUpgradeForSlot(slot, ownedItemIds),
                                onClick = onOpenGear,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Two quick navigation buttons (min 48.dp height for accessibility)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenGear,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, TurquoiseGlow),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_gear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = TurquoiseGlow,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (hasUpgrade) "${strings.gearButton} ▲" else strings.gearButton,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hasUpgrade) Color(0xFF4ADE80) else TurquoiseGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onOpenBestiary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AntiqueGold),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_bestiary_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = AntiqueGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (totalSlain > 0) "${strings.bestiaryButton} ($totalSlain)" else strings.bestiaryButton,
                        style = MaterialTheme.typography.labelLarge,
                        color = AntiqueGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniGearSlotChip(
    slot: GearSlot,
    item: GearItemDef?,
    hasUpgrade: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val accent = when {
        hasUpgrade -> Color(0xFF4ADE80)
        item != null -> Color(item.rarity.accentHex)
        else -> BronzeBorder.copy(alpha = 0.55f)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = SlateBlue.copy(alpha = if (item != null) 0.9f else 0.45f),
        border = BorderStroke(if (item != null || hasUpgrade) 1.5.dp else 1.dp, accent),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag("menu_slot_${slot.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = (item?.shortCode ?: "—") + if (hasUpgrade) " ▲" else "",
                style = MaterialTheme.typography.labelMedium,
                color = if (item != null || hasUpgrade) accent else MutedSteel,
                maxLines = 1,
            )
            Text(
                text = strings.slotLabel(slot),
                style = MaterialTheme.typography.labelSmall,
                color = if (item != null) ParchmentWhite else MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Full equipment modal showing Alp, 3 interactive gear slots (tap to unequip),
 * total active stat bonuses, and the player's owned item inventory.
 */
@Composable
fun HeroGearOverlay(
    atlas: PixelSpriteAtlas,
    ownedItemIds: Set<String>,
    equippedGear: EquippedGear,
    onEquip: (GearItemDef) -> Unit,
    onUnequip: (GearSlot) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val ownedItems = GearCatalog.items.filter { ownedItemIds.contains(it.id) }
    val bonuses = equippedGear.computeBonuses()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MidnightStone.copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, TurquoiseGlow.copy(alpha = 0.85f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .testTag("gear_overlay"),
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
                            text = strings.heroGearTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = AntiqueGold,
                        )
                        Text(
                            text = strings.formatOwnedCount(ownedItems.size, GearCatalog.items.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("gear_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cdClose,
                            tint = ParchmentWhite,
                        )
                    }
                }

                // Alp preview + 3 equipped slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AbyssNight.copy(alpha = 0.9f),
                        border = BorderStroke(2.dp, AntiqueGold),
                        modifier = Modifier.size(92.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PixelSpriteBox(
                                bitmap = atlas.alpIdle,
                                modifier = Modifier.size(76.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GearSlot.entries.forEach { slot ->
                            val equippedItem = GearCatalog.findById(equippedGear.idFor(slot))
                            EquippedSlotRow(
                                slot = slot,
                                item = equippedItem,
                                hasUpgrade = equippedGear.hasUpgradeForSlot(slot, ownedItemIds),
                                onUnequip = { onUnequip(slot) },
                            )
                        }
                    }
                }

                // Total stat bonuses strip
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SlateBlue.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, BronzeBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = strings.totalBonusesLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                        )
                        Text(
                            text = formatBonusesSummary(bonuses, strings),
                            style = MaterialTheme.typography.labelMedium,
                            color = TurquoiseGlow,
                        )
                    }
                }

                Text(
                    text = "${strings.inventoryHeader} • ${strings.tapSlotHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AntiqueGold,
                )

                // Owned inventory list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ownedItems, key = { it.id }) { item ->
                        val isEquipped = equippedGear.isEquipped(item.id)
                        val currentInSlot = GearCatalog.findById(equippedGear.idFor(item.slot))
                        val isUpgrade = !isEquipped && item.isUpgradeOver(currentInSlot)
                        val powerDelta = if (isUpgrade) item.powerScore() - (currentInSlot?.powerScore() ?: 0) else 0
                        InventoryItemCard(
                            item = item,
                            isEquipped = isEquipped,
                            isUpgrade = isUpgrade,
                            powerDelta = powerDelta,
                            onAction = {
                                if (isEquipped) onUnequip(item.slot) else onEquip(item)
                            },
                        )
                    }
                }

                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = AbyssNight,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gear_done_button"),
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
private fun EquippedSlotRow(
    slot: GearSlot,
    item: GearItemDef?,
    hasUpgrade: Boolean,
    onUnequip: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = when {
        hasUpgrade -> Color(0xFF4ADE80)
        item != null -> Color(item.rarity.accentHex)
        else -> BronzeBorder.copy(alpha = 0.5f)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = ElevatedStone.copy(alpha = 0.9f),
        border = BorderStroke(if (hasUpgrade) 1.5.dp else 1.dp, accent),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = item != null, onClick = onUnequip)
            .testTag("equipped_slot_${slot.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = slotIcon(slot),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasUpgrade) "${strings.slotLabel(slot)}  ▲ ${strings.gearUpgradeTag}" else strings.slotLabel(slot),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasUpgrade) Color(0xFF4ADE80) else MutedSteel,
                )
                Text(
                    text = item?.displayName(strings.language) ?: strings.emptySlot,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item != null) ParchmentWhite else MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item != null) {
                Text(
                    text = strings.unequipAction,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun InventoryItemCard(
    item: GearItemDef,
    isEquipped: Boolean,
    isUpgrade: Boolean,
    powerDelta: Int,
    onAction: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val accent = Color(item.rarity.accentHex)
    val upgradeGreen = Color(0xFF4ADE80)
    val borderColor = when {
        isEquipped -> AntiqueGold
        isUpgrade -> upgradeGreen
        else -> accent
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isEquipped) TurquoiseContainer.copy(alpha = 0.7f) else SlateBlue.copy(alpha = 0.88f),
        border = BorderStroke(if (isEquipped || isUpgrade) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAction)
            .testTag("gear_item_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = AbyssNight.copy(alpha = 0.85f),
                border = BorderStroke(1.5.dp, accent),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = item.shortCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.displayName(strings.language),
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f)),
                    ) {
                        Text(
                            text = strings.rarityLabel(item.rarity),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                if (isUpgrade) {
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = upgradeGreen.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, upgradeGreen),
                        modifier = Modifier.testTag("gear_upgrade_badge_${item.id}"),
                    ) {
                        Text(
                            text = "▲ ${strings.gearUpgradeTag} (${strings.gearUpgradeDeltaFormat.format(powerDelta)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = upgradeGreen,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    text = item.statSummary(strings.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUpgrade) upgradeGreen else TurquoiseGlow,
                )
                Text(
                    text = item.displayDesc(strings.language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = when {
                    isEquipped -> AntiqueGold.copy(alpha = 0.2f)
                    isUpgrade -> upgradeGreen.copy(alpha = 0.18f)
                    else -> AbyssNight
                },
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isEquipped) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = AntiqueGold,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = when {
                            isEquipped -> strings.equippedLabel
                            isUpgrade -> "▲ ${strings.equipAction}"
                            else -> strings.equipAction
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isEquipped -> AntiqueGold
                            isUpgrade -> upgradeGreen
                            else -> TurquoiseGlow
                        },
                    )
                }
            }
        }
    }
}

/**
 * Bestiary / "Anı Defteri" overlay showing slain counts, pixel sprites
 * (silhouetted if undiscovered), milestone rank, and mythology lore.
 */
@Composable
fun BestiaryOverlay(
    atlas: PixelSpriteAtlas,
    stats: BestiaryStats,
    onClose: () -> Unit,
) {
    val strings = LocalGameStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MidnightStone.copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.85f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .testTag("bestiary_overlay"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.bestiaryTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = AntiqueGold,
                        )
                        Text(
                            text = "${strings.bestiarySubtitle} • ${strings.formatBestiaryTotal(stats.totalKills)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("bestiary_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cdClose,
                            tint = ParchmentWhite,
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "karabura") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.KARABURA),
                            lore = strings.enemyLore(EnemyType.KARABURA),
                            sprite = atlas.karaburaA,
                            count = stats.karaburaKills,
                            accent = Color(0xFF38BDF8),
                            isElite = false,
                        )
                    }
                    item(key = "alkarisi") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.ALKARISI),
                            lore = strings.enemyLore(EnemyType.ALKARISI),
                            sprite = atlas.alkarisiA,
                            count = stats.alkarisiKills,
                            accent = TurquoiseGlow,
                            isElite = false,
                        )
                    }
                    item(key = "gulyabani") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.GULYABANI),
                            lore = strings.enemyLore(EnemyType.GULYABANI),
                            sprite = atlas.gulyabaniA,
                            count = stats.gulyabaniKills,
                            accent = Color(0xFFF97316),
                            isElite = false,
                        )
                    }
                    item(key = "root_stalker") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.ROOT_STALKER),
                            lore = strings.enemyLore(EnemyType.ROOT_STALKER),
                            sprite = atlas.rootStalkerA,
                            count = stats.rootStalkerKills,
                            accent = Color(0xFF10B981),
                            isElite = false,
                        )
                    }
                    item(key = "frost_hound") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.FROST_HOUND),
                            lore = strings.enemyLore(EnemyType.FROST_HOUND),
                            sprite = atlas.frostHoundA,
                            count = stats.frostHoundKills,
                            accent = Color(0xFF7DD3FC),
                            isElite = false,
                        )
                    }
                    item(key = "steppe_raider") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.STEPPE_RAIDER),
                            lore = strings.enemyLore(EnemyType.STEPPE_RAIDER),
                            sprite = atlas.steppeRaiderA,
                            count = stats.steppeRaiderKills,
                            accent = Color(0xFFF59E0B),
                            isElite = false,
                        )
                    }
                    item(key = "shadow_wraith") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.SHADOW_WRAITH),
                            lore = strings.enemyLore(EnemyType.SHADOW_WRAITH),
                            sprite = atlas.shadowWraithA,
                            count = stats.shadowWraithKills,
                            accent = Color(0xFFC084FC),
                            isElite = false,
                        )
                    }
                    item(key = "ash_stalker") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.ASH_STALKER),
                            lore = strings.enemyLore(EnemyType.ASH_STALKER),
                            sprite = atlas.ashStalkerA,
                            count = stats.ashStalkerKills,
                            accent = Color(0xFFF97316),
                            isElite = false,
                        )
                    }
                    item(key = "magma_brute") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.MAGMA_BRUTE),
                            lore = strings.enemyLore(EnemyType.MAGMA_BRUTE),
                            sprite = atlas.magmaBruteA,
                            count = stats.magmaBruteKills,
                            accent = Color(0xFFEA580C),
                            isElite = false,
                        )
                    }
                    item(key = "ember_wraith") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.EMBER_WRAITH),
                            lore = strings.enemyLore(EnemyType.EMBER_WRAITH),
                            sprite = atlas.emberWraithA,
                            count = stats.emberWraithKills,
                            accent = Color(0xFFFB923C),
                            isElite = false,
                        )
                    }
                    item(key = "mire_lurker") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.MIRE_LURKER),
                            lore = strings.enemyLore(EnemyType.MIRE_LURKER),
                            sprite = atlas.mireLurkerA,
                            count = stats.mireLurkerKills,
                            accent = Color(0xFF84CC16),
                            isElite = false,
                        )
                    }
                    item(key = "bog_stalker") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.BOG_STALKER),
                            lore = strings.enemyLore(EnemyType.BOG_STALKER),
                            sprite = atlas.bogStalkerA,
                            count = stats.bogStalkerKills,
                            accent = Color(0xFF65A30D),
                            isElite = false,
                        )
                    }
                    item(key = "plague_wraith") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.PLAGUE_WRAITH),
                            lore = strings.enemyLore(EnemyType.PLAGUE_WRAITH),
                            sprite = atlas.plagueWraithA,
                            count = stats.plagueWraithKills,
                            accent = Color(0xFFA3E635),
                            isElite = false,
                        )
                    }
                    item(key = "storm_sentinel") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.STORM_SENTINEL),
                            lore = strings.enemyLore(EnemyType.STORM_SENTINEL),
                            sprite = atlas.stormSentinelA,
                            count = stats.stormSentinelKills,
                            accent = Color(0xFF38BDF8),
                            isElite = false,
                        )
                    }
                    item(key = "sky_raider") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.SKY_RAIDER),
                            lore = strings.enemyLore(EnemyType.SKY_RAIDER),
                            sprite = atlas.skyRaiderA,
                            count = stats.skyRaiderKills,
                            accent = Color(0xFF7DD3FC),
                            isElite = false,
                        )
                    }
                    item(key = "thunder_spirit") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.THUNDER_SPIRIT),
                            lore = strings.enemyLore(EnemyType.THUNDER_SPIRIT),
                            sprite = atlas.thunderSpiritA,
                            count = stats.thunderSpiritKills,
                            accent = Color(0xFFFDE047),
                            isElite = false,
                        )
                    }
                    item(key = "abyss_guard") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.ABYSS_GUARD),
                            lore = strings.enemyLore(EnemyType.ABYSS_GUARD),
                            sprite = atlas.abyssGuardA,
                            count = stats.abyssGuardKills,
                            accent = Color(0xFFE11D48),
                            isElite = false,
                        )
                    }
                    item(key = "soul_devourer") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.SOUL_DEVOURER),
                            lore = strings.enemyLore(EnemyType.SOUL_DEVOURER),
                            sprite = atlas.soulDevourerA,
                            count = stats.soulDevourerKills,
                            accent = Color(0xFFFB7185),
                            isElite = false,
                        )
                    }
                    item(key = "erliks_chosen") {
                        BestiaryEntryCard(
                            title = strings.enemyTitle(EnemyType.ERLIKS_CHOSEN),
                            lore = strings.enemyLore(EnemyType.ERLIKS_CHOSEN),
                            sprite = atlas.erliksChosenA,
                            count = stats.erliksChosenKills,
                            accent = Color(0xFFBE123C),
                            isElite = false,
                        )
                    }
                    item(key = "elite") {
                        BestiaryEntryCard(
                            title = strings.bestiaryEliteTitle,
                            lore = strings.bestiaryEliteLore,
                            sprite = atlas.gulyabaniA,
                            count = stats.eliteKills,
                            accent = AntiqueGold,
                            isElite = true,
                        )
                    }
                }

                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = AbyssNight,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("bestiary_done_button"),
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
private fun BestiaryEntryCard(
    title: String,
    lore: String,
    sprite: ImageBitmap,
    count: Int,
    accent: Color,
    isElite: Boolean,
) {
    val strings = LocalGameStrings.current
    val discovered = count > 0
    val milestone = when {
        count >= 50 -> "★★★"
        count >= 10 -> "★★"
        count >= 1 -> "★"
        else -> "☆☆☆"
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateBlue.copy(alpha = if (discovered) 0.9f else 0.55f),
        border = BorderStroke(
            width = if (isElite && discovered) 2.dp else 1.dp,
            color = if (discovered) accent else BronzeBorder.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bestiary_card_${title.lowercase().replace(' ', '_')}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AbyssNight.copy(alpha = 0.85f),
                border = BorderStroke(1.5.dp, if (discovered) accent else MutedSteel.copy(alpha = 0.4f)),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PixelSpriteBox(
                        bitmap = sprite,
                        silhouette = !discovered,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (discovered) title else "???",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (discovered) ParchmentWhite else MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = milestone,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (discovered) AntiqueGold else MutedSteel.copy(alpha = 0.6f),
                    )
                }
                Text(
                    text = if (discovered) lore else strings.bestiaryUndiscovered,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel,
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AbyssNight.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, if (discovered) accent.copy(alpha = 0.7f) else BronzeBorder.copy(alpha = 0.3f)),
                ) {
                    Text(
                        text = strings.formatSlainCount(count),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (discovered) accent else MutedSteel,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * Draws a crisp nearest-neighbor pixel-art ImageBitmap centered inside its bounds.
 */
@Composable
fun PixelSpriteBox(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
    silhouette: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height).roundToInt()
        val ox = ((size.width - side) * 0.5f).roundToInt()
        val oy = ((size.height - side) * 0.5f).roundToInt()
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(ox, oy),
            dstSize = IntSize(side, side),
            filterQuality = FilterQuality.None,
            colorFilter = if (silhouette) ColorFilter.tint(Color(0xFF0A1422)) else null,
        )
    }
}

private fun slotIcon(slot: GearSlot): ImageVector = when (slot) {
    GearSlot.WEAPON -> Icons.Filled.AutoAwesome
    GearSlot.ARMOR -> Icons.Outlined.Shield
    GearSlot.TALISMAN -> Icons.Outlined.AutoAwesome
}

private fun formatBonusesSummary(bonuses: GearBonuses, strings: GameStrings): String {
    if (bonuses.isEmpty) return strings.noBonusesLabel
    val isTr = strings.language.code == "tr"
    val parts = ArrayList<String>(5)
    if (bonuses.bonusDamage > 0f) parts.add("+${bonuses.bonusDamage.toInt()} ${if (isTr) "HASAR" else "DMG"}")
    if (bonuses.bonusMaxHp > 0f) parts.add("+${bonuses.bonusMaxHp.toInt()} ${if (isTr) "CAN" else "HP"}")
    if (bonuses.bonusMoveSpeed > 0f) parts.add("+${bonuses.bonusMoveSpeed.toInt()} ${if (isTr) "HIZ" else "SPD"}")
    if (bonuses.bonusAttackSpeedPct > 0f) {
        val pct = (bonuses.bonusAttackSpeedPct * 100f).toInt()
        parts.add("+$pct% ${if (isTr) "SAL.HIZI" else "ASPD"}")
    }
    if (bonuses.bonusPickupRadius > 0f) parts.add("+${bonuses.bonusPickupRadius.toInt()} ${if (isTr) "ÇEKİM" else "PULL"}")
    return parts.joinToString("  •  ")
}

/**
 * Compact stage-end equipment drop card displayed on the Game Over summary overlay.
 */
@Composable
fun StageDropsCard(
    items: List<GearItemDef>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val strings = LocalGameStrings.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateBlue.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stage_drops_card"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = strings.stageDropsTitle,
                style = MaterialTheme.typography.labelSmall,
                color = AntiqueGold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            items.forEach { item ->
                val accent = Color(item.rarity.accentHex)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AbyssNight.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = item.shortCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayName(strings.language),
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.statSummary(strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = TurquoiseGlow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = strings.rarityLabel(item.rarity),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }
            }
        }
    }
}
