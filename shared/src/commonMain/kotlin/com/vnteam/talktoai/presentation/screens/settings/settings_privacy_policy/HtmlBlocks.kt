package com.vnteam.talktoai.presentation.screens.settings.settings_privacy_policy

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

sealed interface HtmlBlock {
    data class Heading(val text: AnnotatedString) : HtmlBlock
    data class Paragraph(val text: AnnotatedString) : HtmlBlock
    data class ListItem(val marker: String, val text: AnnotatedString) : HtmlBlock
}

private val tagRegex = Regex("<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>")
private val hrefRegex = Regex("href\\s*=\\s*\\\\*[\"']([^\"'\\\\]*)", RegexOption.IGNORE_CASE)
private val entityRegex = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
private val whitespaceRegex = Regex("[ \\t\\r\\n\\u00A0]+")
private val ignoredContentRegexes = listOf(
    Regex("<!--[\\s\\S]*?-->"),
    Regex("<head[^>]*>[\\s\\S]*?</head>", RegexOption.IGNORE_CASE),
    Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE),
    Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE),
)
private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val blockTags = setOf("p", "div", "section", "article", "blockquote", "tr") + headingTags
private val namedEntities = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
    "ndash" to "–",
    "mdash" to "—",
    "laquo" to "«",
    "raquo" to "»",
    "copy" to "©",
    "hellip" to "…",
)

fun parseHtmlBlocks(html: String, linkStyles: TextLinkStyles? = null): List<HtmlBlock> {
    var source = html.replace("<![CDATA[", "").replace("]]>", "")
    ignoredContentRegexes.forEach { source = source.replace(it, "") }
    val parser = HtmlBlockParser(linkStyles)
    var cursor = 0
    for (match in tagRegex.findAll(source)) {
        parser.appendText(source.substring(cursor, match.range.first))
        parser.handleTag(
            isClosing = match.groupValues[1].isNotEmpty(),
            name = match.groupValues[2].lowercase(),
            attributes = match.groupValues[3]
        )
        cursor = match.range.last + 1
    }
    parser.appendText(source.substring(cursor))
    return parser.finish()
}

private class HtmlBlockParser(private val linkStyles: TextLinkStyles?) {

    private val blocks = mutableListOf<HtmlBlock>()
    private var builder = AnnotatedString.Builder()
    private var lastChar: Char? = null
    private var visibleChars = 0
    private var boldChars = 0
    private var boldDepth = 0
    private var italicDepth = 0
    private var underlineDepth = 0
    private var headingDepth = 0
    private var linkUrl: String? = null
    private val listStack = mutableListOf<ListState>()
    private var pendingMarker: String? = null

    private class ListState(val ordered: Boolean, var counter: Int = 0)

    fun appendText(raw: String) {
        if (raw.isEmpty()) return
        var text = whitespaceRegex.replace(decodeEntities(raw), " ")
        if (text.startsWith(' ') && (lastChar == null || lastChar == ' ' || lastChar == '\n')) {
            text = text.trimStart(' ')
        }
        if (text.isEmpty()) return
        val style = currentStyle()
        val url = linkUrl
        when {
            url != null -> builder.withLink(LinkAnnotation.Url(url, linkStyles)) {
                this.appendStyled(text, style)
            }

            else -> builder.appendStyled(text, style)
        }
        lastChar = text.last()
        val visible = text.count { !it.isWhitespace() }
        visibleChars += visible
        if (boldDepth > 0) boldChars += visible
    }

    fun handleTag(isClosing: Boolean, name: String, attributes: String) {
        when (name) {
            "br" -> if (!isClosing) appendLineBreak()
            "strong", "b" -> boldDepth = (boldDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
            "em", "i" -> italicDepth = (italicDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
            "u" -> underlineDepth = (underlineDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
            "a" -> linkUrl = if (isClosing) null else extractUrl(attributes)
            "ul", "ol" -> {
                flush()
                if (isClosing) {
                    listStack.removeLastOrNull()
                } else {
                    listStack.add(ListState(ordered = name == "ol"))
                }
            }

            "li" -> {
                flush()
                if (!isClosing) {
                    val list = listStack.lastOrNull()
                    pendingMarker = when {
                        list == null -> BULLET
                        list.ordered -> "${++list.counter}."
                        else -> BULLET
                    }
                }
            }

            in headingTags -> {
                flush()
                headingDepth = (headingDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
            }

            in blockTags -> flush()
        }
    }

    fun finish(): List<HtmlBlock> {
        flush()
        return blocks
    }

    private fun appendLineBreak() {
        if (lastChar == null) return
        builder.append("\n")
        lastChar = '\n'
    }

    private fun flush() {
        var text = builder.toAnnotatedString()
        while (text.isNotEmpty() && (text.last() == ' ' || text.last() == '\n')) {
            text = text.subSequence(0, text.length - 1)
        }
        if (text.isNotEmpty()) {
            val marker = pendingMarker
            val isFullyBold = visibleChars > 0 && boldChars == visibleChars
            blocks += when {
                marker != null -> HtmlBlock.ListItem(marker, text)
                headingDepth > 0 || isFullyBold -> HtmlBlock.Heading(text)
                else -> HtmlBlock.Paragraph(text)
            }
        }
        builder = AnnotatedString.Builder()
        lastChar = null
        visibleChars = 0
        boldChars = 0
        pendingMarker = null
    }

    private fun currentStyle(): SpanStyle = SpanStyle(
        fontWeight = if (boldDepth > 0) FontWeight.Bold else null,
        fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
        textDecoration = if (underlineDepth > 0) TextDecoration.Underline else null,
    )

    private fun AnnotatedString.Builder.appendStyled(text: String, style: SpanStyle) {
        if (style == SpanStyle()) append(text) else withStyle(style) { append(text) }
    }

    private fun extractUrl(attributes: String): String? =
        hrefRegex.find(attributes)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

    private fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        return entityRegex.replace(text) { match ->
            val value = match.groupValues[1]
            when {
                value.startsWith("#x") || value.startsWith("#X") ->
                    codePointToString(value.substring(2).toIntOrNull(16))

                value.startsWith("#") -> codePointToString(value.substring(1).toIntOrNull())
                else -> namedEntities[value] ?: ""
            }
        }
    }

    private fun codePointToString(code: Int?): String =
        if (code != null && code in 1..0xFFFF) code.toChar().toString() else ""

    private companion object {
        const val BULLET = "•"
    }
}
