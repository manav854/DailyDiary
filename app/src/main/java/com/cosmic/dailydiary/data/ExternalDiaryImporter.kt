package com.cosmic.dailydiary.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.abs

/**
 * Pure-JVM importer for Daylio (.csv), Day One (.json/.zip), Journey (.zip/.json),
 * Diarium (.json/.zip), and generic CSV/Markdown/Text diary exports.
 * Uses only Kotlin stdlib, `org.json`, and `java.util.zip` (zero third-party libraries).
 */
object ExternalDiaryImporter {
    private const val STAGING_PARENT_DIR = "external_import_staging"
    private const val STAGING_RETENTION_MS = 3_600_000L
    private const val MAX_TEXT_BYTES = 50_000_000L
    private const val MAX_MEDIA_BYTES = 50_000_000L
    private const val MAX_ZIP_TOTAL_BYTES = 300_000_000L
    private const val MAX_ZIP_ENTRIES = 5_000
    private const val IO_BUFFER_BYTES = 16 * 1024
    private const val BLANK_DEDUP_WINDOW_MS = 60_000L
    private const val UTF8_BOM = '\uFEFF'

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
    private val audioExtensions = setOf("m4a", "mp4", "aac", "mp3", "wav", "ogg", "3gp", "caf")
    private val textExtensions = setOf("json", "csv", "md", "markdown", "txt")

