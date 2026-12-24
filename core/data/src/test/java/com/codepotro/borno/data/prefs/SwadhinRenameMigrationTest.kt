package com.codepotro.borno.data.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.codepotro.borno.common.model.LegacyLayoutIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwadhinRenameMigrationTest {
    private val primary = stringPreferencesKey("pref_primary_layout_id")
    private val enabled = stringSetPreferencesKey("pref_enabled_layout_ids")
    private val order = stringPreferencesKey("pref_enabled_layout_order")

    @Test
    fun oldLayoutIdsAndKeysMoveToTheNewNames() {
        val before = mutablePreferencesOf(
            primary to "bn_borno",
            enabled to setOf("en_qwerty", "bn_borno", "bn_borno_phonetic", "bn_avro"),
            order to "bn_borno,en_qwerty,bn_borno_phonetic",
            booleanPreferencesKey("pref_borno_remember_suggestion_choice") to false,
            booleanPreferencesKey("pref_extra_row_bn_borno_numbers") to true,
            booleanPreferencesKey("pref_extra_row_bn_borno_phonetic_numbers") to true,
            booleanPreferencesKey("pref_auto_capitalization") to true
        )
        assertTrue(SwadhinRenameMigration.needsRename(before))
        val after = SwadhinRenameMigration.rename(before)
        assertEquals("bn_swadhin", after[primary])
        // the original বর্ণ ফোনেটিক keeps its own id
        assertEquals(setOf("en_qwerty", "bn_swadhin", "bn_borno_phonetic", "bn_avro"), after[enabled])
        assertEquals("bn_swadhin,en_qwerty,bn_borno_phonetic", after[order])
        assertEquals(false, after[booleanPreferencesKey("pref_swadhin_remember_suggestion_choice")])
        assertNull(after[booleanPreferencesKey("pref_borno_remember_suggestion_choice")])
        assertEquals(true, after[booleanPreferencesKey("pref_extra_row_bn_swadhin_numbers")])
        assertNull(after[booleanPreferencesKey("pref_extra_row_bn_borno_numbers")])
        assertEquals(true, after[booleanPreferencesKey("pref_extra_row_bn_borno_phonetic_numbers")])
        assertEquals(true, after[booleanPreferencesKey("pref_auto_capitalization")])
        assertFalse(SwadhinRenameMigration.needsRename(after))
    }

    @Test
    fun alreadyMigratedSettingsAreLeftAlone() {
        val prefs = mutablePreferencesOf(primary to "bn_swadhin", enabled to setOf("en_qwerty", "bn_swadhin"))
        assertFalse(SwadhinRenameMigration.needsRename(prefs))
    }

    @Test
    fun newValueWinsIfBothKeysExist() {
        val before = mutablePreferencesOf(
            booleanPreferencesKey("pref_borno_remember_suggestion_choice") to true,
            booleanPreferencesKey("pref_swadhin_remember_suggestion_choice") to false
        )
        val after = SwadhinRenameMigration.rename(before)
        assertEquals(false, after[booleanPreferencesKey("pref_swadhin_remember_suggestion_choice")])
    }

    @Test
    fun legacyIdHelper() {
        assertEquals("bn_swadhin", LegacyLayoutIds.canonical("bn_borno"))
        assertEquals("bn_swadhin_symbols", LegacyLayoutIds.canonical("bn_borno_symbols"))
        assertEquals("bn_borno_phonetic", LegacyLayoutIds.canonical("bn_borno_phonetic"))
        assertEquals("bn_avro", LegacyLayoutIds.canonical("bn_avro"))
    }
}
