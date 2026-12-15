package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test
import javax.crypto.KeyGenerator

class ActivationTest {
    private val id = "ab".repeat(16)
    private val secret = "CD".repeat(32)
    private val token = "TNG1" + "B".repeat(64)
    private val reply = """{"host":"db.test","production":"sample","warehouse":"empty","username":"demo","password":"mock-pass","deviceKey":"$secret"}"""
    private val profile = Activation.profile(reply, id)
    private val appId = "com.sungsan.thaiscannerv1.nextgen"

    @Test fun regularPrivateOnly() {
        assertTrue(Activation.allowed(appId, 5, "https://server", "trusted"))
        assertFalse(Activation.allowed(appId, 4, "https://server", "trusted"))
        assertFalse(Activation.allowed(appId + ".otalab", 5, "https://server", "trusted"))
        assertFalse(Activation.allowed(appId, 5, "github", "system"))
        assertFalse(Activation.allowed(appId, 5, "https://server", "system"))
        assertFalse(Activation.allowed(appId, 5, "http://server", "trusted"))
    }

    @Test fun qrMustBeExact() {
        assertTrue(Activation.valid(token))
        for (bad in listOf(token.drop(1), token.dropLast(1), token + "A", " " + token, token + "\n",
            token.lowercase(), "TNG1" + "G".repeat(64), "https://server/" + token)) {
            assertFalse(Activation.valid(bad))
        }
    }

    @Test fun malformedProfilesCannotReachSql() {
        assertEquals("db.test", profile.config.host)
        assertEquals(id, profile.identity?.id)
        assertEquals(secret, profile.identity?.key)
        assertFalse(profile.toString().contains("mock-pass"))
        assertFalse(profile.identity.toString().contains(secret))
        for (bad in listOf(reply.replace("db.test", "db/other"), reply.replace(secret,"short"),
            reply.replace("mock-pass",""), reply.replace("\"demo\"", "12"),
            reply.replace("sample","a;b"), reply.replace("db.test","db:8877"), "{}",
            reply + "{}", reply.dropLast(1) + ""","username":"another"}""")) {
            assertThrows(Exception::class.java) { Activation.profile(bad, id) }
        }
        assertThrows(Exception::class.java) { Activation.profile(reply, "wrong") }
    }

    @Test fun enrollmentMustVerifyBeforeSaving() {
        var saved: DeviceProfile? = null
        assertFalse(Activation.enroll(profile, { false }) { saved = it })
        assertNull(saved)
        assertTrue(Activation.enroll(profile, { it == profile.config }) { saved = it })
        assertSame(profile, saved)
        assertThrows(IllegalStateException::class.java) {
            Activation.enroll(profile, { true }) { error("Storage failure") }
        }
    }

    @Test fun encryptedIdentityAndDatabaseAreAtomicWithLegacySupport() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val old = DbEnvelope.seal(profile.config, key, appId)
        assertEquals(1, old.first().toInt())
        assertNull(DbEnvelope.openProfile(old, key, appId).identity)
        val bytes = DbEnvelope.sealProfile(profile, key, appId)
        assertEquals(2, bytes.first().toInt())
        assertFalse(bytes.decodeToString().contains(secret))
        assertFalse(bytes.decodeToString().contains("mock-pass"))
        assertEquals(profile.config, DbEnvelope.open(bytes, key, appId))
        assertEquals(secret, DbEnvelope.openProfile(bytes, key, appId).identity?.key)
        assertThrows(Exception::class.java) { DbEnvelope.openProfile(bytes, key, appId + ".other") }
        bytes[0] = 1
        assertThrows(Exception::class.java) { DbEnvelope.openProfile(bytes, key, appId) }
    }
}
