package com.sungsan.thaiscannerv1

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

abstract class ScannerActivity : AppCompatActivity() {
    private val reader = ScannerAttachment(
        attach = { KeyenceScanner.attach(applicationContext) },
        detach = KeyenceScanner::detach,
    )
    private var resumed = false
    private var processingBarcode = false
    private var expandedLotTable = false
    private var acceptanceTone: ToneGenerator? = null
    private val scanReadinessListener = ViewTreeObserver.OnPreDrawListener {
        refreshScanReadiness()
        true
    }

    override fun onContentChanged() {
        super.onContentChanged()
        configureScanInput(R.id.EditTextBarcode)
        configureScanInput(R.id.EditTextCartonNo)
    }

    private fun configureScanInput(id: Int) {
        val input = findViewById<EditText>(id) ?: return
        input.showSoftInputOnFocus = false
        ViewCompat.setOnApplyWindowInsetsListener(input) { view, insets ->
            val ime = WindowInsetsCompat.Type.ime()
            if (view.hasFocus() && insets.isVisible(ime)) {
                // An input method can request visibility after a hardware key changes focus.
                view.post {
                    if (view.hasFocus() && view.hasWindowFocus()) {
                        WindowCompat.getInsetsController(window, view).hide(ime)
                    }
                }
            }
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        reader.start()
        window.decorView.viewTreeObserver.addOnPreDrawListener(scanReadinessListener)
    }

    override fun onResume() {
        super.onResume()
        reader.start()
        resumed = true
        refreshScanReadiness()
    }

    override fun onPause() {
        resumed = false
        KeyenceScanner.allowReading(false)
        super.onPause()
    }

    internal fun releaseReaderForInstall() = reader.stop()

    override fun onStop() {
        window.decorView.viewTreeObserver.removeOnPreDrawListener(scanReadinessListener)
        reader.stop()
        super.onStop()
    }

    override fun onDestroy() {
        acceptanceTone?.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        refreshScanReadiness()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_ENTER || event.action != KeyEvent.ACTION_UP ||
            !isScanInputReady()
        ) {
            return super.dispatchKeyEvent(event)
        }

        processingBarcode = true
        refreshScanReadiness()
        return try {
            super.dispatchKeyEvent(event)
        } finally {
            processingBarcode = false
            refreshScanReadiness()
        }
    }

    protected fun fitLotTable(rowCount: Int, footerId: Int, expandAt: Int = 12) {
        val expanded = rowCount >= expandAt && resources.configuration.screenHeightDp < 560
        if (expanded == expandedLotTable) return
        expandedLotTable = expanded

        val density = resources.displayMetrics.density
        val header = findViewById<View>(R.id.workflow_header)
        val headerPadding = ((if (expanded) 3 else 8) * density).roundToInt()
        header.minimumHeight = ((if (expanded) 32 else 52) * density).roundToInt()
        header.setPaddingRelative(header.paddingStart, headerPadding, header.paddingEnd, headerPadding)

        val footer = findViewById<View>(footerId)
        val footerPadding = ((if (expanded) 0 else 7) * density).roundToInt()
        footer.setPaddingRelative(footer.paddingStart, footerPadding, footer.paddingEnd, footerPadding)

        val insets = WindowCompat.getInsetsController(window, window.decorView)
        if (expanded) {
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insets.show(WindowInsetsCompat.Type.systemBars())
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }

    protected fun playScanAccepted(completed: Boolean = false) {
        playScanFeedback(
            completed,
            playCompletion = { playScannerNoticeSound(applicationContext, ScannerNoticeSound.COMPLETION) },
            playAccepted = { KeyenceScanner.playAcceptedBeep(applicationContext, ::playAndroidTone) },
        )
    }

    private fun playAndroidTone() {
        if (isDestroyed) return
        try {
            val tone = acceptanceTone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 85)
                .also { acceptanceTone = it }
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        } catch (error: RuntimeException) {
            Log.w("ScannerActivity", "Could not play the accepted scan tone", error)
        }
    }

    private fun refreshScanReadiness() {
        if (resumed) KeyenceScanner.allowReading(isScanInputReady())
    }

    private fun isScanInputReady(): Boolean {
        val input = currentFocus as? EditText ?: return false
        return resumed && hasWindowFocus() && !processingBarcode && input.isEnabled &&
            input.isShown && (input.id == R.id.EditTextBarcode || input.id == R.id.EditTextCartonNo)
    }
}
