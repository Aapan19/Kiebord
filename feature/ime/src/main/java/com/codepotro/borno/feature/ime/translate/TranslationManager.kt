package com.codepotro.borno.feature.ime.translate

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of one translation request. [engineUsed] tells the UI which engine really answered. */
data class TranslationResult(val text: String, val engineUsed: TranslatorEngine, val fellBack: Boolean = false)

object TranslationManager {
    /** Remembers recent results so retyping or toggling back and forth is instant and free. */
    private val cache = object : LinkedHashMap<String, TranslationResult>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationResult>?) = size > 64
    }

    private fun isOnline(context: Context): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork ?: return false)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
    } catch (e: SecurityException) {
        true // the phone would not tell us; just try the online engines and let them fail normally
    }

    /**
     * Picks the engine from settings. Automatic tries the online engines that have a key (when online),
     * and falls back to ML Kit when offline, when no key exists, or when an online call fails.
     */
    suspend fun translate(context: Context, text: String, from: TranslatorLanguage, to: TranslatorLanguage): TranslationResult {
        val settings = TranslatorSettings.get(context)
        val chosen = settings.engine
        val cacheKey = listOf(chosen.id, chosen.let { if (it in TranslatorEngine.aiEngines) settings.model(it) else "" }, settings.style.id, from.code, to.code, text).joinToString("\u0001")
        synchronized(cache) { cache[cacheKey] }?.let { return it }
        val fresh = withContext(Dispatchers.IO) {
            when (chosen) {
                TranslatorEngine.ML_KIT -> TranslationResult(MlKitTranslator.translate(text, from, to), TranslatorEngine.ML_KIT)
                TranslatorEngine.BERGAMOT -> TranslationResult(BergamotTranslator.translate(context, text, from, to), TranslatorEngine.BERGAMOT)
                TranslatorEngine.AUTOMATIC -> {
                    // 1) online engines that have a key (Gemini, Groq, then the others), 2) ML Kit, 3) Bergamot.
                    var online: TranslationResult? = null
                    if (isOnline(context)) {
                        for (engine in TranslatorEngine.onlineEngines) {
                            if (!settings.hasKey(engine)) continue
                            online = runCatching { viaEngine(settings, engine, text, from, to) }.getOrNull()
                            if (online != null) break
                        }
                    }
                    online ?: offlineFallback(context, text, from, to)
                }
                else -> {
                    if (chosen != TranslatorEngine.MYMEMORY && !settings.hasKey(chosen)) throw TranslationException("No API key", TranslationException.Kind.BAD_KEY)
                    viaEngine(settings, chosen, text, from, to)
                }
            }
        }
        // Results that fell back to ML Kit are not cached, so the online engine is retried next time.
        if (!fresh.fellBack) synchronized(cache) { cache[cacheKey] = fresh }
        return fresh
    }

    /** Offline engines in order: ML Kit first (Full edition only), then Bergamot. Throws the last problem if none works. */
    private suspend fun offlineFallback(context: Context, text: String, from: TranslatorLanguage, to: TranslatorLanguage): TranslationResult {
        var last: Exception? = null
        if (MlKitTranslator.AVAILABLE) {
            try { return TranslationResult(MlKitTranslator.translate(text, from, to), TranslatorEngine.ML_KIT, fellBack = true) } catch (e: Exception) { last = e }
        }
        if (BergamotTranslator.AVAILABLE) {
            try { return TranslationResult(BergamotTranslator.translate(context, text, from, to), TranslatorEngine.BERGAMOT, fellBack = true) } catch (e: Exception) { last = e }
        }
        throw (last as? TranslationException)
            ?: TranslationException(last?.message ?: "No online engine worked and no offline engine is available", TranslationException.Kind.NETWORK)
    }

    private fun bergamotReady(context: Context, from: TranslatorLanguage, to: TranslatorLanguage) =
        BergamotModels.isPackReady(context, from) && BergamotModels.isPackReady(context, to)

    /** Tries every key the person added for this engine, one after another, until one works. */
    private fun viaEngine(settings: TranslatorSettings, engine: TranslatorEngine, text: String, from: TranslatorLanguage, to: TranslatorLanguage): TranslationResult {
        var last: TranslationException? = null
        // MyMemory needs no key; its single saved value is only an optional email.
        val keys = if (engine == TranslatorEngine.MYMEMORY) listOf(settings.apiKeys(engine).firstOrNull().orEmpty()) else settings.apiKeys(engine)
        for (key in keys) {
            try {
                val out = OnlineTranslators.translate(engine, key, text, from, to, settings.model(engine), settings.style)
                return TranslationResult(out, engine)
            } catch (e: TranslationException) {
                last = e
                if (e.kind == TranslationException.Kind.NETWORK) break
            }
        }
        throw last ?: TranslationException("No API key", TranslationException.Kind.BAD_KEY)
    }

    suspend fun verifyKey(engine: TranslatorEngine, key: String, model: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { OnlineTranslators.verify(engine, key, model) }
    }

    suspend fun fetchModels(engine: TranslatorEngine, key: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching { OnlineTranslators.listModels(engine, key) }
    }
}
