package com.codepotro.borno.feature.ime.voice

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One downloadable model file; a pack can serve several languages. */
class OfflinePack(val id: String, val size: Long, val sha256: String)

/** [code] is the keyboard's language code, [recognizerCode] the one the model knows. */
class OfflineLanguage(val code: String, val label: String, val pack: OfflinePack, val recognizerCode: String = code)

/**
 * The speech models of Telegram's TinyASR (Apache 2.0) with the Silero voice detector (MIT).
 * Downloaded only when the user asks, from one fixed commit, and accepted only with the expected SHA-256.
 * Kept outside Android's backup: they are large and can be downloaded again.
 */
object OfflineVoiceModel {
    private const val BASE =
        "https://raw.githubusercontent.com/dkaraush/tinyasr/82df8aaa266baacd80f54f80459028dd24e55b31/models/"

    private val VAD = OfflinePack("silero_vad.onnx", 1_936_861L, "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13")

    private val BN = OfflinePack("bn.tzf", 35_834_382L, "acf676cdf33b97072f83224a5af7af105f1a4d86d7e448b6a4afc5d387cba791")
    private val EN_RU = OfflinePack("en-ru-uk.tzf", 33_400_935L, "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53")
    private val AR = OfflinePack("ar.tzf", 31_288_207L, "5fe1ead077de58c3ad899b9ca8f25bf64797872ca8f8a380d41a8ed927e8cbb4")
    private val HI_UR = OfflinePack("hi-mr-ur.tzf", 31_845_599L, "5f537351717b1770462a9d5b5c073e02a8f861b7610afcf517f7b7127cff3840")
    private val AS = OfflinePack("gu-bn-pa-si-or-as.tzf", 38_290_793L, "5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d")
    private val ES = OfflinePack("en-es-it-pt.tzf", 32_201_841L, "7f2dcfcf16abd076769291aff538afa48ae08697c1ec69b90c7b9896f28b2e20")
    private val ZH = OfflinePack("zh.tzf", 37_248_441L, "5c381dab6ed388ac485c957835e3fe0d67edaebf00c98163b0666dabab478eea")
    private val FA = OfflinePack("fa.tzf", 35_815_700L, "aaec798b1752cac92070a21f76ade1eb5773d118990345006f92891978a81514")
    private val FR_DE = OfflinePack("fr-de.tzf", 32_274_593L, "bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226")
    private val MS = OfflinePack("id-ms.tzf", 31_307_751L, "6182c427226c7ac59e92690fb86cde8414eba8ecb41af1d048bfb19d0e552756")
    private val JA = OfflinePack("ja.tzf", 38_764_152L, "a45ae9ceefd835f445129186d305162ee40a2c7603b2c8bd762e4a51cbb303d7")
    private val TR = OfflinePack("tr-az.tzf", 31_313_514L, "84120b4649fa4d0d44888ef149d03cac9e4cdfd895d3dd17739f07cc63c85f67")
    val LANGUAGES: List<OfflineLanguage> = listOf(
        OfflineLanguage("bn", "Bengali (বাংলা)", BN),
        OfflineLanguage("en", "English", EN_RU),
        OfflineLanguage("ar", "Arabic", AR),
        OfflineLanguage("ur", "Urdu", HI_UR),
        OfflineLanguage("hi", "Hindi", HI_UR),
        OfflineLanguage("mr", "Marathi", HI_UR),
        OfflineLanguage("as", "Assamese", AS),
        OfflineLanguage("gu", "Gujarati", AS),
        OfflineLanguage("pa", "Punjabi", AS),
        OfflineLanguage("si", "Sinhala", AS),
        OfflineLanguage("or", "Odia", AS),
        OfflineLanguage("es", "Spanish", ES),
        OfflineLanguage("it", "Italian", ES),
        OfflineLanguage("pt", "Portuguese", ES),
        OfflineLanguage("zh", "Chinese", ZH, "zh-Hans"),
        OfflineLanguage("fa", "Persian (Farsi)", FA),
        OfflineLanguage("fr", "French", FR_DE),
        OfflineLanguage("de", "German", FR_DE),
        OfflineLanguage("ms", "Malay", MS),
        OfflineLanguage("id", "Indonesian", MS),
        OfflineLanguage("ja", "Japanese", JA),
        OfflineLanguage("tr", "Turkish", TR),
        OfflineLanguage("az", "Azerbaijani", TR),
        OfflineLanguage("ru", "Russian", EN_RU),
        OfflineLanguage("uk", "Ukrainian", EN_RU)
    )

