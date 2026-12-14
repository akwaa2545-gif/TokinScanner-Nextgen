package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Test

class ScanCompletionFeedbackTest {
    @Test
    fun intermediateScanPlaysOnlyTheAcceptanceBeep() {
        assertEquals(listOf("accepted"), soundsFor(completed = false))
    }

    @Test
    fun completingScanPlaysOnlyTheCompletionChime() {
        assertEquals(listOf("completion"), soundsFor(completed = true))
    }

    @Test
    fun completingScanFallsBackIfTheChimeCannotStart() {
        assertEquals(listOf("completion", "accepted"), soundsFor(completed = true, chimeStarts = false))
    }

    private fun soundsFor(completed: Boolean, chimeStarts: Boolean = true): List<String> = buildList {
        playScanFeedback(
            completed,
            playCompletion = { add("completion"); chimeStarts },
            playAccepted = { add("accepted") },
        )
    }
}
