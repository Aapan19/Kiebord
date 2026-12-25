package com.codepotro.borno.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KiebordPreferencesTest {

    @Test
    fun testSuggestionBarModeDefaultsAndConstants() {
        val prefs = KiebordPreferences()
        assertEquals(KiebordPreferences.SUGGESTION_BAR_MODE_SCROLLABLE, prefs.suggestionBarMode)
        assertEquals("normal", KiebordPreferences.SUGGESTION_BAR_MODE_NORMAL)
        assertEquals("scrollable", KiebordPreferences.SUGGESTION_BAR_MODE_SCROLLABLE)

        val normalPrefs = prefs.copy(suggestionBarMode = KiebordPreferences.SUGGESTION_BAR_MODE_NORMAL)
        assertEquals(KiebordPreferences.SUGGESTION_BAR_MODE_NORMAL, normalPrefs.suggestionBarMode)
    }

    @Test
    fun testKeypressAndGlideDefaultsAreOff() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.vibrateOnKeypress)
        assertEquals(false, prefs.showKeyPopups)
        assertEquals(false, prefs.gestureTypingEnabled)
        assertEquals(false, prefs.multilingualTyping)
    }

    @Test
    fun testEmojiSuggestionsDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.emojiSuggestions)

        val disabledPrefs = prefs.copy(emojiSuggestions = false)
        assertEquals(false, disabledPrefs.emojiSuggestions)
    }

    @Test
    fun testPhoneticAutoCorrectDefault() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.phoneticAutoCorrect)

        val disabledPrefs = prefs.copy(phoneticAutoCorrect = false)
        assertEquals(false, disabledPrefs.phoneticAutoCorrect)
    }

    @Test
    fun testSwadhinRememberSuggestionChoiceDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.swadhinRememberSuggestionChoice)

        val enabledPrefs = prefs.copy(swadhinRememberSuggestionChoice = true)
        assertEquals(true, enabledPrefs.swadhinRememberSuggestionChoice)
    }

    @Test
    fun testRequestedPreferenceDefaultsAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.nextWordPrediction)
        assertEquals(false, prefs.hardwareKeyboardEnabled)

        val enabled = prefs.copy(
            nextWordPrediction = true,
            hardwareKeyboardEnabled = true
        )
        assertEquals(true, enabled.nextWordPrediction)
        assertEquals(true, enabled.hardwareKeyboardEnabled)
    }

    @Test
    fun testFastDeleteEnabledDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.fastDeleteEnabled)

        val disabledPrefs = prefs.copy(fastDeleteEnabled = false)
        assertEquals(false, disabledPrefs.fastDeleteEnabled)
    }

    @Test
    fun testShowGlobeKeyDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.showGlobeKey)

        val disabledPrefs = prefs.copy(showGlobeKey = false)
        assertEquals(false, disabledPrefs.showGlobeKey)
    }

    @Test
    fun testShowEmojiKeyDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.showEmojiKey)

        val enabledPrefs = prefs.copy(showEmojiKey = true)
        assertEquals(true, enabledPrefs.showEmojiKey)
    }

    @Test
    fun testAutoDeleteRecentClipsDefaultsAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.autoDeleteRecentClips)
        assertEquals(48, prefs.autoDeleteRecentClipsDurationHours)

        val updated = prefs.copy(autoDeleteRecentClips = true, autoDeleteRecentClipsDurationHours = 12)
        assertEquals(true, updated.autoDeleteRecentClips)
        assertEquals(12, updated.autoDeleteRecentClipsDurationHours)
    }

    @Test
    fun testAutoSpaceAfterSuggestionPerLanguage() {
        val prefs = KiebordPreferences(autoSpaceAfterSuggestion = true)
        assertEquals(true, prefs.isAutoSpaceAfterSuggestionEnabled("en"))
        assertEquals(true, prefs.isAutoSpaceAfterSuggestionEnabled("bn"))
        assertEquals(true, prefs.isAutoSpaceAfterSuggestionEnabled("tr"))

        val bnDisabled = prefs.copy(autoSpaceAfterSuggestionDisabledLanguages = setOf("bn"))
        assertEquals(true, bnDisabled.isAutoSpaceAfterSuggestionEnabled("en"))
        assertEquals(false, bnDisabled.isAutoSpaceAfterSuggestionEnabled("bn"))
        assertEquals(false, bnDisabled.isAutoSpaceAfterSuggestionEnabled("bn_swadhin"))
        assertEquals(true, bnDisabled.isAutoSpaceAfterSuggestionEnabled("tr"))

        val masterDisabled = bnDisabled.copy(autoSpaceAfterSuggestion = false)
        assertEquals(false, masterDisabled.isAutoSpaceAfterSuggestionEnabled("en"))
        assertEquals(false, masterDisabled.isAutoSpaceAfterSuggestionEnabled("bn"))
        assertEquals(false, masterDisabled.isAutoSpaceAfterSuggestionEnabled("tr"))
        assertEquals(true, masterDisabled.isAutoSpaceAfterSuggestionLanguageEnabled("en"))
        assertEquals(false, masterDisabled.isAutoSpaceAfterSuggestionLanguageEnabled("bn"))
    }

    @Test
    fun testSelectiveDeleteEnabledDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.selectiveDeleteEnabled)

        val disabledPrefs = prefs.copy(selectiveDeleteEnabled = false)
        assertEquals(false, disabledPrefs.selectiveDeleteEnabled)
    }

    @Test
    fun testLongPressPrimaryShortcutsEnabledDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(true, prefs.longPressPrimaryShortcutsEnabled)

        val disabledPrefs = prefs.copy(longPressPrimaryShortcutsEnabled = false)
        assertEquals(false, disabledPrefs.longPressPrimaryShortcutsEnabled)
    }

    @Test
    fun testLongPressPrimaryShortcutsSecondaryDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.longPressPrimaryShortcutsSecondary)

        val primaryPrefs = prefs.copy(longPressPrimaryShortcutsSecondary = false)
        assertEquals(false, primaryPrefs.longPressPrimaryShortcutsSecondary)
    }

    @Test
    fun testSpacebarSwipeModeDefaultsAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(KiebordPreferences.SPACEBAR_MODE_SWIPE_LAYOUT_HOLD_CURSOR, prefs.spacebarSwipeMode)

        val updated = prefs.copy(spacebarSwipeMode = KiebordPreferences.SPACEBAR_MODE_SWIPE_CURSOR_HOLD_LAYOUT)
        assertEquals(KiebordPreferences.SPACEBAR_MODE_SWIPE_CURSOR_HOLD_LAYOUT, updated.spacebarSwipeMode)
    }

    @Test
    fun testVolumeKeyGesturesDefaultsAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.volumeKeyGesturesEnabled)
        assertEquals(KiebordPreferences.VOLUME_ACTION_MOVE_CURSOR, prefs.volumeKeyGestureAction)

        val enabled = prefs.copy(
            volumeKeyGesturesEnabled = true,
            volumeKeyGestureAction = KiebordPreferences.VOLUME_ACTION_SWITCH_LAYOUT
        )
        assertEquals(true, enabled.volumeKeyGesturesEnabled)
        assertEquals(KiebordPreferences.VOLUME_ACTION_SWITCH_LAYOUT, enabled.volumeKeyGestureAction)
    }

    @Test
    fun testFloatingKeyboardPreferencesDefaultsAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.isFloatingMode)
        assertEquals(320.0f, prefs.floatingWidthPortraitDp, 0.01f)
        assertEquals(420.0f, prefs.floatingWidthLandscapeDp, 0.01f)
        assertEquals(1.0f, prefs.floatingHeightScalePortrait, 0.01f)
        assertEquals(0.95f, prefs.floatingHeightScaleLandscape, 0.01f)
        assertEquals(0.5f, prefs.floatingOffsetRatioXPortrait, 0.01f)
        assertEquals(0.7f, prefs.floatingOffsetRatioYPortrait, 0.01f)

        val updated = prefs.copy(
            isFloatingMode = true,
            floatingWidthPortraitDp = 300.0f,
            floatingHeightScalePortrait = 0.85f,
            floatingOffsetRatioXPortrait = 0.4f,
            floatingOffsetRatioYPortrait = 0.6f
        )
        assertEquals(true, updated.isFloatingMode)
        assertEquals(300.0f, updated.floatingWidthPortraitDp, 0.01f)
        assertEquals(0.85f, updated.floatingHeightScalePortrait, 0.01f)
        assertEquals(0.4f, updated.floatingOffsetRatioXPortrait, 0.01f)
        assertEquals(0.6f, updated.floatingOffsetRatioYPortrait, 0.01f)
    }

    @Test
    fun testShowEmojiRowDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(false, prefs.showEmojiRow)
        assertEquals(emptyList<String>(), prefs.recentEmojis)
        org.junit.Assert.assertTrue(
            "drawerTools must contain EMOJI_ROW_TOGGLE by default",
            prefs.drawerTools.contains("EMOJI_ROW_TOGGLE")
        )

        val updated = prefs.copy(
            showEmojiRow = true,
            recentEmojis = listOf("😊", "🔥")
        )
        assertEquals(true, updated.showEmojiRow)
        assertEquals(listOf("😊", "🔥"), updated.recentEmojis)
    }

    @Test
    fun testLearnedWordsMinOccurrencesDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertEquals(2, KiebordPreferences.DEFAULT_LEARNED_WORDS_MIN_OCCURRENCES)
        assertEquals(1, KiebordPreferences.MIN_LEARNED_WORDS_OCCURRENCES)
        assertEquals(5, KiebordPreferences.MAX_LEARNED_WORDS_OCCURRENCES)
        assertEquals(2, prefs.learnedWordsMinOccurrences)

        val stricter = prefs.copy(learnedWordsMinOccurrences = 4)
        assertEquals(4, stricter.learnedWordsMinOccurrences)

        val instant = prefs.copy(learnedWordsMinOccurrences = 1)
        assertEquals(1, instant.learnedWordsMinOccurrences)
    }

    @Test
    fun testQuickActionOverridesDefaultAndMutation() {
        val prefs = KiebordPreferences()
        assertTrue(prefs.quickActionOverrides.isEmpty())

        // Disable an action (null value)
        val disabled = prefs.copy(quickActionOverrides = mapOf("emoji" to null))
        assertEquals(1, disabled.quickActionOverrides.size)
        assertTrue(disabled.quickActionOverrides.containsKey("emoji"))
        assertNull(disabled.quickActionOverrides["emoji"])

        // Remap an action (string value)
        val remapped = prefs.copy(quickActionOverrides = mapOf("z" to "undo"))
        assertEquals("undo", remapped.quickActionOverrides["z"])

        // Multiple overrides
        val multi = prefs.copy(quickActionOverrides = mapOf(
            "emoji" to null,
            "z" to "undo",
            "settings" to "one_handed"
        ))
        assertEquals(3, multi.quickActionOverrides.size)
        assertNull(multi.quickActionOverrides["emoji"])
        assertEquals("undo", multi.quickActionOverrides["z"])
        assertEquals("one_handed", multi.quickActionOverrides["settings"])
    }
}
