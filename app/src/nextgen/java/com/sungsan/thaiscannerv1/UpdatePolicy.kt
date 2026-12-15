package com.sungsan.thaiscannerv1

import com.google.gson.JsonParser
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest

internal const val REPOSITORY = "akwaa2545-gif/TokinScanner-Nextgen"
internal const val APK_NAME = "Tokin-NextGen.apk"
internal data class Asset(val size: Long, val sha256: String)
internal data class Release(val code: Int, val asset: Asset?) {
    // Never trust an arbitrary download URL supplied in metadata.
    val url get() = "https://github.com/$REPOSITORY/releases/download/nextgen-v$code/$APK_NAME"
}

internal fun parseRelease(json: String): Release? {
    val root = JsonParser.parseString(json).asJsonObject
    if (root["draft"]?.asBoolean != false || root["prerelease"]?.asBoolean != false) return null
    val tag = root["tag_name"]?.asString ?: return null
    if (!tag.matches(Regex("nextgen-v[1-9][0-9]{0,9}"))) return null
    val code = tag.substringAfter("nextgen-v").toIntOrNull() ?: return null
    val asset = runCatching {
        val file = root["assets"].asJsonArray.map { it.asJsonObject }.single {
            it["name"]?.asString == APK_NAME && it["state"]?.asString == "uploaded"
        }
        val size = file["size"].asString.toLong()
        val digest = file["digest"].asString
        require(size in 1L..(100L * 1024 * 1024) && digest.matches(Regex("sha256:[0-9a-f]{64}")))
        Asset(size, digest.substringAfter(':'))
    }.getOrNull()
    return Release(code, asset)
}

// A timeout, stale response, cancelled install or removed asset cannot lower the floor.
internal fun requiredCode(installed: Int, stored: Int, latest: Int?): Int =
    maxOf(stored, latest ?: 0).takeIf { it > installed } ?: 0

// A restored workflow can be Android's first screen after process death.
internal fun checkOnResume(menu: Boolean, installed: Int, required: Int, coldStart: Boolean): Boolean =
    menu || required > installed || coldStart

// A running scan must retain access to Save. Poll when back on Workbench.
internal fun pollForNewReleases(menu: Boolean): Boolean = menu

internal enum class UpdateStatus { UNKNOWN, CURRENT, REQUIRED }

/** Main thread only. Internal screen transitions overlap, a full background ends the session. */
internal class UpdateSession {
    private var visibleActivities = 0
    private var deferred = false

    fun started() { visibleActivities++ }

    fun stopped(changingConfiguration: Boolean) {
        visibleActivities--
        if (visibleActivities == 0 && !changingConfiguration) deferred = false
    }

    fun defer() { deferred = true }

    fun shouldCheck(manual: Boolean) = manual || !deferred
}

internal fun updateStatus(installed: Int, required: Int, latest: Int?): UpdateStatus = when {
    requiredCode(installed, required, latest) > 0 -> UpdateStatus.REQUIRED
    latest == null -> UpdateStatus.UNKNOWN
    else -> UpdateStatus.CURRENT
}

internal fun allowedDownload(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme == "https" && uri.port == -1 && uri.userInfo == null &&
        uri.host in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
}

internal fun acceptPackage(
    currentId: String, candidateId: String, required: Int, candidate: Long,
    trustedSigners: Set<String>, candidateSigners: Set<String>,
): Boolean = currentId == candidateId && candidate == required.toLong() &&
    trustedSigners.isNotEmpty() && trustedSigners == candidateSigners

internal fun copyVerified(input: InputStream, out: OutputStream, asset: Asset, progress: (Int) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(32768)
    var count = 0L
    var percent = -1
    while (true) {
        val bytes = input.read(buf)
        if (bytes == -1) break
        count += bytes
        if (count > asset.size) throw IOException("Oversized APK")
        out.write(buf, 0, bytes)
        digest.update(buf, 0, bytes)
        val next = (count * 100 / asset.size).toInt()
        if (next != percent) {
            percent = next
            progress(percent)
        }
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    if (count != asset.size || hash != asset.sha256) throw IOException("APK digest mismatch")
}
