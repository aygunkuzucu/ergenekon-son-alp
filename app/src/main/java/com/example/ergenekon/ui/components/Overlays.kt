package com.example.ergenekon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ergenekon.engine.boss.BossPresentationCatalog
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.StageCatalog
import com.example.ergenekon.model.UpgradeOption
import com.example.ergenekon.model.UpgradeType
import com.example.ergenekon.renderer.PixelSpriteAtlas
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.ElevatedStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.HammeredBronze
import com.example.ui.theme.MidnightStone
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoiseGlow

/**
 * Full-bleed atmospheric main menu featuring the generated Ergenekon valley key art.
 */
@Composable
fun MainMenuOverlay(
    state: GameUiState,
    atlas: PixelSpriteAtlas,
    onPlayClick: () -> Unit,
    onSoundToggle: () -> Unit,
    onLanguageSelect: (AppLanguage) -> Unit,
    onOpenGear: () -> Unit,
    onOpenBestiary: () -> Unit,
    onOpenRegions: () -> Unit,
    onOpenHallOfAncestors: () -> Unit,
    onOpenTrials: () -> Unit = {},
    onOpenEndless: () -> Unit = {},
    onOpenClasses: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val strings = LocalGameStrings.current

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen bundled hero pixel artwork rendered directly offline
        Image(
            painter = painterResource(R.drawable.img_menu_hero_1798213355760),
            contentDescription = strings.cdMenuHero,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Atmospheric dark-fantasy obsidian scrim so crest & actions command focus
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianVoid.copy(alpha = 0.90f),
                        0.32f to ObsidianVoid.copy(alpha = 0.36f),
                        0.66f to ObsidianVoid.copy(alpha = 0.28f),
                        1.0f to ObsidianVoid.copy(alpha = 0.96f),
                    )
                ),
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            // Top bar with audio toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.saveRecord.totalRuns > 0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MidnightStone.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, BronzeBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${strings.bestPrefix} ${formatTime(state.saveRecord.bestTimeSeconds)} • ${state.saveRecord.bestKills} ${strings.killsSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.gold > 0) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MidnightStone.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.78f)),
                            modifier = Modifier.testTag("menu_gold_badge"),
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
                                    text = "${state.gold}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AntiqueGold,
                                )
                            }
                        }
                    }

                    AudioToggleChip(
                        label = strings.sfxLabel,
                        enabled = state.soundEnabled,
                        icon = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = strings.cdSoundToggle,
                        activeColor = TurquoiseGlow,
                        onClick = onSoundToggle,
                        modifier = Modifier.testTag("menu_sound_button"),
                    )

                    val settingsStrings = remember(strings.language) {
                        com.example.ergenekon.i18n.OnboardingStrings.forLanguage(strings.language)
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(4.dp),
                        color = CharcoalStone.copy(alpha = 0.90f),
                        border = BorderStroke(1.2.dp, AgedBronze),
                        modifier = Modifier
                            .size(48.dp)
                            .turkicCornerTicks(color = GildedRim, cornerLength = 5.dp, strokeWidth = 1.dp, rivetSize = 1.5.dp)
                            .testTag("menu_settings_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = settingsStrings.settingsButtonCd,
                                tint = AntiqueGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Restrained ambient crest pulse (unmounts completely outside MAIN_MENU)
            val crestPulse by rememberInfiniteTransition(label = "menu_crest").animateFloat(
                initialValue = 0.78f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "crest_alpha",
            )

            // Ornamental bronze-turquoise title crest with Ancient Turkic Tamga framing
            TurkicPanel(
                borderColor = AgedBronze.copy(alpha = 0.65f),
                cornerAccent = GildedRim.copy(alpha = crestPulse),
                containerColor = ObsidianVoid.copy(alpha = 0.56f),
                cornerRadius = 6.dp,
                borderWidth = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = strings.menuTagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = TurquoiseGlow.copy(alpha = crestPulse),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.game_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = AntiqueGold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TamgaDivider(
                        lineColor = AgedBronze.copy(alpha = 0.9f),
                        gemColor = TurquoiseGlow.copy(alpha = crestPulse),
                        lineWidth = 52.dp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.game_subtitle),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TurquoiseGlow,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }

            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // Character & equipped gear showcase + quick links to Equipment & Bestiary
            MainMenuHeroGearCard(
                atlas = atlas,
                equippedGear = state.equippedGear,
                ownedItemIds = state.ownedItemIds,
                ownedCount = state.ownedItemIds.size,
                totalCount = GearCatalog.items.size,
                totalSlain = state.bestiaryStats.totalKills,
                onOpenGear = onOpenGear,
                onOpenBestiary = onOpenBestiary,
            )

            // Bottom play panel
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Language selector (Türkçe / English) right on the entry screen
                LanguageSelectorPanel(
                    selected = state.language,
                    onSelect = onLanguageSelect,
                )

                // Campaign progress strip integrated cleanly above the primary CTA
                val totalRegionsCount = RegionCatalog.regions.size
                val clearedRegionsCount = state.completedRegionIds.size
                val selectedRegion = RegionCatalog.get(state.selectedRegionId)
                val campaignProgress = if (totalRegionsCount > 0) clearedRegionsCount.toFloat() / totalRegionsCount else 0f
                val isTrMenu = strings.language == AppLanguage.TR
                TurkicPanel(
                    borderColor = BronzeBorder.copy(alpha = 0.72f),
                    cornerAccent = GildedRim.copy(alpha = 0.85f),
                    containerColor = CharcoalStone.copy(alpha = 0.88f),
                    cornerRadius = 6.dp,
                    borderWidth = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_campaign_progress"),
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
                                text = strings.campaignProgressFormat.format(clearedRegionsCount, totalRegionsCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${(campaignProgress * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TurquoiseGlow,
                            )
                        }
                        TurkicProgressBar(
                            fraction = campaignProgress,
                            height = 7.dp,
                            fillStart = TurquoiseGlow.copy(alpha = 0.8f),
                            fillEnd = AntiqueGold,
                            segments = totalRegionsCount,
                        )
                    }
                }

                Button(
                    onClick = onPlayClick,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = ObsidianVoid,
                    ),
                    border = BorderStroke(2.dp, AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .turkicCornerTicks(
                            color = ObsidianVoid.copy(alpha = 0.55f),
                            innerShadow = AntiqueGold.copy(alpha = 0.45f),
                            cornerLength = 8.dp,
                        )
                        .testTag("play_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = strings.playButton,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onOpenRegions,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalStone.copy(alpha = 0.86f),
                    ),
                    border = BorderStroke(1.5.dp, Color(selectedRegion.palette.runeAccentHex).copy(alpha = 0.9f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .turkicCornerTicks(
                            color = Color(selectedRegion.palette.runeAccentHex),
                            cornerLength = 6.dp,
                            strokeWidth = 1.2.dp,
                        )
                        .testTag("menu_regions_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Map,
                        contentDescription = null,
                        tint = Color(selectedRegion.palette.runeAccentHex),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "${strings.regionsButton} ($clearedRegionsCount/$totalRegionsCount) • ${selectedRegion.displayName(strings.language)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(selectedRegion.palette.runeAccentHex),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val activeClassDef = com.example.ergenekon.engine.classes.HeroClassCatalog.get(state.selectedClassId)
                val activeClassAccent = Color(state.selectedClassId.accentHex)
                val activeClassMastery = state.classMasteryMap[state.selectedClassId]?.level ?: 0
                val activeClassSprite = atlas.heroSprites(state.selectedClassId).idle
                OutlinedButton(
                    onClick = onOpenClasses,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalStone.copy(alpha = 0.86f),
                    ),
                    border = BorderStroke(1.5.dp, activeClassAccent.copy(alpha = 0.9f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .turkicCornerTicks(
                            color = activeClassAccent,
                            cornerLength = 6.dp,
                            strokeWidth = 1.2.dp,
                        )
                        .testTag("menu_classes_button"),
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.size(22.dp)) {
                        drawImage(
                            image = activeClassSprite,
                            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "${strings.menuClassesButton} • ${activeClassDef.displayName(strings.language)} • LV $activeClassMastery",
                        style = MaterialTheme.typography.labelLarge,
                        color = activeClassAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val unclaimedAchievementsCount = remember(state.meta, state.completedRegionIds) {
                    com.example.ergenekon.meta.MetaProgressionEngine
                        .evaluateAchievements(state.meta, state.completedRegionIds)
                        .count { it.status == com.example.ergenekon.meta.AchievementStatus.COMPLETED_UNCLAIMED }
                }
                OutlinedButton(
                    onClick = onOpenHallOfAncestors,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalStone.copy(alpha = 0.86f),
                    ),
                    border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.88f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .turkicCornerTicks(
                            color = AntiqueGold,
                            cornerLength = 6.dp,
                            strokeWidth = 1.2.dp,
                        )
                        .testTag("menu_hall_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = AntiqueGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (isTrMenu) "ATALAR SALONU" else "HALL OF ANCESTORS",
                        style = MaterialTheme.typography.labelLarge,
                        color = AntiqueGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (unclaimedAchievementsCount > 0) {
                        Spacer(modifier = Modifier.size(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = AntiqueGold,
                            modifier = Modifier.testTag("menu_hall_claim_badge"),
                        ) {
                            Text(
                                text = "+$unclaimedAchievementsCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = AbyssNight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                // Phase 12: Ancestors' Trials & Endless Survival mode entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenTrials,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CharcoalStone.copy(alpha = 0.94f),
                        ),
                        border = BorderStroke(1.3.dp, Color(0xFFA855F7).copy(alpha = 0.85f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .turkicCornerTicks(
                                color = Color(0xFFD8B4FE).copy(alpha = 0.72f),
                                cornerLength = 6.dp,
                                strokeWidth = 1.2.dp,
                            )
                            .testTag("menu_trials_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Whatshot,
                            contentDescription = null,
                            tint = Color(0xFFD8B4FE),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = if (isTrMenu) "SINAVLAR" else "TRIALS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD8B4FE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val endlessAccent = if (state.isEndlessUnlocked) Color(0xFF38BDF8) else MutedSteel
                    OutlinedButton(
                        onClick = onOpenEndless,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CharcoalStone.copy(alpha = 0.94f),
                        ),
                        border = BorderStroke(1.3.dp, endlessAccent.copy(alpha = if (state.isEndlessUnlocked) 0.9f else 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .turkicCornerTicks(
                                color = endlessAccent.copy(alpha = if (state.isEndlessUnlocked) 0.75f else 0.4f),
                                cornerLength = 6.dp,
                                strokeWidth = 1.2.dp,
                            )
                            .testTag("menu_endless_button"),
                    ) {
                        Icon(
                            imageVector = if (state.isEndlessUnlocked) Icons.Filled.AllInclusive else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = endlessAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = if (isTrMenu) "SONSUZ" else "ENDLESS",
                            style = MaterialTheme.typography.labelMedium,
                            color = endlessAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Hero badge + Controls hint
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = CharcoalStone.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .turkicCornerTicks(
                            color = GildedRim.copy(alpha = 0.55f),
                            cornerLength = 6.dp,
                            strokeWidth = 1.1.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = AntiqueGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.warriorHeader,
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                            )
                            Text(
                                text = strings.controlsHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSteel,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            }
            }
        }
    }
}

@Composable
private fun LanguageSelectorPanel(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MidnightStone.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, BronzeBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language_selector_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageOptionButton(
                label = "TÜRKÇE",
                selected = selected == AppLanguage.TR,
                onClick = { onSelect(AppLanguage.TR) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("lang_tr_button"),
            )
            LanguageOptionButton(
                label = "ENGLISH",
                selected = selected == AppLanguage.EN,
                onClick = { onSelect(AppLanguage.EN) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("lang_en_button"),
            )
        }
    }
}

@Composable
private fun LanguageOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) TurquoiseContainer else SlateBlue.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AntiqueGold else BronzeBorder.copy(alpha = 0.45f),
        ),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) AntiqueGold else MutedSteel,
            )
        }
    }
}

/**
 * Level-Up modal pausing the battle and presenting 3 random upgrade blessings.
 */
@Composable
fun LevelUpOverlay(
    level: Int,
    choices: List<UpgradeOption>,
    onSelectUpgrade: (UpgradeOption) -> Unit,
) {
    val strings = LocalGameStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.84f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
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
                border = BorderStroke(1.dp, TurquoiseGlow),
            ) {
                Text(
                    text = strings.formatLevelReached(level),
                    style = MaterialTheme.typography.labelMedium,
                    color = TurquoiseGlow,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            Text(
                text = strings.levelUpTitle,
                style = MaterialTheme.typography.displayMedium,
                color = AntiqueGold,
            )
            Text(
                text = strings.levelUpHint,
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSteel,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            choices.forEachIndexed { index, option ->
                UpgradeCard(
                    option = option,
                    onClick = { onSelectUpgrade(option) },
                    modifier = Modifier.testTag("upgrade_card_$index"),
                )
            }
        }
    }
}

@Composable
private fun UpgradeCard(
    option: UpgradeOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val display = strings.localizeUpgrade(option)
    val (icon, defaultAccent) = upgradeVisuals(display.type)
    val accent = display.accentHex?.let { Color(it) } ?: defaultAccent
    val levelUpGreen = Color(0xFF34D399)
    val borderColor = when {
        display.isRecommended -> AntiqueGold
        option.type == UpgradeType.WEAPON_UNLOCK || option.type == UpgradeType.WEAPON_UPGRADE -> accent
        option.type == UpgradeType.PASSIVE_UPGRADE -> accent.copy(alpha = 0.85f)
        else -> if (option.isCoreStat) AntiqueGold else TurquoiseGlow
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (display.isRecommended) CarvedIron.copy(alpha = 0.98f) else CharcoalStone.copy(alpha = 0.96f),
        border = BorderStroke(if (display.isRecommended) 2.dp else 1.5.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .turkicCornerTicks(
                color = if (display.isRecommended) AntiqueGold else borderColor.copy(alpha = 0.85f),
                cornerLength = 7.dp,
                strokeWidth = 1.3.dp,
            )
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top highlight bar for the recommended choice and/or existing-skill level-up status
            if (display.isRecommended || display.isExistingUpgrade) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (display.isRecommended) {
                                AntiqueGold.copy(alpha = 0.16f)
                            } else {
                                levelUpGreen.copy(alpha = 0.10f)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (display.isRecommended) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = AntiqueGold,
                        ) {
                            Text(
                                text = strings.recommendedBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = AbyssNight,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                    .testTag("upgrade_recommended_badge"),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    if (display.isExistingUpgrade) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = levelUpGreen.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, levelUpGreen),
                        ) {
                            Text(
                                text = strings.sameSkillLevelUpBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = levelUpGreen,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("upgrade_existing_lvlup_badge_${option.id}"),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MidnightStone,
                    border = BorderStroke(1.5.dp, if (display.isRecommended) AntiqueGold else accent),
                    modifier = Modifier.size(50.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = display.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (display.isRecommended) AntiqueGold else ParchmentWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (display.isNew) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = accent.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accent),
                            ) {
                                Text(
                                    text = strings.newBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = display.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel,
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = if (display.isExistingUpgrade) {
                            levelUpGreen.copy(alpha = 0.14f)
                        } else {
                            MidnightStone.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (display.isExistingUpgrade) levelUpGreen.copy(alpha = 0.65f) else BronzeBorder.copy(alpha = 0.6f),
                        ),
                    ) {
                        Text(
                            text = display.rankLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (display.isExistingUpgrade) levelUpGreen else accent.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MidnightStone,
                    border = BorderStroke(1.dp, if (display.isRecommended) AntiqueGold else accent),
                ) {
                    Text(
                        text = display.statDelta,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (display.isRecommended) AntiqueGold else accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

private fun upgradeVisuals(type: UpgradeType): Pair<ImageVector, Color> = when (type) {
    UpgradeType.ATTACK_DAMAGE -> Icons.Outlined.MyLocation to AntiqueGold
    UpgradeType.MOVE_SPEED -> Icons.Filled.Speed to TurquoiseGlow
    UpgradeType.ATTACK_SPEED -> Icons.Filled.Bolt to Color(0xFF67E8F9)
    UpgradeType.MAX_HEALTH -> Icons.Filled.Favorite to CrimsonHealth
    UpgradeType.SLASH_RANGE -> Icons.Outlined.AutoAwesome to AntiqueGold
    UpgradeType.PICKUP_MAGNET -> Icons.Outlined.Radar to TurquoiseGlow
    UpgradeType.WEAPON_UNLOCK -> Icons.Filled.AutoAwesome to TurquoiseGlow
    UpgradeType.WEAPON_UPGRADE -> Icons.Filled.Star to AntiqueGold
    UpgradeType.PASSIVE_UPGRADE -> Icons.Outlined.Diamond to Color(0xFFC084FC)
}

/**
 * Treasure Chest & Legendary Weapon Evolution modal with celebratory entry spring.
 */
@Composable
fun ChestRewardOverlay(
    reward: ChestRewardSnapshot,
    onClaim: () -> Unit,
) {
    val strings = LocalGameStrings.current
    val display = strings.localizeChest(reward)
    val accent = Color(display.accentHex)
    val scaleAnim = remember(display.title) { Animatable(0.78f) }
    LaunchedEffect(display.title) {
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.86f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CharcoalStone.copy(alpha = 0.98f),
            border = BorderStroke(if (display.isEvolution) 2.5.dp else 1.5.dp, accent),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .turkicCornerTicks(
                    color = if (display.isEvolution) AntiqueGold else accent,
                    cornerLength = 10.dp,
                )
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                }
                .testTag("chest_reward_card"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accent),
                ) {
                    Text(
                        text = if (display.isEvolution) {
                            strings.evolutionAwakenedBadge
                        } else {
                            strings.chestRewardBadge
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElevatedStone,
                    border = BorderStroke(2.dp, accent),
                    modifier = Modifier.size(68.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (display.isEvolution) Icons.Filled.AutoAwesome else Icons.Outlined.CardGiftcard,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                Text(
                    text = display.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (display.isEvolution) AntiqueGold else ParchmentWhite,
                    textAlign = TextAlign.Center,
                )

                if (display.isEvolution && display.baseWeaponName != null && display.passiveName != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SlateBlue.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BronzeBorder),
                    ) {
                        Text(
                            text = "${display.baseWeaponName}  +  ${display.passiveName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Text(
                    text = display.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSteel,
                    textAlign = TextAlign.Center,
                )

                if (display.bonusLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AbyssNight.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f)),
                    ) {
                        Text(
                            text = display.bonusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onClaim,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (display.isEvolution) AntiqueGold else TurquoiseGlow,
                        contentColor = AbyssNight,
                    ),
                    border = BorderStroke(1.5.dp, if (display.isEvolution) TurquoiseGlow else AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("chest_claim_button"),
                ) {
                    Text(
                        text = strings.claimRewardButton,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/**
 * Clean dark-fantasy pause overlay.
 */
@Composable
fun PauseOverlay(
    state: GameUiState,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onSoundToggle: () -> Unit,
    onLanguageSelect: (AppLanguage) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    debugDiagnosticsProvider: (() -> String)? = null,
) {
    val strings = LocalGameStrings.current
    var showDebugDiagnostics by remember { mutableStateOf(false) }
    val modeLabel = when (state.gameMode) {
        com.example.ergenekon.engine.modes.GameMode.ENDLESS -> strings.pauseModeEndlessFormat.format(state.endlessHud.currentWave)
        com.example.ergenekon.engine.modes.GameMode.TRIAL -> strings.pauseModeTrialLabel
        com.example.ergenekon.engine.modes.GameMode.MASTERY_TRIAL -> strings.pauseModeMasteryTrialLabel
        com.example.ergenekon.engine.modes.GameMode.CAMPAIGN -> {
            val reg = RegionCatalog.get(state.selectedRegionId)
            strings.pauseModeCampaignFormat.format(reg.stageNumber, reg.displayName(strings.language))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.78f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CharcoalStone.copy(alpha = 0.97f),
            border = BorderStroke(1.5.dp, BronzeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .turkicCornerTicks(color = GildedRim, cornerLength = 9.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AbyssNight.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, TurquoiseGlow.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("pause_mode_badge"),
                ) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TurquoiseGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Text(
                    text = strings.pausedTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = AntiqueGold,
                )

                StatRow(strings.statDamage, "${state.runStats.currentDamage}", strings.statSpeed, "${state.runStats.currentMoveSpeed}")
                StatRow(
                    strings.statAttackSpeed,
                    "%.2f/s".format(state.runStats.currentAttacksPerSec),
                    strings.statTime,
                    formatTime(state.elapsedSeconds.toInt()),
                )

                if (state.activeBlessings.isNotEmpty() || state.activeSynergies.isNotEmpty()) {
                    val isTr = strings.language == AppLanguage.TR
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AbyssNight.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (state.activeBlessings.isNotEmpty()) {
                                Text(
                                    text = if (isTr) "AKTİF LÜTUFLAR (${state.activeBlessings.size})" else "ACTIVE BLESSINGS (${state.activeBlessings.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AntiqueGold,
                                )
                                Text(
                                    text = state.activeBlessings.joinToString(" • ") {
                                        "${it.shortCode} ${it.rank}/${it.maxRank}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentWhite,
                                )
                            }
                            if (state.activeSynergies.isNotEmpty()) {
                                Text(
                                    text = if (isTr) "SİNERJİLER:" else "SYNERGIES:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TurquoiseGlow,
                                )
                                state.activeSynergies.forEach { syn ->
                                    Text(
                                        text = "✦ ${syn.displayName(strings.language)} — ${syn.displayBonus(strings.language)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(syn.accentHex),
                                    )
                                }
                            }
                        }
                    }
                }

                AudioToggleChip(
                    label = strings.sfxLabel,
                    enabled = state.soundEnabled,
                    icon = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = strings.cdSoundToggle,
                    activeColor = TurquoiseGlow,
                    onClick = onSoundToggle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pause_sound_button"),
                )

                LanguageSelectorPanel(
                    selected = state.language,
                    onSelect = onLanguageSelect,
                )

                val pauseOnboardingStrings = remember(strings.language) {
                    com.example.ergenekon.i18n.OnboardingStrings.forLanguage(strings.language)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AgedBronze),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CarvedIron.copy(alpha = 0.72f),
                        contentColor = AntiqueGold,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = AntiqueGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = pauseOnboardingStrings.settingsButtonLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = AntiqueGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = AbyssNight,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(strings.resumeButton, style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_restart_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = AntiqueGold)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        strings.restartButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = AntiqueGold,
                    )
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, BronzeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_menu_button"),
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = null, tint = MutedSteel)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        strings.mainMenuButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = MutedSteel,
                    )
                }

                if (debugDiagnosticsProvider != null) {
                    TextButton(
                        onClick = { showDebugDiagnostics = !showDebugDiagnostics },
                        modifier = Modifier.testTag("pause_debug_diag_toggle"),
                    ) {
                        Text(
                            text = if (showDebugDiagnostics) "HIDE DIAGNOSTICS" else "DEBUG DIAGNOSTICS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoiseGlow.copy(alpha = 0.8f),
                        )
                    }
                    if (showDebugDiagnostics) {
                        val report = remember(showDebugDiagnostics, state.elapsedSeconds) {
                            debugDiagnosticsProvider()
                        }
                        Surface(
                            color = AbyssNight.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, TurquoiseGlow.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pause_debug_diag_panel"),
                        ) {
                            Text(
                                text = report,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                ),
                                color = ParchmentWhite.copy(alpha = 0.9f),
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Game Over screen showing run summary, personal bests saved locally, and instant restart.
 */
@Composable
fun GameOverOverlay(
    state: GameUiState,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onOpenHallOfAncestors: () -> Unit = {},
) {
    val strings = LocalGameStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.86f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CharcoalStone.copy(alpha = 0.97f),
            border = BorderStroke(1.5.dp, CrimsonHealth.copy(alpha = 0.85f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp)
                .turkicCornerTicks(color = CrimsonHealth.copy(alpha = 0.9f), cornerLength = 9.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val gameOverHeadline = when {
                    state.endlessSummary != null -> strings.endlessSummaryTitle
                    state.masteryTrialResult?.succeeded == false -> strings.masteryTrialFailedTitle
                    state.trialResult?.succeeded == false -> strings.trialFailedTitle
                    else -> strings.gameOverTitle
                }
                Text(
                    text = gameOverHeadline,
                    style = MaterialTheme.typography.displayLarge,
                    color = if (state.endlessSummary != null) Color(0xFF38BDF8) else CrimsonHealth,
                    textAlign = TextAlign.Center,
                )
                if (state.isNewBestTime || state.isNewBestKills) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = TurquoiseContainer,
                        border = BorderStroke(1.dp, AntiqueGold),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = strings.newRecordSaved,
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGold,
                            )
                        }
                    }
                }

                StatRow(
                    strings.statSurvived,
                    formatTime(state.elapsedSeconds.toInt()),
                    strings.statBest,
                    formatTime(state.saveRecord.bestTimeSeconds),
                )
                StatRow(
                    strings.statSlain,
                    "${state.kills}",
                    strings.statBestKills,
                    "${state.saveRecord.bestKills}",
                )
                StatRow(
                    strings.statLevel,
                    "${state.level}",
                    strings.statHighestLevel,
                    "${state.saveRecord.highestLevel}",
                )
                if (state.maxCombo >= 2) {
                    StatBox(
                        label = strings.maxComboStat,
                        value = "${state.maxCombo}x",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gameover_max_combo"),
                    )
                }

                if (state.lastDroppedItems.isNotEmpty()) {
                    StageDropsCard(items = state.lastDroppedItems)
                }

                state.endlessSummary?.let { endlessSum ->
                    EndlessSummaryBox(summary = endlessSum)
                }

                state.trialResult?.let { trialRes ->
                    TrialResultSummaryBox(result = trialRes)
                }

                state.masteryTrialResult?.let { mtRes ->
                    MasteryTrialResultSummaryBox(result = mtRes)
                }

                state.runSummary?.let { summary ->
                    if (state.endlessSummary == null && state.trialResult == null && state.masteryTrialResult == null) {
                        RunSummaryCard(summary = summary)
                    }
                }
                if (state.lastRunMasteryXp > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(state.selectedClassId.accentHex).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(state.selectedClassId.accentHex).copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = strings.classMasteryXpGainFormat.format(state.lastRunMasteryXp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(state.selectedClassId.accentHex),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onRestart,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = AbyssNight,
                    ),
                    border = BorderStroke(1.5.dp, AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("restart_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        strings.restartButton,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                OutlinedButton(
                    onClick = onOpenHallOfAncestors,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gameover_hall_button"),
                ) {
                    Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = AntiqueGold)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = strings.hallOfAncestorsButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = AntiqueGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, BronzeBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gameover_menu_button"),
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = null, tint = MutedSteel)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        strings.mainMenuButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = MutedSteel,
                    )
                }
            }
        }
    }
}

/**
 * Celebratory modal shown after defeating a stage boss, confirming that all
 * collected & auto-equipped items are permanently saved before entering the next map.
 */
@Composable
fun StageClearOverlay(
    state: GameUiState,
    onNextStage: () -> Unit,
    onMainMenu: () -> Unit,
    onOpenHallOfAncestors: () -> Unit = {},
    onReplayFinalRegion: () -> Unit = {},
) {
    val strings = LocalGameStrings.current
    val isTrialVictory = state.trialResult?.succeeded == true
    val isMasteryTrialVictory = state.masteryTrialResult?.succeeded == true
    val isAnyTrialVictory = isTrialVictory || isMasteryTrialVictory
    val isFinalRegion = !isAnyTrialVictory && (state.isCampaignFinalVictory || state.stageNumber >= RegionCatalog.regions.size)
    val nextStage = StageCatalog.forStage((state.stageNumber + 1).coerceAtMost(RegionCatalog.regions.size))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.88f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CharcoalStone.copy(alpha = 0.98f),
            border = BorderStroke(2.dp, AntiqueGold),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isFinalRegion) 460.dp else 420.dp)
                .turkicCornerTicks(color = AntiqueGold, cornerLength = 10.dp)
                .testTag(
                    when {
                        isMasteryTrialVictory -> "mastery_trial_victory_overlay"
                        isTrialVictory -> "trial_victory_overlay"
                        isFinalRegion -> "campaign_victory_overlay"
                        else -> "stage_clear_overlay"
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = (if (isFinalRegion) AntiqueGold else Color(0xFF34D399)).copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, if (isFinalRegion) AntiqueGold else Color(0xFF34D399)),
                ) {
                    Text(
                        text = when {
                            isMasteryTrialVictory -> strings.masteryTrialClearedBadge
                            isTrialVictory -> strings.trialClearedBadge
                            isFinalRegion -> strings.endgameTag
                            else -> strings.stageItemsSavedLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFinalRegion) AntiqueGold else Color(0xFF34D399),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Text(
                    text = when {
                        isMasteryTrialVictory -> strings.masteryTrialVictoryTitle
                        isTrialVictory -> strings.trialVictoryTitle
                        isFinalRegion -> strings.campaignVictoryTitle
                        else -> strings.stageClearTitle
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = AntiqueGold,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = when {
                        isMasteryTrialVictory -> {
                            val res = state.masteryTrialResult
                            val def = com.example.ergenekon.engine.classes.MasteryTrialCatalog.get(res.trialId)
                            "${def.displayName(strings.language)} • ${res.difficulty.displayLabel(strings.language)}"
                        }
                        isTrialVictory -> {
                            val res = state.trialResult
                            val def = com.example.ergenekon.engine.modes.TrialCatalog.get(res.trialId)
                            "${def.displayName(strings.language)} • ${res.difficulty.displayLabel(strings.language)}"
                        }
                        isFinalRegion -> strings.campaignVictorySubtitle
                        else -> strings.stageClearSubtitleFormat.format(nextStage.displayName(strings.language))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        isAnyTrialVictory -> Color(0xFF34D399)
                        isFinalRegion -> TurquoiseGlow
                        else -> Color(nextStage.runeAccentHex)
                    },
                    textAlign = TextAlign.Center,
                )

                if (!isAnyTrialVictory) {
                    val defeatedBossSpec = BossPresentationCatalog.forRegion(
                        RegionCatalog.forStage(state.stageNumber).id,
                    )
                    val bossAccent = Color(defeatedBossSpec.primaryColorHex)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ObsidianVoid.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, bossAccent.copy(alpha = 0.8f)),
                        modifier = Modifier.testTag("stage_clear_defeated_boss_badge"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "♛ ${defeatedBossSpec.displayName(strings.language)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AntiqueGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = defeatedBossSpec.displayTitle(strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = bossAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!isAnyTrialVictory && state.clearedStageGold > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (state.clearedStageWasFirstClear) AntiqueGold.copy(alpha = 0.2f) else SlateBlue.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (state.clearedStageWasFirstClear) AntiqueGold else BronzeBorder),
                        modifier = Modifier.testTag("stage_clear_reward_banner"),
                    ) {
                        Text(
                            text = if (state.clearedStageWasFirstClear) {
                                strings.stageClearFirstClearBanner.format(state.clearedStageGold)
                            } else {
                                strings.stageClearReplayNote.format(state.clearedStageGold)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.clearedStageWasFirstClear) AntiqueGold else TurquoiseGlow,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                if (isFinalRegion) {
                    val completedCount = com.example.ergenekon.meta.MetaProgressionEngine
                        .evaluateAchievements(state.meta, state.completedRegionIds)
                        .count { it.status != com.example.ergenekon.meta.AchievementStatus.IN_PROGRESS }
                    val ancestralLevel = state.meta.progressionLevel(completedCount)
                    val totalRelics = com.example.ergenekon.meta.RelicId.entries.size

                    // 8 completed regions emblem rows (2 x 4)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RegionCatalog.regions.chunked(4).forEach { rowRegions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowRegions.forEach { region ->
                                    val cleared = state.completedRegionIds.contains(region.id.code)
                                    val accent = Color(region.palette.secondaryAccentHex)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (cleared) accent.copy(alpha = 0.2f) else SlateBlue.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, if (cleared) accent else BronzeBorder.copy(alpha = 0.45f)),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = if (cleared) accent else MutedSteel.copy(alpha = 0.4f),
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = "R${region.stageNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (cleared) ParchmentWhite else MutedSteel,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StatRow(
                        labelA = strings.statBossesDefeated,
                        valueA = "${state.completedRegionIds.size}/${RegionCatalog.regions.size}",
                        labelB = strings.statTotalSlain,
                        valueB = "${state.meta.lifetimeKills}",
                    )
                    StatRow(
                        labelA = strings.statEvolutions,
                        valueA = "${state.meta.evolvedWeaponIds.size}/5",
                        labelB = strings.statRelicsFound,
                        valueB = "${state.meta.unlockedRelicIds.size}/$totalRelics",
                    )
                    StatBox(
                        label = strings.statAncestralLevel,
                        value = "LV $ancestralLevel",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (isMasteryTrialVictory) {
                    MasteryTrialResultSummaryBox(result = state.masteryTrialResult)
                } else if (isTrialVictory) {
                    TrialResultSummaryBox(result = state.trialResult)
                } else {
                    if (state.clearedStageItems.isNotEmpty()) {
                        StageDropsCard(items = state.clearedStageItems)
                    }
                    state.runSummary?.let { summary ->
                        RunSummaryCard(summary = summary)
                    }
                }
                if (state.lastRunMasteryXp > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(state.selectedClassId.accentHex).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(state.selectedClassId.accentHex).copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = strings.classMasteryXpGainFormat.format(state.lastRunMasteryXp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(state.selectedClassId.accentHex),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (isFinalRegion) {
                    Button(
                        onClick = onOpenHallOfAncestors,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = AbyssNight,
                        ),
                        border = BorderStroke(1.5.dp, TurquoiseGlow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("campaign_victory_hall_button"),
                    ) {
                        Icon(Icons.Outlined.AccountBalance, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.hallOfAncestorsButton,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    OutlinedButton(
                        onClick = onReplayFinalRegion,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.2.dp, TurquoiseGlow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("campaign_victory_replay_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = TurquoiseGlow)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.replayFinalRegionButton,
                            style = MaterialTheme.typography.titleMedium,
                            color = TurquoiseGlow,
                        )
                    }

                    OutlinedButton(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, BronzeBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("stage_clear_menu_button"),
                    ) {
                        Icon(Icons.Outlined.Home, contentDescription = null, tint = MutedSteel)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            strings.mainMenuButton,
                            style = MaterialTheme.typography.titleMedium,
                            color = MutedSteel,
                        )
                    }
                } else if (isAnyTrialVictory) {
                    Button(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = AbyssNight,
                        ),
                        border = BorderStroke(1.5.dp, Color(0xFF34D399)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("trial_victory_menu_button"),
                    ) {
                        Icon(Icons.Outlined.Home, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.mainMenuButton,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                } else {
                    Button(
                        onClick = onNextStage,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = AbyssNight,
                        ),
                        border = BorderStroke(1.5.dp, Color(nextStage.runeAccentHex)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("next_stage_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.nextStageButton,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    OutlinedButton(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, BronzeBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("stage_clear_menu_button"),
                    ) {
                        Icon(Icons.Outlined.Home, contentDescription = null, tint = MutedSteel)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            strings.mainMenuButton,
                            style = MaterialTheme.typography.titleMedium,
                            color = MutedSteel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(
    labelA: String,
    valueA: String,
    labelB: String,
    valueB: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatBox(labelA, valueA, Modifier.weight(1f))
        StatBox(labelB, valueB, Modifier.weight(1f))
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = SlateBlue.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteel,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = ParchmentWhite,
            )
        }
    }
}

@Composable
private fun MasteryTrialResultSummaryBox(
    result: com.example.ergenekon.engine.classes.MasteryTrialResultSnapshot,
) {
    val strings = LocalGameStrings.current
    val def = com.example.ergenekon.engine.classes.MasteryTrialCatalog.get(result.trialId)
    val accent = if (result.succeeded) Color(0xFF34D399) else CrimsonHealth
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AbyssNight.copy(alpha = 0.72f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mastery_trial_result_box"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${def.displayName(strings.language)} • ${result.difficulty.displayLabel(strings.language)}",
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                text = def.formatProgress(result.progressValue, result.targetValue, strings.language) +
                    " • ${formatTime(result.elapsedSeconds)}",
                style = MaterialTheme.typography.labelMedium,
                color = ParchmentWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (result.succeeded && result.grantedGold > 0) {
                Text(
                    text = strings.masteryTrialRewardFormat.format(result.grantedGold),
                    style = MaterialTheme.typography.titleMedium,
                    color = AntiqueGold,
                )
            } else if (result.succeeded) {
                Text(
                    text = strings.masteryTrialRewardClaimed,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    text = strings.trialNoRewardOnFail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel,
                    textAlign = TextAlign.Center,
                )
            }
            val relicId = result.unlockedClassRelicId
            if (relicId != null) {
                val relicDef = com.example.ergenekon.meta.RelicCatalog.get(relicId)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AntiqueGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mastery_trial_relic_unlocked_banner"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = strings.masteryTrialUnlockRelicBanner,
                            style = MaterialTheme.typography.labelSmall,
                            color = AntiqueGold,
                        )
                        Text(
                            text = relicDef.displayName(strings.language),
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentWhite,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioToggleChip(
    label: String,
    enabled: Boolean,
    icon: ImageVector,
    contentDescription: String,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (enabled) MidnightStone.copy(alpha = 0.88f) else AbyssNight.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (enabled) activeColor else BronzeBorder.copy(alpha = 0.55f)),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) activeColor else MutedSteel,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) activeColor else MutedSteel,
                maxLines = 1,
            )
        }
    }
}

/**
 * Ancient Turkic pre-boss confirmation dialog pausing combat right before a Campaign
 * stage boss arrives so the player can either engage immediately or defer the boss
 * and summon it later via the on-screen HUD button.
 */
@Composable
fun BossConfirmOverlay(
    stageNumber: Int,
    onConfirm: () -> Unit,
    onDefer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val regionId = RegionId.fromStage(stageNumber)
    val bossSpec = BossPresentationCatalog.forRegion(regionId)
    val bossAccent = Color(bossSpec.primaryColorHex)
    val bossSecondary = Color(bossSpec.secondaryColorHex)
    val bossName = bossSpec.displayName(strings.language)
    val bossTitle = bossSpec.displayTitle(strings.language)
    val scale = remember { Animatable(0.90f) }
    var decisionMade by remember(stageNumber) { mutableStateOf(false) }
    LaunchedEffect(stageNumber) {
        scale.snapTo(0.90f)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssNight.copy(alpha = 0.78f))
            .consumeOverlayTouches()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("boss_confirm_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ObsidianVoid.copy(alpha = 0.97f),
            border = BorderStroke(2.dp, bossAccent),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .turkicCornerTicks(
                    color = AntiqueGold,
                    innerShadow = Color(bossSpec.flashColorHex),
                    cornerLength = 10.dp,
                    strokeWidth = 1.6.dp,
                ),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = bossAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, bossAccent.copy(alpha = 0.85f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Whatshot,
                            contentDescription = null,
                            tint = AntiqueGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = strings.bossConfirmTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = AntiqueGold,
                            maxLines = 1,
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "♛ ${bossName.uppercase()} ♛",
                        style = MaterialTheme.typography.titleLarge,
                        color = AntiqueGold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = bossTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = bossSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = strings.bossConfirmQuestionFormat.format(bossName),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ParchmentWhite,
                    textAlign = TextAlign.Center,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!decisionMade) {
                                decisionMade = true
                                onDefer()
                            }
                        },
                        enabled = !decisionMade,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.2.dp, BronzeBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CharcoalStone.copy(alpha = 0.90f),
                            contentColor = ParchmentWhite,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("boss_confirm_no_button"),
                    ) {
                        Text(
                            text = strings.bossConfirmNoButton,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Button(
                        onClick = {
                            if (!decisionMade) {
                                decisionMade = true
                                onConfirm()
                            }
                        },
                        enabled = !decisionMade,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.4.dp, AntiqueGold),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bossAccent,
                            contentColor = ObsidianVoid,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("boss_confirm_yes_button"),
                    ) {
                        Text(
                            text = strings.bossConfirmYesButton,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Consumes unhandled pointer events on full-screen modal scrims so taps outside overlay cards
 * never leak through to the virtual joystick, skill button, or HUD behind them.
 */
internal fun Modifier.consumeOverlayTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}

