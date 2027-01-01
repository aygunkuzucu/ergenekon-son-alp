package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.classes.ClassSkillHudSnapshot
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.ParchmentWhite

/**
 * Compact bottom-right active class skill trigger with radial cooldown sweep, active glow, and passive badge.
 */
@Composable
fun ActiveSkillButton(
    hud: ClassSkillHudSnapshot,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 68.dp,
    highlighted: Boolean = false,
    enabled: Boolean = true,
) {
    val strings = LocalGameStrings.current
    val def = HeroClassCatalog.get(hud.classId)
    val accent = Color(hud.classId.skillAccentHex)
    val isReady = hud.isReady
    val isActive = hud.isActive
    val effectiveSize = buttonSize.coerceAtLeast(56.dp)
    val cdSeconds = kotlin.math.ceil(hud.cooldownRemaining).toInt()
    val skillName = def.skill.displayName(strings.language)
    val stateDesc = when {
        isActive -> if (strings.language == com.example.ergenekon.model.AppLanguage.TR) "Etkin" else "Active"
        isReady -> strings.classSkillReady
        else -> if (strings.language == com.example.ergenekon.model.AppLanguage.TR) "$cdSeconds saniye beklemede" else "$cdSeconds seconds cooldown"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hud.passiveLabel.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AbyssNight.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
            ) {
                Text(
                    text = hud.passiveLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Surface(
            shape = CircleShape,
            color = com.example.ui.theme.CharcoalStone.copy(alpha = if (isReady || isActive) 0.95f else 0.78f),
            border = BorderStroke(
                width = if (highlighted || isActive) 3.dp else if (isReady) 2.5.dp else 1.5.dp,
                color = when {
                    highlighted -> com.example.ui.theme.GildedRim
                    isActive -> Color.White
                    isReady -> accent
                    else -> com.example.ui.theme.AgedBronze.copy(alpha = 0.55f)
                },
            ),
            shadowElevation = if (isReady || isActive) 8.dp else 0.dp,
            modifier = Modifier
                .size(effectiveSize)
                .clip(CircleShape)
                .semantics {
                    contentDescription = skillName
                    stateDescription = stateDesc
                }
                .clickable(enabled = enabled && isReady, onClick = onActivate)
                .testTag("hud_class_skill_button"),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (isReady || isActive) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                        drawCircle(
                            color = com.example.ui.theme.GildedRim.copy(alpha = 0.35f),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
                if (!isReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.58f * hud.cooldownRatio)),
                    )
                    Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                        drawArc(
                            color = accent.copy(alpha = 0.85f),
                            startAngle = -90f,
                            sweepAngle = 360f * (1f - hud.cooldownRatio.coerceIn(0f, 1f)),
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                } else if (isActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(accent.copy(alpha = 0.22f)),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = classSkillIcon(hud.skillId),
                        contentDescription = def.skill.displayName(strings.language),
                        tint = if (isReady || isActive) accent else ParchmentWhite.copy(alpha = 0.45f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (isReady) {
                            strings.classSkillReady
                        } else {
                            "${cdSeconds}s"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isReady) accent else ParchmentWhite.copy(alpha = 0.90f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
