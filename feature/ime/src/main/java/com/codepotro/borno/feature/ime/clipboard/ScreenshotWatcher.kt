package com.codepotro.borno.feature.ime.clipboard

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Copies new screenshots into the clipboard. Only files that look like screenshots
 * are read, and only the last two hours are picked up the first time.
 */
class ScreenshotWatcher(context: Context, private val manager: SandboxedClipboardManager) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanLock = Mutex()
    private var observer: ContentObserver? = null
    private val scanRunnable = Runnable { scan(notify = true) }

    /** Safe to call many times. Does nothing until photo access is granted. */
    fun start() {
        if (!hasImageAccess(appContext)) return
        if (observer == null) {
            val obs = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    handler.removeCallbacks(scanRunnable)
                    handler.postDelayed(scanRunnable, 700L)
                }
            }
            try {
                appContext.contentResolver.registerContentObserver(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, obs
                )
                observer = obs
            } catch (_: Exception) {
            }
        }
        scan(notify = false)
    }

    fun stop() {
        handler.removeCallbacks(scanRunnable)
        observer?.let { runCatching { appContext.contentResolver.unregisterContentObserver(it) } }
        observer = null
    }

    fun scan(notify: Boolean) {
        scope.launch {
            try {
                importRecent(notify)
            } catch (_: Exception) {
            }
        }
    }

    private class Shot(val id: Long, val dateAdded: Long, val mime: String)

    private suspend fun importRecent(notify: Boolean) = scanLock.withLock {
        if (!manager.historyEnabled || !hasImageAccess(appContext) || !isUserUnlocked()) return@withLock
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val nowSec = System.currentTimeMillis() / 1000
        val since = maxOf(prefs.getLong(KEY_MARK, 0L), nowSec - RECENT_WINDOW_SEC)

        val shots = ArrayList<Shot>()
        var maxSeen = since
        val pathColumn = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            legacyPathColumn()
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.MIME_TYPE,
            pathColumn
        )
        appContext.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Images.Media.DATE_ADDED} > ?",
            arrayOf(since.toString()),
            "${MediaStore.Images.Media.DATE_ADDED} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val date = c.getLong(2)
                if (date > maxSeen) maxSeen = date
                val name = c.getString(1).orEmpty()
                val path = c.getString(4).orEmpty()
                if (looksLikeScreenshot(name, path)) {
                    shots.add(Shot(c.getLong(0), date, c.getString(3).orEmpty()))
                }
            }
        }

        var allCopied = true
        for ((index, shot) in shots.withIndex()) {
            val fileName = copyToStore(shot)
            if (fileName == null) {
                allCopied = false
                continue
            }
            val isNewest = index == shots.lastIndex
            val isFresh = shot.dateAdded >= nowSec - FRESH_WINDOW_SEC
            withContext(Dispatchers.Main) {
                manager.addImage(fileName, shot.dateAdded * 1000L, notifyQuickPaste = notify && isNewest && isFresh)
            }
        }
        // A failed copy is retried on the next scan.
        if (allCopied) prefs.edit().putLong(KEY_MARK, maxSeen).apply()
    }

    private fun copyToStore(shot: Shot): String? {
        return try {
            val ext = when (shot.mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val name = "${UUID.randomUUID()}.$ext"
            val dir = manager.imageDir
            if (!dir.exists()) dir.mkdirs()
            val src = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, shot.id)
            val out = File(dir, name)
            val input = appContext.contentResolver.openInputStream(src) ?: return null
            input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            if (out.length() == 0L) {
                out.delete()
                null
            } else name
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun legacyPathColumn(): String = MediaStore.MediaColumns.DATA

    private fun isUserUnlocked(): Boolean {
        val um = appContext.getSystemService(UserManager::class.java)
        return um?.isUserUnlocked ?: true
    }

    companion object {
        private const val PREFS = "kiebord_clip_screenshots"
        private const val KEY_MARK = "last_date_added"
        private const val KEY_ASKED = "permission_asked"
        const val RECENT_WINDOW_SEC = 2 * 60 * 60L
        private const val FRESH_WINDOW_SEC = 90L

        fun looksLikeScreenshot(displayName: String, path: String): Boolean {
            val text = "$path/$displayName".lowercase()
            return listOf("screenshot", "screen_shot", "screen-shot", "screen shot").any { it in text }
        }

        fun requiredPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

        fun hasImageAccess(context: Context): Boolean =
            requiredPermissions().all {
                context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
            }

        fun shouldAskFirstTime(context: Context): Boolean =
            !hasImageAccess(context) &&
                !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ASKED, false)

        /** Treats every screenshot taken until now as already handled. */
        fun skipExisting(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_MARK, System.currentTimeMillis() / 1000).apply()
        }

        fun markAsked(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ASKED, true).apply()
        }
    }
}