    private val dayOneMomentRegex = Regex("!\\[[^\\]]*]\\(dayone-moment://([A-Za-z0-9._-]+)\\)")
    private val dayOneInlineAudioRegex = Regex("\\[[^\\]]*]\\(dayone-moment://audio/([A-Za-z0-9._-]+)\\)")
    private val scriptStyleRegex = Regex("<(script|style)\\b[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val brTagRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val liOpenRegex = Regex("<li\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val doubleBreakCloseRegex = Regex("</(p|h[1-6]|blockquote)>", RegexOption.IGNORE_CASE)
    private val singleBreakCloseRegex = Regex("</(div|li|tr|ul|ol|section|article|header)>", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("<[^>]+>")
    private val numericEntityRegex = Regex("&#(x[0-9a-fA-F]+|\\d+);")
    private val htmlLikeRegex = Regex("<(p|div|br|ul|ol|li|h[1-6]|span|strong|em|b|i|blockquote)\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val windowsDrivePrefixRegex = Regex("^[A-Za-z]:")

    private val dateHeaderRegex = Regex("^(?:#{1,6}\\s+|Date:\\s*)?(.+?)\\s*$", RegexOption.IGNORE_CASE)
    private val isoDatePrefixRegex = Regex("^(\\d{4}-\\d{2}-\\d{2})(?:\\s*[-–—:|]\\s*(.*))?$")
    private val monthNameDateRegex = Regex(
        "^([A-Za-z]+\\s+\\d{1,2},?\\s+\\d{4}|\\d{1,2}\\s+[A-Za-z]+\\s+\\d{4})(?:\\s*[-–—:|]\\s*(.*))?$"
    )
    private val metaLineRegex = Regex("^(mood|rating|tags|tag|time|title|heading|date)\\s*:\\s*(.+)$", RegexOption.IGNORE_CASE)

    private val dateFormatters: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.ROOT),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("M/d/yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("d.M.yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ROOT),
        DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MMMM d yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MMM d yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    )

    private val timeFormatters: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT),
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT),
        DateTimeFormatter.ofPattern("H:mm", Locale.ROOT),
        DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    )

    fun cleanupStaleStagingDirs(context: Context) {
        runCatching {
            val parent = File(context.applicationContext.cacheDir, STAGING_PARENT_DIR)
            if (!parent.isDirectory) return
            val cutoff = System.currentTimeMillis() - STAGING_RETENTION_MS
            parent.listFiles()?.forEach { child ->
                if (child.lastModified() < cutoff) {
                    child.deleteRecursively()
                }
            }
        }
    }

    /**
     * Reads and stages an external diary export stream (auto-detecting format or using [requestedSource]),
     * enforces Zip-Slip and size bounds, and computes preview stats + duplicate indices.
     */
    fun stageFromStream(
        context: Context,
        inputStream: InputStream,
        fileName: String,
        requestedSource: ExternalImportSource = ExternalImportSource.AUTO,
        existingEntries: List<DiaryEntry> = emptyList(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        fallbackDate: LocalDate = LocalDate.now()
    ): StagedExternalImport {
        val parent = File(context.applicationContext.cacheDir, STAGING_PARENT_DIR).apply { mkdirs() }
        val stagingRoot = File(parent, "imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        return stageFromStreamInto(
            stagingRoot = stagingRoot,
            inputStream = inputStream,
            fileName = fileName,
            requestedSource = requestedSource,
            existingEntries = existingEntries,
            zoneId = zoneId,
            fallbackDate = fallbackDate
        )
    }

    internal fun stageFromStreamInto(
        stagingRoot: File,
        inputStream: InputStream,
        fileName: String,
        requestedSource: ExternalImportSource = ExternalImportSource.AUTO,
        existingEntries: List<DiaryEntry> = emptyList(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        fallbackDate: LocalDate = LocalDate.now()
    ): StagedExternalImport {
        try {
            if (!stagingRoot.exists()) stagingRoot.mkdirs()
            val buffered = if (inputStream.markSupported()) inputStream else BufferedInputStream(inputStream)
            val hasZipHeader = hasZipMagic(buffered)
            if (fileName.endsWith(".zip", ignoreCase = true) && !hasZipHeader) {
                throw IllegalArgumentException("Selected file is not a valid ZIP archive.")
            }

            if (hasZipHeader) {
                return stageZipArchive(
                    stagingRoot = stagingRoot,
                    inputStream = buffered,
                    fileName = fileName,
                    requestedSource = requestedSource,
                    existingEntries = existingEntries,
                    zoneId = zoneId,
                    fallbackDate = fallbackDate
                )
            }

            val bytes = readBoundedBytes(buffered, MAX_TEXT_BYTES)
            val text = stripBom(bytes.toString(Charsets.UTF_8))
            if (text.isBlank()) {
                throw IllegalArgumentException("Selected file is empty.")
            }
            val (detected, records) = parseTextContent(
                text = text,
                fileName = fileName,
                requestedSource = requestedSource,
                zoneId = zoneId,
                fallbackDate = fallbackDate
            )
            if (records.isEmpty()) {
                throw IllegalArgumentException("No diary entries could be found in this file.")
            }
            val preview = buildPreview(
                detectedSource = detected,
                fileName = fileName,
                records = records,
                availablePhotos = emptyMap(),
                availableAudio = emptyMap(),
                existingEntries = existingEntries
            )
            return StagedExternalImport(preview = preview, stagingRoot = stagingRoot)
        } catch (e: Exception) {
            runCatching { stagingRoot.deleteRecursively() }
            throw e
        }
    }

    private fun stageZipArchive(
        stagingRoot: File,
        inputStream: InputStream,
        fileName: String,
        requestedSource: ExternalImportSource,
        existingEntries: List<DiaryEntry>,
        zoneId: ZoneId,
        fallbackDate: LocalDate
    ): StagedExternalImport {
        val textFiles = LinkedHashMap<String, String>()
        val photoFiles = LinkedHashMap<String, File>()
        val audioFiles = LinkedHashMap<String, File>()
        val mediaRoot = File(stagingRoot, "media").apply { mkdirs() }
        val canonicalMediaRoot = mediaRoot.canonicalPath + File.separator

        var entryCount = 0
        var totalBytes = 0L
        var mediaIndex = 0

        ZipInputStream(inputStream).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw IllegalArgumentException("Archive contains too many entries (limit $MAX_ZIP_ENTRIES).")
                }
                val entryName = validateZipEntryPath(entry.name)
                if (entry.isDirectory || shouldIgnoreArchiveEntry(entryName)) {
                    zis.closeEntry()
                    continue
                }
                val ext = entryName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                when {
                    ext in textExtensions -> {
                        val contentBytes = readBoundedBytes(zis, MAX_TEXT_BYTES)
                        totalBytes += contentBytes.size
                        ensureWithinTotalLimit(totalBytes)
                        textFiles[entryName] = stripBom(contentBytes.toString(Charsets.UTF_8))
                    }
                    ext in imageExtensions -> {
                        mediaIndex++
                        val safeBase = "${mediaIndex}_${MediaFileUtils.sanitizeFileName(entryName.substringAfterLast('/')) ?: "img.$ext"}"
                        val dest = File(mediaRoot, safeBase)
                        if (!dest.canonicalPath.startsWith(canonicalMediaRoot)) {
                            throw IllegalArgumentException("Unsafe archive path rejected: $entryName")
                        }
                        val written = copyBoundedToFile(zis, dest, MAX_MEDIA_BYTES)
                        totalBytes += written
                        ensureWithinTotalLimit(totalBytes)
                        if (written > 0L) {
                            photoFiles[entryName] = dest
                        }
                    }
                    ext in audioExtensions -> {
                        mediaIndex++
                        val safeBase = "${mediaIndex}_${MediaFileUtils.sanitizeFileName(entryName.substringAfterLast('/')) ?: "aud.$ext"}"
                        val dest = File(mediaRoot, safeBase)
                        if (!dest.canonicalPath.startsWith(canonicalMediaRoot)) {
                            throw IllegalArgumentException("Unsafe archive path rejected: $entryName")
                        }
                        val written = copyBoundedToFile(zis, dest, MAX_MEDIA_BYTES)
                        totalBytes += written
                        ensureWithinTotalLimit(totalBytes)
                        if (written > 0L) {
                            audioFiles[entryName] = dest
                        }
                    }
                }
                zis.closeEntry()
            }
        }

        if (textFiles.isEmpty()) {
            throw IllegalArgumentException("ZIP archive does not contain any supported JSON, CSV, Markdown, or text entries.")
        }

        val jsonFiles = textFiles.filterKeys { it.endsWith(".json", ignoreCase = true) }
        val photoLookup = buildMediaLookupIndex(photoFiles)
        val audioLookup = buildMediaLookupIndex(audioFiles)

        val (detected, rawRecords) = when {
            requestedSource == ExternalImportSource.JOURNEY -> {
                ExternalImportSource.JOURNEY to parseJourneyArchive(jsonFiles, zoneId)
            }
            requestedSource == ExternalImportSource.DAY_ONE -> {
                ExternalImportSource.DAY_ONE to parseDayOneArchive(jsonFiles, zoneId)
            }
            requestedSource == ExternalImportSource.DIARIUM -> {
                ExternalImportSource.DIARIUM to parseDiariumArchive(jsonFiles, zoneId)
            }
            requestedSource == ExternalImportSource.DAYLIO || requestedSource == ExternalImportSource.GENERIC -> {
                val firstText = textFiles.entries.first()
                parseTextContent(firstText.value, firstText.key, requestedSource, zoneId, fallbackDate)
            }
            else -> detectAndParseArchive(textFiles, jsonFiles, zoneId, fallbackDate)
        }

        if (rawRecords.isEmpty()) {
            throw IllegalArgumentException("No diary entries found inside this archive.")
        }

        val resolvedRecords = rawRecords.map { rec ->
            val seenPaths = HashSet<String>()
            val resolvedPhotos = rec.photoRefs
                .mapNotNull { ref -> resolveMediaKey(ref, photoLookup) }
                .filter { key ->
                    val file = photoLookup[key] ?: return@filter false
                    seenPaths.add(file.canonicalPath)
                }
                .take(MediaFileUtils.MAX_PHOTOS_PER_ENTRY)
            val resolvedAudio = rec.audioRef?.let { ref -> resolveMediaKey(ref, audioLookup) }
            rec.copy(photoRefs = resolvedPhotos, audioRef = resolvedAudio)
        }

        val preview = buildPreview(
            detectedSource = detected,
            fileName = fileName,
            records = resolvedRecords,
            availablePhotos = photoLookup,
            availableAudio = audioLookup,
            existingEntries = existingEntries
        )
        return StagedExternalImport(
            preview = preview,
            stagingRoot = stagingRoot,
            stagedPhotosByRef = photoLookup,
            stagedAudioByRef = audioLookup
        )
    }

    private fun detectAndParseArchive(
        textFiles: Map<String, String>,
        jsonFiles: Map<String, String>,
        zoneId: ZoneId,
        fallbackDate: LocalDate
    ): Pair<ExternalImportSource, List<ImportedDiaryRecord>> {
        if (jsonFiles.isNotEmpty()) {
            // Check DailyDiary backup first so we can guide the user to Restore instead
            jsonFiles.values.forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.startsWith("{")) {
                    runCatching { JSONObject(trimmed) }.getOrNull()?.let { obj ->
                        if (obj.optString("app").equals("DailyDiary", ignoreCase = true)) {
                            throw IllegalArgumentException(
                                "This looks like a DailyDiary backup. Use \"Restore from Backup\" instead."
                            )
                        }
                    }
                }
            }

            // Journey: entries with "date_journal"
            val journeyCandidates = jsonFiles.values.filter { isJourneyJson(it) }
            if (journeyCandidates.isNotEmpty()) {
                return ExternalImportSource.JOURNEY to parseJourneyArchive(
                    jsonFiles.filterValues { isJourneyJson(it) },
                    zoneId
                )
            }

            // Day One: root object with "entries" array containing creationDate/uuid/richText
            val dayOneCandidates = jsonFiles.filterValues { isDayOneJson(it) }
            if (dayOneCandidates.isNotEmpty()) {
                return ExternalImportSource.DAY_ONE to parseDayOneArchive(dayOneCandidates, zoneId)
            }

            // Diarium: array or object with heading/rating/date
            val diariumCandidates = jsonFiles.filterValues { isDiariumJson(it) }
            if (diariumCandidates.isNotEmpty()) {
                return ExternalImportSource.DIARIUM to parseDiariumArchive(diariumCandidates, zoneId)
            }
        }

        // Fall back to first CSV/MD/TXT inside ZIP
        val fallbackEntry = textFiles.entries.firstOrNull { !it.key.endsWith(".json", ignoreCase = true) }
            ?: textFiles.entries.first()
        return parseTextContent(
            text = fallbackEntry.value,
            fileName = fallbackEntry.key,
            requestedSource = ExternalImportSource.AUTO,
            zoneId = zoneId,
            fallbackDate = fallbackDate
        )
    }

    internal fun parseTextContent(
        text: String,
        fileName: String,
        requestedSource: ExternalImportSource = ExternalImportSource.AUTO,
        zoneId: ZoneId = ZoneId.systemDefault(),
        fallbackDate: LocalDate = LocalDate.now()
    ): Pair<ExternalImportSource, List<ImportedDiaryRecord>> {
        val cleaned = stripBom(text)
        val trimmed = cleaned.trim()
        if (trimmed.isEmpty()) return ExternalImportSource.GENERIC to emptyList()

        return when (requestedSource) {
            ExternalImportSource.DAYLIO -> ExternalImportSource.DAYLIO to parseDaylioCsv(cleaned, zoneId)
            ExternalImportSource.DAY_ONE -> ExternalImportSource.DAY_ONE to parseDayOneJson(cleaned, zoneId)
            ExternalImportSource.JOURNEY -> ExternalImportSource.JOURNEY to parseJourneyJson(cleaned, zoneId)
            ExternalImportSource.DIARIUM -> ExternalImportSource.DIARIUM to parseDiariumJson(cleaned, zoneId)
            ExternalImportSource.GENERIC -> {
                if (fileName.endsWith(".csv", ignoreCase = true) || looksLikeGenericCsv(cleaned)) {
                    ExternalImportSource.GENERIC to parseGenericCsv(cleaned, zoneId)
                } else {
                    ExternalImportSource.GENERIC to parseGenericMarkdownOrText(cleaned, zoneId, fallbackDate)
                }
            }
            ExternalImportSource.AUTO -> {
                when {
                    trimmed.startsWith("{") || trimmed.startsWith("[") -> {
                        if (trimmed.startsWith("{")) {
                            runCatching { JSONObject(trimmed) }.getOrNull()?.let { obj ->
                                if (obj.optString("app").equals("DailyDiary", ignoreCase = true)) {
                                    throw IllegalArgumentException(
                                        "This looks like a DailyDiary backup. Use \"Restore from Backup\" instead."
                                    )
                                }
                            }
                        }
                        when {
                            isJourneyJson(trimmed) -> ExternalImportSource.JOURNEY to parseJourneyJson(trimmed, zoneId)
                            isDayOneJson(trimmed) -> ExternalImportSource.DAY_ONE to parseDayOneJson(trimmed, zoneId)
                            isDiariumJson(trimmed) -> ExternalImportSource.DIARIUM to parseDiariumJson(trimmed, zoneId)
                            else -> throw IllegalArgumentException(
                                "Unrecognized JSON format. Select Day One, Journey, or Diarium manually if needed."
                            )
                        }
                    }
                    looksLikeDaylioCsv(cleaned) -> ExternalImportSource.DAYLIO to parseDaylioCsv(cleaned, zoneId)
                    fileName.endsWith(".csv", ignoreCase = true) || looksLikeGenericCsv(cleaned) -> {
                        ExternalImportSource.GENERIC to parseGenericCsv(cleaned, zoneId)
                    }
                    else -> ExternalImportSource.GENERIC to parseGenericMarkdownOrText(cleaned, zoneId, fallbackDate)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Daylio (.csv)
    // -------------------------------------------------------------------------

    internal fun parseDaylioCsv(
        rawCsv: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedDiaryRecord> {
        val rows = parseCsv(rawCsv)
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        val hasHeader = header.any { it == "full_date" || it == "date" || it == "mood" || it == "note" || it == "activities" }
        val startIndex = if (hasHeader) 1 else 0

        val dateIdx = header.indexOfFirst { it == "full_date" || it == "date" }.takeIf { it >= 0 } ?: 0
        val timeIdx = header.indexOfFirst { it == "time" }.takeIf { it >= 0 } ?: 3
        val moodIdx = header.indexOfFirst { it == "mood" }.takeIf { it >= 0 } ?: 4
        val activitiesIdx = header.indexOfFirst { it == "activities" }.takeIf { it >= 0 } ?: 5
        val titleIdx = header.indexOfFirst { it == "note_title" || it == "title" }.takeIf { it >= 0 } ?: 6
        val noteIdx = header.indexOfFirst { it == "note" || it == "content" || it == "text" }.takeIf { it >= 0 } ?: 7

        val records = mutableListOf<ImportedDiaryRecord>()
        for (i in startIndex until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rawDate = row.getOrNull(dateIdx).orEmpty().trim()
            val date = parseFlexibleDate(rawDate) ?: continue
            val rawTime = row.getOrNull(timeIdx).orEmpty().trim()
            val time = parseFlexibleTime(rawTime) ?: LocalTime.NOON
            val createdAt = date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
            val moodLevel = mapMoodLabel(row.getOrNull(moodIdx).orEmpty())
            val rawActivities = row.getOrNull(activitiesIdx).orEmpty()
            val tags = splitTags(rawActivities, preferPipe = true)
            val title = row.getOrNull(titleIdx).orEmpty().trim()
            val note = row.getOrNull(noteIdx).orEmpty().trim()

            records.add(
                ImportedDiaryRecord(
                    date = date.toString(),
                    createdAt = createdAt,
                    moodLevel = moodLevel,
                    title = title,
                    body = note,
                    tags = tags,
                    sourceLabel = "Daylio"
                )
            )
        }
        return records
    }

    // -------------------------------------------------------------------------
    // Day One (.json / .zip)
    // -------------------------------------------------------------------------

    private fun parseDayOneArchive(
        jsonFiles: Map<String, String>,
        zoneId: ZoneId
    ): List<ImportedDiaryRecord> {
        val out = mutableListOf<ImportedDiaryRecord>()
        jsonFiles.entries.sortedBy { it.key }.forEach { (_, json) ->
            if (isDayOneJson(json)) {
                out.addAll(parseDayOneJson(json, zoneId))
            }
        }
        return out
    }

    internal fun parseDayOneJson(
        rawJson: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedDiaryRecord> {
        val root = JSONObject(stripBom(rawJson).trim())
        val entriesArray = root.optJSONArray("entries") ?: return emptyList()
        val out = mutableListOf<ImportedDiaryRecord>()

        for (i in 0 until entriesArray.length()) {
            val obj = entriesArray.optJSONObject(i) ?: continue
            val entryZone = obj.optString("timeZone").trim()
                .takeIf { it.isNotEmpty() }
                ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                ?: zoneId

            val rawDate = obj.optString("creationDate").trim()
            val (date, createdAt) = parseTimestampToDateAndEpoch(rawDate, entryZone) ?: continue

            val rawText = obj.optString("text", "")
            val photoRefs = LinkedHashSet<String>()
            val audioRefs = LinkedHashSet<String>()
            var audioDurationMs = 0L

            obj.optJSONArray("photos")?.let { photos ->
                for (p in 0 until photos.length()) {
                    val po = photos.optJSONObject(p) ?: continue
                    val md5 = po.optString("md5").trim()
                    val identifier = po.optString("identifier").trim()
                    if (md5.isNotEmpty()) photoRefs.add(md5)
                    if (identifier.isNotEmpty()) photoRefs.add(identifier)
                }
            }
            obj.optJSONArray("audios")?.let { audios ->
                for (a in 0 until audios.length()) {
                    val ao = audios.optJSONObject(a) ?: continue
                    val md5 = ao.optString("md5").trim()
                    val identifier = ao.optString("identifier").trim()
                    if (md5.isNotEmpty()) audioRefs.add(md5)
                    if (identifier.isNotEmpty()) audioRefs.add(identifier)
                    if (audioDurationMs == 0L) {
                        val secs = ao.optDouble("duration", Double.NaN)
                        if (secs.isFinite() && secs > 0.0) {
                            audioDurationMs = (secs * 1000.0).toLong()
                        }
                    }
                }
            }

            // Capture inline dayone-moment links before cleaning them out of body text
            dayOneInlineAudioRegex.findAll(rawText).forEach { match ->
                match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(audioRefs::add)
            }
            dayOneMomentRegex.findAll(rawText).forEach { match ->
                match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(photoRefs::add)
            }

            val cleanedText = rawText
                .replace(dayOneInlineAudioRegex, "")
                .replace(dayOneMomentRegex, "")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()

            val tags = parseJsonTags(obj.opt("tags"))
            val moodLevel = when {
                obj.has("mood") && !obj.isNull("mood") -> mapMoodValue(obj.opt("mood"))
                obj.has("starRating") && !obj.isNull("starRating") -> obj.optInt("starRating", 3).coerceIn(1, 5)
                else -> 3
            }

            out.add(
                ImportedDiaryRecord(
                    date = date.toString(),
                    createdAt = createdAt,
                    moodLevel = moodLevel,
                    title = "",
                    body = cleanedText,
                    tags = tags,
                    photoRefs = photoRefs.toList(),
                    audioRef = audioRefs.firstOrNull(),
                    audioDurationMs = audioDurationMs,
                    sourceLabel = "Day One"
                )
            )
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Journey (.zip / .json)
    // -------------------------------------------------------------------------

    private fun parseJourneyArchive(
        jsonFiles: Map<String, String>,
        zoneId: ZoneId
    ): List<ImportedDiaryRecord> {
        val out = mutableListOf<ImportedDiaryRecord>()
        jsonFiles.entries.sortedBy { it.key }.forEach { (_, json) ->
            out.addAll(parseJourneyJson(json, zoneId))
        }
        return out
    }

    internal fun parseJourneyJson(
        rawJson: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedDiaryRecord> {
        val trimmed = stripBom(rawJson).trim()
        val objects = if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        } else {
            val obj = JSONObject(trimmed)
            val arr = obj.optJSONArray("entries")
            if (arr != null) {
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            } else {
                listOf(obj)
            }
        }

        val out = mutableListOf<ImportedDiaryRecord>()
        for (obj in objects) {
            val entryZone = obj.optString("timezone").trim()
                .takeIf { it.isNotEmpty() }
                ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                ?: zoneId

            val rawDateJournal = obj.opt("date_journal")
            val (date, createdAt) = parseEpochOrStringDate(rawDateJournal, entryZone) ?: continue

            val rawText = obj.optString("text", "")
            val isHtml = obj.optString("type").equals("html", ignoreCase = true) || htmlLikeRegex.containsMatchIn(rawText)
            val body = if (isHtml) stripHtmlToText(rawText) else rawText.trim()
            val tags = parseJsonTags(obj.opt("tags"))
            val moodLevel = mapJourneyMood(obj)

            val photoRefs = mutableListOf<String>()
            obj.optJSONArray("photos")?.let { photos ->
                for (p in 0 until photos.length()) {
                    val ref = photos.optString(p).trim()
                    if (ref.isNotEmpty()) photoRefs.add(ref)
                }
            }

            out.add(
                ImportedDiaryRecord(
                    date = date.toString(),
                    createdAt = createdAt,
                    moodLevel = moodLevel,
                    title = "",
                    body = body,
                    tags = tags,
                    photoRefs = photoRefs,
                    sourceLabel = "Journey"
                )
            )
        }
        return out
    }

    private fun mapJourneyMood(obj: JSONObject): Int {
        if (obj.has("mood") && !obj.isNull("mood")) {
            val rawMood = obj.opt("mood")
            if (rawMood is Number && rawMood.toInt() in 1..5) {
                return rawMood.toInt()
            }
            if (rawMood is String && rawMood.isNotBlank()) {
                return mapMoodLabel(rawMood)
            }
        }
        if (obj.has("sentiment") && !obj.isNull("sentiment")) {
            val rawSentiment = obj.opt("sentiment")
            if (rawSentiment is Number) {
                val value = rawSentiment.toDouble()
                if (!value.isFinite() || value == 0.0) return 3
                return when {
                    value > 1.0 && value <= 5.0 -> Math.round(value).toInt().coerceIn(1, 5)
                    value >= 0.6 -> 5
                    value >= 0.2 -> 4
                    value > -0.2 -> 3
                    value > -0.6 -> 2
                    else -> 1
                }
            }
            if (rawSentiment is String && rawSentiment.isNotBlank()) {
                return mapMoodLabel(rawSentiment)
            }
        }
        return 3
    }

    // -------------------------------------------------------------------------
    // Diarium (.json / .zip)
    // -------------------------------------------------------------------------

    private fun parseDiariumArchive(
        jsonFiles: Map<String, String>,
        zoneId: ZoneId
    ): List<ImportedDiaryRecord> {
        val out = mutableListOf<ImportedDiaryRecord>()
        jsonFiles.entries.sortedBy { it.key }.forEach { (_, json) ->
            if (isDiariumJson(json)) {
                out.addAll(parseDiariumJson(json, zoneId))
            }
        }
        return out
    }

    internal fun parseDiariumJson(
        rawJson: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedDiaryRecord> {
        val trimmed = stripBom(rawJson).trim()
        val entriesArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            else -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("entries")
                    ?: root.optJSONArray("items")
                    ?: root.optJSONArray("days")
                    ?: root.optJSONArray("journal")
                    ?: if (root.has("date")) JSONArray().put(root) else return emptyList()
            }
        }

        val out = mutableListOf<ImportedDiaryRecord>()
        for (i in 0 until entriesArray.length()) {
            val obj = entriesArray.optJSONObject(i) ?: continue
            val rawDate = obj.optString("date").trim()
            val (date, createdAt) = parseTimestampToDateAndEpoch(rawDate, zoneId)
                ?: parseFlexibleDate(rawDate)?.let { d ->
                    d to d.atTime(LocalTime.NOON).atZone(zoneId).toInstant().toEpochMilli()
                }
                ?: continue

            val heading = obj.optString("heading", obj.optString("title", "")).trim()
            val rawText = when {
                obj.has("text") && !obj.isNull("text") -> obj.optString("text", "")
                obj.has("content") && !obj.isNull("content") -> obj.optString("content", "")
                obj.has("html") && !obj.isNull("html") -> obj.optString("html", "")
                else -> ""
            }
            val cleanedBody = stripHtmlToText(rawText)
            val tags = parseJsonTags(obj.opt("tags"))
            val rating = when {
                obj.has("rating") && !obj.isNull("rating") -> {
                    val r = obj.optDouble("rating", 0.0)
                    if (r.isFinite() && r >= 1.0) Math.round(r).toInt().coerceIn(1, 5) else 3
                }
                obj.has("mood") && !obj.isNull("mood") -> mapMoodValue(obj.opt("mood"))
                else -> 3
            }

            val photoRefs = mutableListOf<String>()
            for (key in listOf("photos", "attachments", "media")) {
                obj.optJSONArray(key)?.let { arr ->
                    for (p in 0 until arr.length()) {
                        val item = arr.opt(p)
                        when (item) {
                            is String -> if (item.isNotBlank()) photoRefs.add(item.trim())
                            is JSONObject -> {
                                val ref = item.optString("file", item.optString("name", item.optString("path", ""))).trim()
                                if (ref.isNotEmpty()) photoRefs.add(ref)
                            }
                        }
                    }
                }
            }

            out.add(
                ImportedDiaryRecord(
                    date = date.toString(),
                    createdAt = createdAt,
                    moodLevel = rating,
                    title = heading,
                    body = cleanedBody,
                    tags = tags,
                    photoRefs = photoRefs,
                    sourceLabel = "Diarium"
                )
            )
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Generic CSV / Markdown / Plain Text
    // -------------------------------------------------------------------------

    internal fun parseGenericCsv(
        rawCsv: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedDiaryRecord> {
        val rows = parseCsv(rawCsv)
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.trim().lowercase(Locale.ROOT) }

        val dateIdx = header.indexOfFirst { it in setOf("date", "full_date", "created_at", "created", "timestamp", "day") }
        if (dateIdx < 0) return emptyList()
        val timeIdx = header.indexOfFirst { it == "time" }
        val titleIdx = header.indexOfFirst { it in setOf("title", "heading", "note_title", "subject") }
        val contentIdx = header.indexOfFirst { it in setOf("content", "note", "text", "body", "entry", "description") }
        val moodIdx = header.indexOfFirst { it in setOf("mood", "rating", "mood_level", "moodlevel", "sentiment") }
        val tagsIdx = header.indexOfFirst { it in setOf("tags", "tag", "activities", "labels", "categories") }

        val out = mutableListOf<ImportedDiaryRecord>()
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rawDate = row.getOrNull(dateIdx).orEmpty().trim()
            val parsedPair = parseTimestampToDateAndEpoch(rawDate, zoneId)
                ?: parseFlexibleDate(rawDate)?.let { d ->
                    val t = if (timeIdx >= 0) parseFlexibleTime(row.getOrNull(timeIdx).orEmpty()) ?: LocalTime.NOON else LocalTime.NOON
                    d to d.atTime(t).atZone(zoneId).toInstant().toEpochMilli()
                }
                ?: continue
            val title = if (titleIdx >= 0) row.getOrNull(titleIdx).orEmpty().trim() else ""
            val content = if (contentIdx >= 0) row.getOrNull(contentIdx).orEmpty().trim() else ""
            val moodLevel = if (moodIdx >= 0) mapMoodLabel(row.getOrNull(moodIdx).orEmpty()) else 3
            val tags = if (tagsIdx >= 0) splitTags(row.getOrNull(tagsIdx).orEmpty(), preferPipe = false) else emptyList()

            out.add(
                ImportedDiaryRecord(
                    date = parsedPair.first.toString(),
                    createdAt = parsedPair.second,
                    moodLevel = moodLevel,
                    title = title,
                    body = content,
                    tags = tags,
                    sourceLabel = "CSV"
                )
            )
        }
        return out
    }

    internal fun parseGenericMarkdownOrText(
        rawText: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        fallbackDate: LocalDate = LocalDate.now()
    ): List<ImportedDiaryRecord> {
        val text = stripBom(rawText).replace("\r\n", "\n").replace("\r", "\n")
        if (text.isBlank()) return emptyList()

        val lines = text.split("\n")
        data class Section(val date: LocalDate, val title: String, val lines: MutableList<String>)
        val sections = mutableListOf<Section>()
        var current: Section? = null

        for (line in lines) {
            val headerMatch = tryParseDateHeaderLine(line)
            if (headerMatch != null) {
                current = Section(headerMatch.first, headerMatch.second, mutableListOf())
                sections.add(current)
            } else {
                current?.lines?.add(line)
            }
        }

        if (sections.isEmpty()) {
            val body = text.trim()
            return listOf(
                ImportedDiaryRecord(
                    date = fallbackDate.toString(),
                    createdAt = fallbackDate.atTime(LocalTime.NOON).atZone(zoneId).toInstant().toEpochMilli(),
                    moodLevel = 3,
                    title = "",
                    body = body,
                    tags = TagUtils.extractHashtagsFromText(body),
                    sourceLabel = "Markdown/Text"
                )
            )
        }

        return sections.mapNotNull { sec ->
            var title = sec.title.trim()
            var moodLevel = 3
            var time: LocalTime? = null
            val tags = LinkedHashSet<String>()
            val bodyLines = mutableListOf<String>()
            var readingMeta = true

            for (line in sec.lines) {
                val trimmed = line.trim()
                if (trimmed == "---" && bodyLines.isEmpty()) continue
                if (readingMeta && trimmed.isEmpty() && bodyLines.isEmpty()) continue
                val meta = if (readingMeta) metaLineRegex.matchEntire(trimmed) else null
                if (meta != null) {
                    val key = meta.groupValues[1].lowercase(Locale.ROOT)
                    val value = meta.groupValues[2].trim()
                    when (key) {
                        "mood", "rating" -> moodLevel = mapMoodLabel(value)
                        "tags", "tag" -> tags.addAll(splitTags(value, preferPipe = false))
                        "time" -> time = parseFlexibleTime(value) ?: time
                        "title", "heading" -> if (title.isEmpty()) title = value
                    }
                } else {
                    readingMeta = false
                    bodyLines.add(line)
                }
            }

            val body = bodyLines.joinToString("\n").trim()
            if (title.isEmpty() && body.isEmpty() && tags.isEmpty()) return@mapNotNull null
            tags.addAll(TagUtils.extractHashtagsFromText(body))
            val createdAt = sec.date.atTime(time ?: LocalTime.NOON).atZone(zoneId).toInstant().toEpochMilli()
            ImportedDiaryRecord(
                date = sec.date.toString(),
                createdAt = createdAt,
                moodLevel = moodLevel,
                title = title,
                body = body,
                tags = tags.toList(),
                sourceLabel = "Markdown/Text"
            )
        }
    }

    private fun tryParseDateHeaderLine(line: String): Pair<LocalDate, String>? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val isExplicitHeader = trimmed.startsWith("#") ||
            trimmed.startsWith("Date:", ignoreCase = true) ||
            trimmed.endsWith(":") ||
            isoDatePrefixRegex.matches(trimmed)
        if (!isExplicitHeader) return null

        val inner = dateHeaderRegex.matchEntire(trimmed)?.groupValues?.get(1)?.trim() ?: return null
        isoDatePrefixRegex.matchEntire(inner)?.let { m ->
            val date = parseFlexibleDate(m.groupValues[1]) ?: return null
            val title = m.groupValues[2].trim().trimStart('#').trim()
            return date to title
        }
        monthNameDateRegex.matchEntire(inner)?.let { m ->
            val date = parseFlexibleDate(m.groupValues[1]) ?: return null
            val title = m.groupValues[2].trim()
            return date to title
        }
        return null
    }

    // -------------------------------------------------------------------------
    // RFC-4180 CSV Parser & HTML-to-Text Converter (Zero Third-Party Libs)
    // -------------------------------------------------------------------------

    internal fun parseCsv(input: String): List<List<String>> {
        val text = stripBom(input).replace("\r\n", "\n").replace("\r", "\n")
        if (text.isEmpty()) return emptyList()

        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length

        while (i < n) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> if (field.isEmpty()) inQuotes = true else field.append(ch)
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        if (i + 1 < n && text[i + 1] == '\n') i++
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }

        // Remove trailing empty row caused by final newline
        while (rows.isNotEmpty() && rows.last().size == 1 && rows.last().first().isEmpty()) {
            rows.removeAt(rows.lastIndex)
        }
        return rows
    }

    internal fun stripHtmlToText(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        var text = rawHtml
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(scriptStyleRegex, "")
            .replace(brTagRegex, "\n")
            .replace(liOpenRegex, "• ")
            .replace(doubleBreakCloseRegex, "\n\n")
            .replace(singleBreakCloseRegex, "\n")
            .replace(htmlTagRegex, "")
        text = decodeHtmlEntities(text)
        return text
            .split("\n")
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var out = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        out = numericEntityRegex.replace(out) { match ->
            val token = match.groupValues[1]
            val codePoint = if (token.startsWith("x", ignoreCase = true)) {
                token.substring(1).toIntOrNull(16)
            } else {
                token.toIntOrNull(10)
            }
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Mood, Tag, Date & Duplicate Helpers
    // -------------------------------------------------------------------------

    internal fun mapMoodLabel(raw: String): Int {
        val norm = raw.trim().lowercase(Locale.ROOT)
        if (norm.isEmpty()) return 3
        norm.toIntOrNull()?.let { if (it in 1..5) return it }
        norm.toDoubleOrNull()?.let { d -> if (d.isFinite() && d in 1.0..5.0) return Math.round(d).toInt() }
        return when {
            norm in setOf("rad", "great", "amazing", "awesome", "ecstatic", "fantastic", "super", "excellent", "wonderful", "elated") -> 5
            norm in setOf("good", "happy", "nice", "fine", "well", "pleasant", "cheerful", "calm", "relaxed", "grateful", "content") -> 4
            norm in setOf("meh", "okay", "ok", "neutral", "average", "so-so", "soso", "tired", "bored") -> 3
            norm in setOf("bad", "down", "sad", "stressed", "anxious", "angry", "annoyed", "upset", "frustrated", "worried") -> 2
            norm in setOf("awful", "horrible", "terrible", "depressed", "miserable", "worst", "devastated", "furious") -> 1
            norm.contains("rad") || norm.contains("great") || norm.contains("amazing") -> 5
            norm.contains("good") || norm.contains("happy") -> 4
            norm.contains("awful") || norm.contains("terrible") || norm.contains("horrible") -> 1
            norm.contains("bad") || norm.contains("sad") -> 2
            else -> 3
        }
    }

    private fun mapMoodValue(value: Any?): Int = when (value) {
        is Number -> value.toInt().coerceIn(1, 5)
        is String -> mapMoodLabel(value)
        else -> 3
    }

    internal fun normalizeTextForDedup(text: String): String =
        text.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")

    /**
     * Returns indices inside [records] that duplicate an entry in [existingEntries]
     * (or an earlier record in the same import batch).
     */
    fun findDuplicateIndices(
        records: List<ImportedDiaryRecord>,
        existingEntries: List<DiaryEntry>
    ): Set<Int> {
        val seenTextKeys = HashSet<String>()
        val seenBlankByDate = HashMap<String, MutableList<Long>>()

        existingEntries.forEach { entry ->
            val norm = normalizeTextForDedup(entry.note)
            if (norm.isNotEmpty()) {
                seenTextKeys.add("${entry.date}|$norm")
            } else {
                seenBlankByDate.getOrPut(entry.date) { mutableListOf() }.add(entry.createdAt)
            }
        }

        val duplicateIndices = LinkedHashSet<Int>()
        records.forEachIndexed { index, record ->
            val norm = normalizeTextForDedup(record.combinedNote())
            if (norm.isNotEmpty()) {
                val key = "${record.date}|$norm"
                if (!seenTextKeys.add(key)) {
                    duplicateIndices.add(index)
                }
            } else {
                val timestamps = seenBlankByDate.getOrPut(record.date) { mutableListOf() }
                if (timestamps.any { abs(it - record.createdAt) < BLANK_DEDUP_WINDOW_MS }) {
                    duplicateIndices.add(index)
                } else {
                    timestamps.add(record.createdAt)
                }
            }
        }
        return duplicateIndices
    }

    private fun buildPreview(
        detectedSource: ExternalImportSource,
        fileName: String,
        records: List<ImportedDiaryRecord>,
        availablePhotos: Map<String, File>,
        availableAudio: Map<String, File>,
        existingEntries: List<DiaryEntry>
    ): ExternalImportPreview {
        val sortedDates = records.map { it.date }.sorted()
        val duplicateIndices = findDuplicateIndices(records, existingEntries)
        val photoCount = records.sumOf { rec ->
            rec.photoRefs.count { it in availablePhotos }.coerceAtMost(MediaFileUtils.MAX_PHOTOS_PER_ENTRY)
        }
        val audioCount = records.count { rec ->
            rec.audioRef != null && rec.audioRef in availableAudio
        }
        return ExternalImportPreview(
            detectedSource = detectedSource,
            fileName = fileName,
            records = records,
            earliestDate = sortedDates.firstOrNull(),
            latestDate = sortedDates.lastOrNull(),
            photoCount = photoCount,
            audioCount = audioCount,
            duplicateIndices = duplicateIndices
        )
    }

    // -------------------------------------------------------------------------
    // Format Detection & Small Helpers
    // -------------------------------------------------------------------------

    private fun looksLikeDaylioCsv(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull()?.lowercase(Locale.ROOT) ?: return false
        return firstLine.contains("full_date") &&
            (firstLine.contains("mood") || firstLine.contains("activities") || firstLine.contains("note_title"))
    }

    private fun looksLikeGenericCsv(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull()?.trim() ?: return false
        if (!firstLine.contains(',')) return false
        val cols = parseCsv(firstLine).firstOrNull()?.map { it.trim().lowercase(Locale.ROOT) } ?: return false
        return cols.any { it in setOf("date", "full_date", "created_at", "timestamp", "day") } &&
            cols.any { it in setOf("content", "note", "text", "body", "entry", "title", "heading", "mood") }
    }

    private fun isDayOneJson(raw: String): Boolean {
        val trimmed = stripBom(raw).trim()
        if (!trimmed.startsWith("{")) return false
        val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
        val entries = obj.optJSONArray("entries") ?: return false
        if (entries.length() == 0) return obj.has("metadata")
        val first = entries.optJSONObject(0) ?: return false
        return first.has("creationDate") || first.has("richText") || (first.has("uuid") && first.has("text"))
    }

    private fun isJourneyJson(raw: String): Boolean {
        val trimmed = stripBom(raw).trim()
        val obj = when {
            trimmed.startsWith("{") -> runCatching { JSONObject(trimmed) }.getOrNull()
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed).optJSONObject(0) }.getOrNull()
            else -> null
        } ?: return false
        return obj.has("date_journal") || (obj.optJSONArray("entries")?.optJSONObject(0)?.has("date_journal") == true)
    }

    private fun isDiariumJson(raw: String): Boolean {
        val trimmed = stripBom(raw).trim()
        val first = when {
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed).optJSONObject(0) }.getOrNull()
            trimmed.startsWith("{") -> {
                val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
                root.optJSONArray("entries")?.optJSONObject(0)
                    ?: root.optJSONArray("items")?.optJSONObject(0)
                    ?: root.optJSONArray("days")?.optJSONObject(0)
                    ?: root
            }
            else -> null
        } ?: return false
        return first.has("date") && (first.has("heading") || first.has("rating") || htmlLikeRegex.containsMatchIn(first.optString("text")))
    }

    private fun parseJsonTags(raw: Any?): List<String> {
        val out = LinkedHashSet<String>()
        when (raw) {
            is JSONArray -> {
                for (i in 0 until raw.length()) {
                    val token = raw.optString(i)
                    TagUtils.normalizeTag(token)?.let(out::add)
                }
            }
            is String -> out.addAll(splitTags(raw, preferPipe = false))
        }
        return out.toList()
    }

    private fun splitTags(raw: String, preferPipe: Boolean): List<String> {
        if (raw.isBlank()) return emptyList()
        val delimiters = when {
            raw.contains('|') -> charArrayOf('|')
            raw.contains(';') -> charArrayOf(';')
            preferPipe -> charArrayOf('|', ',')
            else -> charArrayOf(',')
        }
        val out = LinkedHashSet<String>()
        raw.split(*delimiters).forEach { token ->
            TagUtils.normalizeTag(token)?.let(out::add)
        }
        return out.toList()
    }

    private fun parseFlexibleDate(raw: String): LocalDate? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.length >= 10 && cleaned[4] == '-' && cleaned[7] == '-') {
            runCatching { LocalDate.parse(cleaned.substring(0, 10)) }.getOrNull()?.let { return it }
        }
        for (fmt in dateFormatters) {
            try {
                return LocalDate.parse(cleaned, fmt)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    private fun parseFlexibleTime(raw: String): LocalTime? {
        val cleaned = raw.trim().uppercase(Locale.ENGLISH)
        if (cleaned.isEmpty()) return null
        for (fmt in timeFormatters) {
            try {
                return LocalTime.parse(cleaned, fmt)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    private fun parseTimestampToDateAndEpoch(raw: String, zoneId: ZoneId): Pair<LocalDate, Long>? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        runCatching { Instant.parse(cleaned) }.getOrNull()?.let { instant ->
            return instant.atZone(zoneId).toLocalDate() to instant.toEpochMilli()
        }
        runCatching { OffsetDateTime.parse(cleaned) }.getOrNull()?.let { odt ->
            return odt.atZoneSameInstant(zoneId).toLocalDate() to odt.toInstant().toEpochMilli()
        }
        runCatching { ZonedDateTime.parse(cleaned) }.getOrNull()?.let { zdt ->
            return zdt.withZoneSameInstant(zoneId).toLocalDate() to zdt.toInstant().toEpochMilli()
        }
        runCatching { LocalDateTime.parse(cleaned) }.getOrNull()?.let { ldt ->
            return ldt.toLocalDate() to ldt.atZone(zoneId).toInstant().toEpochMilli()
        }
        // Space-separated "yyyy-MM-dd HH:mm:ss"
        if (cleaned.contains(' ') && cleaned.length >= 16) {
            runCatching { LocalDateTime.parse(cleaned.replace(' ', 'T')) }.getOrNull()?.let { ldt ->
                return ldt.toLocalDate() to ldt.atZone(zoneId).toInstant().toEpochMilli()
            }
        }
        return null
    }

    private fun parseEpochOrStringDate(raw: Any?, zoneId: ZoneId): Pair<LocalDate, Long>? {
        if (raw == null) return null
        if (raw is Number) {
            val v = raw.toDouble()
            if (!v.isFinite() || v <= 0.0) return null
            val millis = if (v < 10_000_000_000.0) (v * 1000.0).toLong() else v.toLong()
            val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
            return date to millis
        }
        val str = raw.toString().trim()
        str.toLongOrNull()?.let { num ->
            val millis = if (num < 10_000_000_000L) num * 1000L else num
            return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate() to millis
        }
        return parseTimestampToDateAndEpoch(str, zoneId)
            ?: parseFlexibleDate(str)?.let { d ->
                d to d.atTime(LocalTime.NOON).atZone(zoneId).toInstant().toEpochMilli()
            }
    }

    private fun buildMediaLookupIndex(files: Map<String, File>): Map<String, File> {
        val index = LinkedHashMap<String, File>()
        files.forEach { (archivePath, file) ->
            val normalizedPath = archivePath.lowercase(Locale.ROOT)
            val baseName = archivePath.substringAfterLast('/').lowercase(Locale.ROOT)
            val stem = baseName.substringBeforeLast('.')
            index.putIfAbsent(normalizedPath, file)
            index.putIfAbsent(baseName, file)
            if (stem.isNotEmpty()) {
                index.putIfAbsent(stem, file)
            }
        }
        return index
    }

    private fun resolveMediaKey(rawRef: String, index: Map<String, File>): String? {
        val trimmed = rawRef.trim()
        if (trimmed.isEmpty()) return null
        val lowerFull = trimmed.replace('\\', '/').lowercase(Locale.ROOT)
        val lowerBase = lowerFull.substringAfterLast('/')
        val lowerStem = lowerBase.substringBeforeLast('.')
        return when {
            lowerFull in index -> lowerFull
            lowerBase in index -> lowerBase
            lowerStem.isNotEmpty() && lowerStem in index -> lowerStem
            else -> null
        }
    }

    private fun stripBom(input: String): String =
        if (input.isNotEmpty() && input[0] == UTF8_BOM) input.substring(1) else input

    private fun hasZipMagic(input: InputStream): Boolean {
        if (!input.markSupported()) return false
        input.mark(4)
        val header = ByteArray(4)
        var read = 0
        while (read < 4) {
            val r = input.read(header, read, 4 - read)
            if (r <= 0) break
            read += r
        }
        input.reset()
        return read >= 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            ((header[2] == 0x03.toByte() && header[3] == 0x04.toByte()) ||
                (header[2] == 0x05.toByte() && header[3] == 0x06.toByte()) ||
                (header[2] == 0x07.toByte() && header[3] == 0x08.toByte()))
    }

    internal fun validateZipEntryPath(rawName: String): String {
        if (rawName.isBlank() ||
            rawName.startsWith("/") ||
            rawName.contains("\\") ||
            rawName.contains("\u0000") ||
            windowsDrivePrefixRegex.containsMatchIn(rawName) ||
            rawName.split("/").any { it == ".." }
        ) {
            throw IllegalArgumentException("Unsafe path in archive rejected: $rawName")
        }
        return rawName
    }

    private fun shouldIgnoreArchiveEntry(entryName: String): Boolean {
        val base = entryName.substringAfterLast('/')
        return entryName.startsWith("__MACOSX/") || base == ".DS_Store" || base.startsWith("._")
    }

    private fun ensureWithinTotalLimit(totalBytes: Long) {
        if (totalBytes > MAX_ZIP_TOTAL_BYTES) {
            throw IllegalArgumentException("Archive exceeds maximum safe uncompressed size.")
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Import file exceeds maximum allowed size.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyBoundedToFile(input: InputStream, dest: File, maxBytes: Long): Long {
        var total = 0L
        FileOutputStream(dest).use { out ->
            val buffer = ByteArray(IO_BUFFER_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Media file in archive exceeds maximum allowed size.")
                }
                out.write(buffer, 0, read)
            }
            out.flush()
        }
        return total
    }
}
