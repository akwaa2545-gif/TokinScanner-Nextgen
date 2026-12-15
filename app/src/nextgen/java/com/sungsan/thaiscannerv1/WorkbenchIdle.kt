package com.sungsan.thaiscannerv1

import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window

internal enum class AutoCheck { NEVER, IDLE, LEGACY }

internal fun autoCheck(regular: Boolean, menu: Boolean) = when {
    !regular -> AutoCheck.LEGACY
    menu -> AutoCheck.IDLE
    else -> AutoCheck.NEVER
}

internal const val WORKBENCH_IDLE_MS = 60_000L

internal class IdleCountdown {
    private var since: Long? = null

    fun reset(now: Long) { since = now }
    fun stop() { since = null }
    fun ready(now: Long) = since?.let { now - it >= WORKBENCH_IDLE_MS } ?: false
}

/** Observe the menu window only. Forward every input to the existing Android callback. */
internal class WorkbenchIdle(
    private val window: Window,
    private val pane: View,
    private val handler: Handler,
    private val onIdle: () -> Unit,
) {
    private val clock = IdleCountdown()
    private var original: Window.Callback? = null
    private var observer: Window.Callback? = null
    private var visible = false
    private var touching = false
    private val heldKeys = mutableSetOf<Int>()
    private val due = Runnable { if (ready()) onIdle() }
    private val layout = ViewTreeObserver.OnGlobalLayoutListener {
        if (visible != pane.isShown) restart()
    }

    private fun eligible() = observer != null && pane.isShown && pane.hasWindowFocus() &&
        !touching && heldKeys.isEmpty()

    fun ready() = eligible() && clock.ready(SystemClock.uptimeMillis())

    fun restart() {
        handler.removeCallbacks(due)
        visible = pane.isShown
        if (eligible()) {
            clock.reset(SystemClock.uptimeMillis())
            handler.postDelayed(due, WORKBENCH_IDLE_MS)
        } else clock.stop()
    }

    fun start() {
        if (observer != null) return
        val base = window.callback ?: return
        original = base
        observer = object : Window.Callback by base {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                touching = event.actionMasked != MotionEvent.ACTION_UP &&
                    event.actionMasked != MotionEvent.ACTION_CANCEL
                restart()
                return base.dispatchTouchEvent(event)
            }

            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> heldKeys.add(event.keyCode)
                    KeyEvent.ACTION_UP -> heldKeys.remove(event.keyCode)
                }
                restart()
                return base.dispatchKeyEvent(event)
            }

            override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                restart()
                return base.dispatchGenericMotionEvent(event)
            }

            override fun onWindowFocusChanged(focused: Boolean) {
                base.onWindowFocusChanged(focused)
                if (!focused) clearInput()
                restart()
            }
        }
        window.callback = observer
        pane.viewTreeObserver.addOnGlobalLayoutListener(layout)
        restart()
    }

    private fun clearInput() {
        touching = false
        heldKeys.clear()
    }

    fun stop() {
        if (observer == null) return
        handler.removeCallbacks(due)
        pane.viewTreeObserver.removeOnGlobalLayoutListener(layout)
        if (window.callback === observer) window.callback = original
        observer = null
        original = null
        clearInput()
        clock.stop()
    }
}
