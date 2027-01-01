package com.cosmic.dailydiary.data

import java.util.Locale

/**
 * Pure-JVM helper for normalizing, extracting, merging, and aggregating `#tags` on diary entries.
 */
object TagUtils {
    const val MAX_TAG_LENGTH = 24

    /** Quick-pick starter tags shown in the composer alongside user's existing tags. */
    val defaultSuggestions: List<String> = listOf(
        "gratitude",
        "wins",
        "ideas",
        "health",
        "family",
        "travel",
        "mindful",
        "learning"
    )

    // Avoid matching URL fragments (/foo#bar), HTML entities (&#123;), or markdown headings (##)
    private val hashtagRegex = Regex("(?:^|[^\\p{L}\\p{N}_/&#])#([\\p{L}\\p{N}_][\\p{L}\\p{N}_-]{0,23})")
    private val allowedCharRegex = Regex("[^\\p{L}\\p{N}_-]")

    /**
     * Normalizes a single tag token: removes leading `#`, lowercases, strips invalid punctuation,
     * and truncates to [MAX_TAG_LENGTH]. Returns `null` if nothing valid remains.
     */
    fun normalizeTag(raw: String): String? {
        val trimmed = raw.trim().trimStart('#').trim()
        if (trimmed.isEmpty()) return null
        val cleaned = trimmed
            .replace(Regex("\\s+"), "-")
            .replace(allowedCharRegex, "")
            .trim('-')
            .lowercase(Locale.ROOT)
        if (cleaned.isEmpty()) return null
        return cleaned.take(MAX_TAG_LENGTH).trimEnd('-').takeIf { it.isNotEmpty() }
    }

    /** Extracts distinct normalized `#hashtags` from free-form journal text in order of appearance. */
    fun extractHashtagsFromText(text: String): List<String> {
        if (!text.contains('#')) return emptyList()
        val out = LinkedHashSet<String>()
        hashtagRegex.findAll(text).forEach { match ->
            val raw = match.groupValues.getOrNull(1) ?: return@forEach
            normalizeTag(raw)?.let(out::add)
        }
        return out.toList()
    }

    /** Parses a comma-separated tags column into distinct normalized tag names. */
    fun parseTagsCsv(csv: String): List<String> {
        if (csv.isBlank()) return emptyList()
        val out = LinkedHashSet<String>()
        csv.split(",").forEach { token ->
            normalizeTag(token)?.let(out::add)
        }
        return out.toList()
    }

    /** Serializes tags into a normalized comma-separated string suitable for Room storage. */
    fun formatTagsCsv(tags: Collection<String>): String {
        val out = LinkedHashSet<String>()
        tags.forEach { raw ->
            normalizeTag(raw)?.let(out::add)
        }
        return out.joinToString(",")
    }

    /** Combines explicit chip tags with `#hashtags` detected in [noteText]. */
    fun mergeTags(explicitTags: Collection<String>, noteText: String): List<String> {
        val out = LinkedHashSet<String>()
        explicitTags.forEach { raw ->
            normalizeTag(raw)?.let(out::add)
        }
        extractHashtagsFromText(noteText).forEach(out::add)
        return out.toList()
    }

    fun formatTagChip(tag: String): String {
        val normalized = normalizeTag(tag) ?: return ""
        return "#$normalized"
    }

    /**
     * Collects all tags used across [entries], including legacy `#hashtags` present inside notes,
     * sorted by frequency descending then alphabetically.
     */
    fun collectTagCounts(entries: List<DiaryEntry>, limit: Int = 30): List<Pair<String, Int>> {
        if (entries.isEmpty()) return emptyList()
        val counts = HashMap<String, Int>()
        entries.forEach { entry ->
            mergeTags(entry.tags, entry.note).forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { it.key to it.value }
    }
}
