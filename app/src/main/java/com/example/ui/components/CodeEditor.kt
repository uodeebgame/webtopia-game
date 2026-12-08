package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.ShopCatalog
import com.example.ui.theme.RubyError
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CodeEditor(
    textFieldValue: TextFieldValue,
    onTextFieldValueChange: (TextFieldValue) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    showLineNumbers: Boolean = true,
    themeId: String = "theme_cyber",
    largeFontMode: Boolean = false,
    highContrastMode: Boolean = false,
    errorLine: Int? = null,
    errorMessage: String? = null,
    isResetEnabled: Boolean = true,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    val theme = ShopCatalog.themes[themeId]
        ?: ShopCatalog.themes["theme_cyber"]
        ?: ShopCatalog.themes.values.first()
    val bgColor = if (highContrastMode) Color(0xFF020617) else Color(theme.bgHex)
    val gutterColor = if (highContrastMode) Color(0xFF0F172A) else Color(theme.surfaceHex)
    val textColor = if (highContrastMode) Color(0xFFFFFFFF) else Color(theme.textHex)
    val lineNumColor = if (highContrastMode) Color(0xFF94A3B8) else Color(theme.lineNumHex)
    val accentColor = if (highContrastMode) Color(0xFF38BDF8) else Color(theme.accentHex)
    val baseBorderColor = if (highContrastMode) Color(0xFFE2E8F0) else Color(theme.keywordHex).copy(alpha = 0.35f)
    val borderColor = if (errorLine != null) RubyError.copy(alpha = 0.85f) else baseBorderColor

    val codeFontSize = if (largeFontMode) 16.sp else 14.sp
    val codeLineHeight = if (largeFontMode) 24.sp else 21.sp
    val lineSpacingValue = if (largeFontMode) 24 else 21

    val lines = textFieldValue.text.lines()
    val lineCount = lines.size.coerceAtLeast(1)
    val clampedErrorLine = errorLine?.coerceIn(1, lineCount)

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val horizontalScrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isFocused by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible

    val layoutTextLength = textLayoutResult?.layoutInput?.text?.length ?: -1
    LaunchedEffect(textFieldValue.selection, layoutTextLength, isFocused) {
        if (!isFocused) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (layout.layoutInput.text.length != textFieldValue.text.length) return@LaunchedEffect
        val cursorPos = textFieldValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
        val cursorRect = layout.getCursorRect(cursorPos)
        val paddedRect = Rect(
            left = (cursorRect.left - 32f).coerceAtLeast(0f),
            top = (cursorRect.top - 28f).coerceAtLeast(0f),
            right = cursorRect.right + 64f,
            bottom = cursorRect.bottom + 56f
        )
        bringIntoViewRequester.bringIntoView(paddedRect)
    }

    LaunchedEffect(isImeVisible, isFocused) {
        if (isImeVisible && isFocused) {
            delay(150)
            val layout = textLayoutResult ?: return@LaunchedEffect
            val cursorPos = textFieldValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
            val cursorRect = layout.getCursorRect(cursorPos)
            val paddedRect = Rect(
                left = (cursorRect.left - 32f).coerceAtLeast(0f),
                top = (cursorRect.top - 28f).coerceAtLeast(0f),
                right = cursorRect.right + 64f,
                bottom = cursorRect.bottom + 56f
            )
            bringIntoViewRequester.bringIntoView(paddedRect)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(if (highContrastMode || clampedErrorLine != null) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .testTag("code_editor_container"),
        color = bgColor
    ) {
        Column {
            // Editor Header / Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(gutterColor)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status dots
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFFFF5F56))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFFFFBD2E))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF27C93F))
                )

                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${theme.name.lowercase().replace(" ", "-")}.scroll",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = if (largeFontMode) 13.sp else 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = lineNumColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (clampedErrorLine != null) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(RubyError.copy(alpha = 0.22f))
                            .border(1.dp, RubyError.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("code_editor_error_line_pill")
                    ) {
                        Text(
                            text = "Line $clampedErrorLine",
                            color = RubyError,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onReset,
                    enabled = isResetEnabled,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset Code Template",
                        tint = if (isResetEnabled) accentColor else lineNumColor.copy(alpha = 0.4f)
                    )
                }
            }

            // Concise inline line-issue strip when validation fails
            AnimatedVisibility(visible = clampedErrorLine != null && !errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RubyError.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("code_editor_error_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Issue on line $clampedErrorLine",
                        tint = RubyError,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "L$clampedErrorLine: ${errorMessage.orEmpty()}",
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Editor Body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 132.dp)
                    .padding(10.dp)
            ) {
                if (showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .widthIn(min = if (largeFontMode) 34.dp else 28.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (i in 1..lineCount) {
                            val isErrorLine = i == clampedErrorLine
                            Box(
                                modifier = Modifier
                                    .widthIn(min = if (largeFontMode) 30.dp else 24.dp)
                                    .height(codeLineHeight.value.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isErrorLine) RubyError.copy(alpha = 0.30f) else Color.Transparent
                                    )
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = if (isErrorLine) "!$i" else "$i",
                                    textAlign = TextAlign.End,
                                    style = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = codeFontSize,
                                        lineHeight = codeLineHeight,
                                        fontWeight = if (isErrorLine) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isErrorLine) Color(0xFFFCA5A5) else lineNumColor
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height((lineCount * lineSpacingValue).dp.coerceAtLeast(112.dp))
                            .background(gutterColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                // Interactive Text Input (horizontally scrollable, no soft wrap, min 3 lines)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScrollState)
                ) {
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = onTextFieldValueChange,
                        modifier = Modifier
                            .widthIn(min = 280.dp)
                            .defaultMinSize(minHeight = 104.dp)
                            .bringIntoViewRequester(bringIntoViewRequester)
                            .onFocusChanged { focusState ->
                                isFocused = focusState.isFocused
                                onFocusChanged(focusState.isFocused)
                            }
                            .testTag("code_text_field"),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = codeFontSize,
                            lineHeight = codeLineHeight,
                            fontWeight = FontWeight.Normal,
                            color = textColor
                        ),
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.None
                        ),
                        onTextLayout = { textLayoutResult = it },
                        cursorBrush = SolidColor(accentColor)
                    )
                }
            }
        }
    }
}

@Composable
fun CodeEditor(
    code: String,
    onCodeChange: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    showLineNumbers: Boolean = true,
    themeId: String = "theme_cyber",
    largeFontMode: Boolean = false,
    highContrastMode: Boolean = false,
    errorLine: Int? = null,
    errorMessage: String? = null,
    isResetEnabled: Boolean = true,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    var tfv by remember(code) {
        mutableStateOf(TextFieldValue(text = code, selection = TextRange(code.length)))
    }

    LaunchedEffect(code) {
        if (tfv.text != code) {
            tfv = TextFieldValue(text = code, selection = TextRange(code.length))
        }
    }

    CodeEditor(
        textFieldValue = tfv,
        onTextFieldValueChange = {
            tfv = it
            onCodeChange(it.text)
        },
        onReset = onReset,
        modifier = modifier,
        showLineNumbers = showLineNumbers,
        themeId = themeId,
        largeFontMode = largeFontMode,
        highContrastMode = highContrastMode,
        errorLine = errorLine,
        errorMessage = errorMessage,
        isResetEnabled = isResetEnabled,
        onFocusChanged = onFocusChanged
    )
}
