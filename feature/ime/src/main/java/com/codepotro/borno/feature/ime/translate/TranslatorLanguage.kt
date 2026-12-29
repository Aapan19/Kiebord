package com.codepotro.borno.feature.ime.translate

/** The 16 languages the translator supports. [code] is the ISO code ML Kit and the online engines use. */
enum class TranslatorLanguage(val code: String, val bengaliName: String, val nativeName: String, val englishName: String) {
    BANGLA("bn", "বাংলা", "বাংলা", "Bengali"),
    ENGLISH("en", "ইংরেজি", "English", "English"),
    HINDI("hi", "হিন্দি", "हिन्दी", "Hindi"),
    URDU("ur", "উর্দু", "اردو", "Urdu"),
    ARABIC("ar", "আরবি", "العربية", "Arabic"),
    PERSIAN("fa", "ফার্সি", "فارسی", "Persian"),
    TURKISH("tr", "তুর্কি", "Türkçe", "Turkish"),
    MALAY("ms", "মালয়", "Bahasa Melayu", "Malay"),
    CHINESE("zh", "চীনা", "中文", "Chinese"),
    SPANISH("es", "স্প্যানিশ", "Español", "Spanish"),
    FRENCH("fr", "ফরাসি", "Français", "French"),
    GERMAN("de", "জার্মান", "Deutsch", "German"),
    ITALIAN("it", "ইতালীয়", "Italiano", "Italian"),
    POLISH("pl", "পোলিশ", "Polski", "Polish"),
    FINNISH("fi", "ফিনিশ", "Suomi", "Finnish"),
    RUSSIAN("ru", "রুশ", "Русский", "Russian");

    companion object {
        fun fromCode(code: String?, fallback: TranslatorLanguage): TranslatorLanguage =
            values().firstOrNull { it.code == code } ?: fallback
    }
}
