package com.codepotro.borno.feature.ime.ui.suggestion

import androidx.compose.ui.text.font.FontFamily

/**
 * Font for a suggested word. The keyboard font draws হ্ন and হ্ণ the other way round from
 * Android's Bangla font, so a suggestion looked like one word and typed another. Bangla words
 * therefore use the phone's own font, the same one apps show the typed text in.
 */
fun suggestionFontFamily(text: String, keyboardFont: FontFamily): FontFamily =
    if (text.any { it in '\u0980'..'\u09FF' }) FontFamily.Default else keyboardFont
