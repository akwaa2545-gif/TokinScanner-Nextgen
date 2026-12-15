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
import java.util.concurrent.TimeUnit

internal object KeyenceScanner {
    private val supported = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT)
        .any(::isBtA500Model)

    init {
        Log.i(TAG, "BT-A500 SDK detection: supported=$supported, model=${Build.MODEL}")
    }
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private var startedActivities = 0
    @Volatile private var ready = false
    private var session: KeyenceScannerSession? = null
    private var recovery: ScannerRecovery? = null

    fun attach(context: Context) {
        if (!supported || ++startedActivities != 1) return
        val app = context.applicationContext
        executor.execute {
            recovery = ScannerRecovery(
                focused = { ready },
                apply = { allow, renew -> sync(app, allow, renew) },
                schedule = { delay, task -> executor.schedule({ task() }, delay, TimeUnit.MILLISECONDS) },
                unavailable = { reportUnavailable(app) },
            ).also { it.request(false) }
        }
    }

    fun activationComplete() {
        if (supported) executor.execute { recovery?.activated() }
    }

    fun allowReading(allowed: Boolean) {
        if (!supported || ready == allowed) return
        ready = allowed
        executor.execute { recovery?.request(allowed) }
    }

    private fun sync(app: Context, allow: Boolean, renew: Boolean): Boolean {
        try {
            val current = session ?: run {
                val manager = ScanManager.createScanManager(app) ?: return false
                KeyenceScannerSession(manager).also { session = it }
            }
            return current.update(allow, renew) { ready }
        } catch (error: RuntimeException) {
            Log.w(TAG, "Reader service not ready", error)
            return false
        } finally {
            // After APK replacement the first manager can reject both configuration and lock.
            // Reconnect on the next retry only if this handle owns nothing to restore.
            if (session?.needsRebind == true) {
                Log.w(TAG, "Releasing unconfigured reader for reconnect")
                closeSession()
            }
        }
    }

    private fun closeSession() {
        val closing = session
        session = null
        try {
            closing?.close()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not release the scanner", error)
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
            recovery?.stop()
            recovery = null
            closeSession()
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
) {
    private val gate = ScannerTriggerGate(manager::lockScanner, manager::unlockScanner)
    private var previousSounds: List<FeedbackParams.SoundType>? = null
    private var notification: Notification? = null
    val needsRebind: Boolean get() = gate.needsRebind(configured = previousSounds != null)

    private fun muteReadSounds(): Boolean {
        val feedback = UserFeedback()
        if (manager.getConfig(feedback) != SdkStatus.SUCCESS) return false

        val sounds = feedback.channels().map { it.sound }
        if (previousSounds != null && sounds.all { it == FeedbackParams.SoundType.DISABLE }) return true
        feedback.channels().forEach { it.sound = FeedbackParams.SoundType.DISABLE }
        if (manager.setConfig(feedback) != SdkStatus.SUCCESS) return false

        if (previousSounds == null) previousSounds = sounds
        return true
    }

    fun update(allow: Boolean, renew: Boolean, isReady: () -> Boolean): Boolean {
        // Keep ownership of the QR session's lock until the SDK confirms the unlock.
        // KEYENCE rejects configuration changes while the scanner is locked.
        if (previousSounds == null || renew) {
            if (gate.lockedByApp) {
                // Reading is already blocked. Defer configuration until a scan field is ready.
                if (!allow || !isReady()) return true
                if (!gate.update(true)) return false
            }
            var configured = false
            try {
                configured = muteReadSounds()
                if (!configured) return false
            } finally {
                if (!configured) gate.update(false)
            }
        }
        val desired = allow && isReady()
        if (!gate.update(desired)) return false
        if (desired && !isReady()) return gate.update(false)
        Log.i(TAG, "Scanner trigger readiness applied: ready=$desired")
        return true
    }

    fun playAcceptedBeep(context: Context): Boolean {
        val buzzer = notification ?: Notification.createNotification(context)
            ?.also { notification = it } ?: return false
        return buzzer.startBuzzer(12, 180, 50, 1)
    }

    fun close() {
        try {
            if (!gate.update(true)) Thread.sleep(40)
            if (gate.update(true)) previousSounds?.let(::restoreSounds)
            else Log.w(TAG, "The scanner service did not unlock the trigger")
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
