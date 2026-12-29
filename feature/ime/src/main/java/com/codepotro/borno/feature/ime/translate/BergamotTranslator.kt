package com.codepotro.borno.feature.ime.translate

import android.content.Context

/** Offline translation with Bergamot. Non-English pairs go through English (two steps). */
object BergamotTranslator {
    val AVAILABLE: Boolean get() = BergamotNative.isSupported

    private const val MAX_LOADED = 2
    private val handles = LinkedHashMap<String, Long>(4, 0.75f, true)

    @Synchronized
    private fun handleFor(context: Context, from: String, to: String): Long {
        val key = "$from-$to"
        handles[key]?.let { return it }
        if (!BergamotModels.isPairReady(context, from, to)) throw TranslationException("Language pack missing")
        val handle = try {
            BergamotNative.load(BergamotModels.configFor(context, from, to))
        } catch (e: Throwable) {
            throw TranslationException("Offline engine could not start: " + (e.message ?: e.javaClass.simpleName))
        }
        handles[key] = handle
        while (handles.size > MAX_LOADED) {
            val eldest = handles.entries.first()
            BergamotNative.free(eldest.value)
            handles.remove(eldest.key)
        }
        return handle
    }

    @Synchronized
    private fun run(context: Context, text: String, from: String, to: String): String {
        val h = handleFor(context, from, to)
        return try { BergamotNative.translate(h, text) } catch (e: Throwable) {
            throw TranslationException("Offline translation failed: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    fun translate(context: Context, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        if (!AVAILABLE) throw TranslationException("Bergamot is not supported on this phone")
        if (from == to) return text
        val f = BergamotModels.mozillaCode(from)
        val t = BergamotModels.mozillaCode(to)
        return if (from == TranslatorLanguage.ENGLISH || to == TranslatorLanguage.ENGLISH) run(context, text, f, t)
        else run(context, run(context, text, f, "en"), "en", t)
    }
}
