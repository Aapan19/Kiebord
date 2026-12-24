package com.codepotro.borno.feature.ime.translate

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores the translator choices and API keys on the phone only (private app storage).
 * Keys are never logged and never leave the phone except in the request to the engine they belong to.
 */
class TranslatorSettings private constructor(private val prefs: SharedPreferences) {

    var engine: TranslatorEngine
        get() = (prefs.getString(KEY_ENGINE, null)?.let { id -> TranslatorEngine.fromId(id) } ?: TranslatorEngine.AUTOMATIC).let {
            // The Lite edition has no offline engine, so MyMemory (free, no key) is its default.
            if ((it == TranslatorEngine.ML_KIT && !MlKitTranslator.AVAILABLE) || (it == TranslatorEngine.BERGAMOT && !BergamotTranslator.AVAILABLE)) TranslatorEngine.MYMEMORY else it
        }
        set(value) = prefs.edit().putString(KEY_ENGINE, value.id).apply()

    var source: TranslatorLanguage
        get() = TranslatorLanguage.fromCode(prefs.getString(KEY_SOURCE, null), TranslatorLanguage.BANGLA)
        set(value) = prefs.edit().putString(KEY_SOURCE, value.code).apply()

    var target: TranslatorLanguage
        get() = TranslatorLanguage.fromCode(prefs.getString(KEY_TARGET, null), TranslatorLanguage.ENGLISH)
        set(value) = prefs.edit().putString(KEY_TARGET, value.code).apply()

    var style: TranslationStyle
        get() = TranslationStyle.fromId(prefs.getString(KEY_STYLE, null))
        set(value) = prefs.edit().putString(KEY_STYLE, value.id).apply()

    /** All keys the person added for an engine, in order. Translation tries them one after another. */
    fun apiKeys(engine: TranslatorEngine): List<String> {
        val stored = prefs.getString(KEY_PREFIX + engine.id, "").orEmpty()
        val plain = KeyVault.decrypt(stored)
        // Keys saved by an older version are plain text: read them, then store them encrypted.
        if (stored.isNotEmpty() && !KeyVault.isEncrypted(stored) && plain.isNotEmpty()) {
            KeyVault.encrypt(plain)?.let { prefs.edit().putString(KEY_PREFIX + engine.id, it).apply() }
        }
        return plain.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** Returns false (and saves nothing) if the phone's secure storage cannot encrypt the keys. */
    fun setApiKeys(engine: TranslatorEngine, keys: List<String>): Boolean {
        val joined = keys.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        val enc = KeyVault.encrypt(joined) ?: return false
        prefs.edit().putString(KEY_PREFIX + engine.id, enc).apply()
        return true
    }

    fun hasKey(engine: TranslatorEngine): Boolean = apiKeys(engine).isNotEmpty()

    private fun verifyTag(engine: TranslatorEngine, key: String) = engine.id + ":" + key.trim().hashCode()

    fun isVerified(engine: TranslatorEngine, key: String): Boolean =
        prefs.getStringSet(KEY_VERIFIED, emptySet())?.contains(verifyTag(engine, key)) == true

    fun setVerified(engine: TranslatorEngine, key: String, verified: Boolean) {
        val set = (prefs.getStringSet(KEY_VERIFIED, emptySet()) ?: emptySet()).toMutableSet()
        if (verified) set.add(verifyTag(engine, key)) else set.remove(verifyTag(engine, key))
        prefs.edit().putStringSet(KEY_VERIFIED, set).apply()
    }

    /** The model name used by an AI engine; the engine's default when the person did not choose one. */
    fun model(engine: TranslatorEngine): String =
        prefs.getString(KEY_MODEL + engine.id, null)?.takeIf { it.isNotBlank() } ?: OnlineTranslators.defaultModel(engine)

    fun isCustomModel(engine: TranslatorEngine): Boolean = !prefs.getString(KEY_MODEL + engine.id, null).isNullOrBlank()

    fun setModel(engine: TranslatorEngine, model: String?) {
        prefs.edit().apply {
            if (model.isNullOrBlank()) remove(KEY_MODEL + engine.id) else putString(KEY_MODEL + engine.id, model.trim())
        }.apply()
    }

    /** True when at least one online engine has a key, which Automatic mode needs. */
    /** Whether the small "engine · model" line is shown under the translator box. On by default. */
    var showEngineName: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ENGINE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_ENGINE, value).apply()

    fun anyKeyPresent(): Boolean = TranslatorEngine.onlineEngines.any { hasKey(it) }

    companion object {
        private const val KEY_ENGINE = "engine"
        private const val KEY_SOURCE = "source"
        private const val KEY_TARGET = "target"
        private const val KEY_STYLE = "style"
        private const val KEY_SHOW_ENGINE = "show_engine_name"
        private const val KEY_PREFIX = "key_"
        private const val KEY_MODEL = "model_"
        private const val KEY_VERIFIED = "verified_keys"

        @Volatile private var instance: TranslatorSettings? = null

        fun get(context: Context): TranslatorSettings = instance ?: synchronized(this) {
            instance ?: TranslatorSettings(
                context.applicationContext.getSharedPreferences("kiebord_translator", Context.MODE_PRIVATE)
            ).also { instance = it }
        }
    }
}
