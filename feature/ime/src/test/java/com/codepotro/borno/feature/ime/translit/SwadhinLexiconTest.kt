package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwadhinLexiconTest {
    @Test
    fun banglishVariantsKeepAllTargetsInSourcePriorityOrder() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("mata", "মাটা")
        index.addBanglishMapping("mata", "মাতা")
        index.addBanglishMapping("mata", "মাটা")

        assertEquals(listOf("মাটা", "মাতা"), index.lookup("mata"))
        assertEquals("মাটা", index.primary("mata"))
    }

    @Test
    fun banglishLookupPreservesCaseSensitiveSpellings() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("maTi", "মাটি")
        index.addBanglishMapping("mati", "মাতি")

        assertEquals(listOf("মাটি"), index.lookup("maTi"))
        assertEquals(listOf("মাতি"), index.lookup("mati"))
        assertEquals(emptyList<String>(), index.lookup("MATI"))
    }

    @Test
    fun sentenceCapitalizationOnlyChangesTheFirstBanglishCharacter() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("mata", "মাটা")
        index.addBanglishMapping("maTi", "মাটি")

        assertEquals(listOf("মাটা"), index.lookup("Mata"))
        assertEquals(listOf("মাটি"), index.lookup("maTi"))
    }

    @Test
    fun englishPronunciationLookupIgnoresEnglishLetterCase() {
        val index = SwadhinLexiconIndex()
        index.addEnglishPronunciation("about", "অ্যাবাউট")

        assertEquals(listOf("অ্যাবাউট"), index.lookup("about"))
        assertEquals(listOf("অ্যাবাউট"), index.lookup("ABOUT"))
        assertEquals("অ্যাবাউট", index.primary("ABOUT"))
    }

    @Test
    fun banglishResultsArePrioritizedBeforeEnglishPronunciation() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("computer", "কম্পিউটার")
        index.addEnglishPronunciation("computer", "কম্পিউটার উচ্চারণ")

        assertEquals(listOf("কম্পিউটার", "কম্পিউটার উচ্চারণ"), index.lookup("computer"))
    }

    @Test
    fun shortEnglishWordsDoNotOverrideCorePhoneticKeys() {
        val index = SwadhinLexiconIndex()
        index.addEnglishPronunciation("a", "এ")

        assertNull(index.primary("a"))
        assertEquals(emptyList<String>(), index.lookup("a"))
        assertEquals("এ", index.englishPronunciation("a"))
    }

    @Test
    fun curatedCommonAndAcademicWordsResolveToBangla() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("obhikorsho", "অভিকর্ষ")
        index.addBanglishMapping("chanchalyokor", "চাঞ্চল্যকর")
        index.addBanglishMapping("madhyakarshon", "মাধ্যাকর্ষণ")
        index.addBanglishMapping("swotosfurto", "স্বতঃস্ফূর্ত")
        index.addBanglishMapping("poriprekkhit", "পরিপ্রেক্ষিত")
        index.addBanglishMapping("bishleshon", "বিশ্লেষণ")

        assertEquals("অভিকর্ষ", index.primary("obhikorsho"))
        assertEquals("চাঞ্চল্যকর", index.primary("chanchalyokor"))
        assertEquals("মাধ্যাকর্ষণ", index.primary("madhyakarshon"))
        assertEquals("স্বতঃস্ফূর্ত", index.primary("swotosfurto"))
        assertEquals("পরিপ্রেক্ষিত", index.primary("poriprekkhit"))
        assertEquals("বিশ্লেষণ", index.primary("bishleshon"))
    }

    @Test
    fun expandedUserVocabularyAndCommonWordsResolveToBangla() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("mohakorsho", "মহাকর্ষ")
        index.addBanglishMapping("khetrofol", "ক্ষেত্রফল")
        index.addBanglishMapping("toronggo", "তরঙ্গ")
        index.addBanglishMapping("protifolon", "প্রতিফলন")
        index.addBanglishMapping("bashpivobon", "বাষ্পীভবন")
        index.addBanglishMapping("ghonivobon", "ঘনীভবন")
        index.addBanglishMapping("sfutonangko", "স্ফুটনাঙ্ক")
        index.addBanglishMapping("manobadhikar", "মানবাধিকার")
        index.addBanglishMapping("totthoprojukti", "তথ্যপ্রযুক্তি")
        index.addBanglishMapping("khutinati", "খুঁটিনাটি")
        index.addBanglishMapping("prosonggo", "প্রসঙ্গ")
        index.addBanglishMapping("onushonggo", "অনুষঙ্গ")
        index.addBanglishMapping("ami", "আমি")
        index.addBanglishMapping("khabar", "খাবার")
        index.addBanglishMapping("mobile", "মোবাইল")
        index.addBanglishMapping("proshno", "প্রশ্ন")

        assertEquals("মহাকর্ষ", index.primary("mohakorsho"))
        assertEquals("ক্ষেত্রফল", index.primary("khetrofol"))
        assertEquals("তরঙ্গ", index.primary("toronggo"))
        assertEquals("প্রতিফলন", index.primary("protifolon"))
        assertEquals("বাষ্পীভবন", index.primary("bashpivobon"))
        assertEquals("ঘনীভবন", index.primary("ghonivobon"))
        assertEquals("স্ফুটনাঙ্ক", index.primary("sfutonangko"))
        assertEquals("মানবাধিকার", index.primary("manobadhikar"))
        assertEquals("তথ্যপ্রযুক্তি", index.primary("totthoprojukti"))
        assertEquals("খুঁটিনাটি", index.primary("khutinati"))
        assertEquals("প্রসঙ্গ", index.primary("prosonggo"))
        assertEquals("অনুষঙ্গ", index.primary("onushonggo"))
        assertEquals("আমি", index.primary("ami"))
        assertEquals("খাবার", index.primary("khabar"))
        assertEquals("মোবাইল", index.primary("mobile"))
        assertEquals("প্রশ্ন", index.primary("proshno"))
    }

    @Test
    fun tukitakiAndItsCommonVariantResolveToBangla() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("tukitaki", "টুকিটাকি")
        index.addBanglishMapping("tukitakee", "টুকিটাকি")

        assertEquals("টুকিটাকি", index.primary("tukitaki"))
        assertEquals(listOf("টুকিটাকি"), index.lookup("tukitaki"))
        assertEquals("টুকিটাকি", index.primary("tukitakee"))
    }

    @Test
    fun geographicNamesKeepTheirStandardBanglaFormsAheadOfGenericPhonetics() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("tangail", "টাঙ্গাইল")
        index.addBanglishMapping("chittagong", "চট্টগ্রাম")
        index.addBanglishMapping("coxsbazar", "কক্সবাজার")
        index.addBanglishMapping("dhaka", "ঢাকা")
        index.addBanglishMapping("bangkok", "ব্যাংকক")
        index.addBanglishMapping("japan", "জাপান")

        // Generic phonetic candidates are added after the geographic dictionary.
        index.addBanglishMapping("tangail", "তাঙ্গাইল")
        index.addBanglishMapping("chittagong", "চিটাগং")

        assertEquals("টাঙ্গাইল", index.primary("tangail"))
        assertEquals("চট্টগ্রাম", index.primary("chittagong"))
        assertEquals("কক্সবাজার", index.primary("coxsbazar"))
        assertEquals("ঢাকা", index.primary("dhaka"))
        assertEquals("ব্যাংকক", index.primary("bangkok"))
        assertEquals("জাপান", index.primary("japan"))
    }


    @Test
    fun curatedPronunciationOverridesKeepAllExpectedCandidatesInOrder() {
        val index = SwadhinLexiconIndex()
        index.addBanglishMapping("ri", "রি")
        index.addBanglishMapping("ri", "ঋল")
        index.setBanglishCandidates("ri", listOf("রি", "ঋ", "রী"))
        index.setBanglishCandidates("release", listOf("রিলিজ"))
        index.setBanglishCandidates("ekoi", listOf("একই"))
        index.setBanglishCandidates("tintai", listOf("তিনটাই"))

        assertEquals(listOf("রি", "ঋ", "রী"), index.lookup("ri"))
        assertEquals("রি", index.primary("ri"))
        assertEquals(listOf("রিলিজ"), index.lookup("release"))
        assertEquals("রিলিজ", index.primary("release"))
        assertEquals(listOf("একই"), index.lookup("ekoi"))
        assertEquals(listOf("তিনটাই"), index.lookup("tintai"))
    }

    @Test
    fun activateDeactivateAndLineAreInTheShippedList() {
        val index = SwadhinLexiconIndex()
        java.io.File("src/main/assets/dictionaries/swadhin_extra_common.tsv").readLines()
            .mapNotNull { SwadhinLexicon.parseMappingLine(it) }
            .forEach { (raw, word) -> index.addBanglishMapping(raw, word) }

        assertEquals("এক্টিভেট", index.primary("activate"))
        assertEquals("এক্টিভেট", index.primary("Activet"))
        assertEquals("ডিএক্টিভেট", index.primary("deactivate"))
        assertEquals("ডিএক্টিভেট", index.primary("deactivet"))
        assertEquals("লাইনটা", index.primary("lainta"))
        assertEquals("এনক্রিপশন", index.primary("enkripshon"))
    }

    @Test
    fun mappingParserSkipsCommentsAndMalformedRows() {
        assertNull(SwadhinLexicon.parseMappingLine("# comment"))
        assertNull(SwadhinLexicon.parseMappingLine("malformed"))
        assertEquals("ma" to "মা", SwadhinLexicon.parseMappingLine("ma\tমা"))
    }
}
