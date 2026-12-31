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
}
