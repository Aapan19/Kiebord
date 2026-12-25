package com.codepotro.borno.feature.ime.clipboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SandboxedClipboardManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testAddClipAndQuickPaste() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        val entry = manager.addClip("First clip", notifyQuickPaste = true)
        assertNotNull(entry)
        assertEquals(1, manager.clips.size)
        assertEquals("First clip", manager.clips[0].text)
        assertEquals(entry, manager.quickPasteClip)

        // Adding second clip
        val entry2 = manager.addClip("Second clip", notifyQuickPaste = true)
        assertEquals(2, manager.clips.size)
        assertEquals("Second clip", manager.clips[0].text)
        assertEquals("First clip", manager.clips[1].text)
        assertEquals(entry2, manager.quickPasteClip)
    }

    @Test
    fun testDeleteClipRemovesFromClipsAndClearsQuickPaste() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        val entry1 = manager.addClip("Clip 1", notifyQuickPaste = true)!!
        val entry2 = manager.addClip("Clip 2", notifyQuickPaste = true)!!

        assertEquals(2, manager.clips.size)
        assertEquals(entry2, manager.quickPasteClip)

        // Delete the latest copied clip
        manager.deleteClip(entry2)

        assertEquals(1, manager.clips.size)
        assertEquals(entry1.id, manager.clips[0].id)
        assertNull(manager.quickPasteClip)

        // Syncing must NOT resurrect the deleted clip
        manager.syncFromSystemClipboard()
        assertEquals(1, manager.clips.size)
        assertEquals("Clip 1", manager.clips[0].text)
    }

    @Test
    fun testHistoryOffSavesNothingNewButKeepsSavedClips() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        manager.addClip("Saved before")

        manager.updateHistoryEnabled(false)
        assertNull(manager.addClip("Copied while off"))
        assertNull(manager.quickPasteClip)
        assertEquals(1, manager.clips.size)

        manager.updateHistoryEnabled(true)
        assertNotNull(manager.addClip("Copied after"))
        assertEquals(2, manager.clips.size)
    }

    @Test
    fun testDeleteClipsBatch() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        val entry1 = manager.addClip("Item 1")!!
        val entry2 = manager.addClip("Item 2")!!
        val entry3 = manager.addClip("Item 3")!!

        assertEquals(3, manager.clips.size)

        manager.deleteClips(listOf(entry1.id, entry3.id))
        assertEquals(1, manager.clips.size)
        assertEquals(entry2.id, manager.clips[0].id)
    }

    @Test
    fun testTogglePin() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        val entry = manager.addClip("Pinnable clip")!!
        assertFalse(manager.clips[0].isPinned)

        manager.togglePin(entry)
        assertTrue(manager.clips[0].isPinned)

        manager.togglePin(manager.clips[0])
        assertFalse(manager.clips[0].isPinned)
    }

    @Test
    fun testClearAllUnpinnedKeepsPinned() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        val entry1 = manager.addClip("Unpinned 1")!!
        val entry2 = manager.addClip("Pinned item")!!
        manager.togglePin(entry2)
        val entry3 = manager.addClip("Unpinned 2")!!

        assertEquals(3, manager.clips.size)

        manager.clearAllUnpinned()
        assertEquals(1, manager.clips.size)
        assertEquals("Pinned item", manager.clips[0].text)
        assertTrue(manager.clips[0].isPinned)
    }

    @Test
    fun testClearAll() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        manager.addClip("A")
        val b = manager.addClip("B")!!
        manager.togglePin(b)

        assertEquals(2, manager.clips.size)

        manager.clearAll()
        assertEquals(0, manager.clips.size)
        assertNull(manager.quickPasteClip)
    }

    @Test
    fun testDuplicateClipMovedToTop() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        manager.addClip("Alpha")
        manager.addClip("Beta")
        assertEquals(2, manager.clips.size)
        assertEquals("Beta", manager.clips[0].text)
        assertEquals("Alpha", manager.clips[1].text)

        // Adding "Alpha" again should move it to index 0
        manager.addClip("Alpha")
        assertEquals(2, manager.clips.size)
        assertEquals("Alpha", manager.clips[0].text)
        assertEquals("Beta", manager.clips[1].text)
    }

    @Test
    fun testDirectBootDoesNotWipePersistedHistory() {
        val seed = SandboxedClipboardManager(filesDir = tempFolder.root)
        val pinned = seed.addClip("Pinned before reboot")!!
        seed.togglePin(pinned)
        seed.addClip("Recent before reboot")
        kotlinx.coroutines.runBlocking { seed.saveClipsToDiskAwait() }

        var unlocked = false
        val locked = SandboxedClipboardManager(
            filesDir = tempFolder.root,
            isStorageUnlocked = { unlocked }
        )
        assertFalse(locked.isHistoryLoaded)
        assertEquals(0, locked.clips.size)

        locked.addClip("Copied on lock screen")
        kotlinx.coroutines.runBlocking { locked.saveClipsToDiskAwait() }
        val untouched = SandboxedClipboardManager(filesDir = tempFolder.root)
        assertEquals(2, untouched.clips.size)

        unlocked = true
        assertTrue(locked.reloadAfterUnlock())
        assertTrue(locked.isHistoryLoaded)
        assertEquals(3, locked.clips.size)
        assertEquals("Copied on lock screen", locked.clips[0].text)
        assertTrue(locked.clips.first { it.text == "Pinned before reboot" }.isPinned)

        kotlinx.coroutines.runBlocking { locked.saveClipsToDiskAwait() }
        val reloaded = SandboxedClipboardManager(filesDir = tempFolder.root)
        assertEquals(3, reloaded.clips.size)
    }

    @Test
    fun testPersistenceSaveAndReload() {
        val manager1 = SandboxedClipboardManager(filesDir = tempFolder.root)
        val entry1 = manager1.addClip("Saved clip 1")!!
        manager1.togglePin(entry1)
        manager1.addClip("Saved clip 2")

        // Wait/force synchronous write for test
        kotlinx.coroutines.runBlocking {
            manager1.saveClipsToDiskAwait()
        }

        // New instance loaded from same folder
        val manager2 = SandboxedClipboardManager(filesDir = tempFolder.root)
        assertEquals(2, manager2.clips.size)
        val loaded1 = manager2.clips.firstOrNull { it.text == "Saved clip 1" }
        assertNotNull(loaded1)
        assertTrue(loaded1!!.isPinned)

        val loaded2 = manager2.clips.firstOrNull { it.text == "Saved clip 2" }
        assertNotNull(loaded2)
        assertFalse(loaded2!!.isPinned)
    }

    @Test
    fun testUnpinnedTextClipsHaveNoLimit() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        for (i in 1..55) {
            manager.addClip("Clip number $i")
        }

        val unpinned = manager.clips.filter { !it.isPinned }
        assertEquals(55, unpinned.size)
        assertEquals("Clip number 55", unpinned[0].text)
        assertEquals("Clip number 1", unpinned.last().text)
    }

    private fun storeFakeImage(manager: SandboxedClipboardManager, name: String) {
        manager.imageDir.mkdirs()
        java.io.File(manager.imageDir, name).writeBytes(byteArrayOf(1, 2, 3))
    }

    @Test
    fun testUnpinnedScreenshotsAreLimitedToThirtyAndPinnedOnesAreKept() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        storeFakeImage(manager, "pinned.png")
        val pinned = manager.addImage("pinned.png", timestamp = 1_000L, notifyQuickPaste = false)!!
        manager.togglePin(pinned)

        for (i in 1..35) {
            storeFakeImage(manager, "shot$i.png")
            manager.addImage("shot$i.png", timestamp = 2_000L + i, notifyQuickPaste = false)
        }

        val images = manager.clips.filter { it.isImage }
        assertEquals(31, images.size)
        assertEquals(30, images.count { !it.isPinned })
        assertTrue(images.any { it.isPinned })
        assertFalse(java.io.File(manager.imageDir, "shot1.png").exists())
        assertTrue(java.io.File(manager.imageDir, "shot35.png").exists())
        assertTrue(java.io.File(manager.imageDir, "pinned.png").exists())
    }

    @Test
    fun testScreenshotsAndTextAreMixedNewestFirstAndSurviveRestart() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        manager.addClip("old text", notifyQuickPaste = false, timestamp = 1_000L)
        storeFakeImage(manager, "a.png")
        manager.addImage("a.png", timestamp = 3_000L, notifyQuickPaste = false)
        manager.addClip("middle text", notifyQuickPaste = false, timestamp = 2_000L)
        kotlinx.coroutines.runBlocking { manager.saveClipsToDiskAwait() }

        val reloaded = SandboxedClipboardManager(filesDir = tempFolder.root)
        assertEquals(3, reloaded.clips.size)
        assertEquals(1, reloaded.clips.count { it.isImage })
        assertEquals("image/png", reloaded.imageMime(reloaded.clips.first { it.isImage }))
    }

    @Test
    fun testDeletingAScreenshotRemovesItsFile() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        storeFakeImage(manager, "x.png")
        val entry = manager.addImage("x.png", notifyQuickPaste = false)!!

        manager.deleteClip(entry)

        assertFalse(java.io.File(manager.imageDir, "x.png").exists())
        assertTrue(manager.clips.isEmpty())
    }

    @Test
    fun testTwoQuickBackspacesDismissTheScreenshotPopup() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        storeFakeImage(manager, "p.png")
        manager.addImage("p.png")
        assertNotNull(manager.quickPasteClip)

        manager.onDeleteKey(now = 10_000L)
        assertNotNull(manager.quickPasteClip)
        manager.onDeleteKey(now = 10_400L)
        assertNull(manager.quickPasteClip)
    }

    @Test
    fun testSlowBackspacesKeepThePopup() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        storeFakeImage(manager, "q.png")
        manager.addImage("q.png")

        manager.onDeleteKey(now = 10_000L)
        manager.onDeleteKey(now = 12_000L)
        assertNotNull(manager.quickPasteClip)
    }

    @Test
    fun testScreenshotNamesAreRecognised() {
        assertTrue(ScreenshotWatcher.looksLikeScreenshot("Screenshot_20261217-101500.png", "Pictures/Screenshots/"))
        assertTrue(ScreenshotWatcher.looksLikeScreenshot("IMG_1.png", "DCIM/Screenshots/"))
        assertFalse(ScreenshotWatcher.looksLikeScreenshot("IMG_20261217.jpg", "DCIM/Camera/"))
    }

    @Test
    fun testPurgeExpiredRecentClips() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        val now = System.currentTimeMillis()

        val freshClip = manager.addClip("Fresh clip")!!
        val oldClip = manager.addClip("Old clip")!!
        val pinnedOldClip = manager.addClip("Pinned old clip")!!
        manager.togglePin(pinnedOldClip)

        // Mock timestamps: 5 hours ago for old clips
        val fiveHoursAgo = now - (5 * 3600_000L)
        val idxOld = manager.clips.indexOfFirst { it.id == oldClip.id }
        manager.clips[idxOld] = manager.clips[idxOld].copy(timestamp = fiveHoursAgo)

        val idxPinned = manager.clips.indexOfFirst { it.id == pinnedOldClip.id }
        manager.clips[idxPinned] = manager.clips[idxPinned].copy(timestamp = fiveHoursAgo)

        assertEquals(3, manager.clips.size)

        // Purge clips older than 2 hours
        manager.purgeExpiredRecentClips(durationHours = 2)

        assertEquals(2, manager.clips.size)
        assertTrue(manager.clips.any { it.text == "Fresh clip" })
        assertTrue(manager.clips.any { it.text == "Pinned old clip" })
        assertFalse(manager.clips.any { it.text == "Old clip" })
    }

    @Test
    fun testMultipleRapidClipsAddedAndPreservedOrder() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        for (i in 1..10) {
            manager.addClip("Rapid clip $i", notifyQuickPaste = true)
        }

        assertEquals(10, manager.clips.size)
        assertEquals("Rapid clip 10", manager.clips[0].text)
        assertEquals("Rapid clip 1", manager.clips[9].text)
        assertEquals("Rapid clip 10", manager.quickPasteClip?.text)
    }

    @Test
    fun testRapidClipsConcurrentPersistenceSafety() = kotlinx.coroutines.runBlocking {
        val manager1 = SandboxedClipboardManager(filesDir = tempFolder.root)

        for (i in 1..20) {
            manager1.addClip("Item $i")
        }

        manager1.saveClipsToDiskAwait()

        val manager2 = SandboxedClipboardManager(filesDir = tempFolder.root)
        assertEquals(20, manager2.clips.size)
        assertEquals("Item 20", manager2.clips[0].text)
        assertEquals("Item 1", manager2.clips[19].text)
    }

    @Test
    fun testPurgeExpiredRecentClipsClearsExpiredQuickPasteClip() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        val threeHoursAgo = System.currentTimeMillis() - (3 * 3600_000L)

        val expired = manager.addClip("Expired quick paste", notifyQuickPaste = true, timestamp = threeHoursAgo)!!
        assertEquals(expired.id, manager.quickPasteClip?.id)

        manager.purgeExpiredRecentClips(durationHours = 1)

        assertTrue(manager.clips.isEmpty())
        assertEquals(null, manager.quickPasteClip)
    }

    @Test
    fun testUpdateAutoDeletePolicyPurgesImmediatelyAndPersistsInMemory() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)
        val now = System.currentTimeMillis()

        manager.addClip("Old unpinned", timestamp = now - (4 * 3600_000L))
        val pinnedOld = manager.addClip("Old pinned", timestamp = now - (4 * 3600_000L))!!
        manager.togglePin(pinnedOld)
        manager.addClip("Recent unpinned", timestamp = now - (30 * 60_000L))

        manager.updateAutoDeletePolicy(enabled = true, durationHours = 2)

        assertEquals(2, manager.clips.size)
        assertFalse(manager.clips.any { it.text == "Old unpinned" })
        assertTrue(manager.clips.any { it.text == "Old pinned" })
        assertTrue(manager.clips.any { it.text == "Recent unpinned" })

        // Subsequent purgeExpiredClips uses the live in-memory policy
        manager.addClip("Another old clip", timestamp = now - (3 * 3600_000L))
        manager.purgeExpiredClips()
        assertFalse(manager.clips.any { it.text == "Another old clip" })
    }

    @Test
    fun testSensitiveContentIsNotSaved() {
        val manager = SandboxedClipboardManager(filesDir = tempFolder.root)

        // OTP — should be rejected
        assertNull(manager.addClip("1234"))
        assertEquals(0, manager.clips.size)
        assertNull(manager.quickPasteClip)

        // Card number (Luhn valid) — should be rejected
        assertNull(manager.addClip("4111111111111111"))
        assertEquals(0, manager.clips.size)

        // Password-like — should be rejected
        assertNull(manager.addClip("MyP@ssw0rd!"))
        assertEquals(0, manager.clips.size)

        // Token with prefix — should be rejected
        assertNull(manager.addClip("sk-1234567890abcdefghij"))
        assertEquals(0, manager.clips.size)

        // Normal text — should be accepted
        val entry = manager.addClip("Normal text here")
        assertNotNull(entry)
        assertEquals(1, manager.clips.size)
        assertEquals("Normal text here", manager.clips[0].text)
    }
}

