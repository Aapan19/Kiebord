package com.codepotro.borno.feature.ime.translate

/** Lite edition: no offline engine inside the app, which keeps the APK much smaller. */
object MlKitTranslator {
    const val AVAILABLE = false

    private fun unavailable(): Nothing = throw TranslationException("Offline translation is not included in the Lite edition")

    suspend fun isPackDownloaded(lang: TranslatorLanguage): Boolean = false
    suspend fun downloadPack(lang: TranslatorLanguage, wifiOnly: Boolean = false) { unavailable() }
    suspend fun deletePack(lang: TranslatorLanguage) {}
    suspend fun translate(text: String, from: TranslatorLanguage, to: TranslatorLanguage): String = unavailable()
}
