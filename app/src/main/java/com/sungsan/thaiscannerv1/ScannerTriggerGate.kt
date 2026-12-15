package com.sungsan.thaiscannerv1

internal class ScannerTriggerGate(
    private val lock: () -> Boolean,
    private val unlock: () -> Boolean,
) {
    var lockedByApp = false
        private set

    fun needsRebind(configured: Boolean): Boolean = !configured && !lockedByApp

    fun update(ready: Boolean): Boolean {
        val shouldLock = !ready
        if (shouldLock == lockedByApp) return true

        val changed = if (shouldLock) lock() else unlock()
        if (changed) lockedByApp = shouldLock
        return changed
    }
}
