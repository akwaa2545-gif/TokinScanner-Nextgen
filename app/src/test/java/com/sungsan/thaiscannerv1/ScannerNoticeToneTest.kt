package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannerNoticeToneTest {
    @Test
    fun rejectedScansAndConnectionErrorsUseErrorFeedback() {
        val titles = listOf(
            "ERROR!", "Duplicate Scan!", "Wrong Carton Number!",
            "Wrong Request Number!", "Quantity Exceeds Requirement!", "Already Scanned!",
        )
        titles.forEach { title -> assertEquals(ScannerNoticeTone.ERROR, scannerNoticeTone(title)) }
    }

    @Test
    fun completionAndSaveInformationAvoidErrorFeedback() {
        assertEquals(ScannerNoticeTone.DONE, scannerNoticeTone("Information"))
    }

    @Test
    fun exitAndClearPromptsUseConfirmationFeedback() {
        assertEquals(ScannerNoticeTone.CONFIRM, scannerNoticeTone("Confirmation", confirmation = true))
    }
}
