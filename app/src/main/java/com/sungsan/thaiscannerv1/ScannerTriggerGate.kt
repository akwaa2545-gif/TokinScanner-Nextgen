package com.sungsan.thaiscannerv1

internal class ScannerTriggerGate(
    private val lock: () -> Boolean,
    private val unlock: () -> Boolean,
) {
    private var lockedByApp = false

    fun update(ready: Boolean): Boolean {
        val shouldLock = !ready
        if (shouldLock == lockedByApp) return true

        val changed = if (shouldLock) lock() else unlock()
        if (changed) lockedByApp = shouldLock
        return changed
    }
}
