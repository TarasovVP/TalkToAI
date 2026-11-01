package com.vnteam.talktoai

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontWeight
import com.vnteam.talktoai.presentation.screens.settings.settings_privacy_policy.HtmlBlock
import com.vnteam.talktoai.presentation.screens.settings.settings_privacy_policy.parseHtmlBlocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HtmlBlocksTest {

    @Test
    fun paragraphsBecomeSeparateBlocks() {
        val blocks = parseHtmlBlocks("<p> First   paragraph. </p><p>Second</p>")
        assertEquals(2, blocks.size)
        assertEquals("First paragraph.", assertIs<HtmlBlock.Paragraph>(blocks[0]).text.text)
        assertEquals("Second", assertIs<HtmlBlock.Paragraph>(blocks[1]).text.text)
    }

    @Test
    fun headingTagsBecomeHeadings() {
        val blocks = parseHtmlBlocks("<h2>Title</h2><p>Body</p>")
        assertEquals("Title", assertIs<HtmlBlock.Heading>(blocks[0]).text.text)
        assertIs<HtmlBlock.Paragraph>(blocks[1])
    }

    @Test
    fun paragraphWithOnlyBoldTextIsHeading() {
        val blocks = parseHtmlBlocks("<p><strong>Information Collection</strong></p><p>Text</p>")
        assertEquals("Information Collection", assertIs<HtmlBlock.Heading>(blocks[0]).text.text)
        assertIs<HtmlBlock.Paragraph>(blocks[1])
    }

    @Test
    fun partiallyBoldParagraphStaysParagraphAndKeepsBoldSpan() {
        val blocks = parseHtmlBlocks("<p>Hello <strong>world</strong> again</p>")
        val paragraph = assertIs<HtmlBlock.Paragraph>(blocks.single())
        assertEquals("Hello world again", paragraph.text.text)
        val bold = paragraph.text.spanStyles.single()
        assertEquals(FontWeight.Bold, bold.item.fontWeight)
        assertEquals("world", paragraph.text.text.substring(bold.start, bold.end))
    }

    @Test
    fun unorderedListItemsGetBulletMarkers() {
        val blocks = parseHtmlBlocks("<ul><li>One</li><li>Two</li></ul>")
        assertEquals(2, blocks.size)
        val first = assertIs<HtmlBlock.ListItem>(blocks[0])
        assertEquals("•", first.marker)
        assertEquals("One", first.text.text)
        assertEquals("Two", assertIs<HtmlBlock.ListItem>(blocks[1]).text.text)
    }

    @Test
    fun orderedListItemsAreNumbered() {
        val blocks = parseHtmlBlocks("<ol><li>One</li><li>Two</li></ol>")
        assertEquals("1.", assertIs<HtmlBlock.ListItem>(blocks[0]).marker)
        assertEquals("2.", assertIs<HtmlBlock.ListItem>(blocks[1]).marker)
    }

    @Test
    fun linksWithHttpUrlsGetUrlAnnotations() {
        val blocks = parseHtmlBlocks("<p>See <a href=\"https://example.com/p\">policy</a>.</p>")
        val paragraph = assertIs<HtmlBlock.Paragraph>(blocks.single())
        val link = paragraph.text.getLinkAnnotations(0, paragraph.text.length).single()
        assertEquals("policy", paragraph.text.text.substring(link.start, link.end))
        assertEquals("https://example.com/p", assertIs<LinkAnnotation.Url>(link.item).url)
    }

    @Test
    fun linksWithEscapedQuotesAreParsed() {
        val blocks = parseHtmlBlocks("<p><a href=\\\"https://example.com\\\">x</a></p>")
        val paragraph = assertIs<HtmlBlock.Paragraph>(blocks.single())
        val link = paragraph.text.getLinkAnnotations(0, paragraph.text.length).single()
        assertEquals("https://example.com", assertIs<LinkAnnotation.Url>(link.item).url)
    }

    @Test
    fun linksWithNonHttpTargetsAreKeptAsPlainText() {
        val blocks = parseHtmlBlocks("<p><a href=\"javascript:alert(1)\">click</a></p>")
        val paragraph = assertIs<HtmlBlock.Paragraph>(blocks.single())
        assertEquals("click", paragraph.text.text)
        assertTrue(paragraph.text.getLinkAnnotations(0, paragraph.text.length).isEmpty())
    }

    @Test
    fun headStyleCdataAndCommentsAreDropped() {
        val html = "<![CDATA[<html><head><title>T</title><style>p{}</style></head>" +
                "<body><!-- note --><p>Body</p></body></html>]]>"
        val blocks = parseHtmlBlocks(html)
        assertEquals("Body", assertIs<HtmlBlock.Paragraph>(blocks.single()).text.text)
    }

    @Test
    fun entitiesAreDecoded() {
        val blocks = parseHtmlBlocks("<p>Tom &amp; Jerry &lt;3 &#65;&#x42; &unknown;</p>")
        assertEquals("Tom & Jerry <3 AB", assertIs<HtmlBlock.Paragraph>(blocks.single()).text.text)
    }

    @Test
    fun lineBreakInsideParagraphIsKept() {
        val blocks = parseHtmlBlocks("<p>Line one<br>Line two</p>")
        assertEquals("Line one\nLine two", assertIs<HtmlBlock.Paragraph>(blocks.single()).text.text)
    }

    @Test
    fun plainTextWithoutTagsBecomesSingleParagraph() {
        val blocks = parseHtmlBlocks("Just some text")
        assertEquals("Just some text", assertIs<HtmlBlock.Paragraph>(blocks.single()).text.text)
    }

    @Test
    fun blankInputGivesNoBlocks() {
        assertTrue(parseHtmlBlocks("   ").isEmpty())
        assertTrue(parseHtmlBlocks("").isEmpty())
    }
}
