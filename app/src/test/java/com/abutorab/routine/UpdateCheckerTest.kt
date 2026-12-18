package com.abutorab.routine

import com.abutorab.routine.data.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateCheckerTest {

    @Test
    fun parsesReleaseBodyWithVersionCodeSha256AndMultilineNotes() {
        val sampleHash = "a1b2c3d4e5f60718293a4b5c6d7e8f901234567890abcdef1234567890abcdef"
        val body = """
            versionCode=1042
            sha256=$sampleHash
            notes:
            Faster schedule sync.
            দ্রুত রুটিন সিঙ্ক সুবিধা।
        """.trimIndent()

        val parsed = UpdateChecker.parseReleaseBody(body)
        assertNotNull(parsed)
        assertEquals(1042L, parsed!!.versionCode)
        assertEquals(sampleHash, parsed.sha256)
        assertEquals("Faster schedule sync.\nদ্রুত রুটিন সিঙ্ক সুবিধা।", parsed.notes)
    }

    @Test
    fun returnsNullWhenReleaseBodyHasNoVersionCode() {
        val oldReleaseBody = """
            Download the APK below and install.
            notes:
            Legacy release notes
        """.trimIndent()

        assertNull(UpdateChecker.parseReleaseBody(oldReleaseBody))
        assertNull(UpdateChecker.parseReleaseBody(null))
        assertNull(UpdateChecker.parseReleaseBody("   "))
        assertNull(UpdateChecker.parseReleaseBody("versionCode=abc"))
    }

    @Test
    fun parsesReleaseBodyWithoutSha256OrWithMalformedSha256() {
        val bodyNoSha = """
            versionCode=1050
            notes:
            Minor polish.
        """.trimIndent()

        val parsedNoSha = UpdateChecker.parseReleaseBody(bodyNoSha)
        assertNotNull(parsedNoSha)
        assertEquals(1050L, parsedNoSha!!.versionCode)
        assertNull(parsedNoSha.sha256)
        assertEquals("Minor polish.", parsedNoSha.notes)

        val bodyBadSha = """
            versionCode=1051
            sha256=not-a-64-char-hex
            notes:
            Hotfix.
        """.trimIndent()

        val parsedBadSha = UpdateChecker.parseReleaseBody(bodyBadSha)
        assertNotNull(parsedBadSha)
        assertEquals(1051L, parsedBadSha!!.versionCode)
        assertNull(parsedBadSha.sha256)
        assertEquals("Hotfix.", parsedBadSha.notes)
    }

    @Test
    fun parsesGitHubReleaseJsonAndRespectsHttpsAssetAndVersionCode() {
        val hash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val json = """
            {
              "tag_name": "v1.42",
              "body": "versionCode=1042\nsha256=$hash\nnotes:\nImprovements and fixes.",
              "assets": [
                {
                  "name": "Abutorab-Routine.apk",
                  "browser_download_url": "https://github.com/Sh-ADN/Abutorab-Routine/releases/download/v1.42/Abutorab-Routine.apk",
                  "size": 5242880
                }
              ]
            }
        """.trimIndent()

        val update = UpdateChecker.parseGitHubRelease(json, installedVersionCode = 1041L)
        assertNotNull(update)
        assertEquals("v1.42", update!!.tagName)
        assertEquals(1042L, update.versionCode)
        assertEquals(hash, update.sha256)
        assertEquals("Improvements and fixes.", update.notes)
        assertEquals(5242880L, update.sizeBytes)

        // Already up-to-date
        assertNull(UpdateChecker.parseGitHubRelease(json, installedVersionCode = 1042L))

        // Reject non-HTTPS asset URL
        val httpJson = json.replace("https://github.com/", "http://github.com/")
        assertNull(UpdateChecker.parseGitHubRelease(httpJson, installedVersionCode = 1041L))

        // Older release missing versionCode returns null
        val noVersionJson = """
            {
              "tag_name": "v2026.01.01",
              "body": "How to install:\n1. Download APK",
              "assets": [
                {
                  "name": "Abutorab Routine.apk",
                  "browser_download_url": "https://github.com/Sh-ADN/Abutorab-Routine/releases/download/v1/app.apk",
                  "size": 4000000
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateChecker.parseGitHubRelease(noVersionJson, installedVersionCode = 1L))
    }

    @Test
    fun versionComparisonAcceptsOnlyStrictlyNewerPositiveVersions() {
        assertTrue(UpdateChecker.isUpdateAvailable(remoteVersionCode = 1002L, installedVersionCode = 1001L))
        assertFalse(UpdateChecker.isUpdateAvailable(remoteVersionCode = 1001L, installedVersionCode = 1001L))
        assertFalse(UpdateChecker.isUpdateAvailable(remoteVersionCode = 1000L, installedVersionCode = 1001L))
        assertFalse(UpdateChecker.isUpdateAvailable(remoteVersionCode = 0L, installedVersionCode = 0L))
    }

    @Test
    fun sha256VerificationMatchesBytesAndFilesAndRejectsMismatches() {
        val payload = "Abutorab routine apk bytes".toByteArray(Charsets.UTF_8)
        val expectedHex = UpdateChecker.computeSha256Hex(payload)
        assertEquals(64, expectedHex.length)

        assertTrue(UpdateChecker.verifySha256Bytes(payload, expectedHex))
        assertTrue(UpdateChecker.verifySha256Bytes(payload, expectedHex.uppercase()))
        assertTrue(UpdateChecker.verifySha256Bytes(payload, null))
        assertFalse(UpdateChecker.verifySha256Bytes(payload, "0".repeat(64)))

        val tempFile = File.createTempFile("update-sha-test", ".apk")
        try {
            tempFile.writeBytes(payload)
            assertTrue(UpdateChecker.verifyFileSha256(tempFile, expectedHex))
            assertFalse(UpdateChecker.verifyFileSha256(tempFile, "f".repeat(64)))
        } finally {
            tempFile.delete()
        }
        assertFalse(UpdateChecker.verifyFileSha256(tempFile, expectedHex))
    }

    @Test
    fun checkCadenceEnforcesSixHourMinimumInterval() {
        val sixHours = UpdateChecker.CHECK_INTERVAL_MILLIS
        assertEquals(6L * 60L * 60L * 1000L, sixHours)

        assertTrue(UpdateChecker.shouldCheckForUpdate(lastCheckMillis = 0L, nowMillis = 10_000L))
        assertFalse(UpdateChecker.shouldCheckForUpdate(lastCheckMillis = 1_000_000L, nowMillis = 1_000_000L + sixHours - 1L))
        assertTrue(UpdateChecker.shouldCheckForUpdate(lastCheckMillis = 1_000_000L, nowMillis = 1_000_000L + sixHours))
        assertTrue(UpdateChecker.shouldCheckForUpdate(lastCheckMillis = 1_000_000L, nowMillis = 1_000_000L + sixHours + 60_000L))
    }

    @Test
    fun httpsOnlyCheckAcceptsHttpsAndRejectsHttpFileAndBlank() {
        assertTrue(UpdateChecker.isHttpsUrl("https://api.github.com/repos/Sh-ADN/Abutorab-Routine/releases/latest"))
        assertTrue(UpdateChecker.isHttpsUrl("HTTPS://objects.githubusercontent.com/release/app.apk"))
        assertFalse(UpdateChecker.isHttpsUrl("http://api.github.com/repos/Sh-ADN/Abutorab-Routine/releases/latest"))
        assertFalse(UpdateChecker.isHttpsUrl("file:///data/local/tmp/app.apk"))
        assertFalse(UpdateChecker.isHttpsUrl("https://"))
        assertFalse(UpdateChecker.isHttpsUrl(""))
        assertFalse(UpdateChecker.isHttpsUrl(null))
    }
}
