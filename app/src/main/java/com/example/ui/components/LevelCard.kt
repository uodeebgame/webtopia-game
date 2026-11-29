package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Challenge
import com.example.ui.theme.AccessibleLockedBg
import com.example.ui.theme.AccessibleLockedText
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlitchPurple
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.RubyError
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun LevelCard(
    challenge: Challenge,
    isUnlocked: Boolean,
    isCompleted: Boolean,
    templeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCapstone = challenge.isCapstone
    val displayLevelNumber = if (isCapstone) "BOSS" else "LVL ${challenge.level}"

    val containerBorder = when {
        isCompleted -> EmeraldSuccess.copy(alpha = 0.8f)
        isCapstone && isUnlocked -> GlitchPurple
        isUnlocked -> templeColor.copy(alpha = 0.8f)
        else -> Color.DarkGray
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, containerBorder, RoundedCornerShape(14.dp))
            .clickable(enabled = isUnlocked, onClick = onClick)
            .testTag("level_card_${challenge.id}"),
        colors = CardDefaults.cardColors(
            containerColor = DarkSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isCapstone && isUnlocked) {
                        Brush.horizontalGradient(
                            listOf(
                                GlitchPurple.copy(alpha = 0.2f),
                                DarkSurfaceVariant
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                if (isUnlocked) templeColor.copy(alpha = 0.1f) else Color.Transparent,
                                DarkSurface
                            )
                        )
                    }
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Level badge / Boss icon
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            isCompleted -> EmeraldSuccess.copy(alpha = 0.25f)
                            isCapstone -> GlitchPurple.copy(alpha = 0.3f)
                            isUnlocked -> templeColor.copy(alpha = 0.22f)
                            else -> AccessibleLockedBg
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completed",
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(26.dp)
                    )
                } else if (!isUnlocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = AccessibleLockedText,
                        modifier = Modifier.size(22.dp)
                    )
                } else if (isCapstone) {
                    Icon(
                        imageVector = Icons.Default.Whatshot,
                        contentDescription = "Boss Fight",
                        tint = GlitchPurple,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Text(
                        text = "${challenge.level}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = templeColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Level Info
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = challenge.tier.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCapstone) GlitchPurple else if (isUnlocked) templeColor else AccessibleLockedText,
                        fontSize = 11.5.sp
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    // Type Chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    challenge.isMultipleChoice -> NinjaCyan.copy(alpha = 0.25f)
                                    challenge.type.contains("error") || challenge.type.contains("debug") -> RubyError.copy(alpha = 0.25f)
                                    isCapstone -> GlitchPurple.copy(alpha = 0.3f)
                                    else -> DarkSurfaceVariant
                                }
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                challenge.isMultipleChoice -> "QUIZ"
                                challenge.type.contains("error") -> "FIX ERROR"
                                challenge.type.contains("debug") -> "DEBUG"
                                isCapstone -> "BOSS"
                                else -> "CODE"
                            },
                            color = when {
                                challenge.isMultipleChoice -> NinjaCyan
                                challenge.type.contains("error") -> RubyError
                                isCapstone -> GlitchPurple
                                else -> TextMuted
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = challenge.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isUnlocked) TextWhite else AccessibleLockedText,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )

                Text(
                    text = "+${challenge.xpReward} XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUnlocked) GoldPrimary else AccessibleLockedText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                )
            }

            // Status Stars
            if (isCompleted) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Star",
                            tint = GoldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
