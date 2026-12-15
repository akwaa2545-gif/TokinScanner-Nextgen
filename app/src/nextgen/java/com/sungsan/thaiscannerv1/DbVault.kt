package com.sungsan.thaiscannerv1

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Preserve USB profiles. Generate a key only when provisioning an empty vault. */
internal class DbVault(context: Context) {
    val id = context.packageName
    val file = AtomicFile(File(context.noBackupFilesDir, "database.v1"))
    val alias = "$id.database.v1"

    fun key(): SecretKey? = KeyStore.getInstance("AndroidKeyStore").run {
        load(null)
        getKey(alias, null) as? SecretKey
    }

    fun read(): DbConfig? = readProfile()?.config

    @Synchronized fun readProfile(): DeviceProfile? = try {
        file.openRead().use { stream ->
            require(stream.channel.size() in 1..DbEnvelope.LIMIT.toLong())
            DbEnvelope.openProfile(stream.readBytes(), requireNotNull(key()), id)
        }
    } catch (error: Exception) {
        Log.w("NextGenSetup", "Profile unavailable: " + error.javaClass.simpleName)
        null
    }

    fun empty() = !file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()

    @Synchronized fun enroll(profile: DeviceProfile) {
        check(empty() && profile.identity != null)
        val secret = key() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            generateKey()
        }
        val encrypted = DbEnvelope.sealProfile(profile, secret, id)
        val stream = file.startWrite()
        try {
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
        val restored = requireNotNull(readProfile())
        val identity = requireNotNull(restored.identity)
        check(restored.config == profile.config && identity.key == profile.identity.key &&
            identity.id == profile.identity.id)
    }

    fun verifyConnections(): Boolean = read()?.let(::probe) ?: false

    fun probe(settings: DbConfig): Boolean {
        var complete = true
        for (warehouse in listOf(false, true)) {
            val name = if (warehouse) "warehouse" else "production"
            val verified = try {
                settings.connect(warehouse, probe = true).use { connection ->
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SELECT 1, DB_NAME()").use { rows ->
                            val expected = if (warehouse) settings.warehouse else settings.production
                            rows.next() && rows.getInt(1) == 1 && rows.getString(2).equals(expected, true)
                        }
                    }
                }
            } catch (error: Exception) {
                Log.w("NextGenSetup", "Check failed: " + error.javaClass.simpleName)
                false
            }
            Log.i("NextGenSetup", "$name read-only check: $verified")
            complete = complete && verified
        }
        return complete
    }
}
