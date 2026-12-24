package com.codepotro.borno.feature.ime.translit

import com.codepotro.borno.feature.ime.NativeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneticAutoCorrectTest {

    @Test
    fun testDictionarySize() {
        assertTrue("Dictionary should contain over 2300 entries", PhoneticAutoCorrect.size() >= 2390)
    }

    @Test
    fun testCommonPhoneticCorrections() {
        assertEquals("bolole", PhoneticAutoCorrect.lookup("bolle"))
        assertEquals("amora", PhoneticAutoCorrect.lookup("amra"))
        assertEquals("aponi", PhoneticAutoCorrect.lookup("apni"))
        assertEquals("aponar", PhoneticAutoCorrect.lookup("apnar"))
        assertEquals("ebong", PhoneticAutoCorrect.lookup("abong"))
        assertEquals("fesbuk", PhoneticAutoCorrect.lookup("facebook"))
        assertEquals("iuTiub", PhoneticAutoCorrect.lookup("youtube"))
        assertEquals("allah্", PhoneticAutoCorrect.lookup("allah"))
    }

    @Test
    fun testBornoWholeWordAliases() {
        assertEquals("একই", PhoneticAutoCorrect.lookupSwadhinAlias("ekoi"))
        assertEquals("কোনো", PhoneticAutoCorrect.lookupSwadhinAlias("kono"))
        assertEquals("কোনো", PhoneticAutoCorrect.lookupSwadhinAlias("kOno"))
        assertEquals("কোনো", PhoneticAutoCorrect.lookupSwadhinAlias("kOnO"))
        assertEquals("কো", PhoneticAutoCorrect.lookupSwadhinAlias("ko"))
        assertEquals("কো", PhoneticAutoCorrect.lookupSwadhinAlias("kO"))
        assertEquals("আসতেছে", PhoneticAutoCorrect.lookupSwadhinAlias("asteche"))
        assertEquals("একটু", PhoneticAutoCorrect.lookupSwadhinAlias("ektu"))
    }

    @Test
    fun testCapitalizedInputFallback() {
        // When typing at start of sentence (e.g. "Amra" -> "Amora", "Apni" -> "Aponi")
        assertEquals("Amora", PhoneticAutoCorrect.lookup("Amra"))
        assertEquals("Aponi", PhoneticAutoCorrect.lookup("Apni"))
        assertEquals("Aponar", PhoneticAutoCorrect.lookup("Apnar"))
    }

    @Test
    fun testNonExistentWordReturnsNull() {
        assertNull(PhoneticAutoCorrect.lookup("xyzabc123"))
        assertEquals("xyzabc123", PhoneticAutoCorrect.correctOrSelf("xyzabc123"))
    }

    @Test
    fun testBornoPhoneticTransliterationWithAutoCorrect() {
        if (!NativeEngine.isAvailable()) return

        // Without auto-correct: "bolle" produces "বল্লে"
        val uncorrected = NativeEngine.transliterate("bn_swadhin", "bolle")
        assertEquals("বল্লে", uncorrected)

        // With auto-correct: "bolle" -> "bolole" produces "বললে"
        val correctedPhonetic = PhoneticAutoCorrect.lookup("bolle") ?: "bolle"
        assertEquals("bolole", correctedPhonetic)
        val correctedTranslit = NativeEngine.transliterate("bn_swadhin", correctedPhonetic)
        assertEquals("বললে", correctedTranslit)

        // "amra" -> "amora" produces "আমরা" instead of "আম্রা"
        assertEquals("আম্রা", NativeEngine.transliterate("bn_swadhin", "amra"))
        val amraCorrected = PhoneticAutoCorrect.correctOrSelf("amra")
        assertEquals("আমরা", NativeEngine.transliterate("bn_swadhin", amraCorrected))

        // "apni" -> "aponi" produces "আপনি" instead of "আপ্নি"
        assertEquals("আপ্নি", NativeEngine.transliterate("bn_swadhin", "apni"))
        val apniCorrected = PhoneticAutoCorrect.correctOrSelf("apni")
        assertEquals("আপনি", NativeEngine.transliterate("bn_swadhin", apniCorrected))
    }

    @Test
    fun testAvroPhoneticTransliterationWithAutoCorrect() {
        if (!NativeEngine.isAvailable()) return

        // Without auto-correct: "bolle" produces "বল্লে"
        val uncorrected = NativeEngine.transliterate("bn_avro", "bolle")
        assertEquals("বল্লে", uncorrected)

        // With auto-correct: "bolle" -> "bolole" produces "বললে"
        val correctedPhonetic = PhoneticAutoCorrect.lookup("bolle") ?: "bolle"
        val correctedTranslit = NativeEngine.transliterate("bn_avro", correctedPhonetic)
        assertEquals("বললে", correctedTranslit)

        // "amra" -> "amora" produces "আমরা"
        assertEquals("আম্রা", NativeEngine.transliterate("bn_avro", "amra"))
        val amraCorrected = PhoneticAutoCorrect.correctOrSelf("amra")
        assertEquals("আমরা", NativeEngine.transliterate("bn_avro", amraCorrected))

        // "apni" -> "aponi" produces "আপনি"
        assertEquals("আপ্নি", NativeEngine.transliterate("bn_avro", "apni"))
        val apniCorrected = PhoneticAutoCorrect.correctOrSelf("apni")
        assertEquals("আপনি", NativeEngine.transliterate("bn_avro", apniCorrected))
    }

    @Test
    fun testLookupPerformanceBenchmark() {
        val testWords = listOf("bolle", "amra", "apni", "facebook", "youtube", "not_in_dict", "hello", "advanced", "kolkata", "dhaka")
        val warmupIterations = 20_000
        val measuredIterations = 30_000
        val rounds = 5

        // Warm up the JVM before measuring; a single cold run is not a reliable
        // performance signal on shared GitHub Actions runners.
        repeat(warmupIterations) { i ->
            PhoneticAutoCorrect.lookup(testWords[i % testWords.size])
        }

        val timings = DoubleArray(rounds)
        var totalHits = 0
        repeat(rounds) { round ->
            var hits = 0
            val start = System.nanoTime()
            repeat(measuredIterations) { i ->
                if (PhoneticAutoCorrect.lookup(testWords[(i + round) % testWords.size]) != null) {
                    hits++
                }
            }
            timings[round] = (System.nanoTime() - start) / measuredIterations.toDouble()
            totalHits += hits
        }

        timings.sort()
        val medianNsPerLookup = timings[rounds / 2]

        // Keep this as a generous regression guard, not a microbenchmark-grade
        // 500ns limit that fluctuates with CI load and JVM warm-up.
        assertTrue("Lookup should remain comfortably below 10 microseconds; median was ${medianNsPerLookup}ns (hits=$totalHits)", medianNsPerLookup < 10_000.0)
    }
}