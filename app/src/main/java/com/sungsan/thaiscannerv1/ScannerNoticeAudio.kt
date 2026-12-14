package com.sungsan.thaiscannerv1

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import androidx.annotation.RawRes

private const val NOTICE_AUDIO_TAG = "ScannerNoticeAudio"
private var activeNoticePlayer: MediaPlayer? = null
private var activeNoticeSound: ScannerNoticeSound? = null

internal fun scannerNoticeTone(title: String, confirmation: Boolean = false): ScannerNoticeTone =
    when {
        confirmation -> ScannerNoticeTone.CONFIRM
        title.equals("Information", ignoreCase = true) -> ScannerNoticeTone.DONE
        else -> ScannerNoticeTone.ERROR
    }

internal enum class ScannerNoticeSound(@RawRes val resource: Int, val label: String) {
    ERROR(R.raw.error, "error"),
    COMPLETION(R.raw.scan_complete, "completion"),
    STARTUP(R.raw.startup_intro, "startup"),
}

internal inline fun playScanFeedback(
    completed: Boolean,
    playCompletion: () -> Boolean,
    playAccepted: () -> Unit,
) {
    if (!completed || !playCompletion()) playAccepted()
}

internal fun playScannerNoticeSound(context: Context, sound: ScannerNoticeSound): Boolean {
    val player = try {
        MediaPlayer.create(context.applicationContext, sound.resource)
    } catch (error: RuntimeException) {
        Log.w(NOTICE_AUDIO_TAG, "Could not create the scan ${sound.label} player", error)
        return false
    }
    if (player == null) {
        Log.w(NOTICE_AUDIO_TAG, "Could not open the scan ${sound.label} sound")
        return false
    }

    activeNoticePlayer?.let(::releaseNoticePlayer)
    activeNoticePlayer = player
    activeNoticeSound = sound
    player.setOnCompletionListener { releaseNoticePlayer(it) }
    player.setOnErrorListener { source, error, extra ->
        Log.w(NOTICE_AUDIO_TAG, "Scan ${sound.label} sound failed ($error, $extra)")
        releaseNoticePlayer(source)
        true
    }
    return try {
        player.start()
        Log.d(NOTICE_AUDIO_TAG, "Scan ${sound.label} sound started")
        true
    } catch (error: IllegalStateException) {
        releaseNoticePlayer(player)
        Log.w(NOTICE_AUDIO_TAG, "Could not play the scan ${sound.label} sound", error)
        false
    }
}

internal fun stopScannerNoticeSound(sound: ScannerNoticeSound) {
    if (activeNoticeSound == sound) activeNoticePlayer?.let(::releaseNoticePlayer)
}

private fun releaseNoticePlayer(player: MediaPlayer) {
    if (activeNoticePlayer === player) {
        activeNoticePlayer = null
        activeNoticeSound = null
        player.release()
    }
}
