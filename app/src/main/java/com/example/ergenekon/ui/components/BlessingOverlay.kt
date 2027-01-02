package com.example.ergenekon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.blessings.BlessingCatalog
import com.example.ergenekon.engine.blessings.BlessingCategory
import com.example.ergenekon.engine.blessings.BlessingId
import com.example.ergenekon.engine.blessings.BlessingOption
import com.example.ergenekon.engine.blessings.BlessingRarity
import com.example.ergenekon.engine.blessings.SynergySystem
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoiseGlow
import kotlinx.coroutines.delay

/**
 * Dark-fantasy Ancient Blessing selection modal pausing combat and presenting
 * up to 3 unique blessings with distinct icons, rarity/category hierarchy,
 * rank progression, real stat effects, and live synergy hints.
 */
@Composable
fun BlessingSelectOverlay(
    level: Int,
    choices: List<BlessingOption>,
    onSelectBlessing: (BlessingOption) -> Unit,
) {
    val strings = LocalGameStrings.current
    val lang = strings.language
    val isTr = lang == AppLanguage.TR

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to AbyssNight.copy(alpha = 0.90f),
                    0.5f to Color(0xE80D1624),
                    1.0f to AbyssNight.copy(alpha = 0.94f),
                )
            )
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("blessing_select_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = TurquoiseContainer,
                border = BorderStroke(1.dp, AntiqueGold),
            ) {
                Text(
                    text = if (isTr) "SV $level • KADİM LÜTUF" else "LV $level • ANCIENT BLESSING",
                    style = MaterialTheme.typography.labelMedium,
                    color = AntiqueGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Text(
                text = if (isTr) "ATALARIN LÜTFU" else "ANCESTRAL BLESSING",
                style = MaterialTheme.typography.displayMedium,
                color = AntiqueGold,
                textAlign = TextAlign.Center,
            )
            TamgaDivider(lineColor = AgedBronze, gemColor = AntiqueGold, lineWidth = 46.dp)
            Text(
                text = if (isTr) {
                    "Bu koşu boyunca geçerli olacak bir lütuf seç."
                } else {
                    "Choose one blessing to carry through this run."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(2.dp))

            choices.forEachIndexed { index, option ->
                BlessingOptionCard(
                    option = option,
                    index = index,
                    language = lang,
                    onClick = { onSelectBlessing(option) },
                    modifier = Modifier.testTag("blessing_card_$index"),
                )
            }
        }
    }
}

@Composable
private fun BlessingOptionCard(
    option: BlessingOption,
    index: Int,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val def = BlessingCatalog.get(option.id)
    val isTr = language == AppLanguage.TR
    val rarityColor = Color(option.rarity.accentHex)
    val categoryColor = Color(option.category.accentHex)
    val accent = Color(option.accentHex)
    val synergy = option.synergyHintId?.let { SynergySystem.snapshot(it) }

    val anim = remember(option.id, option.nextRank) { Animatable(0f) }
    LaunchedEffect(option.id, option.nextRank) {
        delay(index * 45L)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }

    val isHighRarity = option.rarity == BlessingRarity.EPIC || option.rarity == BlessingRarity.LEGENDARY

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isHighRarity) CarvedIron.copy(alpha = 0.98f) else CharcoalStone.copy(alpha = 0.96f),
        border = BorderStroke(if (isHighRarity) 2.dp else 1.5.dp, rarityColor),
        modifier = modifier
            .fillMaxWidth()
            .turkicCornerTicks(
                color = rarityColor.copy(alpha = if (isHighRarity) 0.95f else 0.78f),
                cornerLength = 7.dp,
                strokeWidth = 1.3.dp,
            )
            .graphicsLayer {
                alpha = anim.value
                translationY = (1f - anim.value) * 18f
            }
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top bar: Category & Rarity hierarchy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rarityColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = blessingCategoryLabel(option.category, isTr),
                    style = MaterialTheme.typography.labelSmall,
                    color = categoryColor,
                )
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = AbyssNight.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, rarityColor.copy(alpha = 0.8f)),
                ) {
                    Text(
                        text = blessingRarityLabel(option.rarity, isTr),
                        style = MaterialTheme.typography.labelSmall,
                        color = rarityColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Distinct icon frame
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MidnightStone,
                    border = BorderStroke(1.5.dp, accent),
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = blessingIcon(option.id),
                            contentDescription = def.displayName(language),
                            tint = accent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = def.displayName(language),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (option.rarity == BlessingRarity.LEGENDARY) AntiqueGold else ParchmentWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = MidnightStone.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = if (option.isUpgrade) {
                                    "${option.currentRank} → ${option.nextRank}/${option.maxRank}"
                                } else {
                                    "${option.nextRank}/${option.maxRank}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (option.isUpgrade) Color(0xFF34D399) else TurquoiseGlow,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }

                    Text(
                        text = def.displayDesc(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = AbyssNight.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.75f)),
                        ) {
                            Text(
                                text = def.displayEffect(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (synergy != null) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(synergy.accentHex).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(synergy.accentHex).copy(alpha = 0.85f)),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Text(
                                text = if (isTr) {
                                    "✦ SİNERJİ: ${synergy.displayName(language)} (${synergy.displayBonus(language)})"
                                } else {
                                    "✦ SYNERGY: ${synergy.displayName(language)} (${synergy.displayBonus(language)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(synergy.accentHex),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

fun blessingIcon(id: BlessingId): ImageVector = when (id) {
    BlessingId.TENGRIS_WRATH -> Icons.Outlined.Whatshot
    BlessingId.EAGLES_EYE -> Icons.Filled.Visibility
    BlessingId.BLOOD_EDGE -> Icons.Filled.FlashOn
    BlessingId.STORM_SOUL -> Icons.Filled.Bolt
    BlessingId.IRON_WILL -> Icons.Filled.Shield
    BlessingId.WOLFS_INSTINCT -> Icons.Filled.Pets
    BlessingId.ETERNAL_BREATH -> Icons.Filled.Favorite
    BlessingId.SPIRIT_SHIELD -> Icons.Filled.Security
    BlessingId.SWIFT_WIND -> Icons.Filled.Speed
    BlessingId.GOLDEN_FORTUNE -> Icons.Outlined.MonetizationOn
    BlessingId.ANCIENT_KNOWLEDGE -> Icons.AutoMirrored.Outlined.MenuBook
    BlessingId.RELIC_RESONANCE -> Icons.Filled.AutoAwesome
}

private fun blessingCategoryLabel(category: BlessingCategory, isTr: Boolean): String = when (category) {
    BlessingCategory.ATTACK -> if (isTr) "SALDIRI" else "ATTACK"
    BlessingCategory.DEFENSE -> if (isTr) "SAVUNMA" else "DEFENSE"
    BlessingCategory.UTILITY -> if (isTr) "DESTEK" else "UTILITY"
}

private fun blessingRarityLabel(rarity: BlessingRarity, isTr: Boolean): String = when (rarity) {
    BlessingRarity.COMMON -> if (isTr) "SIRADAN" else "COMMON"
    BlessingRarity.RARE -> if (isTr) "NADİR" else "RARE"
    BlessingRarity.EPIC -> if (isTr) "DESTANSI" else "EPIC"
    BlessingRarity.LEGENDARY -> if (isTr) "EFSANEVİ" else "LEGENDARY"
}
