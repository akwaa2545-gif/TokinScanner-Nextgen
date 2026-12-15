package com.sungsan.thaiscannerv1

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import com.google.gson.JsonObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** Private, regular NextGen deployments only. No system roots or redirects for enrollment. */
internal class ActivationClient(private val app: Context) {
    private val origin = app.getString(R.string.ota_origin)
    private val encoded = app.getString(R.string.ota_cert)
    private val build = BuildConfig.VERSION_CODE
    val supported = Activation.allowed(app.packageName, build, origin, encoded)
    private val certificate by lazy {
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate
    }
    private val sockets by lazy {
        // Android still performs the normal hostname check against the IP SAN.
        val pin = object : X509TrustManager {
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                if (chain.firstOrNull() != certificate) throw CertificateException("Unknown enrollment server")
                certificate.checkValidity()
            }
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
                throw CertificateException("Client certificates unsupported")
            }
            override fun getAcceptedIssuers() = arrayOf(certificate)
        }
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(pin), null) }.socketFactory
    }

    private fun deviceId(): String {
        val file = AtomicFile(File(app.noBackupFilesDir, "enrollment.id"))
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) {
            return file.openRead().use {
                require(it.channel.size() == 16L)
                it.readBytes()
            }.hex()
        }
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
        check(file.readFully().contentEquals(bytes))
        return bytes.hex()
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    fun redeem(token: String): DeviceProfile {
        require(Activation.valid(token))
        val id = deviceId()
        val body = JsonObject().apply {
            addProperty("token", token)
            addProperty("deviceId", id)
            addProperty("build", build)
        }
        return Activation.profile(post("redeem", body), id)
    }

    fun report(identity: DeviceIdentity, area: String) {
        val body = JsonObject().apply {
            addProperty("deviceId", identity.id)
            addProperty("deviceKey", identity.key)
            addProperty("build", build)
            addProperty("area", area)
        }
        post("report", body)
    }

    private fun post(action: String, body: JsonObject): String {
        check(supported)
        val conn = URL("$origin/admin/device/$action").openConnection() as HttpsURLConnection
        val bytes = body.toString().toByteArray()
        try {
            conn.sslSocketFactory = sockets
            conn.instanceFollowRedirects = false
            conn.requestMethod = "POST"
            conn.connectTimeout = 6000
            conn.readTimeout = 8000
            conn.useCaches = false
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            certificate.checkValidity()
            conn.outputStream.use { it.write(bytes) }
            if (conn.responseCode != 200) throw IOException("Request rejected")
            require(conn.contentType?.substringBefore(';') == "application/json")
            return readBody(conn)
        } finally {
            bytes.fill(0)
            conn.disconnect()
        }
    }

    private fun readBody(conn: HttpsURLConnection): String {
        val bytes = ByteArray(32769)
        try {
            conn.inputStream.use { stream ->
                var size = 0
                while (size < bytes.size) {
                    val count = stream.read(bytes, size, bytes.size - size)
                    if (count < 0) return bytes.decodeToString(0, size, throwOnInvalidSequence = true)
                    size += count
                }
                throw IOException("Reply too large")
            }
        } finally {
            bytes.fill(0)
        }
    }
}
