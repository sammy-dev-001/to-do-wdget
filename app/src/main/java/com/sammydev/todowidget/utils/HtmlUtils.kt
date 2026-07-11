package com.sammydev.todowidget.utils

/**
 * Utility extensions for HTML processing.
 */

/**
 * Strips HTML tags and standard unescapes to produce plain text from a rich-text HTML string.
 */
fun String.stripHtml(): String = this
    .replace(Regex("<[^>]*>"), "")
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&amp;", "&")
    .trim()
