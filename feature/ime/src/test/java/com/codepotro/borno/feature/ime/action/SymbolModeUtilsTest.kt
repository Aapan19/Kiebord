package com.codepotro.borno.feature.ime.action

import com.codepotro.borno.data.layout.PredefinedLayouts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolModeUtilsTest {

    @Test
    fun resolveActiveAlphaLayoutId_usesPrimaryAlphaOnSymbolsAndMoreSymbols() {
        assertEquals(
            "en_qwerty",
            SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
                layout = PredefinedLayouts.Symbols,
                primaryAlphaLayout = PredefinedLayouts.EnglishQwerty
            )
        )
        assertEquals(
            "en_qwerty",
            SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
                layout = PredefinedLayouts.SymbolsMore,
                primaryAlphaLayout = PredefinedLayouts.EnglishQwerty
            )
        )
        assertEquals(
            "bn_swadhin",
            SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
                layout = PredefinedLayouts.BengaliSwadhinSymbols,
                primaryAlphaLayout = PredefinedLayouts.BengaliSwadhin
            )
        )
        assertEquals(
            "bn_easy",
            SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
                layout = PredefinedLayouts.BengaliBornoEasySymbols,
                primaryAlphaLayout = PredefinedLayouts.BengaliBornoEasy
            )
        )
        assertEquals(
            "bn_avro",
            SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
                layout = PredefinedLayouts.NumberPadExtended,
                primaryAlphaLayout = PredefinedLayouts.BengaliAvro
            )
        )
    }

    @Test
    fun resolveEffectiveLayoutList_excludesSymbolIdsAndResolvesBothDirections() {
        val enabled = listOf("en_qwerty", "bn_swadhin")
        val alphaId = SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
            layout = PredefinedLayouts.Symbols,
            primaryAlphaLayout = PredefinedLayouts.EnglishQwerty
        )
        val effective = SpacebarLayoutSwipeHelper.resolveEffectiveLayoutList(enabled, alphaId)
        assertEquals(listOf("en_qwerty", "bn_swadhin"), effective)
        assertEquals(0, SpacebarLayoutSwipeHelper.resolveCurrentIndex(effective, alphaId))

        assertEquals(
            "bn_swadhin",
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, 80f, 56f)
        )
        assertEquals(
            "bn_swadhin",
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, -80f, 56f)
        )
        assertNull(
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, 30f, 56f)
        )
    }

    @Test
    fun resolveSwipeTargetLayoutId_cyclesCorrectlyWithThreeLayoutsInSymbols() {
        val enabled = listOf("en_qwerty", "bn_swadhin", "bn_avro")
        val alphaId = SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
            layout = PredefinedLayouts.BengaliSwadhinSymbols,
            primaryAlphaLayout = PredefinedLayouts.BengaliSwadhin
        )
        val effective = SpacebarLayoutSwipeHelper.resolveEffectiveLayoutList(enabled, alphaId)
        assertEquals(listOf("en_qwerty", "bn_swadhin", "bn_avro"), effective)
        assertEquals(1, SpacebarLayoutSwipeHelper.resolveCurrentIndex(effective, alphaId))

        assertEquals(
            "bn_avro",
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, 60f, 56f)
        )
        assertEquals(
            "en_qwerty",
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, -60f, 56f)
        )
    }

    @Test
    fun resolveEffectiveLayoutList_singleEnabledLayoutNeverAppendsSymbols() {
        val enabled = listOf("en_qwerty")
        val alphaId = SpacebarLayoutSwipeHelper.resolveActiveAlphaLayoutId(
            layout = PredefinedLayouts.Symbols,
            primaryAlphaLayout = PredefinedLayouts.EnglishQwerty
        )
        val effective = SpacebarLayoutSwipeHelper.resolveEffectiveLayoutList(enabled, alphaId)
        assertEquals(listOf("en_qwerty"), effective)
        assertNull(
            SpacebarLayoutSwipeHelper.resolveSwipeTargetLayoutId(effective, alphaId, 100f, 56f)
        )
    }

    @Test
    fun spaceImmediatelyAfterEnteringSymbolsDoesNotReturn() {
        val state = SymbolModeAutoReturnState()
        state.onEnterSymbolsMode()
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))
    }

    @Test
    fun typingNumberOrSymbolThenSpaceReturnsToAlpha() {
        val state = SymbolModeAutoReturnState()
        state.onEnterSymbolsMode()

        state.onCharacterTyped(isInSymbolsPage = true, committedText = "5")
        assertTrue(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onExitSymbolsMode()
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onCharacterTyped(isInSymbolsPage = true, committedText = "৫")
        assertTrue(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onExitSymbolsMode()
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "৳")
        assertTrue(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onExitSymbolsMode()
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "\u200C")
        assertTrue(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))
    }

    @Test
    fun whitespaceCharacterDoesNotTriggerReturn() {
        val state = SymbolModeAutoReturnState()
        state.onEnterSymbolsMode()
        state.onCharacterTyped(isInSymbolsPage = true, committedText = " ")
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "")
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))
    }

    @Test
    fun backspaceBehaviorWithTypedSymbols() {
        val state = SymbolModeAutoReturnState()
        state.onEnterSymbolsMode()
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "1")
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "2")
        state.onDelete(isInSymbolsPage = true)
        assertTrue(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onDelete(isInSymbolsPage = true)
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))

        state.onDelete(isInSymbolsPage = true)
        assertEquals(0, state.typedCount)
    }

    @Test
    fun bulkDeleteResetsTypedCount() {
        val state = SymbolModeAutoReturnState()
        state.onEnterSymbolsMode()
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "1")
        state.onCharacterTyped(isInSymbolsPage = true, committedText = "0")
        state.onBulkDelete()
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = true))
    }

    @Test
    fun nonSymbolsLayoutNeverTriggersReturn() {
        val state = SymbolModeAutoReturnState()
        state.onCharacterTyped(isInSymbolsPage = false, committedText = "1")
        assertFalse(state.shouldReturnToAlphaOnSpace(isInSymbolsPage = false))
    }
}
