package com.sungsan.thaiscannerv1

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.keyence.autoid.sdk.SdkStatus
import com.keyence.autoid.sdk.notification.Notification
import com.keyence.autoid.sdk.scan.ScanManager
import com.keyence.autoid.sdk.scan.scanparams.UserFeedback
import com.keyence.autoid.sdk.scan.scanparams.userfeedback.FeedbackParams
import java.util.concurrent.Executors

internal object KeyenceScanner {
    private val supported = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT)
        .any(::isBtA500Model)

    init {
        Log.i(TAG, "BT-A500 SDK detection: supported=$supported, model=${Build.MODEL}")
    }
    private val executor = Executors.newSingleThreadExecutor()
    private var startedActivities = 0
    @Volatile private var ready = false
    private var session: KeyenceScannerSession? = null

    fun attach(context: Context) {
        if (!supported || ++startedActivities != 1) return
        val app = context.applicationContext
        executor.execute {
            try {
                val manager = ScanManager.createScanManager(app)
                if (manager == null) {
                    reportUnavailable(app)
                } else {
                    val opened = KeyenceScannerSession(manager, isReady = { ready }) {
                        reportUnavailable(app)
                    }
                    session = opened
                    opened.start()
                }
            } catch (error: RuntimeException) {
                Log.e(TAG, "Could not initialize the scanner", error)
                reportUnavailable(app)
            }
        }
    }

    fun allowReading(allowed: Boolean) {
        if (!supported || ready == allowed) return
        ready = allowed
        executor.execute {
            try {
                session?.update(allowed)
            } catch (error: RuntimeException) {
                Log.e(TAG, "Could not update the scanner trigger", error)
            }
        }
    }

    fun playAcceptedBeep(context: Context, playAndroidTone: () -> Unit) {
        if (!supported) {
            playAndroidTone()
            return
        }

        val app = context.applicationContext
        executor.execute {
            val played = try {
                session?.playAcceptedBeep(app) == true
            } catch (error: RuntimeException) {
                Log.w(TAG, "Could not play the BT-A500 buzzer", error)
                false
            }
            if (played) {
                Log.i(TAG, "BT-A500 buzzer started for an accepted scan")
            } else {
                Log.w(TAG, "BT-A500 buzzer unavailable for an accepted scan; using Android audio")
                Handler(Looper.getMainLooper()).post { playAndroidTone() }
            }
        }
    }

    fun detach() {
        if (!supported || --startedActivities != 0) return
        ready = false
        executor.execute {
            val closing = session
            session = null
            try {
                closing?.close()
            } catch (error: RuntimeException) {
                Log.e(TAG, "Could not release the scanner", error)
            }
        }
    }

    private fun reportUnavailable(context: Context) {
        Log.e(TAG, "The BT-A500 scanner could not be configured")
        Handler(Looper.getMainLooper()).post {
            if (startedActivities > 0) {
                Toast.makeText(context, R.string.scanner_unavailable, Toast.LENGTH_LONG).show()
            }
        }
    }
}

private const val TAG = "KeyenceScanner"

internal fun isBtA500Model(name: String): Boolean =
    name.filter(Char::isLetterOrDigit).contains("BTA500", ignoreCase = true)

private class KeyenceScannerSession(
    private val manager: ScanManager,
    private val isReady: () -> Boolean,
    private val onUnavailable: () -> Unit,
) {
    private val gate = ScannerTriggerGate(manager::lockScanner, manager::unlockScanner)
    private var previousSounds: List<FeedbackParams.SoundType>? = null
    private var notification: Notification? = null

    private var failureReported = false

    fun start() {
        try {
            if (!muteReadSounds()) reportFailure()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not configure scanner sound", error)
            reportFailure()
        } finally {
            update(false)
        }
    }

    private fun muteReadSounds(): Boolean {
        val feedback = UserFeedback()
        if (manager.getConfig(feedback) != SdkStatus.SUCCESS) return false

        val sounds = feedback.channels().map { it.sound }
        feedback.channels().forEach { it.sound = FeedbackParams.SoundType.DISABLE }
        if (manager.setConfig(feedback) != SdkStatus.SUCCESS) return false

        previousSounds = sounds
        return true
    }

    fun update(ready: Boolean) {
        val allowTrigger = ready && previousSounds != null
        if (!changeTrigger(allowTrigger) { !allowTrigger || isReady() }) {
            Log.w(TAG, "The scanner service did not change the trigger state")
            reportFailure()
        } else if (!allowTrigger || isReady()) {
            Log.i(TAG, "Scanner trigger readiness applied: ready=$allowTrigger")
        }
    }

    private fun changeTrigger(ready: Boolean, stillNeeded: () -> Boolean = { true }): Boolean {
        if (!stillNeeded() || gate.update(ready)) return true
        Thread.sleep(40)
        return !stillNeeded() || gate.update(ready)
    }

    private fun reportFailure() {
        if (failureReported) return
        failureReported = true
        onUnavailable()
    }

    fun playAcceptedBeep(context: Context): Boolean {
        val buzzer = notification ?: Notification.createNotification(context)
            ?.also { notification = it } ?: return false
        return buzzer.startBuzzer(12, 180, 50, 1)
    }

    fun close() {
        try {
            val unlocked = changeTrigger(true)
            if (!unlocked) Log.w(TAG, "The scanner service did not unlock the trigger")
            previousSounds?.let(::restoreSounds)
        } finally {
            try {
                notification?.releaseNotification()
            } finally {
                manager.releaseScanManager()
            }
        }
    }

    private fun restoreSounds(sounds: List<FeedbackParams.SoundType>) {
        val feedback = UserFeedback()
        if (manager.getConfig(feedback) != SdkStatus.SUCCESS) {
            Log.w(TAG, "Could not read scanner settings to restore the original sounds")
            return
        }

        feedback.channels().zip(sounds).forEach { (channel, sound) -> channel.sound = sound }
        if (manager.setConfig(feedback) != SdkStatus.SUCCESS) {
            Log.w(TAG, "Could not restore the original scanner sounds")
        }
    }

    private fun UserFeedback.channels(): List<FeedbackParams> =
        listOf(success, error, ocrAlert, dataSend)
}
