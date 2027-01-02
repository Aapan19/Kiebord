package com.codepotro.borno.feature.ime.voice

/**
 * Bridge to native/tinyasr-jni. Built for arm64 only, so [available] is false on other phones.
 * Every call for one model must come from the same thread.
 */
internal object TinyAsrNative {
    val available: Boolean by lazy {
        try {
            System.loadLibrary("tinyasr_jni")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun load(model: String, vad: String): Long
    external fun free(models: Long)
    external fun start(models: Long, language: String): Long
    external fun push(session: Long, samples: ShortArray, length: Int): String?
    external fun end(session: Long)
}
