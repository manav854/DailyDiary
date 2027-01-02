package com.cosmic.dailydiary.data

import android.content.Context
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UpdateCheckerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var cacheDir: File
    private lateinit var context: Context

    @Before
    fun setUp() {
        cacheDir = tempFolder.newFolder("cache")
        context = mockAppContext(cacheDir = cacheDir)
    }

    @Test
    fun isNewerVersion_comparesSemanticallyIncludingMultiDigitAndPrerelease() {
        assertTrue(UpdateChecker.isNewerVersion("1.2.4", "1.2.3"))
        assertTrue(UpdateChecker.isNewerVersion("v1.2.10", "1.2.9"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.0", "1.99.99"))
        assertTrue(UpdateChecker.isNewerVersion("1.2.4", "1.2.4-beta1"))
        assertFalse(UpdateChecker.isNewerVersion("1.2.3", "1.2.3"))
        assertFalse(UpdateChecker.isNewerVersion("v1.2.3", "1.2.3"))
        assertFalse(UpdateChecker.isNewerVersion("1.2.3", "1.2.4"))
        assertFalse(UpdateChecker.isNewerVersion("1.2.4-alpha1", "1.2.4"))
        assertFalse(UpdateChecker.isNewerVersion("invalid", "1.2.3"))
    }

    @Test
    fun parseLatestReleaseJson_extractsVersionNotesAndApkAssetUrl() {
        val json = """
            {
              "tag_name": "v1.2.5",
              "html_url": "https://github.com/manav854/DailyDiary/releases/tag/v1.2.5",
              "body": "### Highlights\n- Faster restore\n- Bug fixes",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/manav854/DailyDiary/releases/download/v1.2.5/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateChecker.parseLatestReleaseJson(json)
        assertNotNull(info)
        assertEquals("1.2.5", info!!.versionName)
        assertEquals("v1.2.5", info.tagName)
        assertTrue(info.releaseNotes.contains("Faster restore"))
        assertEquals(
            "https://github.com/manav854/DailyDiary/releases/download/v1.2.5/app-release.apk",
            info.apkDownloadUrl
        )
    }

    @Test
    fun parseLatestReleaseJson_returnsNullWhenNoHttpsApkAssetOrTag() {
        assertNull(UpdateChecker.parseLatestReleaseJson("""{ "tag_name": "v1.2.5", "assets": [] }"""))
        assertNull(
            UpdateChecker.parseLatestReleaseJson(
                """{ "tag_name": "v1.2.5", "assets": [ { "name": "app.apk", "browser_download_url": "http://insecure/app.apk" } ] }"""
            )
        )
        assertNull(UpdateChecker.parseLatestReleaseJson("""{ "assets": [] }"""))
        assertNull(UpdateChecker.parseLatestReleaseJson("   "))
    }

    @Test
    fun cleanupOldUpdates_deletesAllFilesAndSubdirectoriesInUpdatesCache() {
        val updatesDir = UpdateChecker.getUpdatesDir(context)
        assertEquals(File(cacheDir, "updates"), updatesDir)
        assertTrue(updatesDir.mkdirs())

        val apkFile = File(updatesDir, "DailyDiary-update.apk").apply { writeText("fake-apk") }
        val tmpFile = File(updatesDir, "DailyDiary-update.apk.tmp").apply { writeText("partial") }
        val nestedDir = File(updatesDir, "stale").apply { mkdirs() }
        val nestedFile = File(nestedDir, "leftover.bin").apply { writeText("old") }
        val siblingBackup = File(cacheDir, "shared_backups/keep.json").apply {
            parentFile?.mkdirs()
            writeText("{}")
        }

        UpdateChecker.cleanupOldUpdates(context)

        assertFalse(apkFile.exists())
        assertFalse(tmpFile.exists())
        assertFalse(nestedFile.exists())
        assertFalse(nestedDir.exists())
        assertEquals(emptyList<File>(), updatesDir.listFiles()?.toList().orEmpty())
        assertTrue(siblingBackup.exists())
    }

    @Test
    fun cleanupOldUpdates_handlesMissingDirectoryAndNonDirectoryWithoutThrowing() {
        val updatesDir = UpdateChecker.getUpdatesDir(context)
        assertFalse(updatesDir.exists())

        UpdateChecker.cleanupOldUpdates(context)
        assertFalse(updatesDir.exists())

        assertTrue(updatesDir.createNewFile())
        UpdateChecker.cleanupOldUpdates(context)
        assertTrue(updatesDir.isFile)
    }

    @Test
    fun downloadApk_rejectsNonHttpsAndInvalidUrlsWithoutTouchingCacheOrProgress() = runTest {
        val invalidUrls = listOf(
            "",
            "   ",
            "http://github.com/manav854/DailyDiary/releases/download/v1.2.5/app-release.apk",
            "ftp://example.com/app-release.apk",
            "https://",
            "not-a-valid-url"
        )
        var progressCalls = 0

        for (url in invalidUrls) {
            val result = UpdateChecker.downloadApk(context, url) { _, _ -> progressCalls++ }
            assertTrue("Expected failure for URL '$url'", result.isFailure)
            assertTrue(
                "Expected IllegalArgumentException for URL '$url' but got ${result.exceptionOrNull()}",
                result.exceptionOrNull() is IllegalArgumentException
            )
        }

        assertEquals(0, progressCalls)
        assertFalse(UpdateChecker.getUpdatesDir(context).exists())
    }

    @Test
    fun parseLatestReleaseJson_extractsPublishedAtSizeAndHandlesNullOrMissingBody() {
        val json = """
            {
              "tag_name": "v1.8.0",
              "published_at": "2027-01-01T15:30:33Z",
              "body": null,
              "assets": [
                {
                  "name": "app-release.apk",
                  "size": 3051283,
                  "browser_download_url": "https://github.com/manav854/DailyDiary/releases/download/v1.8.0/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateChecker.parseLatestReleaseJson(json)!!
        assertEquals("1.8.0", info.versionName)
        assertEquals("2027-01-01T15:30:33Z", info.publishedAt)
        assertEquals(3_051_283L, info.apkSizeBytes)
        assertEquals(ChangelogFormatter.DEFAULT_FALLBACK_NOTES, info.releaseNotes)

        val missingBodyJson = """
            {
              "tag_name": "v1.9.0",
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/manav854/DailyDiary/releases/download/v1.9.0/app-release.apk"
                }
              ]
            }
        """.trimIndent()
        val missingInfo = UpdateChecker.parseLatestReleaseJson(missingBodyJson)!!
        assertEquals("", missingInfo.publishedAt)
        assertEquals(0L, missingInfo.apkSizeBytes)
        assertEquals(ChangelogFormatter.DEFAULT_FALLBACK_NOTES, missingInfo.releaseNotes)
    }

    @Test
    fun formatApkSizeAndPublishedDate_formatCleanly() {
        assertEquals("", UpdateChecker.formatApkSize(0L))
        assertEquals("", UpdateChecker.formatApkSize(-10L))
        assertEquals("512 B", UpdateChecker.formatApkSize(512L))
        assertEquals("48 KB", UpdateChecker.formatApkSize(48L * 1024L))
        assertEquals("2.9 MB", UpdateChecker.formatApkSize(3_051_283L))

        assertTrue(UpdateChecker.formatPublishedDate("2027-01-01T15:30:33Z").contains("2027"))
        assertEquals("", UpdateChecker.formatPublishedDate(""))
        assertEquals("", UpdateChecker.formatPublishedDate("not-a-date"))
    }

    @Test
    fun lastSeenVersionCode_detectsPostUpdateWithoutTriggeringOnFreshInstall() {
        // Brand-new install (no prior state, lastSeen == 0)
        assertFalse(
            PreferencesManager.shouldShowWhatsNewOnLaunch(
                currentVersionCode = 16,
                lastSeenVersionCode = 0,
                hasExistingInstallState = false
            )
        )
        // Upgrade from pre-tracking install (v1.8.0 -> v1.9.0)
        assertTrue(
            PreferencesManager.shouldShowWhatsNewOnLaunch(
                currentVersionCode = 16,
                lastSeenVersionCode = 0,
                hasExistingInstallState = true
            )
        )
        // Upgrade from tracked older version (15 -> 16)
        assertTrue(
            PreferencesManager.shouldShowWhatsNewOnLaunch(
                currentVersionCode = 16,
                lastSeenVersionCode = 15,
                hasExistingInstallState = true
            )
        )
        // Already seen current version (16 == 16)
        assertFalse(
            PreferencesManager.shouldShowWhatsNewOnLaunch(
                currentVersionCode = 16,
                lastSeenVersionCode = 16,
                hasExistingInstallState = true
            )
        )

        val prefsCtx = mockAppContext(
            prefs = FakeSharedPreferences(),
            filesDir = tempFolder.newFolder("files"),
            externalDir = tempFolder.newFolder("ext"),
            cacheDir = tempFolder.newFolder("cache2")
        )
        val prefs = PreferencesManager(prefsCtx)
        assertEquals(0, prefs.lastSeenVersionCode)
        assertFalse(prefs.hasExistingInstallState())
        prefs.defaultActivitiesSeeded = true
        assertTrue(prefs.hasExistingInstallState())
        prefs.lastSeenVersionCode = 16
        assertEquals(16, PreferencesManager(prefsCtx).lastSeenVersionCode)
    }
}
