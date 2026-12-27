package com.codepotro.borno.feature.ime.stylish

/** Unicode look-alikes for the English letters A-Z and a-z. Everything else is left as it is. */
enum class StylishStyle(val label: String) {
    SANS_ITALIC("Sans Serif Italic"),
    BOLD("Bold"),
    BOLD_ITALIC("Bold Italic"),
    SANS_BOLD("Sans Serif Bold"),
    SANS_BOLD_ITALIC("Sans Serif Bold Italic"),
    SCRIPT("Script / Cursive"),
    BOLD_SCRIPT("Bold Script"),
    FRAKTUR("Fraktur"),
    BOLD_FRAKTUR("Bold Fraktur"),
    DOUBLE_STRUCK("Double Struck"),
    MONOSPACE("Monospace"),
    FULLWIDTH("Fullwidth"),
    SMALL_CAPS("Small Caps"),
    CIRCLED("Circled"),
    NEGATIVE_CIRCLED("Negative Circled"),
    SQUARED("Squared / Boxed"),
    NEGATIVE_SQUARED("Negative Squared"),
    SUPERSCRIPT("Superscript"),
    SUBSCRIPT("Subscript"),
    UPSIDE_DOWN("Upside Down"),
    ROMAN("Roman Numerals"),
    PARENTHESIZED("Parenthesized"),
    UNDERLINE("Underline"),
    DOUBLE_UNDERLINE("Double Underline"),
    STRIKETHROUGH("Strikethrough"),
    OVERLINE("Overline");

    fun apply(text: String): String {
        val out = StringBuilder()
        // upside-down text reads from the other end
        // (StringBuilder.reverse keeps emoji in one piece)
        for (c in if (this == UPSIDE_DOWN) StringBuilder(text).reverse().toString() else text) {
            if (c in 'a'..'z' || c in 'A'..'Z') out.append(letter(c)) else out.append(c)
        }
        return out.toString()
    }

    private fun letter(c: Char): String {
        val upper = c in 'A'..'Z'
        val i = if (upper) c - 'A' else c - 'a'

        fun run(capital: Int, small: Int) = codePoint((if (upper) capital else small) + i)

        return when (this) {
            SANS_ITALIC -> run(0x1D608, 0x1D622)
            BOLD -> run(0x1D400, 0x1D41A)
            BOLD_ITALIC -> run(0x1D468, 0x1D482)
            SANS_BOLD -> run(0x1D5D4, 0x1D5EE)
            SANS_BOLD_ITALIC -> run(0x1D63C, 0x1D656)
            // some letters were encoded earlier, outside the mathematical block
            SCRIPT -> SCRIPT_GAPS[c]?.let(::codePoint) ?: run(0x1D49C, 0x1D4B6)
            BOLD_SCRIPT -> run(0x1D4D0, 0x1D4EA)
            FRAKTUR -> FRAKTUR_GAPS[c]?.let(::codePoint) ?: run(0x1D504, 0x1D51E)
            BOLD_FRAKTUR -> run(0x1D56C, 0x1D586)
            DOUBLE_STRUCK -> DOUBLE_GAPS[c]?.let(::codePoint) ?: run(0x1D538, 0x1D552)
            MONOSPACE -> run(0x1D670, 0x1D68A)
            FULLWIDTH -> run(0xFF21, 0xFF41)
            SMALL_CAPS -> if (upper) c.toString() else SMALL[i]
            CIRCLED -> run(0x24B6, 0x24D0)
            NEGATIVE_CIRCLED -> run(0x1F150, 0x1F150)
            SQUARED -> run(0x1F130, 0x1F130)
            NEGATIVE_SQUARED -> run(0x1F170, 0x1F170)
            PARENTHESIZED -> run(0x1F110, 0x249C)
            SUPERSCRIPT -> (if (upper) SUPER_CAPITAL[i] else SUPER_SMALL[i]).ifEmpty { c.toString() }
            SUBSCRIPT -> SUB[i].ifEmpty { c.toString() }
            UPSIDE_DOWN -> if (upper) FLIP_CAPITAL[i] else FLIP_SMALL[i]
            ROMAN -> ROMAN_LETTERS[c.uppercaseChar()]?.let { codePoint(if (upper) it else it + 0x10) } ?: c.toString()
            UNDERLINE -> "$c\u0332"
            DOUBLE_UNDERLINE -> "$c\u0333"
            STRIKETHROUGH -> "$c\u0336"
            OVERLINE -> "$c\u0305"
        }
    }

    private companion object {
        fun codePoint(cp: Int): String = String(Character.toChars(cp))

        val SCRIPT_GAPS = mapOf(
            'B' to 0x212C, 'E' to 0x2130, 'F' to 0x2131, 'H' to 0x210B, 'I' to 0x2110, 'L' to 0x2112,
            'M' to 0x2133, 'R' to 0x211B, 'e' to 0x212F, 'g' to 0x210A, 'o' to 0x2134
        )
        val FRAKTUR_GAPS = mapOf('C' to 0x212D, 'H' to 0x210C, 'I' to 0x2111, 'R' to 0x211C, 'Z' to 0x2128)
        val DOUBLE_GAPS = mapOf(
            'C' to 0x2102, 'H' to 0x210D, 'N' to 0x2115, 'P' to 0x2119, 'Q' to 0x211A, 'R' to 0x211D, 'Z' to 0x2124
        )
        val ROMAN_LETTERS = mapOf(
            'I' to 0x2160, 'V' to 0x2164, 'X' to 0x2169, 'L' to 0x216C, 'C' to 0x216D, 'D' to 0x216E, 'M' to 0x216F
        )

        // a to z; an empty entry means Unicode has no such letter and the plain one is kept
        val SMALL = "ᴀ ʙ ᴄ ᴅ ᴇ ꜰ ɢ ʜ ɪ ᴊ ᴋ ʟ ᴍ ɴ ᴏ ᴘ ǫ ʀ ꜱ ᴛ ᴜ ᴠ ᴡ x ʏ ᴢ".split(" ")
        val SUPER_SMALL = "ᵃ ᵇ ᶜ ᵈ ᵉ ᶠ ᵍ ʰ ⁱ ʲ ᵏ ˡ ᵐ ⁿ ᵒ ᵖ - ʳ ˢ ᵗ ᵘ ᵛ ʷ ˣ ʸ ᶻ".split(" ").map { if (it == "-") "" else it }
        val SUPER_CAPITAL = "ᴬ ᴮ - ᴰ ᴱ - ᴳ ᴴ ᴵ ᴶ ᴷ ᴸ ᴹ ᴺ ᴼ ᴾ - ᴿ - ᵀ ᵁ ⱽ ᵂ - - -".split(" ").map { if (it == "-") "" else it }
        val SUB = "ₐ - - - ₑ - - ₕ ᵢ ⱼ ₖ ₗ ₘ ₙ ₒ ₚ - ᵣ ₛ ₜ ᵤ ᵥ - ₓ - -".split(" ").map { if (it == "-") "" else it }
        val FLIP_SMALL = "ɐ q ɔ p ǝ ɟ ƃ ɥ ᴉ ɾ ʞ ן ɯ u o d b ɹ s ʇ n ʌ ʍ x ʎ z".split(" ")
        val FLIP_CAPITAL = "∀ ᗺ Ɔ ᗡ Ǝ Ⅎ ⅁ H I ſ ʞ ˥ W N O Ԁ Ό ᴚ S ⊥ ∩ Λ M X ⅄ Z".split(" ")
    }
}
