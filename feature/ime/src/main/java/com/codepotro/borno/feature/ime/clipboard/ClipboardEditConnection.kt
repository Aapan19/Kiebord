package com.codepotro.borno.feature.ime.clipboard

import android.os.Bundle
import android.os.Handler
import android.view.KeyEvent
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A tiny in-memory text field. While a clipboard entry is being edited, the keyboard types into this instead of
 * the app's real field; the edited text is saved back to the clipboard entry when the person taps Save.
 */
class ClipboardEditConnection : InputConnection {
    private val text = StringBuilder()
    private var selStart = 0
    private var selEnd = 0
    private var compStart = -1
    private var compEnd = -1
    private var batchDepth = 0

    /** What the person typed, for display (Compose reads these). */
    var shownText by mutableStateOf("")
        private set
    var shownCursor by mutableStateOf(0)
        private set

    private fun publish() {
        shownText = text.toString()
        shownCursor = selEnd
    }

    fun snapshotText(): String = text.toString()

    /** Starts the box with existing text and the caret at its end. */
    fun setText(value: String) {
        text.setLength(0); text.append(value)
        selStart = text.length; selEnd = selStart; compStart = -1; compEnd = -1
        publish()
    }

    /** The person tapped the box: put the caret there (ends any word being composed). */
    fun moveCursor(position: Int) {
        compStart = -1; compEnd = -1
        selStart = clamp(position); selEnd = selStart
        publish()
    }

    fun clear() {
        text.setLength(0); selStart = 0; selEnd = 0; compStart = -1; compEnd = -1
        publish()
    }

    private fun clamp(v: Int) = v.coerceIn(0, text.length)

    private fun replaceRange(start: Int, end: Int, with: CharSequence) {
        val s = clamp(minOf(start, end)); val e = clamp(maxOf(start, end))
        text.replace(s, e, with.toString())
    }

    private fun placeCursor(regionStart: Int, regionLen: Int, newCursorPosition: Int) {
        val pos = if (newCursorPosition > 0) regionStart + regionLen + newCursorPosition - 1 else regionStart + newCursorPosition
        selStart = clamp(pos); selEnd = selStart
    }

    private fun writeAtComposingOrSelection(t: CharSequence, newCursorPosition: Int, keepComposing: Boolean) {
        val (s, e) = if (compStart >= 0 && compEnd >= compStart) compStart to compEnd
        else minOf(selStart, selEnd) to maxOf(selStart, selEnd)
        replaceRange(s, e, t)
        val start = clamp(s)
        placeCursor(start, t.length, newCursorPosition)
        if (keepComposing && t.isNotEmpty()) { compStart = start; compEnd = start + t.length } else { compStart = -1; compEnd = -1 }
        if (batchDepth == 0) publish()
    }

    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = text.substring(clamp(selStart - n), clamp(selStart))
    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = text.substring(clamp(selEnd), clamp(selEnd + n))
    override fun getSelectedText(flags: Int): CharSequence? =
        if (selStart == selEnd) null else text.substring(clamp(minOf(selStart, selEnd)), clamp(maxOf(selStart, selEnd)))
    override fun getCursorCapsMode(reqModes: Int): Int = 0

    override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText =
        ExtractedText().also {
            it.text = text.toString()
            it.startOffset = 0
            it.partialStartOffset = -1
            it.partialEndOffset = -1
            it.selectionStart = minOf(selStart, selEnd)
            it.selectionEnd = maxOf(selStart, selEnd)
        }

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        val s = clamp(minOf(selStart, selEnd)); val e = clamp(maxOf(selStart, selEnd))
        val delAfterEnd = clamp(e + afterLength)
        text.delete(e, delAfterEnd)
        val delBeforeStart = clamp(s - beforeLength)
        text.delete(delBeforeStart, s)
        selStart = delBeforeStart; selEnd = delBeforeStart
        compStart = -1; compEnd = -1
        if (batchDepth == 0) publish()
        return true
    }

    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
        deleteSurroundingText(beforeLength, afterLength)

    override fun setComposingText(t: CharSequence?, newCursorPosition: Int): Boolean {
        writeAtComposingOrSelection(t ?: "", newCursorPosition, keepComposing = true); return true
    }

    override fun setComposingRegion(start: Int, end: Int): Boolean {
        val s = clamp(minOf(start, end)); val e = clamp(maxOf(start, end))
        if (s == e) { compStart = -1; compEnd = -1 } else { compStart = s; compEnd = e }
        return true
    }

    override fun finishComposingText(): Boolean { compStart = -1; compEnd = -1; return true }

    override fun commitText(t: CharSequence?, newCursorPosition: Int): Boolean {
        writeAtComposingOrSelection(t ?: "", newCursorPosition, keepComposing = false); return true
    }

    override fun commitCompletion(info: CompletionInfo?): Boolean = false
    override fun commitCorrection(info: CorrectionInfo?): Boolean = false

    override fun setSelection(start: Int, end: Int): Boolean {
        selStart = clamp(start); selEnd = clamp(end)
        if (batchDepth == 0) publish()
        return true
    }

    override fun performEditorAction(actionCode: Int): Boolean = true
    override fun performContextMenuAction(id: Int): Boolean = false

    override fun beginBatchEdit(): Boolean { batchDepth++; return true }
    override fun endBatchEdit(): Boolean {
        if (batchDepth > 0) batchDepth--
        if (batchDepth == 0) publish()
        return batchDepth > 0
    }

    override fun sendKeyEvent(event: KeyEvent?): Boolean {
        if (event == null || event.action != KeyEvent.ACTION_DOWN) return true
        when (event.keyCode) {
            KeyEvent.KEYCODE_DEL -> if (selStart != selEnd) commitText("", 1) else deleteSurroundingText(1, 0)
            KeyEvent.KEYCODE_FORWARD_DEL -> if (selStart != selEnd) commitText("", 1) else deleteSurroundingText(0, 1)
            KeyEvent.KEYCODE_ENTER -> commitText("\n", 1)
            KeyEvent.KEYCODE_DPAD_LEFT -> setSelection(selStart - 1, selStart - 1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> setSelection(selEnd + 1, selEnd + 1)
        }
        return true
    }

    override fun clearMetaKeyStates(states: Int): Boolean = true
    override fun reportFullscreenMode(enabled: Boolean): Boolean = false
    override fun performPrivateCommand(action: String?, data: Bundle?): Boolean = false
    override fun requestCursorUpdates(cursorUpdateMode: Int): Boolean = false
    override fun getHandler(): Handler? = null
    override fun closeConnection() {}
    override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?): Boolean = false
}
