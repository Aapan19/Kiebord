package com.codepotro.borno.feature.ime.clipboard

/**
 * Pattern-based detection of sensitive clipboard content.
 * Pure functions only — no network, no logging, no Android dependencies.
 * Used to decide whether copied text should be excluded from clipboard history.
 */
object ClipboardSensitiveDetector {

    // OTP: 4-8 digits, optionally with OTP context words nearby
    private val otpPattern = Regex("^\\b\\d{4,8}\\b$")
    private val otpContextPattern = Regex(
        "(?i)\\b(otp|one[- ]?time|verification|code|pin|passcode)\\b.*\\b\\d{4,8}\\b|\\b\\d{4,8}\\b.*\\b(otp|one[- ]?time|verification|code|pin|passcode)\\b"
    )

    // Password-like tokens: 8+ chars with mixed case, digits, and symbols
    private val passwordLikePattern = Regex(
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^a-zA-Z0-9\\s])[\\S]{8,}$"
    )

    // Common password/token prefixes
    private val tokenPrefixPattern = Regex(
        "(?i)^(sk|pk|api|token|secret|key|bearer|auth)[-_\\s].{16,}"
    )

    /**
     * Luhn checksum validation for card-number-shaped strings.
     * Accepts 13-19 digits, optionally with spaces or dashes as separators.
     */
    fun isLuhnValid(cardNumber: String): Boolean {
        val digits = cardNumber.filter { it.isDigit() }
        if (digits.length !in 13..19) return false

        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i].digitToInt()
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    /**
     * Card-number-shaped: 13-19 digits with optional space/dash separators.
     * Must pass Luhn checksum to be considered a real card number.
     */
    fun isCardNumber(text: String): Boolean {
        val cleaned = text.replace(" ", "").replace("-", "")
        if (cleaned.length !in 13..19 || !cleaned.all { it.isDigit() }) return false
        return isLuhnValid(cleaned)
    }

    /** True if the text looks like a password or secret token. */
    fun isPasswordLike(text: String): Boolean {
        if (text.length < 8) return false
        if (tokenPrefixPattern.containsMatchIn(text)) return true
        return passwordLikePattern.matches(text)
    }

    /** True if the text looks like an OTP (4-8 digits, optionally with OTP context). */
    fun isOtp(text: String): Boolean {
        val trimmed = text.trim()
        if (otpPattern.matches(trimmed)) return true
        return otpContextPattern.containsMatchIn(trimmed)
    }

    /**
     * True if the text should be excluded from clipboard history.
     * Checks all sensitive patterns. Does NOT log or transmit the text.
     */
    fun isSensitive(text: String): Boolean {
        if (text.isBlank()) return false
        val trimmed = text.trim()
        return isOtp(trimmed) || isCardNumber(trimmed) || isPasswordLike(trimmed)
    }
}
