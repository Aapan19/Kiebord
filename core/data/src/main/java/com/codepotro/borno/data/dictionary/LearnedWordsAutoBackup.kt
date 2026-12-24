package com.codepotro.borno.data.dictionary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps one learned-words file up to date in a folder chosen by the user.
 * The folder is outside the app, so the file stays after an uninstall.
 */
object LearnedWordsAutoBackup {
    private const val PREFS = "kiebord_learned_backup"
    private const val KEY_FOLDER = "folder_uri"
    private const val KEY_LAST_TIME = "last_time"
    private const val KEY_LAST_HASH = "last_hash"
    private const val MIN_INTERVAL_MS = 60 * 60 * 1000L
    private const val MIME = "application/octet-stream"

    private val mutex = Mutex()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun folder(context: Context): Uri? = prefs(context).getString(KEY_FOLDER, null)?.let(Uri::parse)

    fun lastBackupTime(context: Context): Long = prefs(context).getLong(KEY_LAST_TIME, 0L)

    /**
     * Turns auto backup on. A backup already in the folder (for example from
     * before a reinstall) is restored first, so it is never overwritten blindly.
     */
    suspend fun enable(context: Context, folder: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            val existing = findFile(context, folder)
            if (existing != null) {
                val text = context.contentResolver.openInputStream(existing)
                    ?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@withContext false
                if (text.isNotBlank()) {
                    // Refuse to replace a file that cannot be read as a backup.
                    val backup = LearnedWordsBackup.decode(text) ?: return@withContext false
                    LearnedWordsBackup.restore(
                        backup,
                        SwadhinSuggestionChoiceRepository.getInstance(context),
                        UserDictionaryRepository.getInstance(context),
                        SwadhinSuggestionChoiceRepository.getPhoneticInstance(context),
                        SwadhinSuggestionChoiceRepository.getAvroInstance(context)
                    )
                }
            }
            prefs(context).edit()
                .putString(KEY_FOLDER, folder.toString())
                .remove(KEY_LAST_HASH)
                .remove(KEY_LAST_TIME)
                .apply()
            backupNow(context)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun disable(context: Context) {
        prefs(context).edit().clear().apply()
    }

    /** Called when the keyboard closes; writes at most once an hour and only after changes. */
    suspend fun backupIfDue(context: Context) {
        try {
            if (folder(context) == null) return
            if (System.currentTimeMillis() - lastBackupTime(context) < MIN_INTERVAL_MS) return
            backupNow(context)
        } catch (_: Exception) {
            // Storage is locked or the folder is gone; try again next time.
        }
    }

    private suspend fun backupNow(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val folder = folder(context) ?: return@withLock
            val backup = LearnedWordsBackup.capture(
                SwadhinSuggestionChoiceRepository.getInstance(context),
                UserDictionaryRepository.getInstance(context),
                SwadhinSuggestionChoiceRepository.getPhoneticInstance(context),
                SwadhinSuggestionChoiceRepository.getAvroInstance(context)
            )
            // Never replace a saved file with an empty one.
            if (backup.isEmpty) return@withLock
            val text = backup.encode()
            val hash = text.hashCode()
            if (prefs(context).getInt(KEY_LAST_HASH, 0) == hash) return@withLock

            val file = findFile(context, folder) ?: DocumentsContract.createDocument(
                context.contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder)),
                MIME,
                LearnedWordsBackup.FILE_NAME
            ) ?: return@withLock
            context.contentResolver.openOutputStream(file, "wt")?.use {
                it.write(text.toByteArray(Charsets.UTF_8))
            } ?: return@withLock
            prefs(context).edit()
                .putInt(KEY_LAST_HASH, hash)
                .putLong(KEY_LAST_TIME, System.currentTimeMillis())
                .apply()
        }
    }

    private fun findFile(context: Context, folder: Uri): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            folder, DocumentsContract.getTreeDocumentId(folder)
        )
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == LearnedWordsBackup.FILE_NAME) {
                    return DocumentsContract.buildDocumentUriUsingTree(folder, cursor.getString(0))
                }
            }
        }
        return null
    }
}
