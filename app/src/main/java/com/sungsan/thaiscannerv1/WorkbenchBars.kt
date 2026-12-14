package com.sungsan.thaiscannerv1

import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

internal fun tabIndicatorLeft(left: Int, width: Int, markerWidth: Int): Float =
    left + (width - markerWidth) / 2f

internal fun animateTabChange(previous: Boolean?, options: Boolean, motionEnabled: Boolean) =
    previous != null && previous != options && motionEnabled

/** Only the accents move. Both tabs and their touch targets stay in place. */
internal class WorkbenchBars(activity: MainActivity) : DefaultLifecycleObserver {
    private val workbench = activity.findViewById<View>(R.id.workbench_tab)
    private val options = activity.findViewById<View>(R.id.workbench_options_tab)
    private val indicator = activity.findViewById<View>(R.id.workbench_indicator)
    private val glint = activity.findViewById<View>(R.id.workbench_glint)
    private var showingOptions: Boolean? = null

    private val sweep = Runnable { sweepHeader() }

    init {
        activity.lifecycle.addObserver(this)
        activity.findViewById<View>(R.id.workbench_navigation).addOnLayoutChangeListener {
                _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) positionIndicator(animate = false)
        }
    }

    fun select(open: Boolean) {
        if (showingOptions == open) return
        val animate = animateTabChange(showingOptions, open, startupMotionEnabled(indicator.context))
        showingOptions = open
        positionIndicator(animate)
    }

    private fun positionIndicator(animate: Boolean) {
        val tab = if (showingOptions == true) options else workbench
        val left = tabIndicatorLeft(tab.left, tab.width, indicator.width)
        indicator.animate().cancel()
        if (animate && indicator.isLaidOut) {
            indicator.animate().translationX(left).setDuration(230L)
                .setInterpolator(DecelerateInterpolator()).start()
        } else {
            indicator.translationX = left
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        // Let the launch intro finish before the first pass.
        glint.postDelayed(sweep, 1200L)
    }

    override fun onPause(owner: LifecycleOwner) {
        glint.removeCallbacks(sweep)
        glint.animate().cancel()
        glint.alpha = 0f
        positionIndicator(animate = false)
    }

    private fun sweepHeader() {
        if (!glint.isShown || !startupMotionEnabled(glint.context)) return
        val margin = glint.width * 1.5f
        val clipWidth = (glint.parent as View).width
        glint.translationX = -margin
        glint.alpha = 1f
        glint.animate().translationX(clipWidth + margin * 0.5f).setDuration(1300L)
            .setInterpolator(LinearInterpolator())
            .withEndAction {
                glint.alpha = 0f
                glint.postDelayed(sweep, 3200L)
            }
            .start()
    }
}
