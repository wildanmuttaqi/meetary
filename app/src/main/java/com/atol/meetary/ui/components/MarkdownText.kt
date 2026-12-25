package com.atol.meetary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atol.meetary.ui.theme.MeetaryThemeTokens

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val text: String, val indentLevel: Int) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String, val indentLevel: Int) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock
    data object Divider : MarkdownBlock
}

object MarkdownParser {

    private val headingRegex = Regex("""^\s*(#{1,6})\s+(.*)$""")
    private val bulletRegex = Regex("""^(\s*)[-*+•]\s+(.*)$""")
    private val numberedRegex = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val quoteRegex = Regex("""^\s*>\s?(.*)$""")
    private val dividerRegex = Regex("""^\s*([-*_])\1{2,}\s*$""")
    private val tableSepRegex = Regex("""^\s*\|?(\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?\s*$""")

    fun parseBlocks(raw: String): List<MarkdownBlock> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return emptyList()

        val lines = normalized.lines()
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(paragraphBuffer.joinToString("\n").trim())
                paragraphBuffer.clear()
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                flushParagraph()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                if (i < lines.size) i++ // consume closing ```
                blocks += MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n"))
                continue
            }

            // Markdown table (header line + separator line)
            if (trimmed.contains("|") && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1])) {
                flushParagraph()
                val headers = splitTableRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (rowLine.isEmpty() || !rowLine.contains("|")) break
                    rows += splitTableRow(rowLine)
                    i++
                }
                if (headers.isNotEmpty()) {
                    blocks += MarkdownBlock.Table(headers, rows)
                }
                continue
            }

            // Horizontal divider
            if (dividerRegex.matches(line)) {
                flushParagraph()
                blocks += MarkdownBlock.Divider
                i++
                continue
            }

            // Heading
            val headingMatch = headingRegex.matchEntire(line)
            if (headingMatch != null) {
                flushParagraph()
                val level = headingMatch.groupValues[1].length.coerceIn(1, 4)
                val text = headingMatch.groupValues[2].trim()
                if (text.isNotEmpty()) {
                    blocks += MarkdownBlock.Heading(level, text)
                }
                i++
                continue
            }

            // Blockquote (group consecutive > lines)
            val quoteMatch = quoteRegex.matchEntire(line)
            if (quoteMatch != null) {
                flushParagraph()
                val quoteLines = mutableListOf(quoteMatch.groupValues[1].trim())
                i++
                while (i < lines.size) {
                    val nextQ = quoteRegex.matchEntire(lines[i]) ?: break
                    quoteLines += nextQ.groupValues[1].trim()
                    i++
                }
                blocks += MarkdownBlock.Quote(quoteLines.joinToString("\n").trim())
                continue
            }

            // Bullet list item
            val bulletMatch = bulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                val spaces = bulletMatch.groupValues[1].replace("\t", "  ").length
                val indentLevel = (spaces / 2).coerceIn(0, 3)
                blocks += MarkdownBlock.BulletItem(bulletMatch.groupValues[2].trim(), indentLevel)
                i++
                continue
            }

            // Numbered list item
            val numMatch = numberedRegex.matchEntire(line)
            if (numMatch != null) {
                flushParagraph()
                val spaces = numMatch.groupValues[1].replace("\t", "  ").length
                val indentLevel = (spaces / 2).coerceIn(0, 3)
                blocks += MarkdownBlock.NumberedItem(
                    number = "${numMatch.groupValues[2]}.",
                    text = numMatch.groupValues[3].trim(),
                    indentLevel = indentLevel
                )
                i++
                continue
            }

            paragraphBuffer += trimmed
            i++
        }

        flushParagraph()
        return blocks
    }

    private fun splitTableRow(line: String): List<String> {
        val stripped = line.trim().removePrefix("|").removeSuffix("|")
        return stripped.split("|").map { it.trim() }
    }

    fun buildInlineAnnotatedString(
        raw: String,
        codeBackground: Color,
        codeTextColor: Color,
        accentColor: Color,
        linkColor: Color
    ): AnnotatedString = buildAnnotatedString {
        appendInlineTokens(
            text = raw,
            codeBackground = codeBackground,
            codeTextColor = codeTextColor,
            accentColor = accentColor,
            linkColor = linkColor
        )
    }

    fun stripMarkdownToPlainText(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace("\r\n", "\n")
            .replace(Regex("""```[a-zA-Z0-9_-]*\n?"""), "")
            .replace("```", "")
            .lines()
            .joinToString("\n") { line ->
                line
                    .replace(Regex("""^\s*#{1,6}\s+"""), "")
                    .replace(Regex("""^\s*>\s?"""), "")
                    .replace(Regex("""^\s*[*+]\s+"""), "- ")
                    .replace(Regex("""\[([^\]]+)\]\(([^)]+)\)"""), "$1")
                    .replace(Regex("""\*\*\*(.+?)\*\*\*"""), "$1")
                    .replace(Regex("""\*\*(.+?)\*\*"""), "$1")
                    .replace(Regex("""__(.+?)__"""), "$1")
                    .replace(Regex("""~~(.+?)~~"""), "$1")
                    .replace(Regex("""(?<!\*)\*([^*\n]+?)\*(?!\*)"""), "$1")
                    .replace(Regex("""`([^`\n]+?)`"""), "$1")
            }
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun AnnotatedString.Builder.appendInlineTokens(
        text: String,
        codeBackground: Color,
        codeTextColor: Color,
        accentColor: Color,
        linkColor: Color
    ) {
        var idx = 0
        val len = text.length

        while (idx < len) {
            // 1. Inline code: `code`
            if (text[idx] == '`') {
                val end = text.indexOf('`', idx + 1)
                if (end > idx + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground,
                            color = codeTextColor,
                            fontSize = 13.sp
                        )
                    )
                    append(" ${text.substring(idx + 1, end)} ")
                    pop()
                    idx = end + 1
                    continue
                }
            }

            // 2. Bold + Italic: ***text***
            if (text.startsWith("***", idx)) {
                val end = text.indexOf("***", idx + 3)
                if (end > idx + 3) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    appendInlineTokens(
                        text.substring(idx + 3, end),
                        codeBackground,
                        codeTextColor,
                        accentColor,
                        linkColor
                    )
                    pop()
                    idx = end + 3
                    continue
                }
            }

            // 3. Bold: **text** or __text__
            if (text.startsWith("**", idx) || text.startsWith("__", idx)) {
                val marker = text.substring(idx, idx + 2)
                val end = text.indexOf(marker, idx + 2)
                if (end > idx + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    appendInlineTokens(
                        text.substring(idx + 2, end),
                        codeBackground,
                        codeTextColor,
                        accentColor,
                        linkColor
                    )
                    pop()
                    idx = end + 2
                    continue
                }
            }

            // 4. Strikethrough: ~~text~~
            if (text.startsWith("~~", idx)) {
                val end = text.indexOf("~~", idx + 2)
                if (end > idx + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    appendInlineTokens(
                        text.substring(idx + 2, end),
                        codeBackground,
                        codeTextColor,
                        accentColor,
                        linkColor
                    )
                    pop()
                    idx = end + 2
                    continue
                }
            }

            // 5. Markdown link: [label](url)
            if (text[idx] == '[') {
                val closeBracket = text.indexOf(']', idx + 1)
                if (closeBracket > idx + 1 && closeBracket + 1 < len && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(idx + 1, closeBracket)
                        pushStyle(
                            SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                        append(label)
                        pop()
                        idx = closeParen + 1
                        continue
                    }
                }
                // Highlight meeting timestamps like [04:00] or [01:12:05]
                if (closeBracket > idx + 1 && closeBracket - idx <= 10) {
                    val candidate = text.substring(idx + 1, closeBracket)
                    if (candidate.matches(Regex("""\d{1,2}:\d{2}(:\d{2})?"""))) {
                        pushStyle(
                            SpanStyle(
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                        append("[$candidate]")
                        pop()
                        idx = closeBracket + 1
                        continue
                    }
                }
            }

            // 6. Italic: *text* (not followed by space at open)
            if (text[idx] == '*' && idx + 1 < len && !text[idx + 1].isWhitespace()) {
                val end = text.indexOf('*', idx + 1)
                if (end > idx + 1 && !text[end - 1].isWhitespace()) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendInlineTokens(
                        text.substring(idx + 1, end),
                        codeBackground,
                        codeTextColor,
                        accentColor,
                        linkColor
                    )
                    pop()
                    idx = end + 1
                    continue
                }
            }

            // 7. Italic: _text_ (word-boundary safe so snake_case is preserved)
            if (text[idx] == '_' &&
                (idx == 0 || !text[idx - 1].isLetterOrDigit()) &&
                idx + 1 < len && !text[idx + 1].isWhitespace()
            ) {
                val end = text.indexOf('_', idx + 1)
                val validClose = end > idx + 1 &&
                    !text[end - 1].isWhitespace() &&
                    (end + 1 == len || !text[end + 1].isLetterOrDigit())
                if (validClose) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendInlineTokens(
                        text.substring(idx + 1, end),
                        codeBackground,
                        codeTextColor,
                        accentColor,
                        linkColor
                    )
                    pop()
                    idx = end + 1
                    continue
                }
            }

            append(text[idx])
            idx++
        }
    }
}

