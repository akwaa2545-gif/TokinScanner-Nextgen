package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test

class ScannerRecoveryTest {
    @Test fun installerPauseReleasesOnceAndCancellationReattachesOnce() {
        val events = mutableListOf<String>()
        val attachment = ScannerAttachment({ events.add("attach") }, { events.add("detach") })
        attachment.start() // onStart
        attachment.start() // onResume
        attachment.stop()  // installer covers app without stopping it
        attachment.start() // installer cancelled
        attachment.stop()  // installer launched again
        attachment.stop()  // onStop
        assertEquals(listOf("attach", "detach", "attach", "detach"), events)
    }

    @Test fun onlyDiscardAnUnconfiguredManagerThatOwnsNoLock() {
        val gate = ScannerTriggerGate(lock = { true }, unlock = { false })
        assertTrue(gate.needsRebind(configured = false))
        assertFalse(gate.needsRebind(configured = true))
        assertTrue(gate.update(false))
        assertFalse(gate.update(true))
        assertFalse(gate.needsRebind(configured = false))
    }

    private var focused = false
    private var failures = 0
    private var warnings = 0
    private val calls = mutableListOf<Pair<Boolean, Boolean>>()
    private val pending = mutableListOf<() -> Unit>()
    private val recovery = ScannerRecovery(
        focused = { focused },
        apply = { allow, renew ->
            calls.add(allow to renew)
            failures-- <= 0
        },
        schedule = { _, task -> pending.add(task) },
        unavailable = { warnings++ },
    )

    private fun request(ready: Boolean) {
        focused = ready
        recovery.request(ready)
    }

    private fun drain() {
        var remaining = 20
        while (pending.isNotEmpty()) {
            check(remaining-- > 0)
            pending.removeAt(0).invoke()
        }
    }

    @Test fun activationReopensOnlyOnTheFirstFocusedWorkflow() {
        request(false)
        request(true)  // activation QR
        request(false) // QR verification
        recovery.activated()
        request(false) // Workbench
        assertTrue(calls.none { it.second })
        request(true)
        assertEquals(true to true, calls.last())
        request(false)
        request(true)
        assertEquals(1, calls.count { it.second })
        assertEquals(0, warnings)
    }

    @Test fun twoFailedUnlocksRecoverWithoutReopeningOrChangingFocus() {
        request(false)
        failures = 2
        request(true)
        drain()
        assertEquals(3, calls.count { it.first })
        assertEquals(0, warnings)
    }

    @Test fun leavingAFieldWhileUnlockIsPendingDoesNotReopenIt() {
        failures = 1
        request(true)
        request(false)
        drain()
        assertEquals(listOf(true to false, false to false), calls)
    }

    @Test fun lostFocusBeforeQueuedWorkPreservesActivationHandoff() {
        recovery.activated()
        recovery.request(true)
        assertTrue(calls.isEmpty())
        request(true)
        assertEquals(listOf(true to true), calls)
    }

    @Test fun detachCancelsRecoveryAndResetsHandoff() {
        failures = 1
        request(false)
        recovery.activated()
        recovery.stop()
        drain()
        assertEquals(1, calls.size)
        request(true)
        assertEquals(true to false, calls.last())
    }

    @Test fun persistentFailureIsBoundedAndCanRetryOnFreshFocus() {
        failures = 100
        request(true)
        drain()
        assertEquals(1, warnings)
        assertTrue(calls.size in 3..9)
        failures = 0
        request(false)
        request(true)
        assertEquals(true to false, calls.last())
        assertEquals(1, warnings)
    }

    @Test fun activationRefreshSurvivesTwoRejectedUnlocks() {
        recovery.activated()
        failures = 2
        request(true)
        drain()
        assertEquals(List(3) { true to true }, calls)
        request(false)
        request(true)
        assertEquals(true to false, calls.last())
    }

    @Test fun focusLostDuringActivationRefreshDoesNotConsumeTheHandoff() {
        val refresh = mutableListOf<Boolean>()
        val handoff = ScannerRecovery(
            focused = { focused },
            apply = { _, renew ->
                refresh.add(renew)
                if (refresh.size == 1) focused = false
                true
            },
            schedule = { _, _ -> error("Focus changed") },
            unavailable = { error("Unexpected failure") },
        )
        handoff.activated()
        focused = true
        handoff.request(true)
        handoff.request(false)
        focused = true
        handoff.request(true)
        assertEquals(listOf(true, false, true), refresh)
    }

    @Test fun failedMenuLockRetriesWithoutEnablingReading() {
        failures = 2
        request(false)
        drain()
        assertEquals(List(3) { false to false }, calls)
        assertEquals(0, warnings)
    }
}
