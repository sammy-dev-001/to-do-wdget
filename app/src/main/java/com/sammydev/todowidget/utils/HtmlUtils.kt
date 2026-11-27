package com.sammydev.todowidget.utils

/**
 * Utility extensions for HTML processing.
 */

private val BLOCK_BREAK_REGEX = Regex("(?i)</?(p|div|li|h[1-6]|blockquote)\\b[^>]*>|<br\\s*/?>")
private val HTML_TAG_REGEX = Regex("<[^>]*>")
private val MULTI_NEWLINE_REGEX = Regex("\\n{3,}")

/**
 * Strips HTML tags and unescapes common HTML entities to produce readable plain text
 * from a rich-text HTML string while preserving line breaks across blocks.
 */
fun String.stripHtml(): String = this
    .replace(BLOCK_BREAK_REGEX, "\n")
    .replace(HTML_TAG_REGEX, "")
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&amp;", "&")
    .lines()
    .joinToString("\n") { it.trimEnd() }
    .replace(MULTI_NEWLINE_REGEX, "\n\n")
    .trim()
