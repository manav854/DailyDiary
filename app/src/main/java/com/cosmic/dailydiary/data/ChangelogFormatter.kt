package com.cosmic.dailydiary.data

import androidx.annotation.Keep

@Keep
data class ChangelogSpan(
    val text: String,
    val isBold: Boolean = false
)

@Keep
sealed class ChangelogBlock {
    @Keep
    data class Heading(val text: String, val level: Int = 3) : ChangelogBlock()

    @Keep
    data class Bullet(val text: String) : ChangelogBlock()

    @Keep
    data class Paragraph(val text: String) : ChangelogBlock()
}

/**
 * Pure-JVM lightweight Markdown formatter for GitHub Release notes and embedded
 * "What's New" highlights (headings, bullets, bold spans) with zero third-party deps.
 */
object ChangelogFormatter {
    const val DEFAULT_FALLBACK_NOTES = "Bug fixes and improvements."

    const val CURRENT_VERSION_NOTES: String = """
### Improvements
- **Glass Lighting & Specular Borders**: Frosted-glass Bento cards and pills now feature delicate `1.dp` vertical gradient borders tuned for dark and light themes.
- **Ambient Mood Wash**: Soft top background glow on Today crossfades smoothly to match your selected mood color.
- **Tactile Micro-Animations & Tabular Numerals**: Added snappy spring press feedback on mood orbs, pills, and primary buttons, smooth collapsible card resizing, and `tnum` alignment for live timers, streaks, stats, and calendar digits.
- **Floating Dock Fade Scrim**: Scrolling cards now glide softly behind a non-interactive gradient scrim beneath the bottom navigation bar.
- **Polished Empty States**: Refreshed empty views across Calendar, Search/Filters, Trash Bin, Goals, and Stats with tinted circular icon badges and clear actions.
"""

    private val compareLineRegex = Regex(
        """^\s*\*{0,2}Full\s+Changelog\*{0,2}\s*:?\s*https?://github\.com/\S+\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val rawCompareUrlRegex = Regex(
        """https?://github\.com/[^\s)]+/compare/[^\s)]+""",
        RegexOption.IGNORE_CASE
    )
    private val signedCertFooterRegex = Regex(
        """^\s*Signed with persistent certificate SHA-256:.*$""",
        RegexOption.IGNORE_CASE
    )
    private val prAttributionRegex = Regex(
        """\s+by\s+@[\w-]+\s+in\s+https?://github\.com/[^\s)]+/pull/\d+\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val trailingCommitHashRegex = Regex("""\s*\(`?[0-9a-f]{7,40}`?\)\s*$""")
    private val markdownLinkRegex = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)""")
    private val headingRegex = Regex("""^\s*(#{1,6})\s+(.+?)\s*$""")
    private val bulletRegex = Regex("""^\s*[-*•]\s+(.+?)\s*$""")
    private val horizontalRuleRegex = Regex("""^\s*[-*_]{3,}\s*$""")

    /**
     * Normalizes line endings, strips raw GitHub comparison URLs / cert footers / PR links,
     * and falls back to [DEFAULT_FALLBACK_NOTES] when empty.
     */
    fun cleanReleaseNotes(raw: String?): String {
        if (raw.isNullOrBlank()) return DEFAULT_FALLBACK_NOTES

        val normalized = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")

        val cleanedLines = mutableListOf<String>()
        for (rawLine in normalized) {
            val trimmed = rawLine.trim()
            if (compareLineRegex.matches(trimmed)) continue
            if (signedCertFooterRegex.matches(trimmed)) continue
            if (horizontalRuleRegex.matches(trimmed)) continue
            if (trimmed.replace(Regex("""^#{1,6}\s+"""), "").equals("What's Changed", ignoreCase = true)) {
                cleanedLines.add("### Changes")
                continue
            }

            var line = rawLine
                .replace(prAttributionRegex, "")
                .replace(rawCompareUrlRegex, "")
                .replace(markdownLinkRegex) { match ->
                    val label = match.groupValues[1].trim()
                    if (label.startsWith("http://") || label.startsWith("https://")) "" else label
                }
                .replace(trailingCommitHashRegex, "")
                .replace("`", "")
                .trimEnd()

            // Remove orphan trailing bullets left after stripping raw compare URLs
            val cleanedTrim = line.trim()
            if (cleanedTrim.isEmpty()) {
                if (cleanedLines.isNotEmpty() && cleanedLines.last().isNotEmpty()) {
                    cleanedLines.add("")
                }
                continue
            }
            if (cleanedTrim == "-" || cleanedTrim == "*" || cleanedTrim == "•") continue
            line = cleanedTrim
            cleanedLines.add(line)
        }

        while (cleanedLines.isNotEmpty() && cleanedLines.last().isEmpty()) {
            cleanedLines.removeAt(cleanedLines.lastIndex)
        }
        while (cleanedLines.isNotEmpty() && cleanedLines.first().isEmpty()) {
            cleanedLines.removeAt(0)
        }

        // Collapse leading/trailing empty headings with no body beneath them
        val result = cleanedLines.joinToString("\n").trim()
        return result.ifEmpty { DEFAULT_FALLBACK_NOTES }
    }

    /**
     * Parses cleaned release notes into structured headings, bullet items, and paragraphs.
     */
    fun parseBlocks(raw: String?): List<ChangelogBlock> {
        val cleaned = cleanReleaseNotes(raw)
        val blocks = mutableListOf<ChangelogBlock>()

        for (line in cleaned.split("\n")) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 6)
                val title = headingMatch.groupValues[2].trim().trimEnd('#').trim()
                if (title.isNotEmpty()) {
                    blocks.add(ChangelogBlock.Heading(title, level))
                }
                continue
            }

            val bulletMatch = bulletRegex.matchEntire(trimmed)
            if (bulletMatch != null) {
                val item = bulletMatch.groupValues[1].trim()
                if (item.isNotEmpty()) {
                    blocks.add(ChangelogBlock.Bullet(item))
                }
                continue
            }

            blocks.add(ChangelogBlock.Paragraph(trimmed))
        }

        return blocks.ifEmpty { listOf(ChangelogBlock.Paragraph(DEFAULT_FALLBACK_NOTES)) }
    }

    /**
     * Splits a line containing `**bold**` markers into styled [ChangelogSpan] chunks.
     * Unclosed `**` markers are kept safely as literal text.
     */
    fun parseBoldSpans(text: String): List<ChangelogSpan> {
        if (text.isEmpty()) return emptyList()
        if (!text.contains("**")) return listOf(ChangelogSpan(text, isBold = false))

        val spans = mutableListOf<ChangelogSpan>()
        var cursor = 0
        while (cursor < text.length) {
            val openIdx = text.indexOf("**", cursor)
            if (openIdx < 0) {
                val tail = text.substring(cursor)
                if (tail.isNotEmpty()) spans.add(ChangelogSpan(tail, isBold = false))
                break
            }
            val closeIdx = text.indexOf("**", openIdx + 2)
            if (closeIdx < 0) {
                val tail = text.substring(cursor)
                if (tail.isNotEmpty()) spans.add(ChangelogSpan(tail, isBold = false))
                break
            }
            if (openIdx > cursor) {
                spans.add(ChangelogSpan(text.substring(cursor, openIdx), isBold = false))
            }
            val boldText = text.substring(openIdx + 2, closeIdx)
            if (boldText.isNotEmpty()) {
                spans.add(ChangelogSpan(boldText, isBold = true))
            }
            cursor = closeIdx + 2
        }

        return spans.ifEmpty { listOf(ChangelogSpan(text, isBold = false)) }
    }
}
