package com.sungsan.thaiscannerv1

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import android.view.KeyEvent
import android.view.ViewTreeObserver
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity

abstract class ScannerActivity : AppCompatActivity() {
    private var resumed = false
    private var processingBarcode = false
    private var acceptanceTone: ToneGenerator? = null
    private val scanReadinessListener = ViewTreeObserver.OnPreDrawListener {
        refreshScanReadiness()
        true
    }

    override fun onStart() {
        super.onStart()
        KeyenceScanner.attach(applicationContext)
        window.decorView.viewTreeObserver.addOnPreDrawListener(scanReadinessListener)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        refreshScanReadiness()
    }

    override fun onPause() {
        resumed = false
        KeyenceScanner.allowReading(false)
        super.onPause()
    }

    override fun onStop() {
        window.decorView.viewTreeObserver.removeOnPreDrawListener(scanReadinessListener)
        KeyenceScanner.detach()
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

    protected fun playScanAccepted() {
        KeyenceScanner.playAcceptedBeep(applicationContext, ::playAndroidTone)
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
