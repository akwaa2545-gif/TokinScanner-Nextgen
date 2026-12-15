package com.sungsan.thaiscannerv1

import org.junit.Assert.*
import org.junit.Test

class UpdateSourceTest {
    private fun pilot(origin: String) = UpdateSource(origin, "com.sungsan.thaiscannerv1.nextgen.otalab")
    private val origin = "https://ota.example.test:8443"
    private val release = Release(4, Asset(10, "a".repeat(64)))

    @Test fun regularAndLabUseIndependentPrivateFeeds() {
        val regular = UpdateSource(origin, "com.sungsan.thaiscannerv1.nextgen")
        val lab = UpdateSource(origin, "com.sungsan.thaiscannerv1.nextgen.otalab")
        assertEquals("$origin/nextgen/regular/version.json", regular.metadata)
        assertEquals("$origin/nextgen/regular/4/Tokin-NextGen.apk", regular.download(release))
        assertEquals("$origin/nextgen/version.json", lab.metadata)
        assertNotEquals(lab.cachePath, regular.cachePath)
        assertFalse(regular.allows(lab.download(release), release))
        assertFalse(lab.allows(regular.download(release), release))
        assertThrows(IllegalArgumentException::class.java) { UpdateSource(origin, "other") }
    }

    @Test fun usbBaselineIsCurrentOnlyForInstalledRegularBuilds() {
        val id = "com.sungsan.thaiscannerv1.nextgen"
        val source = UpdateSource(origin, id)
        val baseline = """{"package_name":"$id","tag_name":"nextgen-v3","draft":false,"prerelease":false,"usb_only":true,"assets":[]}"""
        assertEquals(Release(3, null), source.readRelease(baseline, 3))
        assertEquals(Release(3, null), source.readRelease(baseline, 4))
        assertThrows(IllegalArgumentException::class.java) { source.readRelease(baseline, 2) }
        assertThrows(IllegalArgumentException::class.java) { source.readRelease(baseline.replace("true","false"), 3) }
        val asset = """{"name":"Tokin-NextGen.apk","state":"uploaded","size":10,"digest":"sha256:${"a".repeat(64)}"}"""
        val newer = baseline.replace("v3", "v4").replace("true","false").replace("[]","[$asset]")
        assertEquals(release, source.readRelease(newer, 3))
        assertThrows(IllegalArgumentException::class.java) { source.readRelease(newer.replace(id, "$id.otalab"), 3) }
        assertThrows(IllegalArgumentException::class.java) { source.readRelease(newer.replace("package_name", "other"), 3) }
        assertThrows(IllegalArgumentException::class.java) { UpdateSource(origin, "$id.otalab").readRelease(newer, 3) }
    }

    @Test fun everyApkIsUnderTheFileProviderRoot() {
        val provider = java.io.File("src/nextgen/res/xml/nextgen_update_paths.xml")
        assertTrue(provider.readText().contains("path=\"nextgen-updates/\""))
        assertEquals("nextgen-updates", pilot("github").cachePath)
        assertTrue(pilot(origin).cachePath.matches(Regex("nextgen-updates/[0-9a-f]{64}")))
    }

    @Test fun versionsAreInstallableAndCachedPerOrigin() {
        val source = pilot(origin)
        val max = release.copy(code = 2_100_000_000)
        assertEquals(max, source.validate(max))
        assertThrows(IllegalArgumentException::class.java) { source.validate(max.copy(code = max.code + 1)) }
        assertNotEquals(source.cacheSuffix, pilot("github").cacheSuffix)
        assertNotEquals(source.cacheSuffix, pilot("https://ota.example.test").cacheSuffix)
        assertEquals("", pilot("github").cacheSuffix)
        assertEquals(source.cacheSuffix, pilot(origin).cacheSuffix)
    }

    @Test fun privateFeedAndApkStayOnOneOrigin() {
        val source = pilot(origin)
        assertEquals("$origin/nextgen/version.json", source.metadata)
        assertEquals("$origin/nextgen/4/Tokin-NextGen.apk", source.download(release))
        assertTrue(source.allows(source.download(release), release))
        for (bad in listOf(release.url, "$origin/nextgen/3/Tokin-NextGen.apk",
            "$origin/nextgen/4/Tokin-NextGen.apk?x=1", "$origin.evil/nextgen/4/Tokin-NextGen.apk"))
            assertFalse(source.allows(bad, release))
        assertFalse(source.redirects)
        assertThrows(IllegalArgumentException::class.java) { source.validate(Release(4, null)) }
        assertEquals(release, source.validate(release))
        assertNull(source.validate(null))
    }

    @Test fun privateOriginMustBeAnExactHttpsOrigin() {
        assertEquals("https://192.0.2.1/nextgen/version.json", pilot("https://192.0.2.1").metadata)
        for (bad in listOf("", "https://", "http://ota.test", "https://user@host", "https://host/path",
            "https://host:0", "https://host:65536", "https://host?x", "https://host#x",
            "https://host/", "https://host:", "https://bad host")) {
            assertThrows(bad, IllegalArgumentException::class.java) { pilot(bad) }
        }
    }

    @Test fun githubIsSeparateAndPreservesExistingChecks() {
        val source = pilot("github")
        assertEquals("https://api.github.com/repos/$REPOSITORY/releases/latest", source.metadata)
        assertTrue(source.redirects)
        assertTrue(source.allows(release.url, release))
        assertFalse(source.allows("$origin/nextgen/4/Tokin-NextGen.apk", release))
        assertEquals(release.url, source.download(release))
        assertEquals(Release(4, null), source.validate(Release(4, null)))
    }
}
