package com.example.ui.screens

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.webtopia.qrcmrm.R
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.WebtopiaLogo
import com.example.ui.theme.CssBlue
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.HtmlOrange
import com.example.ui.theme.JsYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.util.SoundType
import com.example.viewmodel.GameViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    gameViewModel: GameViewModel,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        containerColor = DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ninja Scrolls & Lore",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            gameViewModel.playSfx(SoundType.BUTTON_CLICK)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("help_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkSurface
                )
            )
        }
    ) { innerPadding ->
        ResponsiveScreenContainer(
            modifier = Modifier.padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Official Logo Card Header
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WebtopiaLogo(
                            iconSize = 56.dp,
                            tint = GoldPrimary,
                            showText = true,
                            subtitle = "THE CODE SHINOBI CHRONICLES"
                        )
                    }
                }
            }

            item {
                LoreGuideCard(
                    title = "The Legend of Webtopia",
                    category = "Realm Lore",
                    icon = Icons.Default.AutoAwesome,
                    color = GoldPrimary,
                    imageRes = R.drawable.img_world_map_realm,
                    content = "Webtopia was once a balanced haven powered by three ancient keystones: the Structure Shrine (HTML), the Style Sanctuary (CSS), and the Logic Labyrinth (JavaScript). The corrupt entity known as the Dark Bug has infected the temples with layout glitches and broken scripts. Kai, a young code ninja, must journey through each temple, solve coding puzzles in the scrolls, and defeat each capstone boss to restore balance!"
                )
            }

            item {
                LoreGuideCard(
                    title = "Structure Shrine: HTML Scrolls",
                    category = "HTML Fundamentals",
                    icon = Icons.Default.Code,
                    color = HtmlOrange,
                    imageRes = R.drawable.img_temple_html,
                    content = "HTML provides the skeleton of all web creations. Use tags like <header>, <main>, <article>, <section>, <aside>, and <footer> to structure content semantically. Ensure tags are properly opened and closed in valid hierarchy!"
                )
            }

            item {
                LoreGuideCard(
                    title = "Style Sanctuary: CSS Scrolls",
                    category = "CSS & Responsive Design",
                    icon = Icons.Default.Palette,
                    color = CssBlue,
                    imageRes = R.drawable.img_temple_css,
                    content = "CSS governs color, typography, layout, and animation. Harness Flexbox (display: flex), CSS Grid (display: grid; grid-template-columns: ...), transitions, and keyframe animations (@keyframes) to restore visual elegance."
                )
            }

            item {
                LoreGuideCard(
                    title = "Logic Labyrinth: JavaScript Scrolls",
                    category = "JavaScript & Asynchronous Logic",
                    icon = Icons.Default.Terminal,
                    color = JsYellow,
                    imageRes = R.drawable.img_temple_js,
                    content = "JavaScript brings interactivity and life to web applications. Write clean functions, register user interactions with addEventListener('click', ...), and handle asynchronous data streams with async/await and Promises!"
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }
}

@Composable
private fun LoreGuideCard(
    title: String,
    category: String,
    icon: ImageVector,
    color: Color,
    content: String,
    @DrawableRes imageRes: Int? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (imageRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        DarkSurface.copy(alpha = 0.9f)
                                    )
                                )
                            )
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(color.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = color,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    lineHeight = 22.sp
                )
            }
        }
    }
}
