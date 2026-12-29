package com.codepotro.borno.feature.ime.translate

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads and manages the Bergamot translation models (Mozilla Firefox Translations, MPL-2.0).
 * Models only exist for pairs with English, so a language "pack" is English→X plus X→English.
 */
object BergamotModels {
    private const val CATALOGUE = "https://firefox.settings.services.mozilla.com/v1/buckets/main/collections/translations-models/records"
    private const val ATTACHMENTS = "https://firefox-settings-attachments.cdn.mozilla.net/"

    fun mozillaCode(lang: TranslatorLanguage): String = if (lang == TranslatorLanguage.CHINESE) "zh-Hans" else lang.code

    private fun root(context: Context) = File(context.filesDir, "bergamot").apply { mkdirs() }
    private fun dir(context: Context, from: String, to: String) = File(root(context), "$from-$to")

    /** Ready = both directions downloaded. English needs nothing. */
    fun isPackReady(context: Context, lang: TranslatorLanguage): Boolean {
        if (lang == TranslatorLanguage.ENGLISH) return true
        val code = mozillaCode(lang)
        return isPairReady(context, "en", code) && isPairReady(context, code, "en")
    }

    fun isPairReady(context: Context, from: String, to: String): Boolean {
        val marker = File(dir(context, from, to), "ready.json")
        if (!marker.exists()) return false
        return runCatching {
            val o = JSONObject(marker.readText())
            listOf("model", "lex", "vocab", "srcvocab", "trgvocab").all { k -> !o.has(k) || File(dir(context, from, to), o.getString(k)).exists() }
        }.getOrDefault(false)
    }

    fun deletePack(context: Context, lang: TranslatorLanguage) {
        if (lang == TranslatorLanguage.ENGLISH) return
        val code = mozillaCode(lang)
        dir(context, "en", code).deleteRecursively()
        dir(context, code, "en").deleteRecursively()
    }

