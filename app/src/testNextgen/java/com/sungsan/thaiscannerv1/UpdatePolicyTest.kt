package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class UpdatePolicyTest {
    @Suppress("DEPRECATION")
    @Test fun archiveFlagsCollectAndReadCurrentSignersOnAndroidTen() {
        val legacy = android.content.pm.PackageManager.GET_SIGNATURES
        val modern = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        assertEquals(legacy, archiveSignerFlags(24))
        assertEquals(legacy, archiveSignerFlags(27))
        assertEquals(legacy or modern, archiveSignerFlags(28))
        assertEquals(legacy or modern, archiveSignerFlags(29))
        assertEquals(modern, archiveSignerFlags(30))
        assertEquals(modern, archiveSignerFlags(34))
    }

    @Test fun laterAllowsWorkAcrossMenuAndWorkflowUntilBackground() {
        val session = UpdateSession()
        session.started()
        assertTrue(session.shouldCheck(manual = false))
        session.defer()
        assertFalse(session.shouldCheck(manual = false))
        assertTrue(session.shouldCheck(manual = true))
        session.started()
        session.stopped(changingConfiguration = false)
        assertFalse(session.shouldCheck(manual = false))
        session.started()
        session.stopped(changingConfiguration = false)
        assertFalse(session.shouldCheck(manual = false))
        session.stopped(changingConfiguration = false)
        session.started()
        assertTrue(session.shouldCheck(manual = false))
    }

    @Test fun rotationKeepsLaterButProcessRestartPromptsAgain() {
        val session = UpdateSession()
        session.started()
        session.defer()
        session.stopped(changingConfiguration = true)
        session.started()
        assertFalse(session.shouldCheck(manual = false))
        assertTrue(UpdateSession().shouldCheck(manual = false))
    }

    @Test fun statusRequiresAConfirmedReleaseAndLaterDoesNotClearTheFloor() {
        assertEquals(UpdateStatus.UNKNOWN, updateStatus(5, 0, null))
        assertEquals(UpdateStatus.CURRENT, updateStatus(5, 0, 5))
        assertEquals(UpdateStatus.CURRENT, updateStatus(5, 0, 4))
        assertEquals(UpdateStatus.REQUIRED, updateStatus(5, 0, 6))
        assertEquals(UpdateStatus.REQUIRED, updateStatus(5, 6, null))
        assertEquals(UpdateStatus.REQUIRED, updateStatus(5, 6, 5))
        assertEquals(UpdateStatus.CURRENT, updateStatus(6, 6, 6))
    }

    @Test fun mandatoryLockAppliesToWorkbenchAndRestoredScanScreens() {
        for (menu in listOf(true, false)) {
            assertTrue(checkOnResume(menu, installed = 4, required = 5, coldStart = false))
            assertTrue(checkOnResume(menu, installed = 4, required = 5, coldStart = true))
            assertTrue(checkOnResume(menu, installed = 4, required = 0, coldStart = true))
        }
        assertFalse(checkOnResume(false, installed = 5, required = 5, coldStart = false))
    }

    @Test fun neverPollBetweenLastBarcodeAndSave() {
        assertFalse(checkOnResume(menu = false, installed = 4, required = 0, coldStart = false))
        assertFalse(pollForNewReleases(menu = false))
        assertTrue(checkOnResume(menu = true, installed = 4, required = 0, coldStart = false))
        assertTrue(pollForNewReleases(menu = true))
    }

    private val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val metadata = """{"tag_name":"nextgen-v12","draft":false,"prerelease":false,
        "assets":[{"name":"Tokin-NextGen.apk","state":"uploaded","size":3,"digest":"sha256:$digest"}]}"""

    @Test fun acceptsOnlyDedicatedStableTags() {
        val found = parseRelease(metadata)!!
        assertEquals(12, found.code)
        assertEquals(digest, found.asset!!.sha256)
        assertTrue(found.url.endsWith("/releases/download/nextgen-v12/Tokin-NextGen.apk"))
        for (tag in listOf("v12", "nextgen-v0", "nextgen-v-1", "nextgen-v1.2", "nextgen-v12/test", "nextgen-v9999999999")) {
            assertNull(parseRelease(metadata.replace("nextgen-v12",tag)))
        }
        assertNull(parseRelease(metadata.replace("false","true")))
        assertNull(parseRelease(metadata.replace("\"draft\":false","\"draft\":true")))
        assertNull(parseRelease(metadata.replace("\"prerelease\":false","\"prerelease\":true")))
    }

    @Test fun badAssetCannotBeUsedOrBypassMandatoryVersion() {
        for (invalid in listOf(metadata.replace("Tokin-NextGen.apk","other.apk"),
            metadata.replace("uploaded","new"),metadata.replace(digest,"wrong"),
            metadata.replace(":3,",":0,"),metadata.replace(":3,",":999999999,"))) {
            val result = parseRelease(invalid)!!
            assertEquals(12, result.code)
            assertNull(result.asset)
        }
    }

    @Test fun updateSurvivesCancelOfflineAndOlderReleases() {
        assertEquals(0, requiredCode(2,0,null))
        assertEquals(0, requiredCode(2,0,2))
        assertEquals(0, requiredCode(2,0,1))
        assertEquals(12, requiredCode(2,0,12))
        assertEquals(12, requiredCode(2,12,null))
        assertEquals(12, requiredCode(2,12,3))
        assertEquals(13, requiredCode(2,12,13))
        assertEquals(0, requiredCode(12,12,null))
        assertEquals(0, requiredCode(13,12,11))
    }

    @Test fun restrictRedirectsToHttpsGitHubAssets() {
        for (host in listOf("github.com","release-assets.githubusercontent.com","objects.githubusercontent.com"))
            assertTrue(allowedDownload("https://$host/example?token=test"))
        for (url in listOf("http://github.com/example","https://github.com.evil.org/",
            "https://evil.org@github.com/test","https://github.com:8443/a","file:///tmp/file","//github.com")) {
            assertFalse(allowedDownload(url))
        }
    }

    @Test fun verifiesLengthDigestAndProgress() {
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Int>()
        val asset = Asset(3,digest)
        copyVerified("abc".byteInputStream(),output,asset) { progress.add(it) }
        assertEquals("abc",output.toString("UTF-8"))
        assertEquals(100,progress.last())
        for (bad in listOf("","ab","abcd","xyz")) {
            assertThrows(java.io.IOException::class.java) {
                copyVerified(ByteArrayInputStream(bad.toByteArray()),ByteArrayOutputStream(),asset){}
            }
        }
    }

    @Test fun checkInstalledIdentityAndExactVersion() {
        assertTrue(acceptPackage("pkg","pkg",3,3L,setOf("a"),setOf("a")))
        assertFalse(acceptPackage("pkg","other",3,3L,setOf("a"),setOf("a")))
        assertFalse(acceptPackage("pkg","pkg",3,2L,setOf("a"),setOf("a")))
        assertFalse(acceptPackage("pkg","pkg",3,3L,setOf("a"),setOf("b")))
        assertFalse(acceptPackage("pkg","pkg",3,3L,setOf("a"),emptySet()))
        assertFalse(acceptPackage("pkg","pkg",3,3L,setOf("a"),setOf("a","b")))
        assertFalse(acceptPackage("pkg","pkg",3,3L,emptySet(),emptySet()))
    }
}
