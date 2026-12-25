package com.codepotro.borno.feature.ime.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.codepotro.borno.feature.ime.R

/**
 * Shared typography for spacebar layout labels. Uses the Hadi display font
 * (SIL OFL 1.1) for Bengali script labels and falls back to the default
 * theme font for Latin/other scripts.
 */
internal object SpacebarFont {
    const val SWADHIN_NAME = "স্বাধীন"

    private val hadi = FontFamily(Font(R.font.hadi, FontWeight.Normal))

    fun isSwadhin(label: String): Boolean = label == SWADHIN_NAME

    /** Returns true if the label contains Bengali script characters. */
    fun isBengaliLabel(label: String): Boolean =
        label.any { it in '\u0980'..'\u09FF' }

    /** The font for a spacebar layout name, or [default] for Latin/other. */
    fun forLabel(label: String, default: FontFamily): FontFamily =
        if (isBengaliLabel(label)) hadi else default
}
