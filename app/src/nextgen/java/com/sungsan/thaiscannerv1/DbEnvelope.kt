package com.sungsan.thaiscannerv1

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object DbEnvelope {
    private const val LEGACY = 1
    private const val ENROLLED = 2
    private const val IV_SIZE = 12
    private const val HEADER = 1 + IV_SIZE
    const val LIMIT = 32768

    private fun aad(id: String, format: Int) = "$id:database:$format".toByteArray()

    fun seal(settings: DbConfig, key: SecretKey, id: String): ByteArray =
        sealProfile(DeviceProfile(settings), key, id)

    fun sealProfile(profile: DeviceProfile, key: SecretKey, id: String): ByteArray {
        val settings = profile.config
        val format = if (profile.identity == null) LEGACY else ENROLLED
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad(id, format))
        check(cipher.iv.size == IV_SIZE)
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeUTF(settings.host)
            out.writeUTF(settings.production)
            out.writeUTF(settings.warehouse)
            out.writeUTF(settings.username)
            out.writeUTF(settings.password)
            profile.identity?.let {
                out.writeUTF(it.id)
                out.writeUTF(it.key)
            }
        }
        val data = buffer.toByteArray()
        return try {
            byteArrayOf(format.toByte()) + cipher.iv + cipher.doFinal(data)
        } finally {
            data.fill(0)
        }
    }

    fun open(blob: ByteArray, key: SecretKey, id: String): DbConfig =
        openProfile(blob, key, id).config

    fun openProfile(blob: ByteArray, key: SecretKey, id: String): DeviceProfile {
        require(blob.size in (HEADER + 16)..LIMIT)
        val format = blob[0].toInt()
        require(format == LEGACY || format == ENROLLED)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob, 1, IV_SIZE))
        cipher.updateAAD(aad(id, format))
        val bytes = cipher.doFinal(blob, HEADER, blob.size - HEADER)
        return try {
            DataInputStream(bytes.inputStream()).use { input ->
                val result = DbConfig(input.readUTF(), input.readUTF(), input.readUTF(), input.readUTF(), input.readUTF())
                val identity = if (format == ENROLLED) DeviceIdentity(input.readUTF(), input.readUTF()) else null
                require(input.available() == 0)
                DeviceProfile(result, identity)
            }
        } finally {
            bytes.fill(0)
        }
    }
}
