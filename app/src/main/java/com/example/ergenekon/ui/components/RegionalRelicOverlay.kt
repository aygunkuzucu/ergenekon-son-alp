package com.example.ergenekon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ergenekon.engine.emanet.RegionalRelicBadgeSnapshot
import com.example.ergenekon.engine.emanet.RegionalRelicCatalog
import com.example.ergenekon.engine.emanet.RegionalRelicIconKind
import com.example.ergenekon.engine.emanet.RegionalRelicId
import com.example.ergenekon.engine.emanet.RegionalRelicOption
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoiseGlow
import kotlinx.coroutines.delay

/**
 * Post-boss Regional Relic (Bölgesel Emanetler) reward draft overlay.
 * - Freezes simulation safely while open.
 * - Consumes all background pointer touches so inputs cannot leak to gameplay.
 * - Enforces single-choice lockout against double-tap duplicate grants.
 */
@Composable
fun RegionalRelicSelectOverlay(
    stageNumber: Int,
    choices: List<RegionalRelicOption>,
    onSelectRelic: (RegionalRelicOption) -> Unit,
) {
    val strings = LocalGameStrings.current
    val isTr = strings.language == AppLanguage.TR
    var decisionMade by remember(choices) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to AbyssNight.copy(alpha = 0.92f),
                    0.5f to Color(0xEC10141E),
                    1.0f to ObsidianVoid.copy(alpha = 0.96f),
                )
            )
            .pointerInput(Unit) {
                detectTapGestures { /* Consume overlay taps so input cannot leak to arena */ }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("regional_relic_select_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = TurquoiseContainer,
                border = BorderStroke(1.dp, AntiqueGold),
            ) {
                Text(
                    text = if (isTr) {
                        "BÖLGE $stageNumber • BAŞBUĞ GANİMETİ"
                    } else {
                        "REGION $stageNumber • BOSS SPOILS"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = AntiqueGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Text(
                text = if (isTr) "BÖLGESEL EMANETLER" else "REGIONAL RELICS",
                style = MaterialTheme.typography.displayMedium,
                color = AntiqueGold,
                textAlign = TextAlign.Center,
            )
            TamgaDivider(lineColor = AgedBronze, gemColor = GildedRim, lineWidth = 48.dp)
            Text(
                text = if (isTr) {
                    "Sefer boyunca taşıyacağın tek bir kadim emanet seç."
                } else {
                    "Claim one ancient relic to carry through this campaign run."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(2.dp))

            choices.forEachIndexed { index, option ->
                RegionalRelicCard(
                    option = option,
                    index = index,
                    isTr = isTr,
                    enabled = !decisionMade,
                    onClick = {
                        if (!decisionMade) {
                            decisionMade = true
                            onSelectRelic(option)
                        }
                    },
                    modifier = Modifier.testTag("regional_relic_card_$index"),
                )
            }
        }
    }
}

@Composable
private fun RegionalRelicCard(
    option: RegionalRelicOption,
    index: Int,
    isTr: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val relic = option.relicId
    val accentColor = when {
        option.isFallback -> AntiqueGold
        relic != null -> relic.rarity.accentColor
        else -> AntiqueGold
    }
    val iconKind = relic?.iconKind ?: RegionalRelicIconKind.FALLBACK_TRIBUTE
    val title = when {
        option.isFallback -> if (isTr) option.fallbackTitleTr else option.fallbackTitleEn
        relic != null -> relic.localizedTitle(isTr)
        else -> ""
    }
    val lore = when {
        option.isFallback -> if (isTr) "Kadim emanetlerin tamamı en üst rütbeye ulaştı." else "All regional relics have reached their highest rank."
        relic != null -> relic.localizedLore(isTr)
        else -> ""
    }
    val effectText = when {
        option.isFallback -> if (isTr) option.fallbackDescTr else option.fallbackDescEn
        relic != null -> RegionalRelicCatalog.effectDescription(relic, option.nextRank, isTr)
        else -> ""
    }
    val rankLabel = when {
        option.isFallback -> if (isTr) "HARAÇ" else "TRIBUTE"
        option.isNew -> if (isTr) "YENİ • I" else "NEW • I"
        else -> "${romanRank(option.currentRank)} → ${romanRank(option.nextRank)}"
    }

    val anim = remember(option.id) { Animatable(0f) }
    LaunchedEffect(option.id) {
        delay(index * 45L)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = CharcoalStone.copy(alpha = 0.96f),
        border = BorderStroke(if (option.isRegionSignature) 1.8.dp else 1.2.dp, accentColor.copy(alpha = 0.92f)),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = anim.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 20f
            }
            .turkicCornerTicks(
                color = accentColor.copy(alpha = 0.85f),
                cornerLength = 6.dp,
                strokeWidth = 1.2.dp,
                rivetSize = 1.8.dp,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ObsidianVoid.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.85f)),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        RegionalRelicIcon(
                            iconKind = iconKind,
                            accent = accentColor,
                            size = 30.dp,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (option.isFallback) {
                                if (isTr) "EFSANEVİ" else "TRIBUTE"
                            } else {
                                if (isTr) relic?.rarity?.labelTr.orEmpty() else relic?.rarity?.labelEn.orEmpty()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                        if (option.isRegionSignature && relic != null) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = AntiqueGold.copy(alpha = 0.18f),
                                border = BorderStroke(0.8.dp, AntiqueGold.copy(alpha = 0.8f)),
                            ) {
                                Text(
                                    text = if (isTr) "BU BÖLGE" else "SIGNATURE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AntiqueGold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (relic != null) {
                        Text(
                            text = relic.localizedBossName(isTr),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.85f)),
                ) {
                    Text(
                        text = rankLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = effectText,
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentWhite.copy(alpha = 0.94f),
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = lore,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel.copy(alpha = 0.90f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Compact in-run HUD strip displaying collected Regional Relics.
 * Tapping any chip opens [RegionalRelicInspectDialog] with lore and exact stats.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegionalRelicInventoryStrip(
    relics: List<RegionalRelicBadgeSnapshot>,
    onInspect: (RegionalRelicBadgeSnapshot) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (relics.isEmpty()) return
    val isTr = LocalGameStrings.current.language == AppLanguage.TR
    FlowRow(
        modifier = modifier.testTag("hud_regional_relic_strip"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        relics.forEach { badge ->
            val accent = badge.relicId.rarity.accentColor
            val desc = "${badge.relicId.localizedTitle(isTr)} ${romanRank(badge.rank)}"
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = { onInspect(badge) })
                    .semantics { contentDescription = desc }
                    .testTag("hud_relic_${badge.relicId.name.lowercase()}"),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = CharcoalStone.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.90f)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        RegionalRelicIcon(
                            iconKind = badge.relicId.iconKind,
                            accent = accent,
                            size = 13.dp,
                        )
                        Text(
                            text = romanRank(badge.rank),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ParchmentWhite,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lightweight inspection modal showing full localized details for a collected Regional Relic.
 */
@Composable
fun RegionalRelicInspectDialog(
    badge: RegionalRelicBadgeSnapshot,
    onDismiss: () -> Unit,
) {
    val isTr = LocalGameStrings.current.language == AppLanguage.TR
    val relic = badge.relicId
    val accent = relic.rarity.accentColor

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.72f))
            .pointerInput(Unit) {
                detectTapGestures { onDismiss() }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("regional_relic_inspect_dialog"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CharcoalStone.copy(alpha = 0.98f),
            border = BorderStroke(1.6.dp, accent),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .pointerInput(Unit) {
                    detectTapGestures { /* Keep modal open when tapping inside */ }
                }
                .turkicCornerTicks(color = accent, cornerLength = 7.dp, strokeWidth = 1.4.dp, rivetSize = 2.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianVoid,
                    border = BorderStroke(1.4.dp, accent),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        RegionalRelicIcon(
                            iconKind = relic.iconKind,
                            accent = accent,
                            size = 34.dp,
                        )
                    }
                }

                Text(
                    text = "${if (isTr) relic.rarity.labelTr else relic.rarity.labelEn} • ${romanRank(badge.rank)} / III",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = relic.localizedTitle(isTr),
                    style = MaterialTheme.typography.titleLarge,
                    color = ParchmentWhite,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = relic.localizedBossName(isTr),
                    style = MaterialTheme.typography.labelMedium,
                    color = AntiqueGold,
                )
                TamgaDivider(lineColor = AgedBronze, gemColor = accent, lineWidth = 36.dp)
                Text(
                    text = RegionalRelicCatalog.effectDescription(relic, badge.rank, isTr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentWhite,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = relic.localizedLore(isTr),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.2.dp, AntiqueGold),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CarvedIron,
                        contentColor = AntiqueGold,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("regional_relic_inspect_close"),
                ) {
                    Text(
                        text = if (isTr) "KAPAT" else "CLOSE",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/**
 * Distinct Canvas-drawn pixel/geometric emblems matching the Ancient Turkic aesthetic.
 */
@Composable
fun RegionalRelicIcon(
    iconKind: RegionalRelicIconKind,
    accent: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val highlight = ParchmentWhite.copy(alpha = 0.85f)

        when (iconKind) {
            RegionalRelicIconKind.TALON -> {
                // Three curved wolf claws
                val offsets = floatArrayOf(-0.24f, 0f, 0.24f)
                for (i in offsets.indices) {
                    val ox = cx + w * offsets[i]
                    val path = Path().apply {
                        moveTo(ox - w * 0.06f, h * 0.20f)
                        quadraticTo(ox + w * 0.14f, cy, ox - w * 0.08f, h * 0.82f)
                    }
                    drawPath(path, color = accent, style = stroke)
                }
                drawCircle(color = highlight, radius = w * 0.07f, center = Offset(cx, h * 0.20f))
            }
            RegionalRelicIconKind.FEATHER_SEAL -> {
                // Ice feather + diamond rim
                val p = Path().apply {
                    moveTo(cx, h * 0.14f)
                    lineTo(w * 0.72f, cy)
                    lineTo(cx, h * 0.86f)
                    lineTo(w * 0.28f, cy)
                    close()
                }
                drawPath(p, color = accent.copy(alpha = 0.24f))
                drawPath(p, color = accent, style = thinStroke)
                drawLine(highlight, Offset(cx, h * 0.22f), Offset(cx, h * 0.78f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(accent, Offset(cx, h * 0.42f), Offset(w * 0.64f, h * 0.34f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                drawLine(accent, Offset(cx, h * 0.56f), Offset(w * 0.36f, h * 0.48f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
            }
            RegionalRelicIconKind.STEPPE_BRAND -> {
                // Ancient steppe tamga cross-star
                drawCircle(color = accent, radius = w * 0.30f, center = Offset(cx, cy), style = thinStroke)
                drawLine(accent, Offset(cx, h * 0.12f), Offset(cx, h * 0.88f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.16f, cy), Offset(w * 0.84f, cy), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawCircle(color = highlight, radius = w * 0.10f, center = Offset(cx, cy))
            }
            RegionalRelicIconKind.OATH_CUP -> {
                // Shadow goblet
                val cup = Path().apply {
                    moveTo(w * 0.26f, h * 0.22f)
                    lineTo(w * 0.74f, h * 0.22f)
                    lineTo(w * 0.62f, h * 0.58f)
                    lineTo(w * 0.38f, h * 0.58f)
                    close()
                }
                drawPath(cup, color = accent.copy(alpha = 0.28f))
                drawPath(cup, color = accent, style = thinStroke)
                drawLine(accent, Offset(cx, h * 0.58f), Offset(cx, h * 0.78f), strokeWidth = w * 0.09f)
                drawLine(highlight, Offset(w * 0.32f, h * 0.80f), Offset(w * 0.68f, h * 0.80f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            RegionalRelicIconKind.EMBER_CORE -> {
                // Flame heart
                val flame = Path().apply {
                    moveTo(cx, h * 0.12f)
                    cubicTo(w * 0.82f, h * 0.38f, w * 0.84f, h * 0.78f, cx, h * 0.88f)
                    cubicTo(w * 0.16f, h * 0.78f, w * 0.18f, h * 0.38f, cx, h * 0.12f)
                    close()
                }
                drawPath(flame, color = accent.copy(alpha = 0.35f))
                drawPath(flame, color = accent, style = thinStroke)
                drawCircle(color = highlight, radius = w * 0.13f, center = Offset(cx, h * 0.60f))
            }
            RegionalRelicIconKind.REED_TALISMAN -> {
                // Braided vertical reeds + ring
                drawCircle(color = TurquoiseGlow.copy(alpha = 0.24f), radius = w * 0.32f, center = Offset(cx, cy))
                drawCircle(color = accent, radius = w * 0.32f, center = Offset(cx, cy), style = thinStroke)
                drawLine(highlight, Offset(w * 0.38f, h * 0.24f), Offset(w * 0.38f, h * 0.76f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(highlight, Offset(cx, h * 0.16f), Offset(cx, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(highlight, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.62f, h * 0.76f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
            RegionalRelicIconKind.SKY_RUNE -> {
                // Lightning arrow pointing upward
                val bolt = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(w * 0.76f, h * 0.44f)
                    lineTo(cx, h * 0.34f)
                    lineTo(w * 0.24f, h * 0.44f)
                    close()
                }
                drawPath(bolt, color = highlight)
                drawLine(accent, Offset(cx, h * 0.30f), Offset(cx, h * 0.86f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.34f, h * 0.68f), Offset(w * 0.66f, h * 0.68f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }
            RegionalRelicIconKind.SOVEREIGN_SEAL -> {
                // Crowned octagon seal
                drawRect(
                    color = accent.copy(alpha = 0.25f),
                    topLeft = Offset(w * 0.22f, h * 0.28f),
                    size = Size(w * 0.56f, h * 0.56f),
                )
                drawRect(
                    color = accent,
                    topLeft = Offset(w * 0.22f, h * 0.28f),
                    size = Size(w * 0.56f, h * 0.56f),
                    style = thinStroke,
                )
                val crown = Path().apply {
                    moveTo(w * 0.24f, h * 0.28f)
                    lineTo(w * 0.34f, h * 0.14f)
                    lineTo(cx, h * 0.24f)
                    lineTo(w * 0.66f, h * 0.14f)
                    lineTo(w * 0.76f, h * 0.28f)
                }
                drawPath(crown, color = highlight, style = thinStroke)
                drawCircle(color = highlight, radius = w * 0.10f, center = Offset(cx, h * 0.56f))
            }
            RegionalRelicIconKind.FALLBACK_TRIBUTE -> {
                // Radiant coin/sunburst
                drawCircle(color = AntiqueGold.copy(alpha = 0.32f), radius = w * 0.34f, center = Offset(cx, cy))
                drawCircle(color = AntiqueGold, radius = w * 0.34f, center = Offset(cx, cy), style = thinStroke)
                drawCircle(color = highlight, radius = w * 0.12f, center = Offset(cx, cy))
            }
        }
    }
}

private fun romanRank(rank: Int): String = when (rank) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    else -> rank.toString()
}
