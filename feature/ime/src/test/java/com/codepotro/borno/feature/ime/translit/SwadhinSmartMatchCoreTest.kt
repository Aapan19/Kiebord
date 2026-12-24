package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwadhinSmartMatchCoreTest {
    private val vocab = setOf(
        "এখনই", "এখন", "রাত্রি", "কৃষক", "দেখিয়া", "উঠিয়া", "সবই", "ধূসর", "চোখে", "চুলের", "ঈষৎ",
        "বিছানো", "যাচ্ছি", "ভালো", "ঋতু", "ঋণের", "ঘৃণিত", "আমি", "ডরেই", "টলিতে"
    )
    private val known: (String) -> Boolean = { SwadhinSmartMatchCore.normalizeNukta(it) in normalizedVocab }
    private val normalizedVocab = vocab.map { SwadhinSmartMatchCore.normalizeNukta(it) }.toSet()

    private fun best(raw: String, base: String): String =
        SwadhinSmartMatchCore.resolve(raw, base, known).primary?.let { SwadhinSmartMatchCore.normalizeNukta(it) } ?: base

    @Test
    fun acronymsBecomeLetterNames() {
        assertEquals("বিএনপি", best("BNP", "বণপ"))
        assertEquals("ইউএন", best("UN", "ঊণ"))
        assertEquals("এনসিপি", best("NCP", "ণCপ"))
        assertEquals("এনআইডি", SwadhinSmartMatchCore.acronym("NID")!!.first)
    }

    @Test
    fun lowercaseConsonantOnlyInputOffersTheAcronymAsAnExtraNotAsDefault() {
        val r = SwadhinSmartMatchCore.resolve("bnp", "বনপ", known)
        assertNull(r.primary)
        assertEquals(listOf("বিএনপি"), r.extras)
    }

    @Test
    fun aWordTheEngineAlreadyGotRightIsNeverChanged() {
        assertNull(SwadhinSmartMatchCore.resolve("ami", "আমি", known).primary)
        assertTrue(SwadhinSmartMatchCore.resolve("ami", "আমি", known).extras.isEmpty())
        // an acronym only ever joins as an extra when the engine word is real
        assertNull(SwadhinSmartMatchCore.resolve("AMI", "আমি", known).primary)
    }

    @Test
    fun unknownEngineResultIsReplacedOnlyByAVerifiedWord() {
        assertEquals("এখনই", best("ekhonoi", "এখনৈ"))
        assertEquals("রাত্রি", best("ratri", "রাতৃ"))
        assertEquals("কৃষক", best("krishok", "কৃশক"))
        assertEquals(SwadhinSmartMatchCore.normalizeNukta("দেখিয়া"), best("dekhia", "দেখিআ"))
        assertEquals(SwadhinSmartMatchCore.normalizeNukta("উঠিয়া"), best("uThia", "উঠিআ"))
        assertEquals("সবই", best("shoboi", "শবৈ"))
        assertEquals("ধূসর", best("dhUshor", "ধূশর"))
        assertEquals("চুলের", best("chuler", "ছুলের"))
        assertEquals("ঈষৎ", best("IShot", "ঈষত"))
        assertEquals("ভালো", best("bhalo", "ভাল"))
        // nothing verified -> the engine result stays
        assertEquals("কুত্তা", best("kutta", "কুত্তা"))
        assertEquals("অজানাশব্দ", best("ojanashobdo", "অজানাশব্দ"))
    }

    @Test
    fun theEnginesOwnSpellingStaysRightAfterAPromotedWord() {
        val r = SwadhinSmartMatchCore.resolve("ekhonoi", "এখনৈ", known)
        assertEquals("এখনই", r.primary)
        assertEquals("এখনৈ", r.extras.first())
    }

    @Test
    fun capitalLettersAreMeantAndNotSwapped() {
        // capital D = ড, capital T = ট, capital S = ষ: these must not be turned into দ / ত / স
        assertEquals("ডরেই", best("Dorei", "ডরেই"))
        assertEquals("টলিতে", best("Tolite", "টলিতে"))
        // an explicit rri stays ঋ
        assertEquals("ঋতু", best("rritu", "ঋতু"))
    }

    @Test
    fun singleLetterAnswersAreNotTreatedAsMisspellings() {
        assertNull(SwadhinSmartMatchCore.resolve("OI", "ঐ", known).primary)
    }

    @Test
    fun nuktaFormsAreComparedInTheirOneLetterForm() {
        assertEquals("\u09DC", SwadhinSmartMatchCore.normalizeNukta("\u09A1\u09BC"))
        assertEquals("\u09DF", SwadhinSmartMatchCore.normalizeNukta("\u09AF\u09BC"))
    }

    @Test
    fun aVowelRightAfterAVowelSignGetsAGlideEvenWhenNoWordIsKnown() {
        val none: (String) -> Boolean = { false }
        val r = SwadhinSmartMatchCore.resolve("dekhia", "দেখিআ", none)
        assertEquals(SwadhinSmartMatchCore.normalizeNukta("দেখিয়া"), SwadhinSmartMatchCore.normalizeNukta(r.primary!!))
        assertEquals("দেখিআ", r.extras.first())
        // a word that is not touched stays as it is
        assertNull(SwadhinSmartMatchCore.resolve("kutta", "কুত্তা", none).primary)
    }

    @Test
    fun aRealAbhroFormJoinsAfterTheEnginesRealWordAndNeverReplacesIt() {
        val r = SwadhinSmartMatchCore.resolve("ami", "আমি", known, avro = "আমী")
        assertNull(r.primary)
        val known2: (String) -> Boolean = { it == "আমি" || it == "আমী" }
        val r2 = SwadhinSmartMatchCore.resolve("ami", "আমি", known2, avro = "আমী")
        assertNull(r2.primary)
        assertEquals(listOf("আমী"), r2.extras)
    }

    @Test
    fun abhroFormIsUsedWhenItIsTheOnlyVerifiedWord() {
        val known3: (String) -> Boolean = { it == "কাজল" }
        val r = SwadhinSmartMatchCore.resolve("kajol", "কাজোল", known3, avro = "কাজল")
        assertEquals("কাজল", r.primary)
        assertEquals("কাজোল", r.extras.first())
    }

    @Test
    fun pronunciationStyleSpellingsFindTheListedWord() {
        val v = setOf("তোমার", "আপনি", "করেছে", "আচ্ছাদন", "শার্শা", "খুঁটিনাটি", "আরও", "আর", "ঘনত্ব")
        val k: (String) -> Boolean = { SwadhinSmartMatchCore.normalizeNukta(it) in v }
        fun top(raw: String, base: String) = SwadhinSmartMatchCore.resolve(raw, base, k).primary
        assertEquals("তোমার", top("tomar", "তমার"))
        assertEquals("আপনি", top("apni", "আপ্নি"))
        assertEquals("করেছে", top("korechhe", "করেছহে"))
        assertEquals("আচ্ছাদন", top("achhadon", "আছাদন"))
        assertEquals("শার্শা", top("sharsha", "শারশা"))
        assertEquals("খুঁটিনাটি", top("khuTinaTi", "খুটিনাটি"))
        // an ending ও / ই is only ever offered as an extra
        val r = SwadhinSmartMatchCore.resolve("aro", "আর", k)
        assertNull(r.primary)
        assertTrue("আরও" in r.extras)
    }

    @Test
    fun doubledLongVowelsAreReadAsSingleLetters() {
        assertEquals("gan", SwadhinSmartMatchCore.collapseLongVowels("gaan"))
        assertEquals("pani", SwadhinSmartMatchCore.collapseLongVowels("paani"))
        assertEquals("pulish", SwadhinSmartMatchCore.collapseLongVowels("puliish"))
        assertEquals("dudh", SwadhinSmartMatchCore.collapseLongVowels("duudh"))
        assertNull(SwadhinSmartMatchCore.collapseLongVowels("ami"))
        assertNull(SwadhinSmartMatchCore.collapseLongVowels("feeling"))
    }

    @Test
    fun gyaniAndGnaniGiveJnani() {
        val known: (String) -> Boolean = { it == "জ্ঞানী" || it == "জ্ঞান" || it == "গ্যাস" }
        assertEquals("জ্ঞানী", SwadhinSmartMatchCore.resolve("gyani", "গ্যানি", known).primary)
        assertEquals("জ্ঞানী", SwadhinSmartMatchCore.resolve("gnani", "গ্নানি", known).primary)
        // a real গ্য word is never changed
        assertNull(SwadhinSmartMatchCore.resolve("gyas", "গ্যাস", known).primary)
    }
}
