package com.codepotro.borno.data.sticker

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class StickerPack(val name: String, val files: List<String> = emptyList())

@Serializable
data class StickerIndex(
    val version: Int = 1,
    val packs: List<StickerPack> = emptyList(),
    /** Most recently sent first. */
    val recents: List<String> = emptyList()
)

/**
 * The user's own GIFs and stickers, kept in the app's private folder. A file is named by the hash of
 * its content, so the same picture is stored once even when several packs hold it.
 */
class StickerStore(private val dir: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val indexFile get() = File(dir, INDEX_NAME)
    private val revisionState = MutableStateFlow(0)

    /** Changes whenever the packs or recents change, so an open panel can reload. */
    val revision: StateFlow<Int> = revisionState

    @Synchronized
    fun index(): StickerIndex {
        val text = try {
            if (indexFile.isFile) indexFile.readText() else return StickerIndex()
        } catch (_: Exception) {
            return StickerIndex()
        }
        return decodeIndex(text) ?: StickerIndex()
    }

    fun file(name: String): File = File(dir, name)

    /** Adds the pack when there is none of that name. Returns the name used, or null for a blank one. */
    @Synchronized
    fun createPack(name: String): String? {
        val clean = cleanPackName(name) ?: return null
        val current = index()
        if (current.packs.none { it.name == clean }) {
            save(current.copy(packs = current.packs + StickerPack(clean)))
        }
        return clean
    }

    /** Stores a picture in [pack]. Null when it is not a supported picture or is too large. */
    @Synchronized
    fun add(pack: String, input: InputStream): String? {
        val packName = cleanPackName(pack) ?: return null
        val bytes = readLimited(input, MAX_FILE_BYTES) ?: return null
        val extension = extensionOf(bytes) ?: return null
        val name = sha256(bytes) + "." + extension
        dir.mkdirs()
        val target = file(name)
        if (!target.isFile || target.length() != bytes.size.toLong()) target.writeBytes(bytes)
        val current = index()
        val packs = if (current.packs.any { it.name == packName }) current.packs
        else current.packs + StickerPack(packName)
        save(current.copy(packs = packs.map {
            if (it.name == packName && name !in it.files) it.copy(files = it.files + name) else it
        }))
        return name
    }

    @Synchronized
    fun remove(pack: String, name: String) {
        val current = index()
        saveAndClean(current, current.copy(packs = current.packs.map {
            if (it.name == pack) it.copy(files = it.files - name) else it
        }))
    }

    @Synchronized
    fun deletePack(pack: String) {
        val current = index()
        saveAndClean(current, current.copy(packs = current.packs.filterNot { it.name == pack }))
    }

    @Synchronized
    fun recordUsed(name: String) {
        val current = index()
        save(current.copy(recents = (listOf(name) + (current.recents - name)).take(MAX_RECENTS)))
    }

    /** Writes every pack and picture to a backup file. Returns the number of pictures. */
    @Synchronized
    fun export(output: OutputStream): Int {
        val current = index()
        val names = current.packs.flatMap { it.files }.distinct().filter { file(it).isFile }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(INDEX_NAME))
            zip.write(json.encodeToString(StickerIndex.serializer(), current).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                file(name).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return names.size
    }

    /**
     * Adds what a backup holds to what is already here. Entries are read into packs by their content,
     * never written under a name taken from the file. Returns null when it is not a sticker backup.
     */
    @Synchronized
    fun import(input: InputStream): Int? {
        var backup: StickerIndex? = null
        val pictures = HashMap<String, String>()
        val temp = File(dir, "import.tmp")
        temp.deleteRecursively()
        temp.mkdirs()
        try {
            ZipInputStream(input).use { zip ->
                var total = 0L
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++count > MAX_BACKUP_ENTRIES) break
                    val bytes = readLimited(zip, MAX_FILE_BYTES) ?: continue
                    total += bytes.size
                    if (total > MAX_BACKUP_BYTES) break
                    if (entry.name == INDEX_NAME) {
                        backup = decodeIndex(bytes.toString(Charsets.UTF_8))
                    } else if (NAME_PATTERN.matches(entry.name) && extensionOf(bytes) != null) {
                        File(temp, entry.name).writeBytes(bytes)
                        pictures[entry.name] = entry.name
                    }
                }
            }
            val found = backup ?: return null
            val added = HashSet<String>()
            for (pack in found.packs) {
                val name = createPack(pack.name) ?: continue
                for (picture in pack.files) {
                    if (picture !in pictures) continue
                    File(temp, picture).inputStream().use { add(name, it) }?.let { added.add(it) }
                }
            }
            return added.size
        } catch (_: Exception) {
            return null
        } finally {
            temp.deleteRecursively()
        }
    }

    private fun decodeIndex(text: String): StickerIndex? = try {
        val decoded = json.decodeFromString(StickerIndex.serializer(), text)
        decoded.copy(
            packs = decoded.packs.map { pack -> pack.copy(files = pack.files.filter(NAME_PATTERN::matches)) },
            recents = decoded.recents.filter(NAME_PATTERN::matches)
        )
    } catch (_: Exception) {
        null
    }

    private fun saveAndClean(before: StickerIndex, after: StickerIndex) {
        val kept = after.packs.flatMap { it.files }.toSet()
        save(after.copy(recents = after.recents.filter { it in kept }))
        before.packs.flatMap { it.files }.filter { it !in kept }.forEach { file(it).delete() }
    }

    private fun save(index: StickerIndex) {
        dir.mkdirs()
        val temp = File(dir, "$INDEX_NAME.tmp")
        temp.writeText(json.encodeToString(StickerIndex.serializer(), index))
        if (!temp.renameTo(indexFile)) {
            temp.copyTo(indexFile, overwrite = true)
            temp.delete()
        }
        revisionState.value += 1
    }

    companion object {
        const val FOLDER = "stickers"
        const val BACKUP_FILE_NAME = "kiebord_stickers.kbstickers"
        const val DEFAULT_PACK = "My Stickers"
        const val MAX_FILE_BYTES = 8 * 1024 * 1024
        const val MAX_RECENTS = 30
        private const val MAX_BACKUP_BYTES = 300L * 1024 * 1024
        private const val MAX_BACKUP_ENTRIES = 3000
        private const val MAX_PACK_NAME = 24
        private const val INDEX_NAME = "index.json"
        private val NAME_PATTERN = Regex("[0-9a-f]{64}\\.(gif|png|webp|jpg)")

        fun cleanPackName(name: String): String? =
            name.replace('\n', ' ').trim().take(MAX_PACK_NAME).trim().ifEmpty { null }

        fun mimeOf(name: String): String = when (name.substringAfterLast('.')) {
            "gif" -> "image/gif"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        /** The picture type, read from the first bytes rather than trusted from a file name. */
        fun extensionOf(bytes: ByteArray): String? {
            fun at(offset: Int, text: String) = bytes.size >= offset + text.length &&
                text.indices.all { bytes[offset + it] == text[it].code.toByte() }
            return when {
                at(0, "GIF87a") || at(0, "GIF89a") -> "gif"
                at(0, "\u0089PNG") -> "png"
                at(0, "RIFF") && at(8, "WEBP") -> "webp"
                bytes.size > 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
                    bytes[2] == 0xFF.toByte() -> "jpg"
                else -> null
            }
        }

        private fun readLimited(input: InputStream, limit: Int): ByteArray? {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                if (out.size() > limit) return null
            }
            return out.toByteArray()
        }

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        @Volatile
        private var instance: StickerStore? = null

        fun getInstance(context: Context): StickerStore = instance ?: synchronized(this) {
            instance ?: StickerStore(File(context.applicationContext.filesDir, FOLDER)).also { instance = it }
        }
    }
}
