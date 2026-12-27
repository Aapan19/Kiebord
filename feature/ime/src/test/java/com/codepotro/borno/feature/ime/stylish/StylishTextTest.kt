package com.codepotro.borno.feature.ime.stylish

import org.junit.Assert.assertEquals
import org.junit.Test

class StylishTextTest {
    @Test
    fun samplesLookAsRequested() {
        val expected = mapOf(
            StylishStyle.SANS_ITALIC to "𝘏𝘦𝘭𝘭𝘰",
            StylishStyle.BOLD to "𝐇𝐞𝐥𝐥𝐨",
            StylishStyle.BOLD_ITALIC to "𝑯𝒆𝒍𝒍𝒐",
            StylishStyle.SANS_BOLD to "𝗛𝗲𝗹𝗹𝗼",
            StylishStyle.SANS_BOLD_ITALIC to "𝙃𝙚𝙡𝙡𝙤",
            StylishStyle.BOLD_SCRIPT to "𝓗𝓮𝓵𝓵𝓸",
            StylishStyle.FRAKTUR to "ℌ𝔢𝔩𝔩𝔬",
            StylishStyle.BOLD_FRAKTUR to "𝕳𝖊𝖑𝖑𝖔",
            StylishStyle.DOUBLE_STRUCK to "ℍ𝕖𝕝𝕝𝕠",
            StylishStyle.MONOSPACE to "𝙷𝚎𝚕𝚕𝚘",
            StylishStyle.FULLWIDTH to "Ｈｅｌｌｏ",
            StylishStyle.SMALL_CAPS to "Hᴇʟʟᴏ",
            StylishStyle.CIRCLED to "Ⓗⓔⓛⓛⓞ",
            StylishStyle.NEGATIVE_CIRCLED to "🅗🅔🅛🅛🅞",
            StylishStyle.SQUARED to "🄷🄴🄻🄻🄾",
            StylishStyle.NEGATIVE_SQUARED to "🅷🅴🅻🅻🅾",
            StylishStyle.SUPERSCRIPT to "ᴴᵉˡˡᵒ",
            StylishStyle.UPSIDE_DOWN to "oןןǝH"
        )
        for ((style, text) in expected) assertEquals(style.label, text, style.apply("Hello"))
        assertEquals("ₕₑₗₗₒ", StylishStyle.SUBSCRIPT.apply("hello"))
    }

    @Test
    fun banglaDigitsSpacesEmojiAndPunctuationAreKept() {
        val other = "বাংলা ২০২৬ 123 😀 .,!?।"
        for (style in StylishStyle.values()) {
            val out = style.apply(other)
            assertEquals(style.label, if (style == StylishStyle.UPSIDE_DOWN) flipped(other) else other, out)
        }
    }

    @Test
    fun everyLetterGivesSomething() {
        val letters = ('a'..'z').joinToString("") + ('A'..'Z').joinToString("")
        for (style in StylishStyle.values()) for (c in letters) {
            assert(style.apply(c.toString()).isNotEmpty()) { "${style.label} $c" }
        }
    }

    /** Reversed by whole characters, so an emoji stays in one piece. */
    private fun flipped(text: String) = StringBuilder(text).reverse().toString()
}
