package com.sungsan.thaiscannerv1

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw

internal fun shouldShowStartupIntro(restored: Boolean, taskRoot: Boolean, motionEnabled: Boolean): Boolean =
    !restored && taskRoot && motionEnabled

internal fun startupMotionEnabled(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ValueAnimator.areAnimatorsEnabled()
    } else {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }

internal class StartupIntro(private val activity: AppCompatActivity) {
    private val container = activity.findViewById<ViewGroup>(android.R.id.content)
    private val workbench = activity.findViewById<ViewGroup>(R.id.main)
    private val overlay = activity.layoutInflater.inflate(R.layout.startup_intro, container, false)
    private val scanner = overlay.findViewById<View>(R.id.startup_scanner)
    private val barcode = overlay.findViewById<View>(R.id.startup_barcode_target)
    private val ray = overlay.findViewById<View>(R.id.startup_scan_ray)
    private val beam = overlay.findViewById<View>(R.id.startup_scan_beam)
    private val trigger = overlay.findViewById<View>(R.id.startup_scan_trigger)
    private val readCheck = overlay.findViewById<View>(R.id.startup_scan_read)
    private val logo = overlay.findViewById<View>(R.id.startup_logo)
    private val bars = WindowCompat.getInsetsController(activity.window, container)
    private val previousStatusBarAppearance = bars.isAppearanceLightStatusBars
    private val previousNavigationBarAppearance = bars.isAppearanceLightNavigationBars
    private val previousAccessibility = workbench.importantForAccessibility
    private val previousFocusability = workbench.descendantFocusability
    private val density = overlay.resources.displayMetrics.density
    private var showing = false
    private var animator: ValueAnimator? = null
    private val startAnimation = Runnable {
        if (showing) animateIntro()
    }
    private val dismissOnTimeout = Runnable { dismiss() }

    fun show() {
        showing = true
        workbench.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        workbench.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        bars.isAppearanceLightStatusBars = true
        bars.isAppearanceLightNavigationBars = true
        overlay.setOnClickListener { dismiss() }
        drawFrame(0f)
        container.addView(overlay)
        overlay.requestFocus()
        overlay.doOnPreDraw { if (showing) overlay.post(startAnimation) }
    }

    fun dismiss() {
        if (!showing) return
        showing = false
        overlay.removeCallbacks(startAnimation)
        overlay.removeCallbacks(dismissOnTimeout)
        animator?.apply {
            removeAllListeners()
            cancel()
        }
        animator = null
        container.removeView(overlay)
        bars.isAppearanceLightStatusBars = previousStatusBarAppearance
        bars.isAppearanceLightNavigationBars = previousNavigationBarAppearance
        workbench.importantForAccessibility = previousAccessibility
        workbench.descendantFocusability = previousFocusability
        stopScannerNoticeSound(ScannerNoticeSound.STARTUP)
    }

    private fun animateIntro() {
        overlay.postDelayed(dismissOnTimeout, 1350L)
        playScannerNoticeSound(activity, ScannerNoticeSound.STARTUP)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100L
            interpolator = LinearInterpolator()
            addUpdateListener { drawFrame(it.animatedFraction) }
            doOnEnd { dismiss() }
        }
        animator?.start()
    }

    private fun drawFrame(time: Float) {
        val appearance = segment(time, 0f, 0.18f)
        val aim = segment(time, 0.04f, 0.33f)
        val brandReveal = segment(time, 0.66f, 0.84f)
        barcode.alpha = appearance * (1f - 0.22f * brandReveal)
        scanner.alpha = appearance
        scanner.translationX = (1f - aim) * 18f * density
        scanner.translationY = (1f - aim) * 13f * density
        scanner.rotation = (1f - aim) * 12f
        scanner.scaleX = 0.92f + 0.08f * aim
        scanner.scaleY = scanner.scaleX

        trigger.alpha = segment(time, 0.30f, 0.37f) * (1f - segment(time, 0.40f, 0.49f))
        val scanPulse = segment(time, 0.35f, 0.41f) * (1f - segment(time, 0.56f, 0.61f))
        ray.alpha = scanPulse
        beam.alpha = scanPulse
        beam.translationY = segment(time, 0.35f, 0.60f) * 22f * density
        readCheck.alpha = segment(time, 0.60f, 0.70f)

        logo.alpha = brandReveal
        logo.translationY = (1f - brandReveal) * 8f * density
        overlay.alpha = 1f - segment(time, 0.85f, 1f)
    }

    private fun segment(time: Float, start: Float, end: Float): Float {
        val progress = ((time - start) / (end - start)).coerceIn(0f, 1f)
        return progress * progress * (3f - 2f * progress)
    }
}
