package com.codepotro.borno.data.dictionary

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LearnedWordsBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun choicesSurviveBackupAndRestore() {
        val old = BornoSuggestionChoiceRepository(folder.newFolder())
        old.recordChoice("kono", "কোনো")
        old.recordChoice("asteche", "আসতেছে")

        val text = LearnedWordsBackup(choices = old.snapshot()).encode()
        val fresh = BornoSuggestionChoiceRepository(folder.newFolder())
        fresh.merge(LearnedWordsBackup.decode(text)!!.choices)

        assertEquals("কোনো", fresh.getChoice("kono"))
        assertEquals("আসতেছে", fresh.getChoice("asteche"))
    }

    @Test
    fun choiceMadeOnThisDeviceIsNotOverwritten() {
        val repo = BornoSuggestionChoiceRepository(folder.newFolder())
        repo.recordChoice("ko", "কো")

        assertEquals(0, repo.merge(mapOf("ko" to "ক")))
        assertEquals("কো", repo.getChoice("ko"))
    }

    @Test
    fun learnedWordCountsKeepTheLargerValue() = runBlocking {
        val repo = UserDictionaryRepository(folder.newFolder())
        repo.awaitLoaded()
        repo.merge(LearnedUsage(words = mapOf("একটু" to 9)))
        repo.merge(LearnedUsage(words = mapOf("একটু" to 5, "দরকার" to 1)))

        assertEquals(mapOf("একটু" to 9), repo.snapshot().words)
        assertTrue(repo.isLearned("একটু"))
    }

    @Test
    fun unrelatedFilesAreRejected() {
        assertNull(LearnedWordsBackup.decode("{}"))
        assertNull(LearnedWordsBackup.decode("""{"format":"other"}"""))
        assertNull(LearnedWordsBackup.decode("not json"))
    }

    @Test
    fun avroChoicesSurviveAndOlderFilesStillLoad() {
        val text = LearnedWordsBackup(avroChoices = mapOf("kono" to "কোনো")).encode()
        val decoded = LearnedWordsBackup.decode(text)!!
        assertEquals("কোনো", decoded.avroChoices["kono"])
        assertEquals(1, decoded.itemCount)
        val old = LearnedWordsBackup.decode("{\"format\":\"kieboard-learned-words\",\"version\":1,\"choices\":{\"a\":\"আ\"}}")!!
        assertTrue(old.avroChoices.isEmpty())
    }
}
