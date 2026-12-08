package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerTriggerGateTest {
    @Test
    fun locksWhenNotReadyAndUnlocksOnlyWhenReady() {
        val calls = mutableListOf<String>()
        val gate = ScannerTriggerGate(
            lock = { calls.add("lock") },
            unlock = { calls.add("unlock") },
        )

        assertTrue(gate.update(false))
        assertTrue(gate.update(false))
        assertTrue(gate.update(true))
        assertTrue(gate.update(true))
        assertTrue(gate.update(false))

        assertEquals(listOf("lock", "unlock", "lock"), calls)
    }

    @Test
    fun retriesUnlockWhenTheScannerServiceRejectsIt() {
        var unlockAttempts = 0
        val gate = ScannerTriggerGate(
            lock = { true },
            unlock = { ++unlockAttempts == 2 },
        )

        assertTrue(gate.update(false))
        assertFalse(gate.update(true))
        assertTrue(gate.update(true))
        assertEquals(2, unlockAttempts)
    }

    @Test
    fun doesNotUnlockAScannerThisSessionDidNotLock() {
        var unlockAttempts = 0
        val gate = ScannerTriggerGate(
            lock = { false },
            unlock = { ++unlockAttempts > 0 },
        )

        assertFalse(gate.update(false))
        assertTrue(gate.update(true))
        assertEquals(0, unlockAttempts)
    }
}
