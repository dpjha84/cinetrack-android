package com.example.util

import com.example.data.model.TitleReview

/** Turns TMDB community review text into readable text, and decides which reviews to show first. */
object ReviewText {

    private val entities = mapOf(
        "&amp;" to "&", "&quot;" to "\"", "&#39;" to "'", "&apos;" to "'",
        "&lt;" to "<", "&gt;" to ">", "&nbsp;" to " "
    )

    /**
     * Removes the HTML and Markdown that TMDB reviews often contain (tags, links, images, bold and
     * italic markers, headings, quotes) and keeps paragraphs separated by one blank line.
     */
    fun clean(raw: String): String {
        var t = raw.replace("\r\n", "\n").replace('\r', '\n')
        t = t.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("(?i)</p>"), "\n\n")
        t = t.replace(Regex("<[^>]+>"), "")
        entities.forEach { (k, v) -> t = t.replace(k, v) }
        t = t.replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")              // images
        t = t.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")           // [text](url) -> text
        t = t.replace(Regex("(\\*\\*|__)(.+?)\\1"), "$2")                // bold
        t = t.replace(Regex("(?<![\\w*])([*_])(?!\\s)(.+?)(?<!\\s)\\1(?![\\w*])"), "$2") // italic
        // [ \t] rather than \s, so these never swallow the blank line between paragraphs.
        t = t.replace(Regex("(?m)^[ \\t]{0,3}(#{1,6}|>)[ \\t]?"), "")          // headings, quotes
        t = t.replace(Regex("(?m)^[ \\t]*([-*_])[ \\t]*\\1[ \\t]*\\1[ \\t\\-*_]*$"), "") // horizontal rules
        val lines = t.lines().map { it.trim().replace(Regex("[ \\t]{2,}"), " ") }
        return lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** Paragraphs of cleaned text, for the full review. Line breaks inside a paragraph (lists, verse) are kept. */
    fun paragraphs(cleaned: String): List<String> =
        cleaned.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }

    /** One continuous block for a short preview, so blank lines don't use up the visible lines. */
    fun snippet(cleaned: String): String = cleaned.replace(Regex("\\s+"), " ").trim()

    /**
     * Reviews to show first: ones with the author's own score, then ones of a readable length
     * (neither a one-liner nor an essay), then the newest.
     */
    fun order(reviews: List<TitleReview>): List<TitleReview> =
        reviews.sortedWith(
            compareByDescending<TitleReview> { it.rating != null }
                .thenByDescending { it.text.length in 150..3000 }
                .thenByDescending { it.date }
        )

    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /** "2025-05-02" -> "May 2025"; empty when the date can't be read. */
    fun displayDate(isoDate: String): String {
        val parts = isoDate.take(10).split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return ""
        val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return ""
        return "${months[month - 1]} $year"
    }
}
