package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Test

class PackingRequestLotsTest {
    @Test
    fun readsAllLotsInScanOrder() {
        assertEquals(
            listOf("FIRST" to 5, "SECOND" to 10),
            parsePackingRequestLots(listOf("1TFIRST", "Q5", "1TSECOND", "Q10")),
        )
    }

    @Test
    fun allowsTheExistingOptionalTrailingComma() {
        assertEquals(listOf("LOT" to 1), parsePackingRequestLots(listOf("1TLOT", "Q1", "")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsARequestWithoutAnyLotRows() {
        parsePackingRequestLots(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAMalformedLaterLotInsteadOfReturningOnlyTheFirst() {
        parsePackingRequestLots(listOf("1TLOT", "Q1", "BOGUS", "Q2"))
    }
}
