package com.codepotro.borno.common.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyDefTest {

    @Test
    fun flickUp_filtersOutActionTokens() {
        val key = KeyDef(
            label = "ঁ",
            shiftedLabel = "ঃ",
            flickUp = "ঃ",
            shiftedFlickUp = "",
            moreKeys = listOf("ঃ", "ACTION_SELECT_ALL"),
            shiftedMoreKeys = listOf("ACTION_SELECT_ALL")
        )

        assertEquals("ঃ", key.flickUp(ShiftState.UNSHIFTED))
        assertNull(key.flickUp(ShiftState.ONE_SHOT))
        assertNull(key.flickUp(ShiftState.CAPS_LOCK))
    }

    @Test
    fun flickUp_returnsShiftedMoreKeysFirstNonActionWhenShiftedFlickUpNull() {
        val keyWithActionFirst = KeyDef(
            label = "a",
            shiftedLabel = "A",
            shiftedMoreKeys = listOf("ACTION_SELECT_ALL", "Ä")
        )

        assertEquals("Ä", keyWithActionFirst.flickUp(ShiftState.ONE_SHOT))

        val keyWithOnlyAction = KeyDef(
            label = "b",
            shiftedLabel = "B",
            shiftedMoreKeys = listOf("ACTION_SELECT_ALL")
        )

        assertNull(keyWithOnlyAction.flickUp(ShiftState.ONE_SHOT))
    }

    @Test
    fun flickUp_returnsExplicitShiftedFlickUp() {
        val key = KeyDef(
            label = "ক",
            shiftedLabel = "খ",
            flickUp = "খ",
            shiftedFlickUp = "ক"
        )

        assertEquals("খ", key.flickUp(ShiftState.UNSHIFTED))
        assertEquals("ক", key.flickUp(ShiftState.ONE_SHOT))
        assertEquals("ক", key.flickUp(ShiftState.CAPS_LOCK))
    }

    @Test
    fun hasShiftKey_detectsPresenceOfShiftKey() {
        val layoutWithShift = KeyboardLayoutDef(
            id = "with_shift",
            rows = listOf(
                KeyRow(listOf(KeyDef(label = "a"))),
                KeyRow(listOf(KeyDef(type = KeyType.SHIFT), KeyDef(label = "z")))
            )
        )
        val layoutWithoutShift = KeyboardLayoutDef(
            id = "without_shift",
            rows = listOf(
                KeyRow(listOf(KeyDef(label = "q"))),
                KeyRow(listOf(KeyDef(label = "a"), KeyDef(label = "z")))
            )
        )

        org.junit.Assert.assertTrue(layoutWithShift.hasShiftKey())
        org.junit.Assert.assertFalse(layoutWithoutShift.hasShiftKey())
    }

    @Test
    fun moreKeys_filtersPrimaryShortcutsWhenDisabled() {
        val zKey = KeyDef(
            label = "z",
            shiftedLabel = "Z",
            moreKeys = listOf("ACTION_SELECT_ALL", "*")
        )
        assertEquals(listOf("ACTION_SELECT_ALL", "*"), zKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = true))
        assertEquals(listOf("*"), zKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = false))

        val cKey = KeyDef(
            label = "c",
            shiftedLabel = "C",
            moreKeys = listOf("ACTION_COPY", "'", "ç"),
            shiftedMoreKeys = listOf("action:cut", "ACTION_PASTE", "ACTION_UNDO", "ACTION_REDO")
        )
        assertEquals(listOf("'", "ç"), cKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = false))
        assertEquals(emptyList<String>(), cKey.moreKeys(ShiftState.ONE_SHOT, includePrimaryShortcuts = false))

        val commaKey = KeyDef(
            label = ",",
            moreKeys = listOf("ACTION_SETTINGS", "ACTION_ONE_HANDED")
        )
        assertEquals(
            listOf("ACTION_SETTINGS", "ACTION_ONE_HANDED"),
            commaKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = false)
        )

        val enterKey = KeyDef(
            type = KeyType.ACTION,
            icon = "enter",
            moreKeys = listOf("ACTION_EMOJI")
        )
        assertEquals(
            listOf("ACTION_EMOJI", "ACTION_NEW_LINE"),
            enterKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = false)
        )
    }

    @Test
    fun moreKeys_demotesPrimaryShortcutsWhenSecondaryEnabled() {
        val zKey = KeyDef(
            label = "z",
            shiftedLabel = "Z",
            moreKeys = listOf("ACTION_SELECT_ALL", "*")
        )
        assertEquals(
            listOf("*", "ACTION_SELECT_ALL"),
            zKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = true, primaryShortcutsSecondary = true)
        )
        assertEquals(
            listOf("*"),
            zKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = false, primaryShortcutsSecondary = true)
        )

        val cKey = KeyDef(
            label = "c",
            shiftedLabel = "C",
            moreKeys = listOf("ACTION_COPY", "'", "ç"),
            shiftedMoreKeys = listOf("ACTION_COPY")
        )
        val cSecondary = cKey.moreKeys(
            ShiftState.UNSHIFTED,
            includePrimaryShortcuts = true,
            primaryShortcutsSecondary = true
        )
        assertEquals(listOf("'", "ACTION_COPY", "ç"), cSecondary)
        // Re-applying preference (e.g. when opening MoreKeys popup) must stay idempotent
        assertEquals(
            listOf("'", "ACTION_COPY", "ç"),
            KeyDef.applyPrimaryShortcutPreference(
                items = cSecondary,
                includePrimaryShortcuts = true,
                primaryShortcutsSecondary = true
            )
        )
        // Shortcut-only key stays unchanged when shortcuts are enabled
        assertEquals(
            listOf("ACTION_COPY"),
            cKey.moreKeys(ShiftState.ONE_SHOT, includePrimaryShortcuts = true, primaryShortcutsSecondary = true)
        )
        // Multi-item keys where the shortcut was already non-leading stay unchanged
        val conjunctKey = KeyDef(
            label = "স",
            moreKeys = listOf("স্ত", "স্থ", "স্প", "ACTION_SELECT_ALL")
        )
        assertEquals(
            listOf("স্ত", "স্থ", "স্প", "ACTION_SELECT_ALL"),
            conjunctKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = true, primaryShortcutsSecondary = true)
        )

        val commaKey = KeyDef(
            label = ",",
            moreKeys = listOf("ACTION_SETTINGS", "ACTION_ONE_HANDED")
        )
        assertEquals(
            listOf("ACTION_SETTINGS", "ACTION_ONE_HANDED"),
            commaKey.moreKeys(ShiftState.UNSHIFTED, includePrimaryShortcuts = true, primaryShortcutsSecondary = true)
        )
    }

    @Test
    fun resolveCoreRowsForAlpha_replacesEnQwertyTopRowDigitHintsWithSymbolsWhenNumberRowEnabled() {
        val layout = KeyboardLayoutDef(
            id = "en_qwerty",
            name = "English (QWERTY)",
            language = "en",
            rows = listOf(
                KeyRow(
                    listOf(
                        KeyDef("q", "Q", flickUp = "1", moreKeys = listOf("1")),
                        KeyDef("w", "W", flickUp = "2", moreKeys = listOf("2")),
                        KeyDef("e", "E", flickUp = "3", moreKeys = listOf("3", "é", "è")),
                        KeyDef("r", "R", flickUp = "4", moreKeys = listOf("4")),
                        KeyDef("t", "T", flickUp = "5", moreKeys = listOf("5")),
                        KeyDef("y", "Y", flickUp = "6", moreKeys = listOf("6")),
                        KeyDef("u", "U", flickUp = "7", moreKeys = listOf("7", "ú", "ù")),
                        KeyDef("i", "I", flickUp = "8", moreKeys = listOf("8", "í", "ì")),
                        KeyDef("o", "O", flickUp = "9", moreKeys = listOf("9", "ó", "ò")),
                        KeyDef("p", "P", flickUp = "0", moreKeys = listOf("0"))
                    )
                ),
                KeyRow(
                    listOf(
                        KeyDef("a", "A", flickUp = "@", moreKeys = listOf("@")),
                        KeyDef("f", "F", flickUp = "%", moreKeys = listOf("%"))
                    )
                )
            )
        )

        val withoutNumRow = layout.resolveCoreRowsForAlpha(showNumberRow = false)
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), withoutNumRow[0].keys.map { it.flickUp })
        assertEquals(listOf("3", "é", "è"), withoutNumRow[0].keys[2].moreKeys)

        val withNumRow = layout.resolveCoreRowsForAlpha(showNumberRow = true)
        val expectedSymbols = listOf("%", "\\", "|", "=", "[", "]", "<", ">", "{", "}")
        assertEquals(expectedSymbols, withNumRow[0].keys.map { it.flickUp(ShiftState.UNSHIFTED) })
        assertEquals(expectedSymbols, withNumRow[0].keys.map { it.flickUp(ShiftState.ONE_SHOT) })
        assertEquals(listOf("%"), withNumRow[0].keys[0].moreKeys)
        assertEquals(listOf("\\"), withNumRow[0].keys[1].moreKeys)
        assertEquals(listOf("|", "é", "è"), withNumRow[0].keys[2].moreKeys)
        assertEquals(listOf("<", "ú", "ù"), withNumRow[0].keys[6].moreKeys)
        assertEquals(listOf(">", "í", "ì"), withNumRow[0].keys[7].moreKeys)
        assertEquals(listOf("{", "ó", "ò"), withNumRow[0].keys[8].moreKeys)
        assertEquals(listOf("}"), withNumRow[0].keys[9].moreKeys)

        assertEquals(layout.rows[1], withNumRow[1])
    }

    @Test
    fun resolveCoreRowsForAlpha_doesNotModifyNonEnQwertyLayouts() {
        val otherQwerty = KeyboardLayoutDef(
            id = "bn_swadhin",
            name = "Borno Phonetic",
            language = "bn",
            rows = listOf(
                KeyRow(
                    listOf(
                        KeyDef("q", "Q", flickUp = "1", moreKeys = listOf("১", "1")),
                        KeyDef("w", "W", flickUp = "2", moreKeys = listOf("২", "2")),
                        KeyDef("e", "E", flickUp = "3", moreKeys = listOf("৩", "3")),
                        KeyDef("r", "R", flickUp = "4", moreKeys = listOf("৪", "4")),
                        KeyDef("t", "T", flickUp = "5", moreKeys = listOf("ৎ", "৫", "5")),
                        KeyDef("y", "Y", flickUp = "6", moreKeys = listOf("`", "৬", "6")),
                        KeyDef("u", "U", flickUp = "7", moreKeys = listOf("৭", "7")),
                        KeyDef("i", "I", flickUp = "8", moreKeys = listOf("৮", "8")),
                        KeyDef("o", "O", flickUp = "9", moreKeys = listOf("৯", "9")),
                        KeyDef("p", "P", flickUp = "0", moreKeys = listOf("০", "0"))
                    )
                )
            )
        )

        val resolved = otherQwerty.resolveCoreRowsForAlpha(showNumberRow = true)
        assertEquals(otherQwerty.rows, resolved)
    }
}

