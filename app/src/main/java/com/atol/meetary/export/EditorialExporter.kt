package com.atol.meetary.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.data.repository.SummaryMarkdownFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EditorialExporter {

    suspend fun writeMarkdownToUri(
        context: Context,
        uri: Uri,
        details: MeetingWithDetails
    ) = withContext(Dispatchers.IO) {
        val markdown = SummaryMarkdownFormatter.format(details)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(markdown.toByteArray(Charsets.UTF_8))
        } ?: error("Cannot write to target file")
    }

    suspend fun writeEditorialPdfToUri(
        context: Context,
        uri: Uri,
        details: MeetingWithDetails
    ) = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        try {
            renderEditorialPdf(document, details)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: error("Cannot write PDF to target file")
        } finally {
            document.close()
        }
    }

    private fun renderEditorialPdf(document: PdfDocument, details: MeetingWithDetails) {
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 48f
        val maxWidth = pageWidth - (marginX * 2f)
        val bottomLimit = pageHeight - 54f

        val paperColor = Color.parseColor("#F9F6F0")
        val inkColor = Color.parseColor("#1C1917")
        val mutedColor = Color.parseColor("#57524C")
        val ruleColor = Color.parseColor("#DBD3C6")
        val slateColor = Color.parseColor("#2F4858")
        val terracottaColor = Color.parseColor("#B83B2A")

        val bgPaint = Paint().apply { color = paperColor; style = Paint.Style.FILL }
        val dotPaint = Paint().apply { color = terracottaColor; style = Paint.Style.FILL; isAntiAlias = true }
        val rulePaint = Paint().apply { color = ruleColor; strokeWidth = 1f }
        val brandPaint = Paint().apply {
            color = mutedColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 11f
            isAntiAlias = true
        }
        val metaPaint = Paint().apply {
            color = mutedColor
            typeface = Typeface.MONOSPACE
            textSize = 9.5f
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = inkColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 22f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = inkColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 14.5f
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = inkColor
            typeface = Typeface.SANS_SERIF
            textSize = 11f
            isAntiAlias = true
        }
        val accentNumPaint = Paint().apply {
            color = slateColor
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 10.5f
            isAntiAlias = true
        }

        var pageNumber = 1
        var currentPage = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = currentPage.canvas
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
        var cursorY = 52f

        fun startNewPage() {
            document.finishPage(currentPage)
            pageNumber += 1
            currentPage = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = currentPage.canvas
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
            cursorY = 54f
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > bottomLimit) {
                startNewPage()
            }
        }

        fun drawWrappedLines(
            text: String,
            paint: Paint,
            startX: Float,
            availableWidth: Float,
            lineHeight: Float
        ) {
            text.split("\n").forEach { paragraph ->
                if (paragraph.isBlank()) {
                    cursorY += lineHeight * 0.6f
                    return@forEach
                }
                val words = paragraph.trim().split(Regex("\\s+"))
                var line = StringBuilder()
                for (word in words) {
                    val candidate = if (line.isEmpty()) word else "$line $word"
                    if (paint.measureText(candidate) <= availableWidth) {
                        line = StringBuilder(candidate)
                    } else {
                        ensureSpace(lineHeight)
                        canvas.drawText(line.toString(), startX, cursorY, paint)
                        cursorY += lineHeight
                        line = StringBuilder(word)
                    }
                }
                if (line.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), startX, cursorY, paint)
                    cursorY += lineHeight
                }
            }
        }

        // Editorial masthead
        canvas.drawCircle(marginX + 4f, cursorY - 4f, 4f, dotPaint)
        canvas.drawText("MEETARY", marginX + 14f, cursorY, brandPaint)
        val dateText = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            .format(Date(details.meeting.createdAtMillis))
        val metaLine = buildString {
            append(dateText)
            append("  |  ")
            append(MeetingRepository.formatTimestamp(details.meeting.durationMillis))
            if (details.meeting.projectTag.isNotBlank()) {
                append("  |  ")
                append(details.meeting.projectTag)
            }
        }
        cursorY += 20f
        canvas.drawText(metaLine, marginX, cursorY, metaPaint)
        cursorY += 28f

        drawWrappedLines(details.meeting.title, titlePaint, marginX, maxWidth, 27f)
        cursorY += 8f
        canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, rulePaint)
        cursorY += 24f

        if (details.meeting.overview.isNotBlank()) {
            ensureSpace(40f)
            canvas.drawText("Ikhtisar / Overview", marginX, cursorY, headingPaint)
            cursorY += 18f
            drawWrappedLines(details.meeting.overview, bodyPaint, marginX, maxWidth, 16.5f)
            cursorY += 14f
            canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, rulePaint)
            cursorY += 22f
        }

        if (details.meeting.decisions.isNotEmpty()) {
            ensureSpace(40f)
            canvas.drawText("Keputusan Utama / Key Decisions", marginX, cursorY, headingPaint)
            cursorY += 18f
            details.meeting.decisions.forEachIndexed { idx, decision ->
                ensureSpace(22f)
                canvas.drawText("%02d".format(idx + 1), marginX, cursorY, accentNumPaint)
                drawWrappedLines(decision, bodyPaint, marginX + 24f, maxWidth - 24f, 16f)
                cursorY += 5f
            }
            cursorY += 10f
            canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, rulePaint)
            cursorY += 22f
        }

        if (details.actionItems.isNotEmpty()) {
            ensureSpace(40f)
            canvas.drawText("Action Items", marginX, cursorY, headingPaint)
            cursorY += 18f
            details.actionItems.sortedBy { it.sortOrder }.forEach { item ->
                ensureSpace(26f)
                val box = if (item.isCompleted) "[x]" else "[ ]"
                canvas.drawText(box, marginX, cursorY, accentNumPaint)
                val meta = listOf(item.owner, item.dueHint).filter { it.isNotBlank() }.joinToString(", ")
                val text = if (meta.isNotBlank()) "${item.description} ($meta)" else item.description
                drawWrappedLines(text, bodyPaint, marginX + 26f, maxWidth - 26f, 16f)
                cursorY += 5f
            }
        }

        if (details.bookmarks.isNotEmpty()) {
            cursorY += 12f
            canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, rulePaint)
            cursorY += 22f
            ensureSpace(36f)
            canvas.drawText("Momen Ditandai / Bookmarks", marginX, cursorY, headingPaint)
            cursorY += 18f
            details.bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                ensureSpace(20f)
                val ts = MeetingRepository.formatTimestamp(bm.offsetMillis)
                canvas.drawText(ts, marginX, cursorY, accentNumPaint)
                drawWrappedLines(bm.note.ifBlank { "Marked moment" }, bodyPaint, marginX + 46f, maxWidth - 46f, 15.5f)
                cursorY += 4f
            }
        }

        document.finishPage(currentPage)
    }
}
