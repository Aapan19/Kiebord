package com.codepotro.borno.feature.ime.translit

import android.view.inputmethod.InputConnection
import com.codepotro.borno.feature.ime.NativeEngine

/**
 * Common interface for layout transliteration managers.
 */
interface TransliterationManager {
    val layoutId: String
    val isComposing: Boolean
    val currentRawInput: String
    val currentTransliteration: String
    fun handleCharacter(char: String): Boolean
    fun handleDelete(): Boolean
    fun commitCustom(text: String)
    fun setCustomComposing(text: String)
    fun finishComposing()
    fun reset()
}

/**
 * Generic transliteration manager supporting any phonetic/transliteration layout.
 */
open class GenericTransliterationManager(
    override val layoutId: String,
    private val inputConnectionProvider: () -> InputConnection?,
    var isAutoCorrectEnabled: Boolean = true
) : TransliterationManager {
    var suggestionChoiceProvider: ((raw: String) -> String?)? = null
    /** Swadhin only: the first word of the keyboard's candidate order for [raw]. */
    var swadhinPrimaryProvider: ((raw: String) -> String?)? = null
    /** When this returns true the typed English letters are kept as they are. */
    var keepRawProvider: (() -> Boolean)? = null
    protected val buffer = StringBuilder()
    private var cachedTransliteration: String = ""
    private var isTransliterationDirty: Boolean = false

    override val isComposing: Boolean
        get() = buffer.isNotEmpty()

    val isAutoCorrected: Boolean
        get() = isAutoCorrectEnabled && (layoutId == "bn_swadhin" || layoutId == "bn_borno_phonetic" || layoutId == "bn_avro") &&
                buffer.isNotEmpty() &&
                (PhoneticAutoCorrect.lookup(buffer.toString()) != null ||
                        (layoutId == "bn_swadhin" && PhoneticAutoCorrect.lookupSwadhinAlias(buffer.toString()) != null))

    private var continuationStarted = false

    /** True while the composed letters continue a word already in the text (see [VowelContinuation]). */
    val isContinuingWord: Boolean
        get() = continuationStarted && buffer.isNotEmpty()

    protected fun resolveTransliteration(raw: String): String {
        if (keepRawProvider?.invoke() == true) return raw
        if (continuationStarted) {
            VowelContinuation.resolve(raw) { NativeEngine.transliterate(layoutId, it) }?.let { return it }
        }
        return transliterationFor(raw)
    }

    /** The Bengali result for [raw], even while raw English is being kept. */
    fun transliterationFor(raw: String): String {
        if (raw.isEmpty()) return ""
        if (layoutId == "bn_swadhin") {
            swadhinPrimaryProvider?.invoke(raw)?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val customChoice = suggestionChoiceProvider?.invoke(raw)
        if (!customChoice.isNullOrEmpty()) {
            return customChoice
        }
        // Keep manually curated Swadhin corrections ahead of broad dictionary
        // matches when the two disagree (for example, kono -> কোনো).
        if (isAutoCorrectEnabled && layoutId == "bn_swadhin") {
            PhoneticAutoCorrect.lookupSwadhinAlias(raw)?.let { return it }
        }
        // Exact Swadhin dictionary words take priority over generated phonetics.
        // This dictionary remains active even when optional auto-correction is disabled.
        if (layoutId == "bn_swadhin") {
            SwadhinLexicon.primary(raw)?.let { return it }
        }
        if (!NativeEngine.isAvailable()) return raw
        val engine = engineTransliterationFor(raw)
        // Swadhin only: for spellings without a word-list entry, prefer a verified real word
        // (e.g. ekhonoi -> এখনই, BNP -> বিএনপি). Unverified guesses are never promoted.
        if (layoutId == "bn_swadhin") {
            SwadhinSmartMatch.resolve(raw, engine).primary?.let { return it }
        }
        return engine
    }

    /** The engine's own result for [raw], before any Swadhin word-list or smart-match help. */
    fun engineTransliterationFor(raw: String): String {
        val target = if (isAutoCorrectEnabled && (layoutId == "bn_swadhin" || layoutId == "bn_borno_phonetic" || layoutId == "bn_avro")) {
            PhoneticAutoCorrect.lookup(raw) ?: raw
        } else {
            raw
        }
        return NativeEngine.transliterate(layoutId, target)
    }

    override fun handleCharacter(char: String): Boolean {
        if (!NativeEngine.isAvailable()) {
            return false
        }

        val ic = inputConnectionProvider() ?: return false
        if (buffer.isEmpty()) {
            continuationStarted = keepRawProvider?.invoke() != true &&
                (layoutId == "bn_swadhin" || layoutId == "bn_borno_phonetic" || layoutId == "bn_avro") &&
                VowelContinuation.applies(ic.getTextBeforeCursor(1, 0), char) &&
                VowelContinuation.resolve(char) { NativeEngine.transliterate(layoutId, it) } != null
        }
        buffer.append(char)
        val transliterated = resolveTransliteration(buffer.toString())
        cachedTransliteration = transliterated
        isTransliterationDirty = false
        ic.setComposingText(transliterated, 1)
        return true
    }

    override fun handleDelete(): Boolean {
        if (!isComposing) return false
        val ic = inputConnectionProvider() ?: return false

        if (buffer.isNotEmpty()) {
            val codePoint = buffer.codePointBefore(buffer.length)
            val charCount = Character.charCount(codePoint)
            buffer.delete(buffer.length - charCount, buffer.length)
        }
        if (buffer.isEmpty()) {
            cachedTransliteration = ""
            isTransliterationDirty = false
            ic.setComposingText("", 1)
            ic.finishComposingText()
        } else {
            val transliterated = resolveTransliteration(buffer.toString())
            cachedTransliteration = transliterated
            isTransliterationDirty = false
            ic.setComposingText(transliterated, 1)
        }
        return true
    }

    override val currentRawInput: String
        get() = buffer.toString()

    override val currentTransliteration: String
        get() {
            if (buffer.isEmpty()) return ""
            if (isTransliterationDirty) {
                cachedTransliteration = resolveTransliteration(buffer.toString())
                isTransliterationDirty = false
            }
            return cachedTransliteration
        }

    override fun commitCustom(text: String) {
        val ic = inputConnectionProvider()
        ic?.commitText(text, 1)
        buffer.clear()
        cachedTransliteration = ""
        isTransliterationDirty = false
    }

    override fun setCustomComposing(text: String) {
        val ic = inputConnectionProvider()
        ic?.setComposingText(text, 1)
        continuationStarted = false
        buffer.clear()
        buffer.append(text)
        cachedTransliteration = text
        isTransliterationDirty = false
    }

    override fun finishComposing() {
        if (!isComposing) return
        val ic = inputConnectionProvider()
        ic?.finishComposingText()
        buffer.clear()
        cachedTransliteration = ""
        isTransliterationDirty = false
    }

    fun refreshComposing() {
        if (!isComposing) return
        val ic = inputConnectionProvider() ?: return
        val transliterated = resolveTransliteration(buffer.toString())
        cachedTransliteration = transliterated
        isTransliterationDirty = false
        ic.setComposingText(transliterated, 1)
    }

    override fun reset() {
        buffer.clear()
        cachedTransliteration = ""
        isTransliterationDirty = false
    }
}

/**
 * Borno phonetic transliteration manager.
 */
class SwadhinTransliterationManager(
    inputConnectionProvider: () -> InputConnection?,
    isAutoCorrectEnabled: Boolean = true
) : GenericTransliterationManager("bn_swadhin", inputConnectionProvider, isAutoCorrectEnabled)

/**
 * M17n rule-based input manager.
 * Strictly executes the compiled m17n rules table and never applies phonetic heuristics.
 */
class M17nTransliterationManager(
    override val layoutId: String,
    private val inputConnectionProvider: () -> InputConnection?
) : TransliterationManager {
    private val buffer = StringBuilder()
    private var cachedOutput: String = ""

    override val isComposing: Boolean
        get() = buffer.isNotEmpty()

    override val currentRawInput: String
        get() = buffer.toString()

    override val currentTransliteration: String
        get() = cachedOutput

    override fun handleCharacter(char: String): Boolean {
        if (!NativeEngine.isAvailable()) return false
        val ic = inputConnectionProvider() ?: return false
        buffer.append(char)
        val transliterated = NativeEngine.transliterateM17n(layoutId, buffer.toString())
        cachedOutput = transliterated
        ic.setComposingText(transliterated, 1)
        return true
    }

    override fun handleDelete(): Boolean {
        if (!isComposing) return false
        val ic = inputConnectionProvider() ?: return false
        if (buffer.isNotEmpty()) {
            val codePoint = buffer.codePointBefore(buffer.length)
            val charCount = Character.charCount(codePoint)
            buffer.delete(buffer.length - charCount, buffer.length)
        }
        if (buffer.isEmpty()) {
            cachedOutput = ""
            ic.setComposingText("", 1)
            ic.finishComposingText()
        } else {
            val transliterated = NativeEngine.transliterateM17n(layoutId, buffer.toString())
            cachedOutput = transliterated
            ic.setComposingText(transliterated, 1)
        }
        return true
    }

    override fun commitCustom(text: String) {
        val ic = inputConnectionProvider()
        ic?.commitText(text, 1)
        buffer.clear()
        cachedOutput = ""
    }

    override fun setCustomComposing(text: String) {
        val ic = inputConnectionProvider()
        ic?.setComposingText(text, 1)
        buffer.clear()
        buffer.append(text)
        cachedOutput = text
    }

    override fun finishComposing() {
        if (!isComposing) return
        val ic = inputConnectionProvider()
        ic?.finishComposingText()
        buffer.clear()
        cachedOutput = ""
    }

    override fun reset() {
        buffer.clear()
        cachedOutput = ""
    }
}

object TransliterationManagerFactory {
    private val phoneticLayoutCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun isTransliterationLayout(layoutId: String): Boolean {
        phoneticLayoutCache[layoutId]?.let { return it }
        return if (NativeEngine.isAvailable()) {
            val res = NativeEngine.isPhoneticLayout(layoutId)
            phoneticLayoutCache[layoutId] = res
            res
        } else {
            layoutId == "bn_swadhin" || layoutId == "bn_borno_phonetic" || layoutId == "bn_avro"
        }
    }

    fun create(
        layoutId: String,
        isAutoCorrectEnabled: Boolean = true,
        inputConnectionProvider: () -> InputConnection?
    ): TransliterationManager {
        if (NativeEngine.isM17nLayoutReady(layoutId)) {
            return M17nTransliterationManager(layoutId, inputConnectionProvider)
        }
        return GenericTransliterationManager(layoutId, inputConnectionProvider, isAutoCorrectEnabled)
    }
}
