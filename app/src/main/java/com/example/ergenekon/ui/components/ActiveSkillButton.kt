package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ergenekon.engine.classes.ClassSkillHudSnapshot
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.ParchmentWhite

/**
 * Compact bottom-right active class skill trigger with cooldown overlay and passive badge.
 */
@Composable
fun ActiveSkillButton(
    hud: ClassSkillHudSnapshot,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalGameStrings.current
    val def = HeroClassCatalog.get(hud.classId)
    val accent = Color(hud.classId.skillAccentHex)
    val isReady = hud.isReady

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hud.passiveLabel.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AbyssNight.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
            ) {
                Text(
                    text = hud.passiveLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Surface(
            shape = CircleShape,
            color = AbyssNight.copy(alpha = if (isReady) 0.90f else 0.72f),
            border = BorderStroke(
                width = if (isReady) 2.5.dp else 1.5.dp,
                color = if (isReady) accent else Color.Gray.copy(alpha = 0.55f),
            ),
            shadowElevation = if (isReady) 8.dp else 0.dp,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .clickable(enabled = isReady, onClick = onActivate)
                .testTag("hud_class_skill_button"),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (!isReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f * hud.cooldownRatio)),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = classSkillIcon(hud.skillId),
                        contentDescription = def.skill.displayName(strings.language),
                        tint = if (isReady) accent else ParchmentWhite.copy(alpha = 0.45f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (isReady) {
                            strings.classSkillReady
                        } else {
                            "${kotlin.math.ceil(hud.cooldownRemaining).toInt()}s"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isReady) accent else ParchmentWhite.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
