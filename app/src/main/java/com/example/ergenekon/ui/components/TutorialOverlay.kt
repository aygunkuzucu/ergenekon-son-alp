package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.i18n.OnboardingStrings
import com.example.ergenekon.model.TutorialStateSnapshot
import com.example.ergenekon.model.TutorialStep
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.GildedRim
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.TurquoiseGlow

/**
 * Compact, non-blocking Ancient Turkic onboarding card shown during active play.
 * Positioned safely below the HUD so movement, combat center, and skill triggers remain clear.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TutorialCard(
    tutorialState: TutorialStateSnapshot,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!tutorialState.active) return
    val gameStrings = LocalGameStrings.current
    val strings = remember(gameStrings.language) { OnboardingStrings.forLanguage(gameStrings.language) }
    val step = tutorialState.currentStep
    val copy = strings.copyFor(step)
    val stepNumber = step.index + 1
    val stepBadgeText = strings.tutorialStepFormat.format(stepNumber, tutorialState.totalSteps)

    TurkicPanel(
        borderColor = AgedBronze,
        cornerAccent = GildedRim,
        containerColor = ObsidianVoid.copy(alpha = 0.90f),
        cornerRadius = 6.dp,
        borderWidth = 1.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .semantics {
                contentDescription = "${strings.tutorialBadge}: ${copy.title}. ${copy.body}"
            }
            .testTag("tutorial_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top row: badge + step counter + close button (>= 48dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    TurkicBadge(
                        text = strings.tutorialBadge,
                        accent = AntiqueGold,
                        backgroundColor = CharcoalStone,
                    )
                    TurkicBadge(
                        text = stepBadgeText,
                        accent = TurquoiseGlow,
                        backgroundColor = CarvedIron,
                        modifier = Modifier.testTag("tutorial_step_badge"),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tutorial_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.tutorialCloseCd,
                        tint = ParchmentWhite.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Title row with non-color step icon cue
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = tutorialStepIcon(step),
                    contentDescription = null,
                    tint = tutorialStepAccent(step),
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = AntiqueGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("tutorial_title"),
                )
            }

            Text(
                text = copy.body,
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentWhite.copy(alpha = 0.94f),
                modifier = Modifier.testTag("tutorial_body"),
            )

            TamgaDivider(
                lineColor = AgedBronze.copy(alpha = 0.72f),
                gemColor = GildedRim,
                lineWidth = 48.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            // Action row: FlowRow protects narrow screens under large font scaling
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onSkip,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, AgedBronze),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CharcoalStone.copy(alpha = 0.9f),
                        contentColor = ParchmentWhite.copy(alpha = 0.88f),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tutorial_skip_button"),
                ) {
                    Text(
                        text = strings.tutorialSkip,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.5.dp, GildedRim),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoiseGlow,
                        contentColor = ObsidianVoid,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tutorial_continue_button"),
                ) {
                    Text(
                        text = if (tutorialState.isLastStep) strings.tutorialFinish else strings.tutorialContinue,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

private fun tutorialStepIcon(step: TutorialStep): ImageVector = when (step) {
    TutorialStep.WELCOME -> Icons.Outlined.Explore
    TutorialStep.MOVE_JOYSTICK -> Icons.Filled.OpenWith
    TutorialStep.AUTO_ATTACK -> Icons.Filled.Bolt
    TutorialStep.XP_CRYSTALS -> Icons.Outlined.Diamond
    TutorialStep.LEVEL_UP_SELECTION -> Icons.Outlined.AutoStories
    TutorialStep.CLASS_ABILITY -> Icons.Filled.AutoAwesome
    TutorialStep.BOSS_WARNINGS -> Icons.Filled.WarningAmber
    TutorialStep.CHESTS_EVOLUTIONS -> Icons.Filled.Inventory2
}

private fun tutorialStepAccent(step: TutorialStep): Color = when (step) {
    TutorialStep.WELCOME -> AntiqueGold
    TutorialStep.MOVE_JOYSTICK -> TurquoiseGlow
    TutorialStep.AUTO_ATTACK -> GildedRim
    TutorialStep.XP_CRYSTALS -> TurquoiseGlow
    TutorialStep.LEVEL_UP_SELECTION -> AntiqueGold
    TutorialStep.CLASS_ABILITY -> GildedRim
    TutorialStep.BOSS_WARNINGS -> Color(0xFFFF6B6B)
    TutorialStep.CHESTS_EVOLUTIONS -> AntiqueGold
}
