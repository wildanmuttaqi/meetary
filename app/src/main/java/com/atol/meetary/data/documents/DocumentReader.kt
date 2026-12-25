package com.atol.meetary.data.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

data class LoadedDocumentPayload(
    val fileName: String,
    val suggestedTitle: String,
    val mimeType: String,
    val textContent: String,
    val pdfBytes: ByteArray? = null,
    val rawBytes: ByteArray = ByteArray(0)
)

// Reads PDF (raw bytes for Gemini inline_data), DOCX (XML text extraction), or plain text/Markdown.
class DocumentReader(private val context: Context) {

    suspend fun readFromUri(uri: Uri): LoadedDocumentPayload = withContext(Dispatchers.IO) {
        val fileName = resolveDisplayName(uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = context.contentResolver.getType(uri).orEmpty().ifBlank {
            when (ext) {
                "pdf" -> "application/pdf"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "md", "markdown" -> "text/markdown"
                else -> "text/plain"
            }
        }
        val suggestedTitle = fileName.substringBeforeLast('.').ifBlank { "Dokumen" }

        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open selected document")

        require(rawBytes.isNotEmpty()) { "Selected document is empty" }
        require(rawBytes.size <= MAX_BYTES) { "Document exceeds 18 MB inline limit" }

        return@withContext when {
            mime == "application/pdf" || ext == "pdf" -> LoadedDocumentPayload(
                fileName = fileName,
                suggestedTitle = suggestedTitle,
                mimeType = "application/pdf",
                textContent = "",
                pdfBytes = rawBytes,
                rawBytes = rawBytes
            )
            ext == "docx" || mime.contains("wordprocessingml") -> {
                val extracted = extractDocxPlainText(rawBytes)
                require(extracted.isNotBlank()) { "No readable text found inside DOCX document" }
                LoadedDocumentPayload(
                    fileName = fileName,
                    suggestedTitle = suggestedTitle,
                    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    textContent = extracted.take(MAX_TEXT_CHARS),
                    rawBytes = rawBytes
                )
            }
            else -> {
                val text = String(rawBytes, Charsets.UTF_8).trim()
                require(text.isNotBlank()) { "Document contains no readable text" }
                LoadedDocumentPayload(
                    fileName = fileName,
                    suggestedTitle = suggestedTitle,
                    mimeType = mime,
                    textContent = text.take(MAX_TEXT_CHARS),
                    rawBytes = rawBytes
                )
            }
        }
    }

    suspend fun saveSourceCopy(
        docId: String,
        fileName: String,
        rawBytes: ByteArray
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "documents/$docId").apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val outFile = File(dir, safeName)
        outFile.writeBytes(rawBytes)
        outFile
    }

    fun deleteSourceCopy(docId: String) {
        runCatching {
            File(context.filesDir, "documents/$docId").deleteRecursively()
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty()
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
    }

    companion object {
        private const val MAX_BYTES = 18 * 1024 * 1024
        private const val MAX_TEXT_CHARS = 120_000

        internal fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .replace(Regex("""\s+"""), " ")
                .trim('.')
            return cleaned.ifBlank { "document.txt" }.take(100)
        }

        internal fun extractDocxPlainText(docxBytes: ByteArray): String {
            ZipInputStream(ByteArrayInputStream(docxBytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zip.readBytes().toString(Charsets.UTF_8)
                        return xml
                            .replace(Regex("</w:p>"), "\n")
                            .replace(Regex("</w:tr>"), "\n")
                            .replace(Regex("</w:tc>"), " | ")
                            .replace(Regex("<[^>]+>"), "")
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .replace("&quot;", "\"")
                            .replace("&apos;", "'")
                            .replace(Regex("\\n{3,}"), "\n\n")
                            .trim()
                    }
                    entry = zip.nextEntry
                }
            }
            return ""
        }
    }
}
