package com.cosmic.dailydiary.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object BugReportHelper {
    const val ISSUES_BASE_URL = "https://github.com/manav854/DailyDiary/issues/new"

    fun buildIssueUrl(
        versionName: String,
        versionCode: Long,
        androidVersion: String,
        manufacturer: String,
        model: String
    ): String {
        val cleanManufacturer = manufacturer.trim()
        val cleanModel = model.trim()
        val deviceModel = when {
            cleanManufacturer.isEmpty() && cleanModel.isEmpty() -> "Unknown"
            cleanManufacturer.isEmpty() -> cleanModel
            cleanModel.isEmpty() -> cleanManufacturer
            cleanModel.startsWith(cleanManufacturer, ignoreCase = true) -> cleanModel
            else -> "$cleanManufacturer $cleanModel"
        }
        val cleanAndroid = androidVersion.trim().ifEmpty { "Unknown" }

        val body = buildString {
            appendLine("### Device Information")
            appendLine("- **App Version:** v$versionName ($versionCode)")
            appendLine("- **Android Version:** Android $cleanAndroid")
            appendLine("- **Device Model:** $deviceModel")
            appendLine()
            appendLine("### Steps to reproduce:")
            appendLine("1. ")
            appendLine("2. ")
            appendLine("3. ")
            appendLine()
            appendLine("### Expected behavior:")
            appendLine()
            appendLine("### Actual behavior / Error message:")
            appendLine()
        }

        val encodedTitle = URLEncoder.encode("Bug Report", StandardCharsets.UTF_8.name())
        val encodedBody = URLEncoder.encode(body, StandardCharsets.UTF_8.name())
        return "$ISSUES_BASE_URL?title=$encodedTitle&body=$encodedBody"
    }
}
