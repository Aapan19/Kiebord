package com.codepotro.borno.feature.ime.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickActionResolverTest {

    @Test
    fun actionKeyFromString_knownActions() {
        assertEquals("emoji", QuickActionResolver.actionKeyFromString("ACTION_EMOJI"))
        assertEquals("emoji", QuickActionResolver.actionKeyFromString("action:emoji"))
        assertEquals("emoji", QuickActionResolver.actionKeyFromString("EMOJI"))
        assertEquals("undo", QuickActionResolver.actionKeyFromString("ACTION_UNDO"))
        assertEquals("undo", QuickActionResolver.actionKeyFromString("UNDO"))
        assertEquals("redo", QuickActionResolver.actionKeyFromString("ACTION_REDO"))
        assertEquals("settings", QuickActionResolver.actionKeyFromString("ACTION_SETTINGS"))
        assertEquals("one_handed", QuickActionResolver.actionKeyFromString("ACTION_ONE_HANDED"))
    }

    @Test
    fun actionKeyFromString_unknownAction() {
        assertNull(QuickActionResolver.actionKeyFromString("ACTION_CUT"))
        assertNull(QuickActionResolver.actionKeyFromString("hello"))
        assertNull(QuickActionResolver.actionKeyFromString("A"))
    }

    @Test
    fun actionStringFromKey_knownKeys() {
        assertEquals("ACTION_EMOJI", QuickActionResolver.actionStringFromKey("emoji"))
        assertEquals("ACTION_UNDO", QuickActionResolver.actionStringFromKey("undo"))
        assertEquals("ACTION_REDO", QuickActionResolver.actionStringFromKey("redo"))
        assertEquals("ACTION_SETTINGS", QuickActionResolver.actionStringFromKey("settings"))
        assertEquals("ACTION_ONE_HANDED", QuickActionResolver.actionStringFromKey("one_handed"))
    }

    @Test
    fun actionStringFromKey_unknownKey() {
        assertEquals("custom", QuickActionResolver.actionStringFromKey("custom"))
    }

    @Test
    fun resolve_noOverrides_returnsOriginal() {
        assertEquals("ACTION_UNDO", QuickActionResolver.resolve("ACTION_UNDO", emptyMap()))
        assertEquals("ACTION_EMOJI", QuickActionResolver.resolve("ACTION_EMOJI", emptyMap()))
    }

    @Test
    fun resolve_disabledAction_returnsNull() {
        val overrides = mapOf("undo" to null)
        assertNull(QuickActionResolver.resolve("ACTION_UNDO", overrides))
        // Other actions unaffected
        assertEquals("ACTION_REDO", QuickActionResolver.resolve("ACTION_REDO", overrides))
    }

    @Test
    fun resolve_remappedAction_returnsReplacement() {
        val overrides = mapOf("undo" to "redo")
        assertEquals("ACTION_REDO", QuickActionResolver.resolve("ACTION_UNDO", overrides))
    }

    @Test
    fun resolve_unknownAction_passthrough() {
        val overrides = mapOf("undo" to null)
        assertEquals("ACTION_CUT", QuickActionResolver.resolve("ACTION_CUT", overrides))
        assertEquals("hello", QuickActionResolver.resolve("hello", overrides))
    }

    @Test
    fun resolveList_filtersDisabled() {
        val items = listOf("ACTION_EMOJI", "ACTION_UNDO", "ACTION_REDO")
        val overrides = mapOf("undo" to null)
        val result = QuickActionResolver.resolveList(items, overrides)
        assertEquals(2, result.size)
        assertTrue(result.contains("ACTION_EMOJI"))
        assertTrue(result.contains("ACTION_REDO"))
        assertTrue(!result.contains("ACTION_UNDO"))
    }

    @Test
    fun resolveList_remapsActions() {
        val items = listOf("ACTION_UNDO", "ACTION_REDO")
        val overrides = mapOf("undo" to "redo", "redo" to "undo")
        val result = QuickActionResolver.resolveList(items, overrides)
        assertEquals(2, result.size)
        assertTrue(result.contains("ACTION_REDO"))
        assertTrue(result.contains("ACTION_UNDO"))
    }

    @Test
    fun resolveList_emptyOverrides_returnsOriginal() {
        val items = listOf("ACTION_EMOJI", "ACTION_UNDO")
        assertEquals(items, QuickActionResolver.resolveList(items, emptyMap()))
    }

    @Test
    fun resolveList_allDisabled_returnsEmpty() {
        val items = listOf("ACTION_UNDO", "ACTION_REDO")
        val overrides = mapOf("undo" to null, "redo" to null)
        val result = QuickActionResolver.resolveList(items, overrides)
        assertTrue(result.isEmpty())
    }
}
