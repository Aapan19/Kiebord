package com.codepotro.borno.feature.ime.clipboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class ClipboardEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isOtp: Boolean = false,
    val imageName: String? = null
) {
    val isImage: Boolean get() = imageName != null
}

class SandboxedClipboardManager internal constructor(
    private val filesDir: File,
    private val systemClipboard: ClipboardManager? = null,
    context: Context? = null,
    private val isStorageUnlocked: () -> Boolean = { true }
) {
    private val appContext = context?.applicationContext

    constructor(context: Context) : this(
        filesDir = context.applicationContext.filesDir,
        systemClipboard = context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager,
        context = context,
        isStorageUnlocked = { isUserUnlocked(context.applicationContext) }
    )

    private val prefsContext: Context? = appContext?.let { ctx ->
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            if (ctx.isDeviceProtectedStorage) ctx else ctx.createDeviceProtectedStorageContext()
        } else {
            ctx
        }
    }

    @Volatile
    private var diskLoaded = false
    private val loadLock = Any()

    val isHistoryLoaded: Boolean
        get() = diskLoaded

    val clips = mutableStateListOf<ClipboardEntry>()

    var quickPasteClip by mutableStateOf<ClipboardEntry?>(null)

    private val storageFile by lazy { File(filesDir, "kiebord_clipboard_v1.json") }
    internal val imageDir by lazy { File(filesDir, "clipboard_images") }
    private var lastDeleteKeyTime = 0L
    private var watcher: ScreenshotWatcher? = null

    /** Null when the manager has no Android context (unit tests). */
    fun screenshotWatcher(): ScreenshotWatcher? =
        appContext?.let { ctx -> watcher ?: ScreenshotWatcher(ctx, this).also { watcher = it } }
    private val ioScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val fileWriteMutex = Mutex()

    private var lastSyncedText: String? = null
    private var lastSyncedTimestamp: Long = 0L

    @Volatile
    private var autoDeleteRecentClipsEnabled: Boolean = false
    @Volatile
    private var autoDeleteRecentClipsDurationHours: Int = 24

    private var historyEnabledState by mutableStateOf(true)

    /** When false nothing new is saved (text or screenshots); clips already saved stay until deleted. */
    val historyEnabled: Boolean get() = historyEnabledState

    init {
        loadHistoryEnabledFromPrefs()
        loadAutoDeletePolicyFromPrefs()
        if (isStorageUnlockedSafe()) {
            diskLoaded = loadClipsFromDiskSync()
        }
        purgeExpiredRecentClipsFromPrefs()
        if (appContext != null) {
            ioScope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    syncFromSystemClipboard()
                }
            }
        }
    }

    private fun extractPrimaryClipText(cm: ClipboardManager, callingContext: Context? = null): String? {
        if (!cm.hasPrimaryClip()) return null
        val clipData = cm.primaryClip ?: return null
        val targetContext = callingContext ?: appContext
        for (i in 0 until clipData.itemCount) {
            val item = clipData.getItemAt(i) ?: continue
            val text = item.text?.toString()
                ?: runCatching { item.coerceToText(targetContext)?.toString() }.getOrNull()
                ?: item.htmlText?.let {
                    runCatching {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                            android.text.Html.fromHtml(it, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
                        } else {
                            @Suppress("DEPRECATION")
                            android.text.Html.fromHtml(it).toString()
                        }
                    }.getOrNull()
                }
                ?: item.htmlText

            if (!text.isNullOrBlank()) {
                return text
            }
        }
        return null
    }

    private fun clearSystemClipboardIfMatching(predicate: (String) -> Boolean) {
        try {
            val cm = (appContext?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?: systemClipboard
                ?: return
            val currentText = extractPrimaryClipText(cm)?.trim() ?: return
            if (predicate(currentText)) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    cm.clearPrimaryClip()
                } else {
                    cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
                lastSyncedText = null
                lastSyncedTimestamp = 0L
            }
        } catch (_: Exception) {}
    }

    private fun isStorageUnlockedSafe(): Boolean =
        runCatching { isStorageUnlocked() }.getOrDefault(true)

    fun reloadAfterUnlock(): Boolean {
        if (diskLoaded) return true
        if (!isStorageUnlockedSafe()) return false
        synchronized(loadLock) {
            if (diskLoaded) return true
            val sessionClips = clips.toList()
            val persisted = readClipsFromDisk() ?: return false
            val sessionTexts = sessionClips.mapTo(HashSet()) { it.text }
            val merged = ArrayList<ClipboardEntry>(sessionClips.size + persisted.size)
            merged.addAll(sessionClips)
            val sessionIds = sessionClips.mapTo(HashSet()) { it.id }
            for (entry in persisted) {
                if (entry.isImage) {
                    if (entry.id !in sessionIds) merged.add(entry)
                    continue
                }
                if (entry.text in sessionTexts) {
                    if (entry.isPinned) {
                        val idx = merged.indexOfFirst { it.text == entry.text }
                        if (idx >= 0 && !merged[idx].isPinned) {
                            merged[idx] = merged[idx].copy(isPinned = true)
                        }
                    }
                } else {
                    merged.add(entry)
                }
            }
            val trimmed = enforceUnpinnedLimit(merged)
            clips.clear()
            clips.addAll(trimmed)
            quickPasteClip?.let { qp -> if (trimmed.none { it.id == qp.id }) quickPasteClip = null }
            diskLoaded = true
            if (sessionClips.isNotEmpty()) {
                saveClipsToDisk()
            }
            return true
        }
    }

    /** Keeps the newest 30 unpinned screenshots. Text clips and pinned items have no limit. */
    private fun enforceUnpinnedLimit(list: List<ClipboardEntry>): List<ClipboardEntry> {
        val keep = list.filter { it.isImage && !it.isPinned }
            .sortedByDescending { it.timestamp }
            .take(MAX_UNPINNED_IMAGES)
            .map { it.id }
            .toSet()
        return list.filter { entry ->
            if (entry.isImage && !entry.isPinned && entry.id !in keep) {
                deleteImageFile(entry)
                false
            } else {
                true
            }
        }
    }

    fun updateHistoryEnabled(enabled: Boolean) {
        if (enabled == historyEnabledState) return
        historyEnabledState = enabled
        if (!enabled) quickPasteClip = null
        val ctx = prefsContext ?: return
        runCatching {
            ctx.getSharedPreferences("kiebord_fast_cache", Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_HISTORY_ENABLED, enabled).apply()
        }
        // Screenshots taken while history was off must not be picked up afterwards.
        if (enabled) appContext?.let { ScreenshotWatcher.skipExisting(it) }
    }

    private fun loadHistoryEnabledFromPrefs() {
        val ctx = prefsContext ?: return
        runCatching {
            historyEnabledState = ctx.getSharedPreferences("kiebord_fast_cache", Context.MODE_PRIVATE)
                .getBoolean(KEY_HISTORY_ENABLED, true)
        }
    }

    /** Password managers and the system mark copies like passwords as sensitive (Android 13 flag). */
    private fun isSensitiveClip(cm: ClipboardManager): Boolean = runCatching {
        cm.primaryClipDescription?.extras?.getBoolean(EXTRA_IS_SENSITIVE, false) == true
    }.getOrDefault(false)

    fun syncFromSystemClipboard(callingContext: Context? = null, forceNotify: Boolean = false) {
        try {
            reloadAfterUnlock()
            purgeExpiredOtps()
            purgeExpiredRecentClipsFromPrefs()
            val cm = (callingContext?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?: (appContext?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?: systemClipboard
                ?: return

            if (isSensitiveClip(cm)) {
                // Never stored, and no paste pop-up: the old one would be mistaken for this copy.
                quickPasteClip = null
                return
            }

            val foundText = extractPrimaryClipText(cm, callingContext) ?: return
            val trimmed = foundText.trim()
            if (trimmed.isEmpty()) return

            val clipTimestamp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                try {
                    cm.primaryClipDescription?.timestamp ?: 0L
                } catch (_: Exception) { 0L }
            } else {
                0L
            }

            val now = System.currentTimeMillis()
            if (autoDeleteRecentClipsEnabled && clipTimestamp > 0L) {
                val cutoff = now - (autoDeleteRecentClipsDurationHours.coerceIn(1, 48) * 3600_000L)
                val isPinnedMatch = clips.any { it.isPinned && it.text == trimmed }
                if (!isPinnedMatch && clipTimestamp < cutoff) {
                    clearSystemClipboardIfMatching { it == trimmed }
                    return
                }
            }

            val isNewCopy = forceNotify || (trimmed != lastSyncedText) || (clipTimestamp > 0L && clipTimestamp != lastSyncedTimestamp)

            if (clipTimestamp > 0L) {
                lastSyncedTimestamp = clipTimestamp
            }
            lastSyncedText = trimmed

            if (isNewCopy) {
                val effectiveTimestamp = if (clipTimestamp in 1L..now) clipTimestamp else now
                addClip(trimmed, notifyQuickPaste = true, timestamp = effectiveTimestamp)
            }
        } catch (_: Exception) {}
    }

    fun addClip(
        text: String,
        notifyQuickPaste: Boolean = true,
        timestamp: Long = System.currentTimeMillis()
    ): ClipboardEntry? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || !historyEnabled) return null
        if (ClipboardSensitiveDetector.isSensitive(trimmed)) {
            // Sensitive content (OTP, card number, password-like): never stored.
            quickPasteClip = null
            return null
        }

        val existingIndex = clips.indexOfFirst { it.text == trimmed }
        val entry = if (existingIndex >= 0) {
            val existing = clips[existingIndex]
            clips.removeAt(existingIndex)
            val updated = existing.copy(id = java.util.UUID.randomUUID().toString(), timestamp = timestamp)
            clips.add(0, updated)
            updated
        } else {
            val isOtp = isPotentialOtp(trimmed)
            val newEntry = ClipboardEntry(
                id = java.util.UUID.randomUUID().toString(),
                text = trimmed,
                timestamp = timestamp,
                isOtp = isOtp
            )
            clips.add(0, newEntry)
            newEntry
        }

        if (notifyQuickPaste) {
            quickPasteClip = entry
        }

        saveClipsToDisk()
        return entry
    }

    fun addImage(
        imageName: String,
        timestamp: Long = System.currentTimeMillis(),
        notifyQuickPaste: Boolean = true
    ): ClipboardEntry? {
        if (!File(imageDir, imageName).exists()) return null
        if (!historyEnabled) {
            File(imageDir, imageName).delete()
            return null
        }
        val entry = ClipboardEntry(text = "", timestamp = timestamp, imageName = imageName)
        val index = clips.indexOfFirst { it.timestamp < timestamp }.let { if (it < 0) clips.size else it }
        clips.add(index, entry)
        val trimmed = enforceUnpinnedLimit(clips.toList())
        if (trimmed.size != clips.size) {
            clips.clear()
            clips.addAll(trimmed)
        }
        if (notifyQuickPaste && clips.any { it.id == entry.id }) {
            quickPasteClip = entry
        }
        saveClipsToDisk()
        return entry
    }

    fun imageFile(entry: ClipboardEntry): File? = entry.imageName?.let { File(imageDir, it) }

    fun imageMime(entry: ClipboardEntry): String = when (entry.imageName?.substringAfterLast('.', "")) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    private fun deleteImageFile(entry: ClipboardEntry) {
        val name = entry.imageName ?: return
        runCatching { File(imageDir, name).delete() }
    }

    /** Two quick backspaces close the screenshot paste pop-up (text is deleted as usual). */
    fun onDeleteKey(now: Long = System.currentTimeMillis()) {
        if (quickPasteClip != null && now - lastDeleteKeyTime <= DOUBLE_DELETE_WINDOW_MS) {
            quickPasteClip = null
        }
        lastDeleteKeyTime = now
    }

    fun clearQuickPaste() {
        quickPasteClip = null
    }

    fun togglePin(entry: ClipboardEntry) {
        val index = clips.indexOfFirst { it.id == entry.id }
        if (index >= 0) {
            val updated = entry.copy(isPinned = !entry.isPinned)
            clips[index] = updated
            saveClipsToDisk()
        }
    }

    /** Replaces the text of a text clip, keeping its pin and position. Returns false if nothing changed. */
    fun updateClipText(id: String, newText: String): Boolean {
        val trimmed = newText.trim()
        val index = clips.indexOfFirst { it.id == id }
        if (index < 0 || trimmed.isEmpty()) return false
        val old = clips[index]
        if (old.isImage || old.text == trimmed) return false
        // If the edited text equals another clip, keep one copy (pinned if either was pinned).
        val dupIndex = clips.indexOfFirst { it.id != id && !it.isImage && it.text == trimmed }
        val pinned = old.isPinned || (dupIndex >= 0 && clips[dupIndex].isPinned)
        clips[index] = old.copy(text = trimmed, isPinned = pinned, isOtp = isPotentialOtp(trimmed))
        if (dupIndex >= 0) clips.removeAt(if (dupIndex > index) dupIndex else dupIndex)
        saveClipsToDisk()
        return true
    }

    fun deleteClip(entry: ClipboardEntry) {
        if (entry.isImage) deleteImageFile(entry)
        clips.removeAll { it.id == entry.id }
        if (quickPasteClip?.id == entry.id) {
            quickPasteClip = null
        }
        clearSystemClipboardIfMatching { it == entry.text.trim() }
        saveClipsToDisk()
    }

    fun deleteClips(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val deletedTexts = clips.filter { it.id in idSet }.map { it.text.trim() }.toSet()
        clips.filter { it.id in idSet && it.isImage }.forEach { deleteImageFile(it) }
        clips.removeAll { it.id in idSet }
        if (quickPasteClip?.id in idSet) {
            quickPasteClip = null
        }
        clearSystemClipboardIfMatching { it in deletedTexts }
        saveClipsToDisk()
    }

    fun clearAllUnpinned() {
        val unpinnedTexts = clips.filter { !it.isPinned }.map { it.text.trim() }.toSet()
        clips.filter { !it.isPinned && it.isImage }.forEach { deleteImageFile(it) }
        clips.removeAll { !it.isPinned }
        if (quickPasteClip?.isPinned == false) {
            quickPasteClip = null
        }
        clearSystemClipboardIfMatching { it in unpinnedTexts }
        saveClipsToDisk()
    }

    fun clearAll() {
        clips.filter { it.isImage }.forEach { deleteImageFile(it) }
        clips.clear()
        quickPasteClip = null
        clearSystemClipboardIfMatching { true }
        saveClipsToDisk()
    }

    suspend fun importParsedClips(
        items: List<BornoImportItem>,
        replaceExisting: Boolean
    ): BornoImportResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
        if (replaceExisting) {
            clips.removeAll { !it.isImage }
            quickPasteClip = null
            var pinnedCount = 0
            val deduplicated = mutableListOf<ClipboardEntry>()
            val seenTexts = mutableSetOf<String>()

            for (item in items) {
                val trimmed = item.text.trim()
                if (trimmed.isEmpty()) continue
                if (seenTexts.add(trimmed)) {
                    if (item.isPinned) pinnedCount++
                    deduplicated.add(
                        ClipboardEntry(
                            text = trimmed,
                            timestamp = if (item.timestamp > 0) item.timestamp else System.currentTimeMillis(),
                            isPinned = item.isPinned,
                            isOtp = false
                        )
                    )
                } else if (item.isPinned) {
                    val idx = deduplicated.indexOfFirst { it.text == trimmed }
                    if (idx >= 0 && !deduplicated[idx].isPinned) {
                        deduplicated[idx] = deduplicated[idx].copy(isPinned = true)
                        pinnedCount++
                    }
                }
            }
            clips.addAll(deduplicated)
            saveClipsToDiskAwait()
            BornoImportResult(
                totalFound = items.size,
                importedCount = deduplicated.size,
                updatedPinnedCount = 0,
                skippedDuplicates = items.size - deduplicated.size
            )
        } else {
            var importedCount = 0
            var updatedPinnedCount = 0
            var skippedDuplicates = 0
            val toAdd = mutableListOf<ClipboardEntry>()

            for (item in items) {
                val trimmed = item.text.trim()
                if (trimmed.isEmpty()) continue

                val existingIndex = clips.indexOfFirst { it.text == trimmed }
                if (existingIndex >= 0) {
                    val existing = clips[existingIndex]
                    if (item.isPinned && !existing.isPinned) {
                        clips[existingIndex] = existing.copy(isPinned = true)
                        updatedPinnedCount++
                    } else {
                        skippedDuplicates++
                    }
                } else {
                    toAdd.add(
                        ClipboardEntry(
                            text = trimmed,
                            timestamp = if (item.timestamp > 0) item.timestamp else System.currentTimeMillis(),
                            isPinned = item.isPinned,
                            isOtp = false
                        )
                    )
                    importedCount++
                }
            }
            clips.addAll(0, toAdd)
            saveClipsToDiskAwait()
            BornoImportResult(
                totalFound = items.size,
                importedCount = importedCount,
                updatedPinnedCount = updatedPinnedCount,
                skippedDuplicates = skippedDuplicates
            )
        }
    }

    suspend fun importBornoClipboardBackup(
        inputStream: java.io.InputStream,
        replaceExisting: Boolean = false
    ): Result<BornoImportResult> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val items = BornoClipboardBackupHelper.parseBornoBackup(inputStream)
            if (items.isEmpty()) {
                throw IllegalArgumentException("No valid clipboard items found in backup file.")
            }
            importParsedClips(items, replaceExisting)
        }
    }

    suspend fun exportClipboardBackup(
        outputStream: java.io.OutputStream
    ): Result<Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val snapshot = clips.filter { !it.isImage }
            val success = BornoClipboardBackupHelper.writeBornoBackup(snapshot, outputStream)
            if (!success) {
                throw java.io.IOException("Failed to write clipboard backup to output stream.")
            }
            snapshot.size
        }
    }

    fun purgeOldClips() {
        val pinned = clips.filter { it.isPinned }
        val recentUnpinned = clips.filter { !it.isPinned && !it.isImage }.take(5)
        val unpinnedImages = clips.filter { !it.isPinned && it.isImage }
        clips.clear()
        clips.addAll((pinned + recentUnpinned + unpinnedImages).distinctBy { it.id })
        saveClipsToDisk()
    }

    private fun purgeExpiredOtps() {
        val now = System.currentTimeMillis()
        val fiveMinutes = 5 * 60 * 1000L
        val expiredOtps = clips.filter { it.isOtp && !it.isPinned && (now - it.timestamp > fiveMinutes) }
        if (expiredOtps.isNotEmpty()) {
            val expiredIds = expiredOtps.map { it.id }.toSet()
            val expiredTexts = expiredOtps.map { it.text.trim() }.toSet()
            clips.removeAll { it.id in expiredIds }
            if (quickPasteClip?.id in expiredIds) {
                quickPasteClip = null
            }
            clearSystemClipboardIfMatching { it in expiredTexts }
            saveClipsToDisk()
        }
    }

    fun updateAutoDeletePolicy(enabled: Boolean, durationHours: Int) {
        val clamped = durationHours.coerceIn(1, 48)
        autoDeleteRecentClipsEnabled = enabled
        autoDeleteRecentClipsDurationHours = clamped
        val ctx = prefsContext
        if (ctx != null) {
            try {
                ctx.getSharedPreferences("kiebord_fast_cache", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("auto_delete_recent_clips", enabled)
                    .putInt("auto_delete_recent_clips_duration_hours", clamped)
                    .apply()
            } catch (_: Exception) {}
        }
        if (enabled) {
            purgeExpiredRecentClips(clamped)
        }
    }

    fun purgeExpiredClips() {
        purgeExpiredOtps()
        purgeExpiredRecentClipsFromPrefs()
    }

    fun purgeExpiredRecentClips(durationHours: Int) {
        val now = System.currentTimeMillis()
        val cutoff = now - (durationHours.coerceIn(1, 48) * 3600_000L)
        val expired = clips.filter { !it.isPinned && it.timestamp < cutoff }
        if (expired.isNotEmpty()) {
            val expiredIds = expired.map { it.id }.toSet()
            expired.filter { it.isImage }.forEach { deleteImageFile(it) }
            val expiredTexts = expired.map { it.text.trim() }.toSet()
            clips.removeAll { it.id in expiredIds }
            if (quickPasteClip?.id in expiredIds) {
                quickPasteClip = null
            }
            clearSystemClipboardIfMatching { it in expiredTexts }
            saveClipsToDisk()
        }
    }

    private fun loadAutoDeletePolicyFromPrefs() {
        val ctx = prefsContext ?: return
        try {
            val prefs = ctx.getSharedPreferences("kiebord_fast_cache", Context.MODE_PRIVATE)
            autoDeleteRecentClipsEnabled = prefs.getBoolean("auto_delete_recent_clips", autoDeleteRecentClipsEnabled)
            autoDeleteRecentClipsDurationHours = prefs.getInt("auto_delete_recent_clips_duration_hours", autoDeleteRecentClipsDurationHours).coerceIn(1, 48)
        } catch (_: Exception) {}
    }

    private fun purgeExpiredRecentClipsFromPrefs() {
        loadAutoDeletePolicyFromPrefs()
        if (autoDeleteRecentClipsEnabled) {
            purgeExpiredRecentClips(autoDeleteRecentClipsDurationHours)
        }
    }

    private fun isPotentialOtp(text: String): Boolean {
        return ClipboardSensitiveDetector.isOtp(text)
    }

    private fun writeClipsToFileDirect(snapshot: List<ClipboardEntry>) {
        try {
            val sb = StringBuilder()
            sb.append("[\n")
            for (i in snapshot.indices) {
                val entry = snapshot[i]
                sb.append("  {\n")
                sb.append("    \"id\": \"").append(BornoClipboardBackupHelper.escapeJson(entry.id)).append("\",\n")
                sb.append("    \"text\": \"").append(BornoClipboardBackupHelper.escapeJson(entry.text)).append("\",\n")
                sb.append("    \"timestamp\": ").append(entry.timestamp).append(",\n")
                sb.append("    \"isPinned\": ").append(entry.isPinned).append(",\n")
                sb.append("    \"isOtp\": ").append(entry.isOtp)
                if (entry.imageName != null) {
                    sb.append(",\n    \"image\": \"").append(BornoClipboardBackupHelper.escapeJson(entry.imageName)).append("\"")
                }
                sb.append("\n")
                sb.append("  }")
                if (i < snapshot.size - 1) sb.append(",")
                sb.append("\n")
            }
            sb.append("]\n")

            val parent = storageFile.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val tempFile = File(filesDir, "kiebord_clipboard_v1.tmp")
            tempFile.writeText(sb.toString())
            if (tempFile.exists()) {
                if (!tempFile.renameTo(storageFile)) {
                    if (storageFile.exists()) {
                        storageFile.delete()
                    }
                    tempFile.renameTo(storageFile)
                }
            }
        } catch (_: Exception) {}
    }

    private fun saveClipsToDisk() {
        if (!diskLoaded && !reloadAfterUnlock()) return
        ioScope.launch {
            fileWriteMutex.withLock {
                // Take the snapshot while holding the lock, so a save queued earlier can never
                // overwrite the file with an older list after a newer save has finished.
                writeClipsToFileDirect(clips.toList())
            }
        }
    }

    suspend fun saveClipsToDiskAwait() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (!diskLoaded && !reloadAfterUnlock()) return@withContext
        fileWriteMutex.withLock {
            writeClipsToFileDirect(clips.toList())
        }
    }

    private fun loadClipsFromDiskSync(): Boolean {
        val loaded = readClipsFromDisk() ?: return false
        clips.clear()
        clips.addAll(loaded)
        return true
    }

    @Suppress("UNCHECKED_CAST")
    private fun readClipsFromDisk(): List<ClipboardEntry>? {
        try {
            if (!storageFile.exists()) return emptyList()
            val jsonStr = storageFile.readText()
            if (jsonStr.isBlank()) return emptyList()
            val parsed = BornoClipboardBackupHelper.MiniJson.parse(jsonStr) as? List<Map<String, Any?>> ?: return null
            val loaded = mutableListOf<ClipboardEntry>()
            for (map in parsed) {
                val id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString()
                val text = map["text"] as? String ?: ""
                val timestamp = when (val t = map["timestamp"]) {
                    is Number -> t.toLong()
                    is String -> t.toLongOrNull() ?: System.currentTimeMillis()
                    else -> System.currentTimeMillis()
                }
                val isPinned = map["isPinned"] as? Boolean ?: (map["isPinned"] == 1 || map["isPinned"] == "1")
                val isOtp = map["isOtp"] as? Boolean ?: (map["isOtp"] == 1 || map["isOtp"] == "1")
                val imageName = (map["image"] as? String)?.takeIf { it.isNotBlank() && File(imageDir, it).exists() }
                if (text.isNotBlank() || imageName != null) {
                    loaded.add(
                        ClipboardEntry(
                            id = id,
                            text = text,
                            timestamp = timestamp,
                            isPinned = isPinned,
                            isOtp = isOtp,
                            imageName = imageName
                        )
                    )
                }
            }
            return loaded
        } catch (_: Exception) {
            return null
        }
    }

    companion object {
        internal const val MAX_UNPINNED_IMAGES = 30
        private const val KEY_HISTORY_ENABLED = "clipboard_history_enabled"
        private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
        private const val DOUBLE_DELETE_WINDOW_MS = 800L

        @Volatile
        private var instance: SandboxedClipboardManager? = null

        private fun isUserUnlocked(context: Context): Boolean {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.N) return true
            val userManager = context.getSystemService(android.os.UserManager::class.java)
            return userManager?.isUserUnlocked ?: true
        }

        fun getInstance(context: Context): SandboxedClipboardManager {
            val manager = instance ?: synchronized(this) {
                instance ?: SandboxedClipboardManager(context.applicationContext).also {
                    instance = it
                }
            }
            if (!manager.isHistoryLoaded) manager.reloadAfterUnlock()
            return manager
        }
    }
}
