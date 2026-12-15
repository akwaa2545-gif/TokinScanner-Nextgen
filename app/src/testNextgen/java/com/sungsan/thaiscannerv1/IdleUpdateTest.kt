package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test

class IdleUpdateTest {
    @Test fun onlyRegularWorkbenchWaitsForIdle() {
        assertEquals(AutoCheck.IDLE, autoCheck(regular = true, menu = true))
        assertEquals(AutoCheck.NEVER, autoCheck(regular = true, menu = false))
        assertEquals(AutoCheck.LEGACY, autoCheck(regular = false, menu = true))
        assertEquals(AutoCheck.LEGACY, autoCheck(regular = false, menu = false))
    }

    @Test fun sixtyContinuousSecondsWithNoInteraction() {
        val idle = IdleCountdown()
        assertFalse(idle.ready(120_000))
        idle.reset(100)
        assertFalse(idle.ready(60_099))
        assertTrue(idle.ready(60_100))
        idle.reset(60_101)
        assertFalse(idle.ready(120_100))
        assertTrue(idle.ready(120_101))
    }

    @Test fun focusLossOrHiddenPaneCancelsEvenAnOverdueTimer() {
        val idle = IdleCountdown()
        idle.reset(0)
        idle.stop()
        assertFalse(idle.ready(360_000))
        idle.reset(360_000)
        assertFalse(idle.ready(419_999))
        assertTrue(idle.ready(420_000))
    }

    @Test fun newInputInvalidatesOutstandingNetworkResult() {
        val idle = IdleCountdown()
        idle.reset(1)
        assertTrue(idle.ready(60_001))
        idle.reset(60_002)
        assertFalse(idle.ready(60_003))
        idle.stop()
        assertFalse(idle.ready(Long.MAX_VALUE))
    }
}
