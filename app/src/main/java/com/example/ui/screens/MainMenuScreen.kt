package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.ads.BannerAdView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.webtopia.qrcmrm.R
import com.example.data.repository.ShopCatalog
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.WebtopiaHeaderBrand
import com.example.ui.components.XPBar
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.NinjaPurple
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel

@Composable
fun MainMenuScreen(
    gameViewModel: GameViewModel,
    onNavigateToWorldMap: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToShop: () -> Unit
) {
    val context = LocalContext.current
    val profile by gameViewModel.playerProfile.collectAsState()
    val equippedSkin = ShopCatalog.skins[profile.equippedSkinId]
        ?: ShopCatalog.skins["skin_default"]
        ?: ShopCatalog.skins.values.first()

    Scaffold(
        containerColor = DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            BannerAdView(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    ) { innerPadding ->
        ResponsiveScreenContainer(
            modifier = Modifier.padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Header Bar with Official Webtopia Logo Brand
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    WebtopiaHeaderBrand(
                        iconSize = 32.dp,
                        tint = GoldPrimary
                    )
                    Text(
                        text = "Kai's Journey • RPG Edition",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(start = 40.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateToShop()
                        },
                        modifier = Modifier.testTag("shop_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = "Dojo Shop",
                            tint = GoldPrimary
                        )
                    }

                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateToSettings()
                        },
                        modifier = Modifier.testTag("settings_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = TextWhite
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                                onNavigateToProfile()
                            }
                            .testTag("profile_top_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.kai_avatar),
                            contentDescription = "Profile Avatar",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, GoldPrimary, CircleShape)
                        )
                    }
                }
            }

            // Hero Card: Realm Map Gateway Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.2.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .clickable {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToWorldMap()
                    },
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_world_map_realm),
                        contentDescription = "Webtopia Mystical World",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.2f),
                                        DarkBg.copy(alpha = 0.85f)
                                    )
                                )
                            )
                            .padding(14.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "REALM OF WEBTOPIA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "3 Ancient Temples Await",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GoldPrimary)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "ENTER MAP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextDark,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Kai's Status & Skin Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, GoldDark.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(DarkSurfaceVariant, DarkSurface)
                            )
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.kai_avatar),
                        contentDescription = "Kai Avatar",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.dp, GoldPrimary, CircleShape)
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Kai",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(NinjaPurple.copy(alpha = 0.3f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = equippedSkin.name,
                                    color = GoldPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = profile.rankTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoldPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${profile.completedLevels.size} Cleared • ${if (profile.isMasterTrainer) "Master Trainer" else "${profile.hintScrollsRemaining} Hint Scrolls"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Menu Buttons List
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuActionButton(
                    title = "TRAVERSE REALMS",
                    subtitle = "HTML, CSS & JavaScript Temples",
                    icon = Icons.Default.Map,
                    isPrimary = true,
                    testTag = "start_game_button",
                    onClick = {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToWorldMap()
                    }
                )

                MenuActionButton(
                    title = "DOJO SHOP & DLC",
                    subtitle = "Mastery Modules, Outfits & Themes",
                    icon = Icons.Default.ShoppingCart,
                    isPrimary = false,
                    accentColor = GoldPrimary,
                    testTag = "shop_menu_button",
                    onClick = {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToShop()
                    }
                )

                MenuActionButton(
                    title = "PLAYER PROFILE",
                    subtitle = "Stats, Badges & Equipped Gear",
                    icon = Icons.Default.Person,
                    isPrimary = false,
                    testTag = "profile_button",
                    onClick = {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToProfile()
                    }
                )

                MenuActionButton(
                    title = "SETTINGS & DATA",
                    subtitle = "Accessibility, Audio & Difficulty",
                    icon = Icons.Default.Settings,
                    isPrimary = false,
                    testTag = "settings_button",
                    onClick = {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToSettings()
                    }
                )

                MenuActionButton(
                    title = "SCROLLS & HELP",
                    subtitle = "Web Ninja Lore & Reference Manual",
                    icon = Icons.Default.HelpOutline,
                    isPrimary = false,
                    testTag = "help_button",
                    onClick = {
                        gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                        onNavigateToHelp()
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Bottom XP Bar
            XPBar(
                currentXP = profile.xp,
                maxXP = profile.currentLevelMaxXp,
                level = profile.level,
                rankTitle = profile.rankTitle
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
        }
    }
}

@Composable
private fun MenuActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPrimary: Boolean,
    accentColor: Color? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) GoldPrimary else DarkSurfaceVariant,
            contentColor = if (isPrimary) TextDark else TextWhite
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = if (isPrimary) 4.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isPrimary) TextDark else (accentColor ?: GoldPrimary),
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isPrimary) TextDark else TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPrimary) Color(0xFF1B2838) else TextMuted,
                    fontWeight = if (isPrimary) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (isPrimary) TextDark else TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
