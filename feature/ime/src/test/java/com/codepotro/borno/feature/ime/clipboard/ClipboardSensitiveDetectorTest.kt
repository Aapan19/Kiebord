package com.codepotro.borno.feature.ime.clipboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardSensitiveDetectorTest {

    // ---------- OTP detection ----------

    @Test
    fun isOtp_plainDigits4to8() {
        assertTrue(ClipboardSensitiveDetector.isOtp("1234"))
        assertTrue(ClipboardSensitiveDetector.isOtp("123456"))
        assertTrue(ClipboardSensitiveDetector.isOtp("12345678"))
    }

    @Test
    fun isOtp_tooShortOrTooLong() {
        assertFalse(ClipboardSensitiveDetector.isOtp("123"))
        assertFalse(ClipboardSensitiveDetector.isOtp("123456789"))
    }

    @Test
    fun isOtp_withContextWords() {
        assertTrue(ClipboardSensitiveDetector.isOtp("Your OTP is 123456"))
        assertTrue(ClipboardSensitiveDetector.isOtp("verification code: 4821"))
        assertTrue(ClipboardSensitiveDetector.isOtp("1234 is your pin"))
        assertTrue(ClipboardSensitiveDetector.isOtp("passcode 98765"))
    }

    @Test
    fun isOtp_nonNumeric() {
        assertFalse(ClipboardSensitiveDetector.isOtp("hello world"))
        assertFalse(ClipboardSensitiveDetector.isOtp("abc123"))
    }

    // ---------- Card number detection (Luhn) ----------

    @Test
    fun isCardNumber_validLuhn() {
        // Synthetic test card numbers that pass Luhn (not real cards)
        assertTrue(ClipboardSensitiveDetector.isCardNumber("4111111111111111")) // 16 digits, Luhn valid
        assertTrue(ClipboardSensitiveDetector.isCardNumber("5500005555555559")) // 16 digits, Luhn valid
        assertTrue(ClipboardSensitiveDetector.isCardNumber("4111 1111 1111 1111")) // with spaces
        assertTrue(ClipboardSensitiveDetector.isCardNumber("4111-1111-1111-1111")) // with dashes
    }

    @Test
    fun isCardNumber_invalidLuhn() {
        assertFalse(ClipboardSensitiveDetector.isCardNumber("4111111111111112")) // fails Luhn
        assertFalse(ClipboardSensitiveDetector.isCardNumber("1234567890123456")) // fails Luhn
    }

    @Test
    fun isCardNumber_wrongLength() {
        assertFalse(ClipboardSensitiveDetector.isCardNumber("411111111111")) // 12 digits, too short
        assertFalse(ClipboardSensitiveDetector.isCardNumber("41111111111111111111")) // 20 digits, too long
    }

    @Test
    fun isCardNumber_nonNumeric() {
        assertFalse(ClipboardSensitiveDetector.isCardNumber("4111a11111111111"))
        assertFalse(ClipboardSensitiveDetector.isCardNumber("hello world this is text"))
    }

    // ---------- Password-like detection ----------

    @Test
    fun isPasswordLike_mixedCaseDigitSymbol() {
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("MyP@ssw0rd!"))
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("Str0ng#Pass"))
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("C0mpl3x!Pass"))
    }

    @Test
    fun isPasswordLike_tokenPrefixes() {
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("sk-1234567890abcdefghij"))
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("api_token_abcdef1234567890"))
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("Bearer eyJhbGciOiJIUzI1NiI"))
        assertTrue(ClipboardSensitiveDetector.isPasswordLike("secret-key-abcdef1234567890"))
    }

    @Test
    fun isPasswordLike_tooShort() {
        assertFalse(ClipboardSensitiveDetector.isPasswordLike("short"))
        assertFalse(ClipboardSensitiveDetector.isPasswordLike("abc123"))
    }

    @Test
    fun isPasswordLike_simpleWords() {
        assertFalse(ClipboardSensitiveDetector.isPasswordLike("hello world"))
        assertFalse(ClipboardSensitiveDetector.isPasswordLike("this is a sentence"))
    }

    // ---------- Combined isSensitive ----------

    @Test
    fun isSensitive_combinesAllPatterns() {
        assertTrue(ClipboardSensitiveDetector.isSensitive("1234")) // OTP
        assertTrue(ClipboardSensitiveDetector.isSensitive("4111111111111111")) // card
        assertTrue(ClipboardSensitiveDetector.isSensitive("MyP@ssw0rd!")) // password
        assertTrue(ClipboardSensitiveDetector.isSensitive("sk-1234567890abcdefghij")) // token
    }

    @Test
    fun isSensitive_normalText() {
        assertFalse(ClipboardSensitiveDetector.isSensitive("hello world"))
        assertFalse(ClipboardSensitiveDetector.isSensitive("This is a normal sentence."))
        assertFalse(ClipboardSensitiveDetector.isSensitive("Call me at 555-0123"))
        assertFalse(ClipboardSensitiveDetector.isSensitive(""))
        assertFalse(ClipboardSensitiveDetector.isSensitive("   "))
    }

    // ---------- Luhn validation ----------

    @Test
    fun isLuhnValid_knownValidNumbers() {
        assertTrue(ClipboardSensitiveDetector.isLuhnValid("4111111111111111"))
        assertTrue(ClipboardSensitiveDetector.isLuhnValid("5500005555555559"))
        assertTrue(ClipboardSensitiveDetector.isLuhnValid("378282246310005")) // 15 digits (Amex test)
    }

    @Test
    fun isLuhnValid_knownInvalidNumbers() {
        assertFalse(ClipboardSensitiveDetector.isLuhnValid("4111111111111112"))
        assertFalse(ClipboardSensitiveDetector.isLuhnValid("1234567890123456"))
    }
}
