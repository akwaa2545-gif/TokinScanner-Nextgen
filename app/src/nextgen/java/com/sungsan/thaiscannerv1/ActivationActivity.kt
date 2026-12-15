package com.sungsan.thaiscannerv1

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.view.isVisible

/** Non-exported setup screen. The same hardware focus gate is used as on scanner workflows. */
class ActivationActivity : ScannerActivity() {
    private val app get() = application as NextGenApplication
    private val input by lazy { findViewById<EditText>(R.id.EditTextBarcode) }
    private val busy = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() { moveTaskToBack(true) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!app.canActivate && app.activation.value != SetupStatus.CHECKING) {
            finish()
            return
        }
        setContentView(R.layout.nextgen_activation)
        onBackPressedDispatcher.addCallback(this, busy)
        input.setOnKeyListener { _, key, event ->
            if (key != KeyEvent.KEYCODE_ENTER) return@setOnKeyListener false
            if (event.action == KeyEvent.ACTION_UP && input.isEnabled && input.hasWindowFocus()) {
                val token = input.text.toString()
                input.text.clear()
                app.activate(token)
            }
            true
        }
        app.activation.observe(this, ::render)
    }

    override fun onPause() {
        if (!isFinishing) input.text.clear()
        super.onPause()
    }

    private fun render(status: SetupStatus) {
        busy.isEnabled = status == SetupStatus.CHECKING
        input.isEnabled = !busy.isEnabled && status != SetupStatus.DONE && app.canActivate
        if (input.isEnabled) input.requestFocus() else KeyenceScanner.allowReading(false)
        findViewById<View>(R.id.activation_progress).isVisible = busy.isEnabled
        val detail = findViewById<TextView>(R.id.activation_detail)
        val failed = status in listOf(SetupStatus.INVALID, SetupStatus.FAILED, SetupStatus.DATABASE)
        detail.setTextColor(getColor(if (failed) R.color.workbench_exit else R.color.ui_muted))
        detail.setText(when (status) {
            SetupStatus.READY -> R.string.activate_help
            SetupStatus.INVALID -> R.string.activate_invalid
            SetupStatus.CHECKING -> R.string.activate_check
            SetupStatus.FAILED -> if (input.isEnabled) R.string.activate_failed else R.string.db_setup_help
            SetupStatus.DATABASE -> R.string.activate_database
            SetupStatus.DONE -> R.string.activate_done
        })
        if (status == SetupStatus.DONE) {
            playScanAccepted()
            KeyenceScanner.activationComplete()
            finish()
        }
    }
}
