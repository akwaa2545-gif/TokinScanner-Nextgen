package com.sungsan.thaiscannerv1

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken

internal class DeviceIdentity(val id: String, val key: String) {
    init {
        require(id.matches(Regex("[0-9a-f]{32}")))
        require(key.matches(Regex("[0-9A-F]{64}")))
    }
}

internal class DeviceProfile(val config: DbConfig, val identity: DeviceIdentity? = null)

/** QR data can only supply a one-time token, never a server address. */
internal object Activation {
    private val code = Regex("TNG1[0-9A-F]{64}")
    private val fields = setOf("host", "production", "warehouse", "username", "password", "deviceKey")
    private val hostName = Regex("[a-zA-Z0-9](?:[a-zA-Z0-9.-]{0,251}[a-zA-Z0-9])?")

    fun allowed(appId: String, build: Int, origin: String, certificate: String) =
        appId == "com.sungsan.thaiscannerv1.nextgen" && build >= 5 &&
            origin.startsWith("https://") && certificate.isNotBlank() && certificate != "system"

    fun valid(token: String) = code.matches(token)

    fun profile(json: String, id: String): DeviceProfile {
        val values = buildMap<String, String> {
            JsonReader(json.reader()).use { reader ->
                reader.strictness = Strictness.STRICT
                reader.beginObject()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    require(name in fields && !containsKey(name) && reader.peek() == JsonToken.STRING)
                    put(name, reader.nextString())
                }
                reader.endObject()
                require(reader.peek() == JsonToken.END_DOCUMENT && keys == fields)
            }
        }
        val host = values.getValue("host")
        require(hostName.matches(host) && ".." !in host)
        val config = DbConfig(host, values.getValue("production"), values.getValue("warehouse"),
            values.getValue("username"), values.getValue("password"))
        return DeviceProfile(config, DeviceIdentity(id, values.getValue("deviceKey")))
    }

    fun enroll(profile: DeviceProfile, probe: (DbConfig) -> Boolean, save: (DeviceProfile) -> Unit): Boolean {
        requireNotNull(profile.identity)
        if (!probe(profile.config)) return false
        save(profile)
        return true
    }
}
