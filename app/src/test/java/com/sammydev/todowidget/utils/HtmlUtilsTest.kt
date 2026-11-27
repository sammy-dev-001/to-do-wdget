package com.sammydev.todowidget.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlUtilsTest {

    @Test
    fun `stripHtml preserves paragraph breaks and decodes entities`() {
        val html = "<p>First &amp; line</p><p>Second &lt;line&gt; &quot;quoted&quot; &#39;ok&#39;</p>"
        assertEquals("First & line\nSecond <line> \"quoted\" 'ok'", html.stripHtml())
    }

    @Test
    fun `stripHtml preserves list item line breaks`() {
        val html = "<ul><li>One</li><li>Two</li></ul>"
        assertEquals("One\nTwo", html.stripHtml())
    }

    @Test
    fun `stripHtml returns blank for empty formatting tags`() {
        val html = "<p><br></p>"
        assertEquals("", html.stripHtml())
    }
}
