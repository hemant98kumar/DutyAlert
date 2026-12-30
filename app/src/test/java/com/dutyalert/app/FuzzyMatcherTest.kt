package com.dutyalert.app

import com.dutyalert.app.domain.model.KeywordCategory
import com.dutyalert.app.domain.model.KeywordItem
import com.dutyalert.app.domain.usecase.FuzzyMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatcherTest {

    @Test
    fun exactMatchCaseInsensitive() {
        val keywords = listOf(KeywordItem(value = "Hemant", category = KeywordCategory.NAME))
        val text = "RTC Duty List: SI HEMANT assigned to Gate 1 morning shift."

        val match = FuzzyMatcher.findBestMatch(text, keywords, similarityThreshold = 0.80f)
        assertNotNull(match)
        assertEquals("Hemant", match?.keyword)
        assertEquals(1.0f, match?.similarity)
    }

    @Test
    fun fuzzyMatchHandlesOcrTypo() {
        val keywords = listOf(KeywordItem(value = "Hemant", category = KeywordCategory.NAME))
        val text = "Morning Duty: Hement Kumar - Gate No. 3"

        val match = FuzzyMatcher.findBestMatch(text, keywords, similarityThreshold = 0.80f)
        assertNotNull(match)
        assertEquals("Hemant", match?.keyword)
        assertTrue((match?.similarity ?: 0f) >= 0.80f)
    }

    @Test
    fun matchesDevanagariHindiKeyword() {
        val keywords = listOf(KeywordItem(value = "हेमंत", category = KeywordCategory.NAME))
        val text = "ड्यूटी आदेश: आरक्षी हेमंत कुमार को गेट नंबर 2 पर तैनात किया गया।"

        val match = FuzzyMatcher.findBestMatch(text, keywords, similarityThreshold = 0.80f)
        assertNotNull(match)
        assertEquals("हेमंत", match?.keyword)
        assertEquals(1.0f, match?.similarity)
    }

    @Test
    fun badgeNumberRequiresStrictMatch() {
        val keywords = listOf(KeywordItem(value = "12345678", category = KeywordCategory.BADGE))
        val wrongText = "PNO: 12349999 on Reserve Duty"
        val exactText = "PNO: 12345678 on Night Patrol"

        assertNull(FuzzyMatcher.findBestMatch(wrongText, keywords, similarityThreshold = 0.70f))
        val match = FuzzyMatcher.findBestMatch(exactText, keywords, similarityThreshold = 0.70f)
        assertNotNull(match)
        assertEquals("12345678", match?.keyword)
    }

    @Test
    fun multiWordFuzzyMatch() {
        val keywords = listOf(KeywordItem(value = "Hemant Kumar", category = KeywordCategory.NAME))
        val text = "List: 1. Rajesh Singh 2. Hement Kumar 3. Vikas Yadav"

        val match = FuzzyMatcher.findBestMatch(text, keywords, similarityThreshold = 0.80f)
        assertNotNull(match)
        assertEquals("Hemant Kumar", match?.keyword)
    }

    @Test
    fun levenshteinDistanceAccuracy() {
        assertEquals(0, FuzzyMatcher.levenshteinDistance("hemant", "hemant"))
        assertEquals(1, FuzzyMatcher.levenshteinDistance("hemant", "hement"))
        assertEquals(3, FuzzyMatcher.levenshteinDistance("kitten", "sitting"))
    }
}
