package com.codepotro.borno.data.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SwadhinSuggestionChoiceRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testSingleCharacterInputCanBeRemembered() {
        val repo = SwadhinSuggestionChoiceRepository(tempFolder.root)

        // Single-letter inputs such as "o" must remember the selected candidate.
        repo.recordChoice("o", "ও")
        assertEquals("ও", repo.getChoice("o"))
        assertTrue(repo.hasChoice("o"))
        assertTrue(repo.isChoiceWord("ও"))

        // Longer inputs must continue to work.
        repo.recordChoice("am", "আমাদের")
        assertEquals("আমাদের", repo.getChoice("am"))
        assertTrue(repo.hasChoice("am"))
        assertTrue(repo.isChoiceWord("আমাদের"))
    }

    @Test
    fun testOverwriteChoice() {
        val repo = SwadhinSuggestionChoiceRepository(tempFolder.root)

        repo.recordChoice("am", "আমাদের")
        assertEquals("আমাদের", repo.getChoice("am"))

        // Overwrite mapping
        repo.recordChoice("am", "আমার")
        assertEquals("আমার", repo.getChoice("am"))
        assertTrue(repo.isChoiceWord("আমার"))
        assertFalse(repo.isChoiceWord("আমাদের"))
    }

    @Test
    fun testUnlearnWordRemovesMapping() {
        val repo = SwadhinSuggestionChoiceRepository(tempFolder.root)

        repo.recordChoice("am", "আমাদের")
        repo.recordChoice("amd", "আমাদের")
        assertTrue(repo.isChoiceWord("আমাদের"))
        assertEquals("আমাদের", repo.getChoice("am"))
        assertEquals("আমাদের", repo.getChoice("amd"))

        // Unlearning word removes all its mappings
        val removed = repo.unlearnWord("আমাদের")
        assertTrue(removed)
        assertFalse(repo.isChoiceWord("আমাদের"))
        assertNull(repo.getChoice("am"))
        assertNull(repo.getChoice("amd"))
    }

    @Test
    fun testUnlearnChoiceRemovesSingleMapping() {
        val repo = SwadhinSuggestionChoiceRepository(tempFolder.root)

        repo.recordChoice("am", "আমাদের")
        repo.recordChoice("amd", "আমাদের")

        val removed = repo.unlearnChoice("am")
        assertTrue(removed)
        assertNull(repo.getChoice("am"))
        assertEquals("আমাদের", repo.getChoice("amd"))
        assertTrue(repo.isChoiceWord("আমাদের"))
    }

    @Test
    fun testDiskPersistence() {
        val dir = tempFolder.root
        val repo1 = SwadhinSuggestionChoiceRepository(dir)
        repo1.recordChoice("am", "আমাদের")
        repo1.recordChoice("tumi", "তুমি")
        repo1.saveToDiskNow()

        // Create new instance from same directory to verify persistence
        val repo2 = SwadhinSuggestionChoiceRepository(dir)
        assertEquals("আমাদের", repo2.getChoice("am"))
        assertEquals("তুমি", repo2.getChoice("tumi"))
        assertTrue(repo2.isChoiceWord("আমাদের"))
        assertTrue(repo2.isChoiceWord("তুমি"))
    }

    @Test
    fun testClearAll() {
        val repo = SwadhinSuggestionChoiceRepository(tempFolder.root)
        repo.recordChoice("am", "আমাদের")
        repo.recordChoice("tumi", "তুমি")

        repo.clearAll()
        assertNull(repo.getChoice("am"))
        assertNull(repo.getChoice("tumi"))
        assertFalse(repo.isChoiceWord("আমাদের"))
    }

    @Test
    fun testChoicesSavedUnderTheOldBornoFileNameAreKept() {
        // the same file name the app wrote before the rename
        val old = java.io.File(tempFolder.root, SwadhinSuggestionChoiceRepository.LEGACY_FILE_NAME)
        val first = SwadhinSuggestionChoiceRepository(tempFolder.root)
        first.recordChoice("bat", "বাঁট")
        // wait for the async save, then pretend the file still has the old name
        val saved = java.io.File(tempFolder.root, "swadhin_suggestion_choices.json")
        for (i in 0 until 50) { if (saved.exists()) break; Thread.sleep(100) }
        assertTrue(saved.exists())
        saved.copyTo(old)
        saved.delete()
        val second = SwadhinSuggestionChoiceRepository(tempFolder.root)
        assertEquals("বাঁট", second.getChoice("bat"))
    }
}
