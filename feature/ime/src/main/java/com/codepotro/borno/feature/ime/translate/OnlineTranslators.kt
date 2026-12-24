package com.codepotro.borno.feature.ime.translate

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

class TranslationException(message: String, val kind: Kind = Kind.OTHER) : Exception(message) {
    enum class Kind { BAD_KEY, NETWORK, QUOTA, OTHER }
}

/** Plain HTTPS calls to the online engines. Blocking: call from a background dispatcher. */
object OnlineTranslators {
    private const val TIMEOUT_MS = 15_000
    /** Gemini "thinking" models (gemini-flash-latest) can need well over 15 s for even a short reply. */
    private const val GEMINI_READ_TIMEOUT_MS = 45_000

    private const val OPENAI_BASE = "https://api.openai.com/v1"
    private const val GROQ_BASE = "https://api.groq.com/openai/v1"
    private const val OPENROUTER_BASE = "https://openrouter.ai/api/v1"
    private const val XAI_BASE = "https://api.x.ai/v1"
    private const val GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta"

    fun defaultModel(engine: TranslatorEngine): String = when (engine) {
        TranslatorEngine.GEMINI -> "gemini-flash-lite-latest"
        TranslatorEngine.GROQ -> "openai/gpt-oss-20b"
        TranslatorEngine.OPENROUTER -> "openrouter/free"
        TranslatorEngine.CHATGPT -> "gpt-4o-mini"
        TranslatorEngine.GROK -> "grok-3-mini"
        else -> ""
    }