@Composable
fun MarkdownInlineText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MeetaryThemeTokens.colors.ink,
    textDecoration: TextDecoration? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val colors = MeetaryThemeTokens.colors
    val cleanedForInline = remember(text) {
        text.trim()
            .replace(Regex("""^\s*#{1,6}\s+"""), "")
            .replace(Regex("""^\s*[-*+]\s+"""), "")
    }
    val annotated = remember(cleanedForInline, colors.isDark) {
        MarkdownParser.buildInlineAnnotatedString(
            raw = cleanedForInline,
            codeBackground = colors.sheetTinted,
            codeTextColor = colors.terracotta,
            accentColor = colors.terracotta,
            linkColor = colors.slateInk
        )
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        color = color,
        textDecoration = textDecoration,
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    bodyColor: Color = MeetaryThemeTokens.colors.ink,
    blockSpacing: Dp = 8.dp
) {
    val colors = MeetaryThemeTokens.colors
    val blocks = remember(markdown) { MarkdownParser.parseBlocks(markdown) }

    if (blocks.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(blockSpacing)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    val topPad = if (block.level <= 2) 4.dp else 2.dp
                    MarkdownInlineText(
                        text = block.text,
                        style = headingStyle,
                        color = colors.ink,
                        modifier = Modifier.padding(top = topPad)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    MarkdownInlineText(
                        text = block.text,
                        style = bodyStyle,
                        color = bodyColor
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    val indentPad = (block.indentLevel * 16).dp
                    val bulletGlyph = if (block.indentLevel == 0) "•" else "◦"
                    val bulletColor = if (block.indentLevel == 0) colors.terracotta else colors.slateInk
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = indentPad),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = bulletGlyph,
                            style = bodyStyle.copy(fontWeight = FontWeight.Bold),
                            color = bulletColor,
                            modifier = Modifier.width(16.dp)
                        )
                        MarkdownInlineText(
                            text = block.text,
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.NumberedItem -> {
                    val indentPad = (block.indentLevel * 16).dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = indentPad),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.number,
                            style = bodyStyle.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = colors.slateInk,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        MarkdownInlineText(
                            text = block.text,
                            style = bodyStyle,
                            color = bodyColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Surface(
                        color = colors.sheetTinted,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .background(colors.terracotta)
                            )
                            MarkdownInlineText(
                                text = block.text,
                                style = bodyStyle.copy(fontStyle = FontStyle.Italic),
                                color = colors.inkMuted,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        color = colors.sheetTinted,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.rule),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 19.sp
                                ),
                                color = colors.ink,
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                is MarkdownBlock.Table -> {
                    val colCount = maxOf(
                        block.headers.size,
                        block.rows.maxOfOrNull { it.size } ?: 0
                    ).coerceAtLeast(1)
                    Surface(
                        color = colors.sheet,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.rule),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(colors.sheetTinted)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                for (c in 0 until colCount) {
                                    MarkdownInlineText(
                                        text = block.headers.getOrElse(c) { "" },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.ink,
                                        modifier = Modifier.width(128.dp)
                                    )
                                }
                            }
                            block.rows.forEach { row ->
                                HorizontalDivider(thickness = 1.dp, color = colors.rule.copy(alpha = 0.65f))
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (c in 0 until colCount) {
                                        MarkdownInlineText(
                                            text = row.getOrElse(c) { "" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = bodyColor,
                                            modifier = Modifier.width(128.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        thickness = 1.dp,
                        color = colors.rule.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}
