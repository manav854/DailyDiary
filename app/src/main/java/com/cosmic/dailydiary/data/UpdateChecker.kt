package com.cosmic.dailydiary.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.Keep
import androidx.core.content.FileProvider
import com.cosmic.dailydiary.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Keep
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val publishedAt: String = "",
    val apkSizeBytes: Long = 0L
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/manav854/DailyDiary/releases/latest"
    private const val UPDATES_DIR_NAME = "updates"
    private const val UPDATE_APK_FILE_NAME = "DailyDiary-update.apk"
    private const val UPDATE_APK_TEMP_FILE_NAME = "DailyDiary-update.apk.tmp"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
    private const val PROGRESS_REPORT_INTERVAL_NS = 50_000_000L
    private val REDIRECT_STATUS_CODES = setOf(
        HttpURLConnection.HTTP_MOVED_PERM,
        HttpURLConnection.HTTP_MOVED_TEMP,
        HttpURLConnection.HTTP_SEE_OTHER,
        307,
        308
    )

    suspend fun checkForUpdates(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "DailyDiary/$currentVersion (Android)")
                setRequestProperty("Accept", "application/vnd.github+json")
            }

            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $statusCode while checking for updates.")
            }

            val bodyText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val latest = parseLatestReleaseJson(bodyText)
                ?: return@withContext UpdateCheckResult.Error("Latest release did not contain a valid APK download link.")

            if (isNewerVersion(latest.versionName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(latest)
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: IOException) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Network error while checking for updates.")
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: e.javaClass.simpleName)
        } finally {
            connection?.disconnect()
        }
    }

    fun getUpdatesDir(context: Context): File =
        File(context.applicationContext.cacheDir, UPDATES_DIR_NAME)

    fun cleanupOldUpdates(context: Context) {
        runCatching {
            val updatesDir = getUpdatesDir(context)
            if (!updatesDir.exists() || !updatesDir.isDirectory) return
            updatesDir.listFiles()?.forEach { child ->
                runCatching {
                    if (child.isDirectory) {
                        child.deleteRecursively()
                    } else {
                        child.delete()
                    }
                }
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val initialUrl = apkUrl.trim()
        if (!isValidHttpsUrl(initialUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Update download URL must use HTTPS.")
            )
        }

        val updatesDir = getUpdatesDir(context)
        val tempFile = File(updatesDir, UPDATE_APK_TEMP_FILE_NAME)
        val targetFile = File(updatesDir, UPDATE_APK_FILE_NAME)
        var connection: HttpURLConnection? = null
        var tempFileCreated = false

        try {
            var currentUrl = initialUrl
            var redirectCount = 0
            val activeConnection: HttpURLConnection

            while (true) {
                currentCoroutineContext().ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "DailyDiary/${BuildConfig.VERSION_NAME} (Android)")
                    setRequestProperty("Accept", "application/vnd.github+json, */*")
                }
                connection = conn
                val statusCode = conn.responseCode

                if (statusCode in REDIRECT_STATUS_CODES) {
                    val location = conn.getHeaderField("Location")?.trim()
                    conn.disconnect()
                    connection = null

                    if (location.isNullOrEmpty()) {
                        return@withContext Result.failure(
                            IOException("Redirect response (HTTP $statusCode) was missing a Location header.")
                        )
                    }
                    redirectCount++
                    if (redirectCount > MAX_REDIRECTS) {
                        return@withContext Result.failure(
                            IOException("Too many redirects while downloading update.")
                        )
                    }
                    val resolvedUrl = try {
                        URL(URL(currentUrl), location).toString()
                    } catch (e: Exception) {
                        return@withContext Result.failure(
                            IOException("Invalid redirect URL while downloading update.", e)
                        )
                    }
                    if (!isValidHttpsUrl(resolvedUrl)) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Refusing non-HTTPS redirect while downloading update.")
                        )
                    }
                    currentUrl = resolvedUrl
                    continue
                }

                if (statusCode !in 200..299) {
                    return@withContext Result.failure(
                        IOException("Failed to download update (HTTP $statusCode).")
                    )
                }
                activeConnection = conn
                break
            }

            if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                return@withContext Result.failure(
                    IOException("Unable to create update cache directory.")
                )
            }
            if (tempFile.exists()) {
                tempFile.delete()
            }

            val totalBytes = activeConnection.contentLengthLong
            var downloadedBytes = 0L
            var lastReportedBytes = -1L
            var lastReportedNs = 0L

            tempFileCreated = true
            activeConnection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        if (bytesRead > 0) {
                            output.write(buffer, 0, bytesRead)
                            downloadedBytes += bytesRead
                            val nowNs = System.nanoTime()
                            if (lastReportedBytes < 0L || nowNs - lastReportedNs >= PROGRESS_REPORT_INTERVAL_NS) {
                                onProgress(downloadedBytes, totalBytes)
                                lastReportedBytes = downloadedBytes
                                lastReportedNs = nowNs
                            }
                        }
                    }
                    output.flush()
                }
            }

            currentCoroutineContext().ensureActive()

            if (downloadedBytes <= 0L || !tempFile.exists() || tempFile.length() <= 0L) {
                runCatching { tempFile.delete() }
                return@withContext Result.failure(
                    IOException("Downloaded update file was empty.")
                )
            }

            if (lastReportedBytes != downloadedBytes) {
                onProgress(downloadedBytes, totalBytes)
            }

            if (!replaceAtomically(tempFile, targetFile)) {
                runCatching { tempFile.delete() }
                return@withContext Result.failure(
                    IOException("Failed to finalize downloaded update file.")
                )
            }

            Result.success(targetFile)
        } catch (ce: CancellationException) {
            if (tempFileCreated) {
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
            throw ce
        } catch (e: Exception) {
            if (tempFileCreated) {
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun getApkUri(context: Context, apkFile: File): Uri {
        val appContext = context.applicationContext
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val apkUri = getApkUri(context, apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUnknownSourcesIntent(context: Context): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.applicationContext.packageName}")
        }
    }

    private fun isValidHttpsUrl(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        return try {
            val parsed = URL(url)
            parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
        } catch (e: Exception) {
            false
        }
    }

    private fun replaceAtomically(tempFile: File, targetFile: File): Boolean {
        if (tempFile.renameTo(targetFile)) return true
        if (targetFile.exists() && !targetFile.delete()) return false
        return tempFile.renameTo(targetFile)
    }

    internal fun formatApkSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        return when {
            bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    internal fun formatPublishedDate(rawIso: String): String {
        val cleaned = rawIso.trim()
        if (cleaned.isEmpty()) return ""
        return runCatching {
            val instant = java.time.Instant.parse(cleaned)
            instant.atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH))
        }.getOrElse {
            if (cleaned.length >= 10 && cleaned[4] == '-' && cleaned[7] == '-') {
                runCatching {
                    java.time.LocalDate.parse(cleaned.substring(0, 10))
                        .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH))
                }.getOrDefault("")
            } else {
                ""
            }
        }
    }

    internal fun parseLatestReleaseJson(json: String): UpdateInfo? {
        if (json.isBlank()) return null
        val root = JSONObject(json)
        val rawTag = if (root.isNull("tag_name")) "" else root.optString("tag_name", "").trim()
        if (rawTag.isEmpty()) return null
        val cleanVersion = rawTag.removePrefix("v").removePrefix("V").trim()
        if (cleanVersion.isEmpty()) return null

        val rawBody = if (root.isNull("body")) "" else root.optString("body", "")
        val notes = ChangelogFormatter.cleanReleaseNotes(rawBody)
        val publishedAt = if (root.isNull("published_at")) "" else root.optString("published_at", "").trim()
        val releasePageUrl = (if (root.isNull("html_url")) "" else root.optString("html_url", "").trim())
            .takeIf { it.startsWith("https://") }
            ?: "https://github.com/manav854/DailyDiary/releases/tag/$rawTag"

        var apkUrl = ""
        var apkSizeBytes = 0L
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.startsWith("https://")) {
                    apkUrl = downloadUrl
                    apkSizeBytes = if (asset.isNull("size")) 0L else asset.optLong("size", 0L).coerceAtLeast(0L)
                    break
                }
            }
        }

        if (apkUrl.isEmpty()) return null
        return UpdateInfo(
            versionName = cleanVersion,
            tagName = rawTag,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            releasePageUrl = releasePageUrl,
            publishedAt = publishedAt,
            apkSizeBytes = apkSizeBytes
        )
    }

    internal fun isNewerVersion(latestVersion: String, currentVersion: String): Boolean {
        val latest = parseSemVer(latestVersion) ?: return false
        val current = parseSemVer(currentVersion) ?: return false

        val maxLen = maxOf(latest.parts.size, current.parts.size)
        for (i in 0 until maxLen) {
            val l = latest.parts.getOrElse(i) { 0 }
            val c = current.parts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }

        // Release version (no prerelease) outranks prerelease with same numeric version (e.g. 1.2.4 > 1.2.4-beta1)
        return when {
            latest.preRelease == null && current.preRelease != null -> true
            latest.preRelease != null && current.preRelease == null -> false
            latest.preRelease != null && current.preRelease != null -> latest.preRelease > current.preRelease
            else -> false
        }
    }

    private data class SemVer(
        val parts: List<Int>,
        val preRelease: String?
    )

    private fun parseSemVer(raw: String): SemVer? {
        val stripped = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        if (stripped.isEmpty()) return null
        val dashIdx = stripped.indexOf('-')
        val numericPart = if (dashIdx >= 0) stripped.substring(0, dashIdx) else stripped
        val preRelease = if (dashIdx >= 0) stripped.substring(dashIdx + 1).takeIf { it.isNotBlank() } else null
        val tokens = numericPart.split(".")
        if (tokens.isEmpty()) return null
        val numbers = tokens.map { it.trim().toIntOrNull() ?: return null }
        return SemVer(numbers, preRelease)
    }
}
