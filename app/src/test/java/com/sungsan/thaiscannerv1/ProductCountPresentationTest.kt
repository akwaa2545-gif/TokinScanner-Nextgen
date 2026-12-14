package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Test

class ProductCountPresentationTest {
    @Test
    fun compactModesPreserveSpaceForEveryBoxOnTheHandheld() {
        assertEquals(CountDensity.NORMAL, countDensity(0, 480))
        assertEquals(CountDensity.NORMAL, countDensity(7, 480))
        assertEquals(CountDensity.DENSE, countDensity(8, 480))
        assertEquals(CountDensity.DENSE, countDensity(14, 480))
        assertEquals(CountDensity.FULL, countDensity(15, 480))
        assertEquals(CountDensity.FULL, countDensity(20, 480))
        assertEquals(CountDensity.NORMAL, countDensity(20, 560))
    }

    @Test
    fun highlightFollowsANewBoxEvenIfTheQueryReturnsRowsInAnotherOrder() {
        val first = ProductList("PART", "TEST-01", "001", "500")
        val next = first.copy(PkgID = "002")
        val divider = ProductList("", "BOX-01", "", "0", isDivider = true)
        val prior = setOf("TEST-01" to "001")
        assertEquals(0, newBoxIndex(listOf(first), emptySet()))
        assertEquals(0, newBoxIndex(listOf(next, first), prior))
        assertEquals(-1, newBoxIndex(listOf(first, divider), prior))
        assertEquals(-1, newBoxIndex(emptyList(), prior))
    }
}
