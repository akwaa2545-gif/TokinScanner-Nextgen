package com.sungsan.thaiscannerv1

/** One shared-reader reference per activity, including a pause without onStop. */
internal class ScannerAttachment(
    private val attach: () -> Unit,
    private val detach: () -> Unit,
) {
    private var attached = false

    fun start() {
        if (attached) return
        attach()
        attached = true
    }

    fun stop() {
        if (!attached) return
        detach()
        attached = false
    }
}

/** Called only on the serial scanner worker, including scheduled retries. */
internal class ScannerRecovery(
    private val focused: () -> Boolean,
    private val apply: (allow: Boolean, renew: Boolean) -> Boolean,
    private val schedule: (Long, () -> Unit) -> Unit,
    private val unavailable: () -> Unit,
) {
    private val delays = longArrayOf(40, 160, 400, 800, 1600)
    private var generation = 0L
    private var renewAfterSetup = false

    fun activated() {
        renewAfterSetup = true
    }

    fun stop() {
        generation++
        renewAfterSetup = false
    }

    fun request(allow: Boolean) {
        attempt(++generation, allow, 0)
    }

    private fun attempt(ticket: Long, allow: Boolean, index: Int) {
        if (ticket != generation || (allow && !focused())) return
        val renew = allow && renewAfterSetup
        if (apply(allow, renew)) {
            if (renew && focused()) renewAfterSetup = false
            return
        }
        if (index == delays.size) {
            if (allow == focused()) unavailable()
            return
        }
        schedule(delays[index]) { attempt(ticket, allow, index + 1) }
    }
}
