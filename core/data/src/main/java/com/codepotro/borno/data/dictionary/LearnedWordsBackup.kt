package com.codepotro.borno.data.dictionary

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LearnedUsage(
    val words: Map<String, Int> = emptyMap(),
    val bigrams: Map<String, Map<String, Int>> = emptyMap(),
    val gestures: Map<String, Int> = emptyMap()
)

/** Everything the keyboard has learned from the user, as one portable file. */
@Serializable
data class LearnedWordsBackup(
    val format: String = FORMAT,
    val version: Int = 1,
    val choices: Map<String, String> = emptyMap(),
    /** Remembered choices of the original Borno Phonetic layout (added later; older files lack it). */
    val phoneticChoices: Map<String, String> = emptyMap(),
    /** Remembered choices of the Avro layout (added later; older files lack it). */
    val avroChoices: Map<String, String> = emptyMap(),
    val usage: LearnedUsage = LearnedUsage()
) {
    val isEmpty: Boolean
        get() = choices.isEmpty() && phoneticChoices.isEmpty() && avroChoices.isEmpty() && usage.words.isEmpty() &&
            usage.bigrams.isEmpty() && usage.gestures.isEmpty()

    /** Number of distinct items, for messages shown to the user. */
    val itemCount: Int
        get() = choices.size + phoneticChoices.size + avroChoices.size + (usage.words.keys + usage.gestures.keys).size

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FORMAT = "kieboard-learned-words"
        const val FILE_NAME = "kiebord_learned_words.bornolearn"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        /** Returns null when [text] is not a learned-words backup. */
        fun decode(text: String): LearnedWordsBackup? = try {
            val element = json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject
            if (element?.containsKey("format") != true) null
            else json.decodeFromJsonElement(serializer(), element).takeIf { it.format == FORMAT }
        } catch (_: Exception) {
            null
        }

        suspend fun capture(
            choiceRepo: SwadhinSuggestionChoiceRepository,
            usageRepo: UserDictionaryRepository,
            phoneticChoiceRepo: SwadhinSuggestionChoiceRepository? = null,
            avroChoiceRepo: SwadhinSuggestionChoiceRepository? = null
        ): LearnedWordsBackup {
            usageRepo.awaitLoaded()
            return LearnedWordsBackup(
                choices = choiceRepo.snapshot(),
                phoneticChoices = phoneticChoiceRepo?.snapshot() ?: emptyMap(),
                avroChoices = avroChoiceRepo?.snapshot() ?: emptyMap(),
                usage = usageRepo.snapshot()
            )
        }

        suspend fun restore(
            backup: LearnedWordsBackup,
            choiceRepo: SwadhinSuggestionChoiceRepository,
            usageRepo: UserDictionaryRepository,
            phoneticChoiceRepo: SwadhinSuggestionChoiceRepository? = null,
            avroChoiceRepo: SwadhinSuggestionChoiceRepository? = null
        ) {
            usageRepo.awaitLoaded()
            choiceRepo.merge(backup.choices)
            phoneticChoiceRepo?.merge(backup.phoneticChoices)
            avroChoiceRepo?.merge(backup.avroChoices)
            usageRepo.merge(backup.usage)
        }
    }
}
