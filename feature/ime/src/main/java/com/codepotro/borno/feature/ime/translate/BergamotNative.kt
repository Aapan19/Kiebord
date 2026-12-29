package com.codepotro.borno.feature.ime.translate

import android.os.Build

/** JNI bridge to Mozilla's Bergamot translator (libbergamot_jni.so). Only exists in arm64 builds for Android 9+. */
object BergamotNative {
    private val loaded: Boolean by lazy {
        Build.VERSION.SDK_INT >= 28 && Build.SUPPORTED_64_BIT_ABIS.contains("arm64-v8a") &&
            runCatching { System.loadLibrary("bergamot_jni") }.isSuccess
    }

    /** True when this phone can run the Bergamot engine. */
    val isSupported: Boolean get() = loaded

    @JvmStatic private external fun nativeLoad(config: ByteArray): Long
    @JvmStatic private external fun nativeTranslate(handle: Long, text: ByteArray): ByteArray
    @JvmStatic private external fun nativeFree(handle: Long)

    fun load(configYaml: String): Long = nativeLoad(configYaml.toByteArray(Charsets.UTF_8))
    fun translate(handle: Long, text: String): String = String(nativeTranslate(handle, text.toByteArray(Charsets.UTF_8)), Charsets.UTF_8)
    fun free(handle: Long) = nativeFree(handle)
}
