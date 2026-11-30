package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.webtopia.qrcmrm.R
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.TextWhite

/**
 * Official Webtopia Logo Composable supporting emblem + typography variants.
 */
@Composable
fun WebtopiaLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 64.dp,
    tint: Color = GoldPrimary,
    showText: Boolean = true,
    subtitle: String? = null,
    textColor: Color = TextWhite
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Ninja Cowl + Circuit Roots Logo Emblem
        Image(
            painter = painterResource(id = R.drawable.ic_webtopia_logo),
            contentDescription = "Webtopia Official Logo",
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )

        if (showText) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "WEBTOPIA",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.Black
                ),
                color = tint
            )

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        letterSpacing = 1.5.sp
                    ),
                    color = textColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}

/**
 * Compact horizontal badge version for TopAppBars and Section Headers.
 */
@Composable
fun WebtopiaHeaderBrand(
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    tint: Color = GoldPrimary
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_webtopia_logo),
            contentDescription = "Webtopia Brand",
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "WEBTOPIA",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = tint
        )
    }
}
