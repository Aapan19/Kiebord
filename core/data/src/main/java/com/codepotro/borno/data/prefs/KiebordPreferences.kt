package com.codepotro.borno.data.prefs

/**
 * Immutable snapshot of all user-configurable settings and preferences for Kiebord.
 */
data class KiebordPreferences(
    // Appearance & Theming
    val theme: String = THEME_DEFAULT_DARK,
    val keyboardHeightScale: Float = 1.0f,
    val keyboardHeightScaleLandscape: Float = 1.0f,
    val chinPaddingPortraitDp: Float = 22.0f,
    val chinPaddingLandscapeDp: Float = 8.0f,
    val horizontalMarginPortraitDp: Float = 0.0f,
    val horizontalMarginLandscapeDp: Float = 0.0f,
    val showNumberRow: Boolean = false,
    val showKeyBorders: Boolean = true,
    val showKeyShadows: Boolean = true,
    val showKeyPopups: Boolean = false,
    val showSecondaryKeys: Boolean = true,
    val showGlobeKey: Boolean = true,
    val showEmojiKey: Boolean = false,
    val showEmojiRow: Boolean = false,
    val recentEmojis: List<String> = emptyList(),
    /** 0..5, default 2. Smaller steps show more, smaller emoji per row; larger steps fewer, bigger ones. */
    val emojiSizeStep: Int = DEFAULT_EMOJI_SIZE_STEP,
    val suggestionFont: String = DEFAULT_SUGGESTION_FONT,
    val suggestionSizeStep: Int = DEFAULT_SUGGESTION_SIZE_STEP,
    /** Whether the chosen suggestion font is used for the letters on the keys too. */
    val fontOnKeys: Boolean = false,
    /** Show the last used emoji in the toolbar while the symbols keyboard (?123) is open. */
    val emojiInSymbols: Boolean = true,
    /** Two halves with a gap, on wide screens only. */
    val splitKeyboard: Boolean = false,
    /** 0 = small gap, 1 = medium, 2 = large. */
    val splitGapStep: Int = 1,

    // Preferences & Haptics
    val vibrateOnKeypress: Boolean = false,
    val vibrationType: String = VIBRATION_TYPE_HAPTIC,
    val vibrationStrength: Int = 50, // 0 - 100%
    val soundOnKeypress: Boolean = false,
    val soundVolume: Int = 100, // 1 - 100%
    val longPressDelayMs: Int = 300, // 100 - 600 ms
    val longPressPrimaryShortcutsEnabled: Boolean = true,
    val longPressPrimaryShortcutsSecondary: Boolean = false,
    val cursorTrackpadEnabled: Boolean = true,
    val spacebarSwipeMode: String = SPACEBAR_MODE_SWIPE_LAYOUT_HOLD_CURSOR,
    val oneHandedMode: String = ONE_HANDED_OFF,
    val isFloatingMode: Boolean = false,
    val floatingWidthPortraitDp: Float = 320.0f,
    val floatingWidthLandscapeDp: Float = 420.0f,
    val floatingHeightScalePortrait: Float = 1.0f,
    val floatingHeightScaleLandscape: Float = 0.95f,
    val floatingOffsetRatioXPortrait: Float = 0.5f,
    val floatingOffsetRatioYPortrait: Float = 0.7f,
    val floatingOffsetRatioXLandscape: Float = 0.5f,
    val floatingOffsetRatioYLandscape: Float = 0.7f,
    val longPressDeleteEnabled: Boolean = true,
    val selectiveDeleteEnabled: Boolean = true,
    val selectiveDeleteMode: String = DELETE_MODE_WORD,
    val fastDeleteEnabled: Boolean = true,
    val volumeKeyGesturesEnabled: Boolean = false,
    val volumeKeyGestureAction: String = VOLUME_ACTION_MOVE_CURSOR,

    // Keyboard Layouts
    val primaryLayoutId: String = LAYOUT_EN_QWERTY,
    val enabledLayoutIds: Set<String> = linkedSetOf(
        LAYOUT_EN_QWERTY,
        LAYOUT_BN_SWADHIN
    ),

    // Corrections & Suggestions
    val suggestionsEnabled: Boolean = true,
    val nextWordPrediction: Boolean = false,
    val phoneticAutoCorrect: Boolean = true,
    val undoCorrectionOnBackspace: Boolean = true,
    val multilingualTyping: Boolean = false,
    val animationsEnabled: Boolean = true,
    val bengaliSmartPhonetic: Boolean = true,
    val bengaliShowRawInputCandidate: Boolean = true,
    val swadhinRememberSuggestionChoice: Boolean = true,
    val learnedWordsEnabled: Boolean = true,
    val learnedWordsMinOccurrences: Int = DEFAULT_LEARNED_WORDS_MIN_OCCURRENCES,
    val gestureTypingEnabled: Boolean = false,
    val showGestureTrail: Boolean = true,
    val autoCapitalization: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val autoSpaceAfterSuggestion: Boolean = true,
    val autoSpaceAfterSuggestionDisabledLanguages: Set<String> = emptySet(),
    val autoSpaceAfterPunctuation: Boolean = false,
    val removeSpaceBeforePunctuation: Boolean = false,
    val traditionalMode: Boolean = false,
    val suggestionBarMode: String = SUGGESTION_BAR_MODE_SCROLLABLE,
    val emojiSuggestions: Boolean = true,

    // Toolbar rearrangement persistence
    val pinnedTools: List<String> = listOf("EMOJI", "TEXT_EDIT", "NUMBER_PAD", "CLIPBOARD", "SETTINGS"),
    val drawerTools: List<String> = listOf("RESIZER", "FLOATING", "NUMBER_ROW_TOGGLE", "SECONDARY_KEYS_TOGGLE", "KEY_POPUP_TOGGLE", "ONE_HANDED", "THEME_TOGGLE", "TRADITIONAL_MODE", "UNDO", "REDO", "EMOJI_ROW_TOGGLE", "SPLIT_KEYBOARD", "STICKERS", "STYLISH_TEXT"),

    // Voice Typing
    val voiceTypingEnabled: Boolean = true,
    val voiceSpokenPunctuation: Boolean = true,
    val voiceOfflineLanguage: String = "",
    val voiceAutoPunctuation: Boolean = false,
    val voiceTypingProvider: String = VOICE_PROVIDER_GOOGLE,

    val autoDeleteRecentClips: Boolean = true,
    val autoDeleteRecentClipsDurationHours: Int = 48,

    // Layout-specific dynamic extra row overrides ("${layoutId}_${rowId}" -> Boolean)
    val extraRowOverrides: Map<String, Boolean> = emptyMap(),

    // Physical / Hardware Keyboard
    val hardwareKeyboardEnabled: Boolean = false,
    val hardwareShowToolbar: Boolean = true,
    val hardwareShowOnScreenKeyboard: Boolean = false,
    val hardwareLayoutSwitchShortcut: String = HW_SHORTCUT_CTRL_SPACE,
    val hardwareBanglaDigits: Boolean = true,
    val hardwareEnglishCompose: Boolean = true,
    val hardwareCandidateSelection: Boolean = true,
    val hardwareDoubleSpacePeriod: Boolean = true,

    // Onboarding / Setup status
    val setupCompleted: Boolean = false
) {
    /** Multiplier applied to emoji size (and, in the emoji panel, the number per row is divided by it). */
    val suggestionSizeScale: Float
        get() = SUGGESTION_SIZE_SCALES[suggestionSizeStep.coerceIn(0, SUGGESTION_SIZE_SCALES.lastIndex)]

    val emojiSizeScale: Float
        get() = EMOJI_SIZE_SCALES[emojiSizeStep.coerceIn(0, EMOJI_SIZE_SCALES.lastIndex)]

    fun isExtraRowEnabled(layoutId: String, rowId: String, default: Boolean = true): Boolean {
        return extraRowOverrides["${layoutId}_${rowId}"] ?: default
    }

    fun isAutoSpaceAfterSuggestionLanguageEnabled(languageCode: String): Boolean {
        val lang = when {
            languageCode.startsWith("bn") -> "bn"
            languageCode.startsWith("en") -> "en"
            else -> languageCode.lowercase().trim()
        }
        return lang !in autoSpaceAfterSuggestionDisabledLanguages
    }

    fun isAutoSpaceAfterSuggestionEnabled(languageCode: String): Boolean {
        if (!autoSpaceAfterSuggestion) return false
        return isAutoSpaceAfterSuggestionLanguageEnabled(languageCode)
    }

    companion object {
        const val DEFAULT_SUGGESTION_FONT = "default"
        const val DEFAULT_SUGGESTION_SIZE_STEP = 2
        val SUGGESTION_SIZE_SCALES = floatArrayOf(0.85f, 0.92f, 1.0f, 1.1f, 1.2f, 1.3f)
        const val DEFAULT_EMOJI_SIZE_STEP = 2
        val EMOJI_SIZE_SCALES = floatArrayOf(0.8f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f)

        const val VOICE_PROVIDER_GOOGLE = "google"
        const val VOICE_PROVIDER_OFFLINE = "tinyasr"

        const val THEME_DEFAULT_DARK = "default_dark"
        const val THEME_AMOLED_BLACK = "amoled_black"
        const val THEME_TOKYO_NIGHT = "tokyo_night"
        const val THEME_NORD = "nord"
        const val THEME_DEFAULT_LIGHT = "default_light"
        const val THEME_ADAPTIVE = "dynamic_adaptive"
        const val THEME_ADAPTIVE_STROKED = "dynamic_adaptive_stroked"

        fun isAdaptiveTheme(themeId: String): Boolean {
            return themeId == THEME_ADAPTIVE || themeId == THEME_ADAPTIVE_STROKED || themeId == "dynamic_adaptive_light_keys"
        }

        const val ONE_HANDED_OFF = "off"
        const val ONE_HANDED_LEFT = "left"
        const val ONE_HANDED_RIGHT = "right"

        const val DELETE_MODE_WORD = "word"
        const val DELETE_MODE_CHARACTER = "character"

        const val SPACEBAR_MODE_SWIPE_LAYOUT_HOLD_CURSOR = "swipe_layout_hold_cursor"
        const val SPACEBAR_MODE_SWIPE_CURSOR_HOLD_LAYOUT = "swipe_cursor_hold_layout"

        const val VOLUME_ACTION_MOVE_CURSOR = "move_cursor"
        const val VOLUME_ACTION_SWITCH_LAYOUT = "switch_layout"

        const val VIBRATION_TYPE_HAPTIC = "haptic"
        const val VIBRATION_TYPE_VIBRATION = "vibration"

        const val SUGGESTION_BAR_MODE_NORMAL = "normal"
        const val SUGGESTION_BAR_MODE_SCROLLABLE = "scrollable"

        const val MIN_LEARNED_WORDS_OCCURRENCES = 1
        const val MAX_LEARNED_WORDS_OCCURRENCES = 5
        const val DEFAULT_LEARNED_WORDS_MIN_OCCURRENCES = 2

        const val LAYOUT_EN_QWERTY = "en_qwerty"
        const val LAYOUT_BN_SWADHIN = "bn_swadhin"
        const val LAYOUT_BN_BORNO_PHONETIC = "bn_borno_phonetic" // original upstream বর্ণ ফোনেটিক
        const val LAYOUT_BN_AVRO = "bn_avro"
        const val LAYOUT_BN_PROBHAT = "bn_probhat"
        const val LAYOUT_BN_NATIONAL = "bn_national"
        const val LAYOUT_BN_EASY = "bn_easy"
        const val LAYOUT_AR_ARABIC = "ar_arabic"

        const val HW_SHORTCUT_CTRL_SPACE = "ctrl_space"
        const val HW_SHORTCUT_SHIFT_SPACE = "shift_space"
        const val HW_SHORTCUT_ALT_SHIFT = "alt_shift"
        const val HW_SHORTCUT_META_SPACE = "meta_space"
    }
}
