package com.codepotro.borno.feature.ime.translate

/** Which engine translates. Automatic is the default. */
enum class TranslatorEngine(val id: String, val label: String, val needsKey: Boolean) {
    // Order = the order shown in Settings.
    AUTOMATIC("auto", "Automatic", false),
    ML_KIT("mlkit", "ML Kit (Offline)", false),
    BERGAMOT("bergamot", "Bergamot (Offline)", false),
    GEMINI("gemini", "Gemini", true),
    GROQ("groq", "Groq", true),
    OPENROUTER("openrouter", "OpenRouter", true),
    MYMEMORY("mymemory", "MyMemory (free, no key)", false),
    GOOGLE("google", "Google Translate API", true),
    CHATGPT("chatgpt", "ChatGPT (OpenAI)", true),
    GROK("grok", "Grok (xAI)", true);

    companion object {
        fun fromId(id: String?): TranslatorEngine = values().firstOrNull { it.id == id } ?: ML_KIT

        /** Order matters: Automatic tries these in this order. Free-tier friendly engines first. */
        val onlineEngines: List<TranslatorEngine> = listOf(GEMINI, GROQ, OPENROUTER, GOOGLE, CHATGPT, GROK)

        /** Engines that are AI chat models, so they have a model name and understand a translation style. */
        val aiEngines: Set<TranslatorEngine> = setOf(GEMINI, GROQ, OPENROUTER, CHATGPT, GROK)
    }
}

/** Translation style. Only the online AI engines follow it; ML Kit and Google Translate ignore it. */
enum class TranslationStyle(val id: String, val label: String, val instruction: String) {
    NATURAL("natural", "Natural (default)", ""),
    IDIOMATIC(
        "idiomatic", "Idiomatic",
        "Translate idiomatically: express the meaning the way a native speaker naturally would, adapting idioms and expressions instead of translating word for word."
    ),
    LITERAL(
        "literal", "Literal",
        "Translate literally: stay as close as possible to the original wording and sentence structure."
    ),
    FORMAL("formal", "Formal", "Use a formal, polite register."),
    CASUAL("casual", "Casual", "Use a casual, conversational register.");

    companion object {
        fun fromId(id: String?): TranslationStyle = values().firstOrNull { it.id == id } ?: NATURAL
    }
}

/** Where the person can get an API key for an engine. */
data class ApiKeyInfo(val engine: TranslatorEngine, val title: String, val keyPageUrl: String, val note: String)

val API_KEY_INFOS: List<ApiKeyInfo> = listOf(
    ApiKeyInfo(TranslatorEngine.GEMINI, "Gemini", "https://aistudio.google.com/apikey", "Free key from Google AI Studio."),
    ApiKeyInfo(TranslatorEngine.GROQ, "Groq", "https://console.groq.com/keys", "Free key: log in, then Create API Key."),
    ApiKeyInfo(TranslatorEngine.OPENROUTER, "OpenRouter", "https://openrouter.ai/keys", "Free models available (limited per minute/day). Create a key; free models need no card."),
    ApiKeyInfo(TranslatorEngine.MYMEMORY, "MyMemory", "https://mymemory.translated.net/doc/usagelimits.php", "Free and works without any key (5,000 characters/day). Add your email below to raise it to 50,000/day."),
    ApiKeyInfo(TranslatorEngine.GOOGLE, "Google Translate API", "https://console.cloud.google.com/apis/library/translate.googleapis.com", "Paid: Google Cloud billing must be enabled."),
    ApiKeyInfo(TranslatorEngine.CHATGPT, "ChatGPT (OpenAI)", "https://platform.openai.com/api-keys", "Paid: API credits are separate from a ChatGPT subscription."),
    ApiKeyInfo(TranslatorEngine.GROK, "Grok (xAI)", "https://console.x.ai", "Paid: needs credits in the xAI console.")
)
