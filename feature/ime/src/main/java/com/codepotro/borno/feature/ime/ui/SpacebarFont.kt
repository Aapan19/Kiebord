package com.codepotro.borno.feature.ime.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.codepotro.borno.feature.ime.R

/**
 * The Hadi display font (SIL Open Font License 1.1). It is used only for the layout name
 * "স্বাধীন" on the spacebar; every other text in the keyboard and the settings keeps its font.
 */
internal object SpacebarFont {
    const val SWADHIN_NAME = "স্বাধীন"

    private val hadi = FontFamily(Font(R.font.hadi, FontWeight.Normal))

    fun isSwadhin(label: String): Boolean = label == SWADHIN_NAME

    /** The font for a spacebar layout name, or [default] for any other name. */
    fun forLabel(label: String, default: FontFamily): FontFamily = if (isSwadhin(label)) hadi else default
}
