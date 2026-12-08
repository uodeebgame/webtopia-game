package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.BannerAdView
import com.example.ads.NativeAdCard
import com.example.data.model.TempleType
import com.example.ui.components.LevelCard
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TempleLevelSelectScreen(
    templeId: String,
    gameViewModel: GameViewModel,
    onNavigateBack: () -> Unit,
    onSelectChallenge: (String) -> Unit
) {
    val temple = TempleType.fromId(templeId)
    val challenges = gameViewModel.challengeRepo.getChallengesForTemple(templeId)
    val profile by gameViewModel.playerProfile.collectAsState()
    val settings by gameViewModel.gameSettings.collectAsState()
    val progress = gameViewModel.getTempleProgress(temple)

    var selectedTierIndex by remember { mutableIntStateOf(0) }
    val tierTabs = listOf("All (${challenges.size})", "Beginner", "Intermediate", "Advanced", "Boss Gauntlet")

    val filteredChallenges = when (selectedTierIndex) {
        1 -> challenges.filter { it.tier == "beginner" && !it.isCapstone }
        2 -> challenges.filter { it.tier == "intermediate" && !it.isCapstone }
        3 -> challenges.filter { it.tier == "advanced" && !it.isCapstone }
        4 -> challenges.filter { it.isCapstone }
        else -> challenges
    }

    Scaffold(
        containerColor = DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = temple.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        )
                        Text(
                            text = temple.shrineName,
                            style = MaterialTheme.typography.bodySmall,
                            color = temple.themeColor
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("temple_select_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            gameViewModel.toggleMusic()
                        },
                        modifier = Modifier.testTag("temple_music_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (settings.musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = if (settings.musicEnabled) "Mute Temple Music" else "Unmute Temple Music",
                            tint = if (settings.musicEnabled) temple.themeColor else TextMuted
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkSurface
                )
            )
        },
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
                modifier = Modifier.fillMaxSize()
            ) {
            // Temple Lore & Artwork Banner Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, temple.themeColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = temple.imageRes),
                        contentDescription = temple.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.3f),
                                        DarkSurface.copy(alpha = 0.88f)
                                    )
                                )
                            )
                            .padding(14.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            Text(
                                text = temple.subtitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${(progress * 100).toInt()}% Cleansed • ${challenges.count { profile.completedLevels.contains(it.id) }}/${challenges.size} Scrolls Restored",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Tier Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTierIndex,
                containerColor = DarkBg,
                contentColor = temple.themeColor,
                edgePadding = 16.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTierIndex]),
                        color = temple.themeColor
                    )
                }
            ) {
                tierTabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTierIndex == index,
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            selectedTierIndex = index
                        },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTierIndex == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTierIndex == index) temple.themeColor else TextMuted,
                                fontSize = 14.sp
                            )
                        }
                    )
                }
            }

            // List of Level Cards
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredChallenges, key = { it.id }) { challenge ->
                    val isUnlocked = gameViewModel.isLevelUnlocked(challenge)
                    val isCompleted = profile.completedLevels.contains(challenge.id)

                    LevelCard(
                        challenge = challenge,
                        isUnlocked = isUnlocked,
                        isCompleted = isCompleted,
                        templeColor = temple.themeColor,
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onSelectChallenge(challenge.id)
                        }
                    )
                }

                // In-feed Native Ad Card
                item {
                    NativeAdCard(modifier = Modifier.padding(vertical = 4.dp))
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
        }
    }
}
