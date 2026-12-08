package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardTab
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlitchPurple
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NinjaCyan
import com.example.ui.theme.RubyError
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

enum class KeyboardCategory(val label: String, val icon: ImageVector) {
    SYMBOLS("Symbols", Icons.Default.DataObject),
    TEMPLE("Keywords", Icons.Default.Code),
    SNIPPETS("Snippets", Icons.Default.Terminal)
}

@Composable
fun CodingKeyboard(
    templeId: String,
    onInsertText: (String, Int) -> Unit,
    onBackspace: () -> Unit,
    onIndent: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = NinjaCyan,
    isCompactMode: Boolean = false
) {
    var selectedCategory by remember { mutableStateOf(KeyboardCategory.SYMBOLS) }
    var isExpanded by remember { mutableStateOf(true) }

    val commonSymbols = remember {
        listOf(
            "<", ">", "/", "=", "\"", "'", "{", "}", "(", ")",
            "[", "]", ";", ":", ".", "#", "-", "_", "!", "+",
            "*", "&", "|", "$", "`", "%", "@", "?"
        )
    }

    val templeKeywords = remember(templeId) {
        when (templeId.lowercase()) {
            "html" -> listOf(
                "<div>", "</div>", "<p>", "</p>", "<span>", "</span>",
                "<h1>", "</h1>", "class=\"\"", "id=\"\"", "src=\"\"",
                "href=\"\"", "alt=\"\"", "<button>", "</button>",
                "<input>", "<header>", "<footer>", "<main>", "<section>",
                "<!-- ", " -->", "<form>", "<table>", "<ul>", "<li>"
            )
            "css" -> listOf(
                "display: ", "flex", "grid", "color: ", "background: ",
                "padding: ", "margin: ", "border: ", "width: ", "height: ",
                "px", "rem", "em", "%", "fr", "auto", "none", "center",
                "position: ", "relative", "absolute", "fixed", "sticky",
                "box-sizing: border-box;", "calc(", "var(--", ")"
            )
            "javascript", "js" -> listOf(
                "const ", "let ", "function ", "return ", "=> ",
                "=== ", "!== ", "true", "false", "null", "undefined",
                "console.log(", "if (", "else {", "for (", "async ",
                "await ", "fetch(", "document.querySelector(",
                "document.getElementById(", ".addEventListener(",
                ".map(", ".filter(", ".reduce(", "try {", "catch (err) {"
            )
            else -> listOf(
                "const ", "function ", "return ", "<", ">", "{", "}",
                "class=", "id=", "display:", "flex", "color:"
            )
        }
    }

    val snippetPresets = remember(templeId) {
        when (templeId.lowercase()) {
            "html" -> listOf(
                Pair("<div class=\"\">", 12),
                Pair("<button id=\"\"></button>", 12),
                Pair("<img src=\"\" alt=\"\">", 10),
                Pair("<a href=\"\"></a>", 9),
                Pair("<!--  -->", 5)
            )
            "css" -> listOf(
                Pair("display: flex;\njustify-content: center;\nalign-items: center;", 0),
                Pair("display: grid;\ngrid-template-columns: repeat(auto-fit, minmax(200px, 1fr));", 0),
                Pair("box-sizing: border-box;", 0),
                Pair(":root {\n  --primary: gold;\n}", 0),
                Pair("transition: all 0.3s ease;", 0)
            )
            "javascript", "js" -> listOf(
                Pair("const  = ;", 6),
                Pair("function () {\n  \n}", 9),
                Pair("addEventListener('click', () => {\n  \n});", 37),
                Pair("try {\n  \n} catch (error) {\n  console.error(error);\n}", 8),
                Pair("const res = await fetch('');", 26)
            )
            else -> listOf(
                Pair("() => {}", 6),
                Pair("console.log();", 12)
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, DarkSurfaceVariant, RoundedCornerShape(12.dp))
            .testTag("coding_keyboard_surface"),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(if (isCompactMode) 6.dp else 8.dp)) {
            // Header Tabs & Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isCompactMode) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Category Pills
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeyboardCategory.values().forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.2f) else DarkBg
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) accentColor else DarkSurfaceVariant,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("keyboard_tab_${cat.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = cat.label,
                                    tint = if (isSelected) accentColor else TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = cat.label,
                                    color = if (isSelected) TextWhite else TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Keyboard Action Controls (Indent & Backspace)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Indent Tab key
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkBg)
                            .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { onIndent() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("keyboard_tab_indent_key"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardTab,
                                contentDescription = "Indent 2 spaces",
                                tint = GoldPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Tab",
                                color = GoldPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Backspace key
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(RubyError.copy(alpha = 0.15f))
                            .border(1.dp, RubyError.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { onBackspace() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("keyboard_backspace_key"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = RubyError,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Toggle expand / collapse
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkBg)
                            .border(1.dp, DarkSurfaceVariant, RoundedCornerShape(8.dp))
                            .clickable { isExpanded = !isExpanded }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("keyboard_toggle_expand"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse Keyboard" else "Expand Keyboard",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    // Key rows based on selected tab
                    when (selectedCategory) {
                        KeyboardCategory.SYMBOLS -> {
                            val handleSymbolClick: (String) -> Unit = { sym ->
                                onInsertText(sym, sym.length)
                            }

                            if (isCompactMode) {
                                // Single compact horizontally scrollable row when soft keyboard is open
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    commonSymbols.forEach { sym ->
                                        KeyChip(
                                            label = sym,
                                            onClick = { handleSymbolClick(sym) },
                                            accentColor = accentColor
                                        )
                                    }
                                }
                            } else {
                                // Row 1: First half of symbols
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    commonSymbols.take(14).forEach { sym ->
                                        KeyChip(
                                            label = sym,
                                            onClick = { handleSymbolClick(sym) },
                                            accentColor = accentColor
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Row 2: Second half of symbols
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    commonSymbols.drop(14).forEach { sym ->
                                        KeyChip(
                                            label = sym,
                                            onClick = { onInsertText(sym, sym.length) },
                                            accentColor = accentColor
                                        )
                                    }
                                }
                            }
                        }

                        KeyboardCategory.TEMPLE -> {
                            val quickPunctuation = remember { listOf("\"", ":", "/", "=", "<", ">") }
                            // Scrolling row of quick punctuation chips + contextual temple keywords/tags
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickPunctuation.forEach { sym ->
                                    KeyChip(
                                        label = sym,
                                        isKeyword = false,
                                        onClick = { onInsertText(sym, sym.length) },
                                        accentColor = accentColor
                                    )
                                }
                                templeKeywords.forEach { kw ->
                                    KeyChip(
                                        label = kw,
                                        isKeyword = true,
                                        onClick = {
                                            // Calculate cursor placement for attributes or tag pairs
                                            val cursorOffset = when {
                                                kw.endsWith("\"\"") -> kw.length - 1
                                                kw.endsWith("()") -> kw.length - 1
                                                kw.endsWith(");") -> kw.length - 2
                                                kw.endsWith(";") -> kw.length
                                                else -> kw.length
                                            }
                                            onInsertText(kw, cursorOffset)
                                        },
                                        accentColor = accentColor
                                    )
                                }
                            }
                        }

                        KeyboardCategory.SNIPPETS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                snippetPresets.forEach { (snippet, cursorOffset) ->
                                    val label = snippet.lines().first().take(22) + if (snippet.lines().size > 1) "..." else ""
                                    KeyChip(
                                        label = label,
                                        isKeyword = true,
                                        onClick = {
                                            val offset = if (cursorOffset > 0) cursorOffset else snippet.length
                                            onInsertText(snippet, offset)
                                        },
                                        accentColor = GoldPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KeyChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKeyword: Boolean = false,
    accentColor: Color = NinjaCyan
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = if (isKeyword) 48.dp else 36.dp, minHeight = 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(DarkBg)
            .border(
                1.dp,
                if (isKeyword) accentColor.copy(alpha = 0.5f) else DarkSurfaceVariant,
                RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .padding(
                horizontal = if (isKeyword) 12.dp else 10.dp,
                vertical = 8.dp
            )
            .testTag("key_chip_${label.filter { it.isLetterOrDigit() || it == '_' }.take(10)}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isKeyword) accentColor else TextWhite,
            fontFamily = FontFamily.Monospace,
            fontSize = if (isKeyword) 12.sp else 14.sp,
            fontWeight = if (isKeyword) FontWeight.SemiBold else FontWeight.Bold
        )
    }
}

/**
 * Helper function to handle text insertion into a TextFieldValue with cursor positioning.
 */
fun insertTextIntoTextField(
    current: TextFieldValue,
    textToInsert: String,
    cursorOffsetInside: Int = textToInsert.length
): TextFieldValue {
    val selection = current.selection
    val start = selection.min.coerceIn(0, current.text.length)
    val end = selection.max.coerceIn(0, current.text.length)

    val newText = current.text.replaceRange(start, end, textToInsert)
    val newCursorPos = (start + cursorOffsetInside).coerceIn(0, newText.length)

    return TextFieldValue(
        text = newText,
        selection = TextRange(newCursorPos)
    )
}

/**
 * Helper function to handle backspace on a TextFieldValue.
 */
fun backspaceTextField(current: TextFieldValue): TextFieldValue {
    val selection = current.selection
    val start = selection.min.coerceIn(0, current.text.length)
    val end = selection.max.coerceIn(0, current.text.length)

    return if (start != end) {
        // Delete selected text
        val newText = current.text.removeRange(start, end)
        TextFieldValue(
            text = newText,
            selection = TextRange(start)
        )
    } else if (start > 0) {
        // Delete previous character
        val newText = current.text.removeRange(start - 1, start)
        TextFieldValue(
            text = newText,
            selection = TextRange(start - 1)
        )
    } else {
        current
    }
}
