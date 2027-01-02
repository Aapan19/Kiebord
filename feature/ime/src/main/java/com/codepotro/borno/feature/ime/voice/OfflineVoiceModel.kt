package com.codepotro.borno.feature.ime.voice

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

/**
 * The Bengali speech model of Telegram's TinyASR (Apache 2.0) with the Silero voice detector (MIT).
 * Downloaded only when the user asks, from one fixed commit, and accepted only with the expected SHA-256.
 * Kept outside Android's backup: it is large and can be downloaded again.
 */
object OfflineVoiceModel {
    private const val BASE =
        "https://raw.githubusercontent.com/dkaraush/tinyasr/82df8aaa266baacd80f54f80459028dd24e55b31/models/"

    private class Part(val remote: String, val local: String, val size: Long, val sha256: String)

    private val PARTS = listOf(
        Part("bn.tzf.gz", "bn.tzf", 35_834_382L, "acf676cdf33b97072f83224a5af7af105f1a4d86d7e448b6a4afc5d387cba791"),
        Part("silero_vad.onnx.gz", "silero_vad.onnx", 1_936_861L, "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13")
    )

    sealed class State {
        data object Missing : State()
        data class Downloading(val percent: Int) : State()
        data object Ready : State()
        data class Failed(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    /** False on phones the recognizer is not built for. */
    val supported: Boolean get() = TinyAsrNative.available

    private fun directory(context: Context) = File(context.noBackupFilesDir, "voice_models")
    fun modelFile(context: Context) = File(directory(context), PARTS[0].local)
    fun vadFile(context: Context) = File(directory(context), PARTS[1].local)

    fun isReady(context: Context): Boolean =
        PARTS.all { File(directory(context), it.local).length() > 0L }

    fun refresh(context: Context) {
        if (_state.value is State.Downloading) return
        _state.value = if (isReady(context)) State.Ready else State.Missing
    }

    @Synchronized
    fun download(context: Context) {
        if (_state.value is State.Downloading) return
        _state.value = State.Downloading(0)
        val directory = directory(context.applicationContext)
        thread(name = "voice-model-download") {
            try {
                if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create folder")
                val total = PARTS.sumOf { it.size }
                var done = 0L
                for (part in PARTS) {
                    val target = File(directory, part.local)
                    if (target.length() == 0L) {
                        fetch(part, directory, target) { bytes ->
                            _state.value = State.Downloading(((done + bytes) * 100 / total).toInt().coerceIn(0, 99))
                        }
                    }
                    done += part.size
                }
                _state.value = State.Ready
            } catch (e: Exception) {
                _state.value = State.Failed(e.message ?: "Download failed")
            }
        }
    }

    private fun fetch(part: Part, directory: File, target: File, progress: (Long) -> Unit) {
        val packed = File(directory, part.local + ".gz.part")
        val unpacked = File(directory, part.local + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val connection = URL(BASE + part.remote).openConnection() as HttpURLConnection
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
            if (!unpacked.renameTo(target)) throw IOException("Cannot save file")
        } finally {
            packed.delete()
            unpacked.delete()
        }
    }

    fun delete(context: Context) {
        if (_state.value is State.Downloading) return
        directory(context).listFiles()?.forEach { it.delete() }
        _state.value = State.Missing
    }
}
