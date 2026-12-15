package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test
import javax.crypto.KeyGenerator

class DbProtectionTest {
    private val example = DbConfig("local.example", "mock-p", "mock-w", "mock-user", "fake-only-pass")
    private val id = "app.example"
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun secretValuesAreEncryptedAndNotPrinted() {
        val k = key()
        val bytes = DbEnvelope.seal(example, k, id)
        assertFalse(bytes.decodeToString().contains("fake-only-pass"))
        assertFalse(example.toString().contains("fake-only-pass"))
        assertFalse(bytes.contentEquals(DbEnvelope.seal(example, k, id)))
        assertEquals(example, DbEnvelope.open(bytes, k, id))
    }

    @Test fun anotherDeviceOrPackageCannotDecrypt() {
        val k = key()
        val bytes = DbEnvelope.seal(example, k, id)
        assertThrows(Exception::class.java) { DbEnvelope.open(bytes, key(), id) }
        assertThrows(Exception::class.java) { DbEnvelope.open(bytes, k, id + ".other") }
    }

    @Test fun damagedOrIncompleteDataIsRejected() {
        val k = key()
        val bytes = DbEnvelope.seal(example, k, id)
        for (i in listOf(0, 1, 14, bytes.lastIndex)) {
            val bad = bytes.clone()
            bad[i] = (bad[i].toInt() xor 1).toByte()
            assertThrows(Exception::class.java) { DbEnvelope.open(bad, k, id) }
        }
        for (i in listOf(0, 1, 13, bytes.size - 1, 32769)) {
            assertThrows(Exception::class.java) { DbEnvelope.open(bytes.copyOf(i), k, id) }
        }
    }

    @Test fun rejectIncompleteSettings() {
        assertThrows(IllegalArgumentException::class.java) { example.copy(password = "") }
        assertThrows(IllegalArgumentException::class.java) { example.copy(host = " ") }
        assertThrows(IllegalArgumentException::class.java) { example.copy(warehouse = "bad;parameter") }
    }
}