    /** A few good starting choices. "Fetch" in the settings screen asks the engine for its real, current list. */
    fun suggestedModels(engine: TranslatorEngine): List<String> = when (engine) {
        TranslatorEngine.GEMINI -> listOf("gemini-flash-lite-latest", "gemini-flash-latest")
        TranslatorEngine.GROQ -> listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "llama-3.3-70b-versatile", "llama-3.1-8b-instant")
        TranslatorEngine.CHATGPT -> listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o")
        TranslatorEngine.GROK -> listOf("grok-3-mini", "grok-3")
        TranslatorEngine.OPENROUTER -> listOf("openrouter/free")
        else -> emptyList()
    }

    private fun chatBase(engine: TranslatorEngine) = when (engine) {
        TranslatorEngine.GROQ -> GROQ_BASE
        TranslatorEngine.OPENROUTER -> OPENROUTER_BASE
        TranslatorEngine.GROK -> XAI_BASE
        else -> OPENAI_BASE
    }

    fun translate(
        engine: TranslatorEngine, key: String, text: String,
        from: TranslatorLanguage, to: TranslatorLanguage,
        model: String = defaultModel(engine), style: TranslationStyle = TranslationStyle.NATURAL
    ): String = when (engine) {
        TranslatorEngine.GOOGLE -> google(key, text, from, to)
        TranslatorEngine.GEMINI -> gemini(key, text, from, to, model, style)
        TranslatorEngine.MYMEMORY -> myMemory(key, text, from, to)
        TranslatorEngine.CHATGPT, TranslatorEngine.GROQ, TranslatorEngine.GROK, TranslatorEngine.OPENROUTER -> chat(engine, key, text, from, to, model, style)
        else -> throw TranslationException("Not an online engine")
    }

    /** A tiny real request, used by the "Verify" button. Throws on failure. */
    fun verify(engine: TranslatorEngine, key: String, model: String = defaultModel(engine)) {
        val out = translate(engine, key, "Hello", TranslatorLanguage.ENGLISH, TranslatorLanguage.BANGLA, model)
        if (out.isBlank()) throw TranslationException("Empty reply")
    }

    /** Asks the engine which models this key can use. Blocking. */
    fun listModels(engine: TranslatorEngine, key: String): List<String> {
        if (engine == TranslatorEngine.GEMINI) {
            val reply = get("$GEMINI_BASE/models?pageSize=200", mapOf("x-goog-api-key" to key))
            val models = JSONObject(reply).optJSONArray("models") ?: return emptyList()
            val out = ArrayList<String>()
            for (i in 0 until models.length()) {
                val m = models.getJSONObject(i)
                if ("generateContent" !in m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()) continue
                val name = m.getString("name").removePrefix("models/")
                if (name.startsWith("gemini-")) out.add(name)
            }
            return out.sortedDescending()
        }
        if (engine !in TranslatorEngine.aiEngines) return emptyList()
        val reply = get(chatBase(engine) + "/models", mapOf("Authorization" to "Bearer $key"))
        val data = JSONObject(reply).optJSONArray("data") ?: return emptyList()
        val skip = listOf("whisper", "tts", "embed", "moderation", "guard", "image", "audio", "dall", "realtime", "transcribe")
        val out = ArrayList<String>()
        for (i in 0 until data.length()) {
            val id = data.getJSONObject(i).getString("id")
            if (skip.none { it in id.lowercase() }) out.add(id)
        }
        // OpenRouter lists hundreds of models; show the free ones first.
        return if (engine == TranslatorEngine.OPENROUTER) out.sortedWith(compareBy({ !it.endsWith(":free") }, { it })) else out.sorted()
    }

    fun prompt(text: String, from: TranslatorLanguage, to: TranslatorLanguage, style: TranslationStyle = TranslationStyle.NATURAL): String =
        "Translate the following text from ${from.englishName} to ${to.englishName}. " +
            "Reply with only the translation, nothing else. " +
            (if (to == TranslatorLanguage.BANGLA) "Use Bangladeshi standard Bangla (not West Bengal/Kolkata style). " else "") +
            (if (style.instruction.isNotEmpty()) style.instruction + " " else "") +
            "Text:\n" + text

    private fun google(key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val body = JSONObject().put("q", text).put("source", from.code).put("target", to.code).put("format", "text")
        val reply = post("https://translation.googleapis.com/language/translate/v2?key=" + URLEncoder.encode(key, "UTF-8"), body.toString(), emptyMap())
        val translated = JSONObject(reply).getJSONObject("data").getJSONArray("translations").getJSONObject(0).getString("translatedText")
        return unescapeHtml(translated)
    }

    /** MyMemory: free, no key. [email] is optional and only raises the daily limit. Text is sent in pieces of up to 450 characters. */
    private fun myMemory(email: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        fun code(l: TranslatorLanguage) = if (l == TranslatorLanguage.CHINESE) "zh-CN" else l.code
        val pieces = splitForMyMemory(text, 450)
        val out = StringBuilder()
        for (piece in pieces) {
            val url = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(piece, "UTF-8") +
                "&langpair=" + URLEncoder.encode(code(from) + "|" + code(to), "UTF-8") +
                (if (email.contains("@")) "&de=" + URLEncoder.encode(email.trim(), "UTF-8") else "")
            val json = JSONObject(get(url, emptyMap()))
            val status = json.optString("responseStatus", "200").toIntOrNull() ?: 200
            val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
            if (status == 429 || translated.startsWith("MYMEMORY WARNING", ignoreCase = true)) {
                throw TranslationException("MyMemory daily limit reached", TranslationException.Kind.QUOTA)
            }
            if (status != 200) throw TranslationException("MyMemory error $status " + json.optString("responseDetails"))
            out.append(unescapeHtml(translated))
        }
        return out.toString().trim()
    }

    internal fun splitForMyMemory(text: String, max: Int): List<String> {
        val result = ArrayList<String>()
        var rest = text
        while (rest.length > max) {
            var cut = rest.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', '\u0964'), max - 1)
            if (cut < max / 3) cut = rest.lastIndexOf(' ', max - 1)
            if (cut < max / 3) cut = max - 1
            result.add(rest.substring(0, cut + 1))
            rest = rest.substring(cut + 1)
        }
        if (rest.isNotEmpty()) result.add(rest)
        return result
    }

    @Volatile private var autoGeminiModel: String? = null

    private fun gemini(key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage, model: String, style: TranslationStyle): String {
        val body = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt(text, from, to, style)))))
        ).toString()
        val isDefault = model == defaultModel(TranslatorEngine.GEMINI)
        val reply = try {
            postGemini(if (isDefault) (autoGeminiModel ?: model) else model, body, key)
        } catch (e: TranslationException) {
            // The default model name may have been retired. Ask which Flash model exists now and retry once.
            if (!isDefault || !e.message.orEmpty().startsWith("HTTP 404")) throw e
            val picked = pickGeminiFlash(key) ?: throw e
            autoGeminiModel = picked
            postGemini(picked, body, key)
        }
        return JSONObject(reply).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
    }

    private fun postGemini(model: String, json: String, key: String): String =
        post("$GEMINI_BASE/models/$model:generateContent", json, mapOf("x-goog-api-key" to key), GEMINI_READ_TIMEOUT_MS)

    private fun pickGeminiFlash(key: String): String? {
        val bad = listOf("lite", "image", "tts", "live", "audio", "exp", "preview", "thinking", "latest", "vision", "robotics", "computer")
        return listModels(TranslatorEngine.GEMINI, key)
            .filter { "flash" in it && bad.none { b -> b in it } }
            .maxWithOrNull(compareBy({ versionOf(it) }, { it }))
    }

    internal fun versionOf(name: String): Double =
        Regex("gemini-([0-9]+(?:\\.[0-9]+)?)").find(name)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    private fun chat(
        engine: TranslatorEngine, key: String, text: String,
        from: TranslatorLanguage, to: TranslatorLanguage, model: String, style: TranslationStyle
    ): String {
        val body = JSONObject().put("model", model).apply {
            // gpt-oss models "think" first, which is slow; ask for the lowest effort.
            if (engine == TranslatorEngine.GROQ && "gpt-oss" in model) put("reasoning_effort", "low")
        }.put(
            "messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt(text, from, to, style)))
        )
        val headers = HashMap<String, String>().apply {
            put("Authorization", "Bearer $key")
            if (engine == TranslatorEngine.OPENROUTER) { put("HTTP-Referer", "https://github.com/" + com.codepotro.borno.feature.ime.BuildConfig.REPO_SLUG); put("X-Title", "KieBoard+") }
        }
        val reply = post(chatBase(engine) + "/chat/completions", body.toString(), headers)
        return JSONObject(reply).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }

    private fun get(url: String, headers: Map<String, String>): String = post(url, null, headers)

    private fun post(url: String, json: String?, headers: Map<String, String>, readTimeoutMs: Int = TIMEOUT_MS): String {
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = if (json == null) "GET" else "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = readTimeoutMs
                doOutput = json != null
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
        } catch (e: Exception) {
            throw TranslationException("Network error: " + e.javaClass.simpleName + " " + (e.message ?: ""), TranslationException.Kind.NETWORK)
        }
        try {
            if (json != null) conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code in 200..299) return text
            throw TranslationException(
                "HTTP $code " + text.take(160).replace("\n", " "),
                when (code) {
                    400, 401, 403 -> TranslationException.Kind.BAD_KEY
                    429 -> TranslationException.Kind.QUOTA
                    else -> TranslationException.Kind.OTHER
                }
            )
        } catch (e: TranslationException) {
            throw e
        } catch (e: java.io.IOException) {
            throw TranslationException("Network error: " + e.javaClass.simpleName + " " + (e.message ?: ""), TranslationException.Kind.NETWORK)
        }
        // No disconnect(): keeping the connection alive lets the next request skip the slow HTTPS handshake.
    }

    internal fun unescapeHtml(s: String): String =
        s.replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}
