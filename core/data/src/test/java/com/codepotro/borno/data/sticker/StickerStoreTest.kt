package com.codepotro.borno.data.sticker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StickerStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun gif(tail: String) = ("GIF89a$tail").toByteArray()
    private fun StickerStore.addGif(pack: String, tail: String) = add(pack, ByteArrayInputStream(gif(tail)))

    @Test
    fun addsOncePerContentAndRejectsOtherFiles() {
        val store = StickerStore(folder.newFolder())
        val first = store.addGif("Fun", "one")!!
        assertEquals(first, store.addGif("Fun", "one"))
        assertEquals(listOf(first), store.index().packs.single().files)
        assertNull(store.add("Fun", ByteArrayInputStream("hello".toByteArray())))
        assertNull(store.add("Fun", ByteArrayInputStream(ByteArray(StickerStore.MAX_FILE_BYTES + 1))))
    }

    @Test
    fun fileStaysWhileAnotherPackHoldsIt() {
        val store = StickerStore(folder.newFolder())
        val name = store.addGif("A", "x")!!
        store.addGif("B", "x")
        store.recordUsed(name)
        store.remove("A", name)
        assertTrue(store.file(name).isFile)
        store.deletePack("B")
        assertFalse(store.file(name).isFile)
        assertEquals(emptyList<String>(), store.index().recents)
    }

    @Test
    fun recentsPutTheLastSentFirst() {
        val store = StickerStore(folder.newFolder())
        val a = store.addGif("A", "a")!!
        val b = store.addGif("A", "b")!!
        store.recordUsed(a)
        store.recordUsed(b)
        store.recordUsed(a)
        assertEquals(listOf(a, b), store.index().recents)
    }

    @Test
    fun backupRestoresPacksOnAnotherPhone() {
        val store = StickerStore(folder.newFolder())
        val name = store.addGif("Office", "a")!!
        store.createPack("Empty")
        val bytes = ByteArrayOutputStream().also { store.export(it) }.toByteArray()
        val other = StickerStore(folder.newFolder())
        other.addGif("Mine", "b")
        assertEquals(1, other.import(ByteArrayInputStream(bytes)))
        assertEquals(listOf("Mine", "Office", "Empty"), other.index().packs.map { it.name })
        assertTrue(other.file(name).isFile)
    }

    @Test
    fun backupCannotWriteOutsideTheStickerFolder() {
        val root = folder.newFolder()
        val store = StickerStore(java.io.File(root, "stickers"))
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use {
            it.putNextEntry(ZipEntry("../evil.gif"))
            it.write(gif("z"))
            it.closeEntry()
        }
        assertNull(store.import(ByteArrayInputStream(bytes.toByteArray())))
        assertFalse(java.io.File(root, "evil.gif").exists())
    }
}