    data class State(
        val ready: Set<String> = emptySet(),
        val downloading: String? = null,
        val percent: Int = 0,
        val failed: String? = null,
        val error: String = ""
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** False on phones the recognizer is not built for. */
    val supported: Boolean get() = TinyAsrNative.available

    fun language(code: String): OfflineLanguage? {
        val base = code.substringBefore('-').substringBefore('_').lowercase()
        return LANGUAGES.firstOrNull { it.code == base }
    }

    private fun directory(context: Context) = File(context.noBackupFilesDir, "voice_models")
    fun modelFile(context: Context, pack: OfflinePack) = File(directory(context), pack.id)
    fun vadFile(context: Context) = File(directory(context), VAD.id)

    fun isReady(context: Context, language: OfflineLanguage): Boolean =
        modelFile(context, language.pack).length() > 0L && vadFile(context).length() > 0L

    private fun readyPacks(context: Context): Set<String> =
        LANGUAGES.filter { isReady(context, it) }.map { it.pack.id }.toSet()

    fun refresh(context: Context) {
        _state.value = _state.value.copy(ready = readyPacks(context))
    }

    /** One download at a time. */
    @Synchronized
    fun download(context: Context, pack: OfflinePack) {
        if (_state.value.downloading != null) return
        val app = context.applicationContext
        _state.value = _state.value.copy(downloading = pack.id, percent = 0, failed = null)
        val directory = directory(app)
        thread(name = "voice-model-download") {
            try {
                if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create folder")
                val parts = listOf(VAD, pack).filter { File(directory, it.id).length() == 0L }
                val total = parts.sumOf { it.size }.coerceAtLeast(1L)
                var done = 0L
                for (part in parts) {
                    fetch(part, directory) { bytes ->
                        _state.value = _state.value.copy(percent = ((done + bytes) * 100 / total).toInt().coerceIn(0, 99))
                    }
                    done += part.size
                }
                _state.value = State(ready = readyPacks(app))
            } catch (e: Exception) {
                _state.value = State(ready = readyPacks(app), failed = pack.id, error = e.message ?: "Download failed")
            }
        }
    }

    private fun fetch(part: OfflinePack, directory: File, progress: (Long) -> Unit) {
        val packed = File(directory, part.id + ".gz.part")
        val unpacked = File(directory, part.id + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val connection = URL(BASE + part.id + ".gz").openConnection() as HttpURLConnection
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Server answered ${connection.responseCode}")
                }
                var bytes = 0L
                val buffer = ByteArray(64 * 1024)
                connection.inputStream.use { input ->
                    packed.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            bytes += read
                            if (bytes > part.size) throw IOException("File is larger than expected")
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            progress(bytes)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            if (digest.digest().joinToString("") { "%02x".format(it) } != part.sha256) {
                throw IOException("File check failed. Please try again.")
            }
            GZIPInputStream(packed.inputStream()).use { input ->
                unpacked.outputStream().use { output -> input.copyTo(output) }
            }
            if (!unpacked.renameTo(File(directory, part.id))) throw IOException("Cannot save file")
        } finally {
            packed.delete()
            unpacked.delete()
        }
    }

    fun delete(context: Context, pack: OfflinePack) {
        if (_state.value.downloading != null) return
        modelFile(context, pack).delete()
        // the voice detector goes with the last model
        if (LANGUAGES.none { modelFile(context, it.pack).length() > 0L }) vadFile(context).delete()
        _state.value = State(ready = readyPacks(context))
    }
}
