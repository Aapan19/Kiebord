package com.codepotro.borno.data.langpack

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePackIdTest {
    @Test
    fun ordinaryIdsAreAccepted() {
        listOf("tr", "tr_q", "bn-extra", "com.example.pack").forEach {
            assertTrue(it, LanguagePackRepository.isSafePackId(it))
        }
    }

    @Test
    fun idsThatLeaveTheFolderAreRejected() {
        listOf("", " ", ".", "..", "../x", "a/b", "a\\b", "a..b", "/data", ".hidden").forEach {
            assertFalse(it, LanguagePackRepository.isSafePackId(it))
        }
    }
}
