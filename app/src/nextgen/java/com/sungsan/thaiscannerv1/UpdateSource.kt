package com.sungsan.thaiscannerv1

import com.google.gson.JsonParser
import java.net.URI
import java.security.MessageDigest

/** A private build never queries GitHub or follows redirects to another site. */
internal const val REGULAR = "com.sungsan.thaiscannerv1.nextgen"
private const val PILOT = "$REGULAR.otalab"

internal class UpdateSource(private val origin: String, private val appId: String) {
    private val github = origin == "github"
    private val regular = !github && appId == REGULAR
    private val feed = if (regular) "$origin/nextgen/regular" else "$origin/nextgen"
    init {
        require(appId == REGULAR || appId == PILOT)
        if (!github) {
            val uri = URI.create(origin)
            require(uri.scheme == "https" && !uri.host.isNullOrEmpty() &&
                uri.rawUserInfo == null && uri.rawPath == "" && uri.rawQuery == null &&
                uri.rawFragment == null && !origin.endsWith(':') &&
                (uri.port == -1 || uri.port in 1..65535)) { "Invalid update origin" }
        }
    }

    val metadata = if (github) "https://api.github.com/repos/$REPOSITORY/releases/latest"
        else "$feed/version.json"
    val redirects get() = github
    // Preserve build 2's GitHub state, but keep private channels independent.
    val cacheSuffix = if (github) "" else "-" + MessageDigest.getInstance("SHA-256")
        .digest((if (regular) feed else origin).toByteArray()).joinToString("") { "%02x".format(it) }
    val cachePath = if (github) "nextgen-updates" else "nextgen-updates/" + cacheSuffix.removePrefix("-")

    fun download(release: Release) = if (github) release.url
        else "$feed/${release.code}/$APK_NAME"

    fun readRelease(json: String, installed: Int): Release? {
        val release = parseRelease(json) ?: return null
        if (github) return validate(release)
        val metadata = JsonParser.parseString(json).asJsonObject
        val advertised = metadata["package_name"]?.asString
        require(advertised == appId || (!regular && advertised == null)) { "Wrong release channel" }
        // A USB baseline can confirm an installed build but can never trigger an install.
        if (metadata["usb_only"]?.asBoolean == true) {
            require(regular && release.code <= installed && metadata["assets"].asJsonArray.size() == 0)
            return release
        }
        return validate(release)
    }

    fun allows(url: String, release: Release) = if (github) allowedDownload(url)
        else url == download(release)

    fun validate(release: Release?): Release? {
        require(release == null || release.code in 1..2_100_000_000) { "Uninstallable version" }
        // A partial metadata upload must never impose a new mandatory version.
        require(github || release == null || release.asset != null) { "Incomplete private release" }
        return release
    }
}
