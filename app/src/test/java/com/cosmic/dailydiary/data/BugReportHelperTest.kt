package com.cosmic.dailydiary.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class BugReportHelperTest {

    @Test
    fun buildIssueUrl_preFillsVersionAndroidDeviceAndStepsPrompt() {
        val url = BugReportHelper.buildIssueUrl(
            versionName = "1.2.2",
            versionCode = 6L,
            androidVersion = "15",
            manufacturer = "Google",
            model = "Pixel 9"
        )
        assertTrue(url.startsWith("https://github.com/manav854/DailyDiary/issues/new?title=Bug+Report&body="))

        val encodedBody = url.substringAfter("&body=")
        val decodedBody = URLDecoder.decode(encodedBody, StandardCharsets.UTF_8.name())
        assertTrue(decodedBody.contains("v1.2.2 (6)"))
        assertTrue(decodedBody.contains("Android 15"))
        assertTrue(decodedBody.contains("Google Pixel 9"))
        assertTrue(decodedBody.contains("Steps to reproduce:"))
    }

    @Test
    fun buildIssueUrl_avoidsDuplicateManufacturerPrefixAndHandlesBlankValues() {
        val dedupedUrl = BugReportHelper.buildIssueUrl(
            versionName = "1.2.2",
            versionCode = 6L,
            androidVersion = "14",
            manufacturer = "samsung",
            model = "Samsung Galaxy S24"
        )
        val decodedDeduped = URLDecoder.decode(dedupedUrl.substringAfter("&body="), StandardCharsets.UTF_8.name())
        assertTrue(decodedDeduped.contains("Samsung Galaxy S24"))
        assertFalse(decodedDeduped.contains("samsung Samsung"))

        val blankUrl = BugReportHelper.buildIssueUrl(
            versionName = "1.2.2",
            versionCode = 6L,
            androidVersion = "",
            manufacturer = "",
            model = ""
        )
        val decodedBlank = URLDecoder.decode(blankUrl.substringAfter("&body="), StandardCharsets.UTF_8.name())
        assertTrue(decodedBlank.contains("Android Unknown"))
        assertTrue(decodedBlank.contains("Device Model:** Unknown"))
    }
}
