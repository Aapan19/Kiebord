package com.codepotro.borno.data.dictionary

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
internal data class SwadhinSuggestionChoicesPayload(
    val version: Int = 1,
    val choices: Map<String, String> = emptyMap()
)

/**
 * Repository that stores chosen suggestions for phonetic input sequences
 * in the Swadhin layout (a second instance serves the original বর্ণ ফোনেটিক).
 */
class SwadhinSuggestionChoiceRepository internal constructor(
    private val baseDir: File,
    private val fileName: String = DEFAULT_FILE_NAME
) {

    constructor(context: Context, fileName: String = DEFAULT_FILE_NAME) : this(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val safe = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
            safe.filesDir
        } else {
            context.filesDir
        },
        fileName
    )

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var saveJob: Job? = null

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val choices = ConcurrentHashMap<String, String>()
    private val reverseIndex = ConcurrentHashMap<String, MutableSet<String>>()

    private val storageFile: File by lazy {
        File(baseDir, fileName)
    }

    init {
        copyLegacyFileIfNeeded()
        loadFromDisk()
    }

    /** Choices saved before the rename live in borno_suggestion_choices.json; copy them over once. */
    private fun copyLegacyFileIfNeeded() {
        if (fileName != DEFAULT_FILE_NAME) return
        try {
            val old = File(baseDir, LEGACY_FILE_NAME)
            if (!storageFile.exists() && old.isFile) old.copyTo(storageFile, overwrite = false)
        } catch (_: Throwable) {}
    }

    /**
     * Records the chosen suggestion for a typed raw input sequence.
     */
    fun recordChoice(raw: String, word: String) {
        val cleanRaw = raw.trim()
        val cleanWord = word.trim()
        if (cleanRaw.length <= MIN_RAW_LENGTH || cleanWord.isEmpty() || cleanWord == cleanRaw) return

        val previousWord = choices.put(cleanRaw, cleanWord)
        if (previousWord != null && previousWord != cleanWord) {
            reverseIndex[previousWord]?.remove(cleanRaw)
            if (reverseIndex[previousWord]?.isEmpty() == true) {
                reverseIndex.remove(previousWord)
            }
        }

        reverseIndex.computeIfAbsent(cleanWord) { ConcurrentHashMap.newKeySet() }.add(cleanRaw)
        scheduleDebouncedSave()
    }

    /**
     * Retrieves the remembered suggestion for the typed [raw] input sequence.
     */
    fun getChoice(raw: String): String? {
        val cleanRaw = raw.trim()
        if (cleanRaw.length <= MIN_RAW_LENGTH) return null
        return choices[cleanRaw]
    }

    /**
     * Checks if a remembered suggestion exists for [raw].
     */
    fun hasChoice(raw: String): Boolean {
        return getChoice(raw) != null
    }

    /**
     * Checks if [word] is currently stored as a suggestion choice.
     */
    fun isChoiceWord(word: String): Boolean {
        val cleanWord = word.trim()
        return reverseIndex.containsKey(cleanWord)
    }

    /**
     * Unlearns all choices mapped to [word].
     */
    fun unlearnWord(word: String): Boolean {
        val cleanWord = word.trim()
        val rawSet = reverseIndex.remove(cleanWord) ?: return false
        var removed = false
        for (raw in rawSet) {
            if (choices.remove(raw) != null) {
                removed = true
            }
        }
        if (removed) {
            scheduleDebouncedSave()
        }
        return removed
    }

    /**
     * Unlearns the specific choice mapping for [raw].
     */
    fun unlearnChoice(raw: String): Boolean {
        val cleanRaw = raw.trim()
        val mappedWord = choices.remove(cleanRaw) ?: return false
        reverseIndex[mappedWord]?.remove(cleanRaw)
        if (reverseIndex[mappedWord]?.isEmpty() == true) {
            reverseIndex.remove(mappedWord)
        }
        scheduleDebouncedSave()
        return true
    }

    /** All remembered "typed spelling -> chosen word" pairs. */
    fun snapshot(): Map<String, String> = choices.toSortedMap()

    /** Adds backed-up choices. A choice already made on this device is kept. */
    fun merge(backup: Map<String, String>): Int {
        var added = 0
        backup.forEach { (raw, word) ->
            if (!choices.containsKey(raw.trim()) && word.isNotBlank()) {
                recordChoice(raw, word)
                added++
            }
        }
        return added
    }

    /**
     * Clears all remembered choices.
     */
    fun clearAll() {
        saveJob?.cancel()
        choices.clear()
        reverseIndex.clear()
        scope.launch {
            try {
                if (storageFile.exists()) {
                    storageFile.delete()
                }
            } catch (_: Throwable) {}
        }
    }

    private fun scheduleDebouncedSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(1500)
            saveToDisk()
        }
    }

    fun saveToDiskNow() {
        saveToDisk()
    }

    private fun saveToDisk() {
        try {
            val payload = SwadhinSuggestionChoicesPayload(choices = HashMap(choices))
            val jsonString = json.encodeToString(SwadhinSuggestionChoicesPayload.serializer(), payload)

            val tempFile = File(baseDir, "$fileName.tmp")
            tempFile.writeText(jsonString)
            if (tempFile.exists()) {
                if (storageFile.exists()) {
                    storageFile.delete()
                }
                if (!tempFile.renameTo(storageFile)) {
                    tempFile.copyTo(storageFile, overwrite = true)
                    tempFile.delete()
                }
            }
        } catch (_: Throwable) {}
    }

    private fun loadFromDisk() {
        try {
            if (!storageFile.exists()) return
            val content = storageFile.readText()
            if (content.isBlank()) return

            val payload = json.decodeFromString(SwadhinSuggestionChoicesPayload.serializer(), content)
            for ((raw, word) in payload.choices) {
                if (raw.length > MIN_RAW_LENGTH && word.isNotEmpty()) {
                    choices[raw] = word
                    reverseIndex.computeIfAbsent(word) { ConcurrentHashMap.newKeySet() }.add(raw)
                }
            }
        } catch (_: Throwable) {}
    }

    companion object {
        const val MIN_RAW_LENGTH = 0
        private const val DEFAULT_FILE_NAME = "swadhin_suggestion_choices.json"
        internal const val LEGACY_FILE_NAME = "borno_suggestion_choices.json"
        private const val PHONETIC_FILE_NAME = "borno_phonetic_suggestion_choices.json"
        private const val AVRO_FILE_NAME = "avro_suggestion_choices.json"

        @Volatile
        private var phoneticInstance: SwadhinSuggestionChoiceRepository? = null

        /** Separate store for the original বর্ণ ফোনেটিক layout, so Swadhin choices never mix with it. */
        fun getPhoneticInstance(context: Context): SwadhinSuggestionChoiceRepository {
            return phoneticInstance ?: synchronized(this) {
                phoneticInstance ?: SwadhinSuggestionChoiceRepository(context.applicationContext, PHONETIC_FILE_NAME).also { phoneticInstance = it }
            }
        }

        @Volatile
        private var avroInstance: SwadhinSuggestionChoiceRepository? = null

        /** Separate store for the Avro (অভ্র) layout. */
        fun getAvroInstance(context: Context): SwadhinSuggestionChoiceRepository {
            return avroInstance ?: synchronized(this) {
                avroInstance ?: SwadhinSuggestionChoiceRepository(context.applicationContext, AVRO_FILE_NAME).also { avroInstance = it }
            }
        }

        @Volatile
        private var instance: SwadhinSuggestionChoiceRepository? = null

        fun getInstance(context: Context): SwadhinSuggestionChoiceRepository {
            return instance ?: synchronized(this) {
                instance ?: SwadhinSuggestionChoiceRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
