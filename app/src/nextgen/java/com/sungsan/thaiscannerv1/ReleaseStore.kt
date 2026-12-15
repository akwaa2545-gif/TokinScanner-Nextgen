package com.sungsan.thaiscannerv1

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory

// Android 9 and 10 collect the archive certificates only when GET_SIGNATURES is set.
// Require the current SigningInfo signers for comparison on both versions.
@Suppress("DEPRECATION")
internal fun archiveSignerFlags(api: Int): Int = when {
    api < 28 -> PackageManager.GET_SIGNATURES
    api <= 29 -> PackageManager.GET_SIGNATURES or PackageManager.GET_SIGNING_CERTIFICATES
    else -> PackageManager.GET_SIGNING_CERTIFICATES
}

/** Called serially on a worker thread. Only the stable release channel is trusted. */
internal class ReleaseStore(private val app: Context) {
    private val updates = UpdateSource(app.getString(R.string.ota_origin), app.packageName)
    // Scope a private CA to this updater. Android still verifies the server hostname.
    private val updateSockets by lazy {
        val encoded = app.getString(R.string.ota_cert)
        if (encoded == "system") return@lazy null
        val der = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
        val trust = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("ota", CertificateFactory.getInstance("X.509")
                .generateCertificate(der.inputStream()))
        }
        val managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        managers.init(trust)
        SSLContext.getInstance("TLS").apply { init(null, managers.trustManagers, null) }.socketFactory
    }
    private val prefs = app.getSharedPreferences("nextgen_updates" + updates.cacheSuffix, Context.MODE_PRIVATE)
    private val directory = File(app.cacheDir, updates.cachePath)
    val apk = File(directory, APK_NAME)
    @Suppress("DEPRECATION")
    private val current = app.packageManager.getPackageInfo(app.packageName, signerFlags())
    val installed = PackageInfoCompat.getLongVersionCode(current).toInt()

    @Volatile private var nextCheck = 0L
    @Volatile var status = UpdateStatus.UNKNOWN
        private set
    private var retryAfter = 0L

    fun needsResumeCheck(menu: Boolean) = checkOnResume(
        menu, installed, prefs.getInt("required", 0), coldStart = nextCheck == 0L
    )

    fun delayUntilCheck() = (nextCheck - SystemClock.elapsedRealtime()).coerceAtLeast(1000L)

    fun check(manual: Boolean = false): Release? {
        val stored = prefs.getInt("required", 0)
        val now = SystemClock.elapsedRealtime()
        if (stored <= installed && (now < retryAfter || (!manual && now < nextCheck))) return null
        val latest = try {
            fetchLatest().also {
                nextCheck = now + if (app.packageName == REGULAR && !updates.redirects) WORKBENCH_IDLE_MS else 300_000L
            }
        } catch (e: Exception) {
            nextCheck = maxOf(nextCheck, now + 60_000L)
            Log.w(TAG, "Release check unavailable: " + e.javaClass.simpleName)
            null
        }
        status = updateStatus(installed, stored, latest?.code)
        val code = requiredCode(installed, stored, latest?.code)
        if (code == 0) {
            if (stored > 0) {
                prefs.edit().clear().apply()
                apk.delete()
            }
            return null
        }
        val cached = if (stored == code) {
            prefs.getString("digest", null)?.let { Asset(prefs.getLong("bytes", 0), it) }
        } else null
        val asset = latest?.takeIf { it.code == code }?.asset ?: cached
        // Wait for the mandatory version to reach disk before offering the installer.
        if (!prefs.edit().putInt("required", code).putString("digest", asset?.sha256)
                .putLong("bytes", asset?.size ?: 0L).commit()) throw IOException("Cannot store release")
        return Release(code, asset)
    }

    private fun fetchLatest(): Release? {
        val url = URL(updates.metadata)
        val conn = connect(url, 3500)
        try {
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode == 403 || conn.responseCode == 429) {
                val seconds = conn.getHeaderField("Retry-After")?.toLongOrNull()
                    ?: conn.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
                        ?.minus(System.currentTimeMillis() / 1000L) ?: 300L
                retryAfter = SystemClock.elapsedRealtime() + seconds.coerceIn(60, 3600) * 1000
                nextCheck = retryAfter
            }
            if (conn.responseCode == 404) return null
            if (conn.responseCode != 200) throw IOException("Release check failed")
            val bytes = ByteArrayOutputStream()
            conn.inputStream.use { source ->
                val block = ByteArray(8192)
                while (true) {
                    val n = source.read(block)
                    if (n == -1) break
                    if (bytes.size() + n > 1024 * 1024) throw IOException("Oversized release")
                    bytes.write(block, 0, n)
                }
            }
            return updates.readRelease(bytes.toString("UTF-8"), installed)
        } finally {
            conn.disconnect()
        }
    }

    private fun connect(url: URL, timeout: Int) = (url.openConnection() as HttpsURLConnection).apply {
        updateSockets?.let { sslSocketFactory = it }
        instanceFollowRedirects = false
        connectTimeout = timeout
        readTimeout = timeout
        useCaches = false
        setRequestProperty("User-Agent", "Tokin-NextGen/$installed")
    }

    fun prepare(release: Release, progress: (Int) -> Unit) {
        val asset = release.asset ?: throw IOException("Release asset missing")
        if (apk.isFile && apk.length() == asset.size) {
            try {
                apk.inputStream().use { copyVerified(it, discard, asset) {} }
                verifyIdentity(apk, release.code)
                return
            } catch (_: IOException) {
                // The cache is disposable. Redownload before offering any unverified file.
                apk.delete()
            }
        }
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Storage unavailable")
        val partial = File(directory, "download.part.apk")
        try {
            download(release, partial, asset, progress)
            verifyIdentity(partial, release.code)
            if (!partial.renameTo(apk)) throw IOException("Could not publish verified APK")
        } finally {
            partial.delete()
        }
    }

    private fun download(release: Release, partial: File, asset: Asset, progress: (Int) -> Unit) {
        var url = URL(updates.download(release))
        repeat(4) {
            if (!updates.allows(url.toString(), release)) throw IOException("Unexpected download host")
            val conn = connect(url, 15000)
            try {
                when (conn.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        if (!updates.redirects) throw IOException("Private update redirects are disabled")
                        val path = conn.getHeaderField("Location") ?: throw IOException("Missing redirect")
                        url = URL(url, path)
                    }
                    200 -> {
                        conn.inputStream.use { input ->
                            partial.outputStream().use { copyVerified(input, it, asset, progress) }
                        }
                        return
                    }
                    else -> throw IOException("Download unavailable")
                }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    @Suppress("DEPRECATION")
    private fun verifyIdentity(file: File, code: Int) {
        val info = app.packageManager.getPackageArchiveInfo(file.absolutePath, archiveSignerFlags(Build.VERSION.SDK_INT))
            ?: throw IOException("Unreadable APK")
        if (code <= installed || !acceptPackage(app.packageName, info.packageName, code,
                PackageInfoCompat.getLongVersionCode(info), current.signers(), info.signers())) {
            throw IOException("Wrong package, signer or build")
        }
    }

    @Suppress("DEPRECATION")
    private fun signerFlags() = if (Build.VERSION.SDK_INT >= 28)
        PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun PackageInfo.signers(): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
        return certs.orEmpty().map { it.toCharsString() }.toSet()
    }

    companion object {
        const val TAG = "NextGenUpdate"
        private val discard = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }
    }
}
