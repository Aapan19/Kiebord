package com.codepotro.borno.feature.ime.translate

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Offline translation through Google ML Kit, plus management of the downloadable language packs. */
object MlKitTranslator {
    /** True in the Full edition, which carries the offline ML Kit engine. */
    const val AVAILABLE = true

    private val clients = HashMap<String, Translator>()

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }

    private fun client(from: TranslatorLanguage, to: TranslatorLanguage): Translator = synchronized(clients) {
        clients.getOrPut(from.code + ">" + to.code) {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(from.code).setTargetLanguage(to.code).build()
            )
        }
    }

    private fun model(lang: TranslatorLanguage) = TranslateRemoteModel.Builder(lang.code).build()

    /** English is built into ML Kit and needs no download. */
    suspend fun isPackDownloaded(lang: TranslatorLanguage): Boolean {
        if (lang == TranslatorLanguage.ENGLISH) return true
        return RemoteModelManager.getInstance().isModelDownloaded(model(lang)).await()
    }

    suspend fun downloadPack(lang: TranslatorLanguage, wifiOnly: Boolean = false) {
        if (lang == TranslatorLanguage.ENGLISH) return
        val conditions = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
        RemoteModelManager.getInstance().download(model(lang), conditions).await()
    }

    suspend fun deletePack(lang: TranslatorLanguage) {
        if (lang == TranslatorLanguage.ENGLISH) return
        RemoteModelManager.getInstance().deleteDownloadedModel(model(lang)).await()
    }

    /** Translates offline. Both packs must already be downloaded, otherwise it fails instead of silently downloading. */
    suspend fun translate(text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        if (!isPackDownloaded(from) || !isPackDownloaded(to)) {
            throw TranslationException("Language pack missing", TranslationException.Kind.OTHER)
        }
        return client(from, to).translate(text).await()
    }
}
