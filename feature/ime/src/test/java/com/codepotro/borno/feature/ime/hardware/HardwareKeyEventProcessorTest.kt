package com.codepotro.borno.feature.ime.hardware

import android.view.KeyCharacterMap
import android.view.KeyEvent
import com.codepotro.borno.common.model.KeyboardLayoutDef
import com.codepotro.borno.data.layout.PredefinedLayouts
import com.codepotro.borno.feature.ime.translit.BengaliBstiEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareKeyEventProcessorTest {

    private class FakeHost(
        override var activeLayout: KeyboardLayoutDef = PredefinedLayouts.BengaliSwadhin,
        override var isTransliterationLayout: Boolean = true,
        override var isM17nLayout: Boolean = false
    ) : HardwareImeHost {
        override var isComposing: Boolean = false
        var passwordOrNull: Boolean = false
        var directCommit: Boolean = false
        var precededByDigit: Boolean = false

        val typedChars = mutableListOf<String>()
        var spacesHandled = 0
        var backspacesHandled = 0
        var finishComposingCalls = 0
        var switchLayoutCalls = 0

        override fun isPasswordOrNullInput(): Boolean = passwordOrNull
        override fun isDirectCommitEditor(): Boolean = directCommit
        override fun isPrecededByDigit(): Boolean = precededByDigit

        override fun handleHardwareCharacter(text: String) {
            typedChars.add(text)
            isComposing = true
        }

        override fun handleHardwareSpace() {
            spacesHandled++
            isComposing = false
        }

        override fun handleHardwareBackspace(): Boolean {
            backspacesHandled++
            return true
        }

        override fun finishComposing() {
            finishComposingCalls++
            isComposing = false
        }

        override fun switchLayoutNext() {
            switchLayoutCalls++
        }
    }

    private fun key(
        keyCode: Int,
        char: Char = '\u0000',
        charNoCaps: Char = char,
        deviceId: Int = 3,
        repeatCount: Int = 0,
        shift: Boolean = false,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
        capsLock: Boolean = false
    ) = HardwareKeyInput(
        keyCode = keyCode,
        deviceId = deviceId,
        repeatCount = repeatCount,
        isShiftPressed = shift,
        isCtrlPressed = ctrl,
        isAltPressed = alt,
        isMetaPressed = meta,
        isCapsLockOn = capsLock,
        unicodeChar = char.code,
        unicodeCharNoCapsLock = charNoCaps.code
    )

    @Test
    fun ignoresVirtualKeyboardAndPasswordFields() {
        val host = FakeHost()
        val processor = HardwareKeyEventProcessor(host)

        val virtualEvent = key(KeyEvent.KEYCODE_A, 'a', deviceId = KeyCharacterMap.VIRTUAL_KEYBOARD)
        assertFalse(processor.onKeyDown(virtualEvent))
        assertFalse(processor.onKeyUp(virtualEvent))

        host.passwordOrNull = true
        assertFalse(processor.onKeyDown(key(KeyEvent.KEYCODE_A, 'a')))
        assertTrue(host.typedChars.isEmpty())
    }

    @Test
    fun pairsConsumedKeyDownAndKeyUp() {
        val host = FakeHost()
        val processor = HardwareKeyEventProcessor(host)

        val ev = key(KeyEvent.KEYCODE_A, 'a')
        assertTrue(processor.onKeyDown(ev))
        assertTrue(processor.onKeyUp(ev))
        assertFalse(processor.onKeyUp(ev))
        assertEquals(listOf("a"), host.typedChars)
    }

    @Test
    fun ctrlSpaceAndLanguageKeySwitchLayout() {
        val host = FakeHost()
        val processor = HardwareKeyEventProcessor(host)

        val ctrlSpace = key(KeyEvent.KEYCODE_SPACE, ' ', ctrl = true)
        assertTrue(processor.onKeyDown(ctrlSpace))
        assertTrue(processor.onKeyUp(ctrlSpace))
        assertEquals(1, host.switchLayoutCalls)

        val langKey = key(KeyEvent.KEYCODE_LANGUAGE_SWITCH)
        assertTrue(processor.onKeyDown(langKey))
        assertTrue(processor.onKeyUp(langKey))
        assertEquals(2, host.switchLayoutCalls)
    }

    @Test
    fun appShortcutsFlushComposingAndPassThrough() {
        val host = FakeHost().apply { isComposing = true }
        val processor = HardwareKeyEventProcessor(host)

        assertFalse(processor.onKeyDown(key(KeyEvent.KEYCODE_C, 'c', ctrl = true)))
        assertEquals(1, host.finishComposingCalls)
        assertFalse(host.isComposing)
    }

    @Test
    fun nationalLayoutWorksWithBstiTraditionalReordering() {
        val host = FakeHost(
            activeLayout = PredefinedLayouts.BengaliNational,
            isTransliterationLayout = false
        )
        val processor = HardwareKeyEventProcessor(host)

        assertTrue(processor.onKeyDown(key(KeyEvent.KEYCODE_D, 'd')))
        assertTrue(processor.onKeyDown(key(KeyEvent.KEYCODE_J, 'j')))
        assertEquals(listOf("ি", "ক"), host.typedChars)

        var buffer = ""
        for (ch in host.typedChars) {
            buffer += ch
            buffer = BengaliBstiEngine.applyBstiRules(buffer, ch.codePointAt(0), isTraditionalMode = true)
        }
        assertEquals("কি", buffer)
    }

    @Test
    fun englishDirectCommitPassesThrough() {
        val host = FakeHost(
            activeLayout = PredefinedLayouts.EnglishQwerty,
            isTransliterationLayout = false
        ).apply { directCommit = true }
        val processor = HardwareKeyEventProcessor(host)

        assertFalse(processor.onKeyDown(key(KeyEvent.KEYCODE_H, 'h')))
        assertTrue(host.typedChars.isEmpty())
    }
}
