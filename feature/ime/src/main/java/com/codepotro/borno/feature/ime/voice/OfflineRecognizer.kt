package com.codepotro.borno.feature.ime.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/**
 * Microphone to offline recognizer. Recording and recognition share one worker thread; the large
 * microphone buffer covers the moments when recognition takes longer than the sound it hears.
 * Nothing leaves the phone.
 */
internal class OfflineRecognizer(private val context: Context) {
    interface Listener {
        fun onReady()
        fun onPiece(piece: OfflineTranscript.Piece)
        fun onFailed(message: String)
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var generation = 0
    private var models = 0L // worker thread only
    private var loadedPack = "" // worker thread only
    private val release = Runnable { worker.execute { freeModels() } }

    fun start(language: OfflineLanguage, listener: Listener) {
        val mine = ++generation
        main.removeCallbacks(release)
        worker.execute { listen(mine, language, listener) }
    }

    fun stop() {
        generation++
        // the model stays loaded for a while, so the next start is quick
        main.removeCallbacks(release)
        main.postDelayed(release, KEEP_MODEL_MS)
    }

    fun destroy() {
        generation++
        main.removeCallbacks(release)
        worker.execute { freeModels() }
        worker.shutdown()
    }

    private fun freeModels() {
        if (models != 0L) TinyAsrNative.free(models)
        models = 0L
    }

    private fun post(mine: Int, action: () -> Unit) {
        main.post { if (mine == generation) action() }
    }

    @SuppressLint("MissingPermission") // VoiceInputManager checks RECORD_AUDIO before starting
    private fun listen(mine: Int, language: OfflineLanguage, listener: Listener) {
        if (mine != generation) return
        var recorder: AudioRecord? = null
        var session = 0L
        try {
            if (loadedPack != language.pack.id) freeModels() // one model in memory at a time
            if (models == 0L) {
                models = TinyAsrNative.load(
                    OfflineVoiceModel.modelFile(context, language.pack).path,
                    OfflineVoiceModel.vadFile(context).path
                )
                loadedPack = language.pack.id
            }
            session = if (models == 0L) 0L else TinyAsrNative.start(models, language.recognizerCode)
            check(session != 0L) { "Offline model could not be loaded. Delete it and download again." }

            val minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minimum, RATE * 2 * BUFFER_SECONDS)
            )
            check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Microphone is busy" }
            recorder.startRecording()
            post(mine) { listener.onReady() }

            val samples = ShortArray(RATE / 10)
            var lastPartial = ""
            while (mine == generation) {
                val read = recorder.read(samples, 0, samples.size)
                check(read >= 0) { "Microphone stopped" }
                if (read == 0) continue
                val events = TinyAsrNative.push(session, samples, read) ?: error("Offline recognition failed")
                for (piece in OfflineTranscript.parse(events)) {
                    if (!piece.final && piece.text == lastPartial) continue
                    lastPartial = if (piece.final) "" else piece.text
                    post(mine) { listener.onPiece(piece) }
                }
            }
        } catch (e: Exception) {
            post(mine) { listener.onFailed(e.message ?: "Offline recognition failed") }
        } finally {
            try {
                recorder?.release()
            } catch (_: Exception) {}
            if (session != 0L) TinyAsrNative.end(session)
        }
    }

    private companion object {
        const val RATE = 16_000
        const val BUFFER_SECONDS = 10
        const val KEEP_MODEL_MS = 60_000L
    }
}
