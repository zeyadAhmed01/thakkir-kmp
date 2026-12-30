package com.thakkir.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class SebhaTest {
    @Test
    fun ringFillsThenStartsAgain() {
        val totals = listOf(0L, 1L, 32L, 33L, 34L, 66L, 100L)
        assertEquals(listOf(0, 1, 32, 33, 1, 33, 1), totals.map(::litBeads))
    }

    @Test
    fun formatsTheSameTotalForBothLanguages() {
        assertEquals("0", AppLanguage.English.formatCount(0L))
        assertEquals("٠", AppLanguage.Arabic.formatCount(0L))
        assertEquals("1234567890", AppLanguage.English.formatCount(1234567890L))
        assertEquals("١٢٣٤٥٦٧٨٩٠", AppLanguage.Arabic.formatCount(1234567890L))
        assertEquals("٩٢٢٣٣٧٢٠٣٦٨٥٤٧٧٥٨٠٧", AppLanguage.Arabic.formatCount(Long.MAX_VALUE))
    }
}
