package com.codepotro.borno.feature.ime.ui.suggestion

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.codepotro.borno.feature.ime.R
import java.io.ByteArrayOutputStream
import java.io.File

/** How suggested words are drawn: the person's font (null = the usual one) and size. */
data class SuggestionStyle(val family: FontFamily? = null, val sizeScale: Float = 1f)

val LocalSuggestionStyle = compositionLocalOf { SuggestionStyle() }

/**
 * Font for a suggested word. A chosen font is used for every word. Without one, the keyboard font
 * draws হ্ন and হ্ণ the other way round from Android's Bangla font, so a suggestion looked like one
 * word and typed another; Bangla words therefore use the phone's own font.
 */
fun suggestionFontFamily(text: String, keyboardFont: FontFamily, chosen: FontFamily? = null): FontFamily =
    chosen ?: if (text.any { it in '\u0980'..'\u09FF' }) FontFamily.Default else keyboardFont

/** The fonts for suggested words: the phone's own, two shipped with the app and any the person adds. */
object SuggestionFonts {
    const val DEFAULT = "default"
    const val HADI = "hadi"
    const val BORNOMALA = "bornomala"
    const val SYSTEM = "system"
    private const val CUSTOM_PREFIX = "custom:"
    private const val FOLDER = "suggestion_fonts"
    private const val MAX_BYTES = 10 * 1024 * 1024

    fun customChoice(fileName: String) = CUSTOM_PREFIX + fileName

    private fun folder(context: Context) = File(context.filesDir, FOLDER)

    /** File names of the fonts the person added. */
    fun customFonts(context: Context): List<String> =
        folder(context).list()?.filter { isFontName(it) }?.sorted().orEmpty()

    /** Null for the usual font, and also when a chosen font can no longer be read. */
    fun family(context: Context, choice: String): FontFamily? = try {
        when {
            choice == HADI -> FontFamily(Font(R.font.hadi))
            choice == BORNOMALA -> FontFamily(Font(R.font.bornomala))
            choice == SYSTEM -> FontFamily.Default
            choice.startsWith(CUSTOM_PREFIX) -> {
                val file = File(folder(context), choice.removePrefix(CUSTOM_PREFIX))
                load(file)?.let { FontFamily(it) }
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    /** Copies a picked .ttf / .otf into the app. Returns its file name, or null when it is not a usable font. */
    fun import(context: Context, uri: Uri): String? = try {
        val name = safeName(displayName(context, uri))
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (out.size() <= MAX_BYTES) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        if (name == null || bytes == null || bytes.size > MAX_BYTES || !looksLikeFont(bytes)) {
            null
        } else {
            val dir = folder(context).apply { mkdirs() }
            val temp = File(dir, "import.tmp").apply { writeBytes(bytes) }
            val target = File(dir, name)
            if (load(temp) != null && temp.renameTo(target)) name else {
                temp.delete()
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    fun delete(context: Context, fileName: String) {
        if (isFontName(fileName)) File(folder(context), fileName).delete()
    }

    internal fun looksLikeFont(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val tag = String(bytes, 0, 4, Charsets.ISO_8859_1)
        return tag == "\u0000\u0001\u0000\u0000" || tag == "OTTO" || tag == "true"
    }

    /** A plain file name ending in .ttf or .otf, or null. */
    internal fun safeName(name: String?): String? {
        val base = name?.substringAfterLast('/')?.substringAfterLast('\\') ?: return null
        val extension = base.substringAfterLast('.', "").lowercase()
        if (extension != "ttf" && extension != "otf") return null
        val stem = base.substringBeforeLast('.')
            .map { if (it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_') it else '_' }
            .joinToString("").trim().take(40)
        return if (stem.isEmpty()) null else "$stem.$extension"
    }

    private fun isFontName(name: String) =
        '/' !in name && (name.endsWith(".ttf") || name.endsWith(".otf"))

    private fun load(file: File): Typeface? {
        if (!file.isFile) return null
        return try {
            if (Build.VERSION.SDK_INT >= 26) Typeface.Builder(file).build() else Typeface.createFromFile(file)
        } catch (_: Exception) {
            null
        }
    }

    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment
}

@Composable
fun rememberSuggestionStyle(choice: String, sizeScale: Float): SuggestionStyle {
    val context = LocalContext.current
    return remember(choice, sizeScale) { SuggestionStyle(SuggestionFonts.family(context, choice), sizeScale) }
}