    /** Size in bytes used on the phone by a language pack. */
    fun packBytes(context: Context, lang: TranslatorLanguage): Long {
        val code = mozillaCode(lang)
        return dir(context, "en", code).walkTopDown().filter { it.isFile }.sumOf { it.length() } +
            dir(context, code, "en").walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /** Builds the Bergamot YAML configuration for a downloaded pair. */
    fun configFor(context: Context, from: String, to: String): String {
        val d = dir(context, from, to)
        val o = JSONObject(File(d, "ready.json").readText())
        fun p(k: String) = File(d, o.getString(k)).absolutePath
        val srcVocab = if (o.has("vocab")) p("vocab") else p("srcvocab")
        val trgVocab = if (o.has("vocab")) p("vocab") else p("trgvocab")
        return """
            models:
              - ${p("model")}
            vocabs:
              - $srcVocab
              - $trgVocab
            shortlist:
              - ${p("lex")}
              - false
            beam-size: 1
            normalize: 1.0
            word-penalty: 0
            max-length-break: 128
            mini-batch-words: 1024
            workspace: 128
            max-length-factor: 2.0
            skip-cost: true
            cpu-threads: 0
            quiet: true
            quiet-translation: true
            gemm-precision: int8shiftAlphaAll
            alignment: soft
        """.trimIndent()
    }

    private class Rec(val fileType: String, val version: String, val filename: String, val location: String, val hash: String, val size: Long)

    private fun versionKey(v: String): List<Int> = v.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    private fun isStable(v: String) = v.all { it.isDigit() || it == '.' }

    private fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val c = (a.getOrElse(i) { 0 }).compareTo(b.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    private fun loadCatalogue(context: Context): JSONArray {
        val cache = File(root(context), "catalogue.json")
        return try {
            val conn = (URL(CATALOGUE + "?_limit=2000").openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000 }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val data = JSONObject(body).getJSONArray("data")
            cache.writeText(data.toString())
            data
        } catch (e: Exception) {
            if (cache.exists()) JSONArray(cache.readText()) else throw TranslationException("Could not reach the model server", TranslationException.Kind.NETWORK)
        }
    }

    private fun recordsFor(catalogue: JSONArray, from: String, to: String): Map<String, Rec> {
        val best = HashMap<String, Rec>()
        for (i in 0 until catalogue.length()) {
            val o = catalogue.getJSONObject(i)
            if (o.optString("fromLang") != from || o.optString("toLang") != to) continue
            if (o.optString("filter_expression").contains("!= 'Android'")) continue
            val att = o.optJSONObject("attachment") ?: continue
            val type = o.optString("fileType")
            val version = o.optString("version")
            val rec = Rec(type, version, att.getString("filename"), att.getString("location"), att.getString("hash"), att.optLong("size"))
            val old = best[type]
            val better = old == null ||
                (isStable(version) && !isStable(old.version)) ||
                (isStable(version) == isStable(old.version) && compare(versionKey(version), versionKey(old.version)) > 0)
            if (better) best[type] = rec
        }
        return best
    }

    /** Downloads both directions of a language pack. [onProgress] gets a fraction from 0 to 1. */
    fun downloadPack(context: Context, lang: TranslatorLanguage, onProgress: (Float) -> Unit = {}) {
        if (lang == TranslatorLanguage.ENGLISH) return
        val code = mozillaCode(lang)
        val catalogue = loadCatalogue(context)
        val pairs = listOf("en" to code, code to "en").map { (f, t) -> Triple(f, t, recordsFor(catalogue, f, t)) }
        for ((f, t, recs) in pairs) {
            val needed = if (recs.containsKey("vocab")) listOf("model", "lex", "vocab") else listOf("model", "lex", "srcvocab", "trgvocab")
            if (needed.any { !recs.containsKey(it) }) throw TranslationException("No offline model for $f→$t", TranslationException.Kind.OTHER)
        }
        val total = pairs.sumOf { (_, _, r) -> r.values.sumOf { it.size } }.coerceAtLeast(1)
        var done = 0L
        for ((f, t, recs) in pairs) {
            if (isPairReady(context, f, t)) { done += recs.values.sumOf { it.size }; onProgress(done.toFloat() / total); continue }
            val d = dir(context, f, t).apply { deleteRecursively(); mkdirs() }
            val marker = JSONObject()
            val needed = if (recs.containsKey("vocab")) listOf("model", "lex", "vocab") else listOf("model", "lex", "srcvocab", "trgvocab")
            for (type in needed) {
                val r = recs.getValue(type)
                val out = File(d, r.filename)
                downloadFile(ATTACHMENTS + r.location, out, r.hash) { got -> onProgress((done + got).toFloat() / total) }
                done += r.size
                marker.put(type, r.filename)
            }
            File(d, "ready.json").writeText(marker.toString())
        }
        onProgress(1f)
    }

    private fun downloadFile(url: String, dest: File, sha256: String, onBytes: (Long) -> Unit) {
        val part = File(dest.parentFile, dest.name + ".part")
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000 }
            if (conn.responseCode != 200) throw TranslationException("Download failed (HTTP ${conn.responseCode})", TranslationException.Kind.NETWORK)
            val md = MessageDigest.getInstance("SHA-256")
            var got = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n); md.update(buf, 0, n)
                        got += n; onBytes(got)
                    }
                }
            }
            val actual = md.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(sha256, ignoreCase = true)) throw TranslationException("Downloaded file is corrupt", TranslationException.Kind.OTHER)
            if (!part.renameTo(dest)) throw TranslationException("Could not save the file", TranslationException.Kind.OTHER)
        } catch (e: TranslationException) {
            part.delete(); throw e
        } catch (e: Exception) {
            part.delete(); throw TranslationException("Download failed: " + (e.message ?: e.javaClass.simpleName), TranslationException.Kind.NETWORK)
        }
    }
}
