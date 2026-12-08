package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.ui.graphics.Color
import com.egyphs.webtopia.qrcmrm.R
import com.example.ui.theme.CssBlue
import com.example.ui.theme.HtmlOrange
import com.example.ui.theme.JsYellow

enum class TempleType(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val shrineName: String,
    val themeColor: Color,
    val bossTitle: String,
    @DrawableRes val imageRes: Int,
    @RawRes val bgmRes: Int
) {
    HTML(
        id = "html",
        displayName = "HTML Temple",
        subtitle = "Master the ancient skeleton of web structure",
        shrineName = "Structure Shrine",
        themeColor = HtmlOrange,
        bossTitle = "The Dark Bug Siege",
        imageRes = R.drawable.img_temple_html,
        bgmRes = R.raw.bgm_temple_structure
    ),
    CSS(
        id = "css",
        displayName = "CSS Temple",
        subtitle = "Command chromatic energy and spatial harmony",
        shrineName = "Style Sanctuary",
        themeColor = CssBlue,
        bossTitle = "The Bugged Transformation",
        imageRes = R.drawable.img_temple_css,
        bgmRes = R.raw.bgm_temple_style
    ),
    JAVASCRIPT(
        id = "javascript",
        displayName = "JavaScript Temple",
        subtitle = "Tame asynchronous flow and logic power",
        shrineName = "Logic Labyrinth",
        themeColor = JsYellow,
        bossTitle = "The Debugged Destiny",
        imageRes = R.drawable.img_temple_js,
        bgmRes = R.raw.bgm_temple_logic
    );

    companion object {
        fun fromId(id: String): TempleType = entries.find { it.id.equals(id, ignoreCase = true) } ?: HTML
    }
}
