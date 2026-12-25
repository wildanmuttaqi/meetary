package com.atol.meetary

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.atol.meetary.ui.components.MarkdownBlock
import com.atol.meetary.ui.components.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun parseBlocks_handlesHeadingsBulletsNumberedQuotesCodeTablesAndDividers() {
        val sample = """
            ## Ringkasan Jawaban
            Berikut detail penting dari transkrip [04:00]:

            - **Prosesor:** Snapdragon 680 `6nm`
              - Hemat daya untuk harian
            1. Harga mulai Rp 2.499.000
            2. Target penjualan Q3

            > Catatan: Harga masih menunggu persetujuan final.

            | Item | Anggaran |
            | --- | --- |
            | Produksi | Rp 150 juta |
            | Marketing | Rp 50 juta |

            ```json
            {"status": "ok"}
            ```
            ---
        """.trimIndent()

        val blocks = MarkdownParser.parseBlocks(sample)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals("Ringkasan Jawaban", (blocks[0] as MarkdownBlock.Heading).text)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertTrue(blocks[2] is MarkdownBlock.BulletItem)
        assertEquals(0, (blocks[2] as MarkdownBlock.BulletItem).indentLevel)
        assertTrue(blocks[3] is MarkdownBlock.BulletItem)
        assertEquals(1, (blocks[3] as MarkdownBlock.BulletItem).indentLevel)
        assertTrue(blocks[4] is MarkdownBlock.NumberedItem)
        assertEquals("1.", (blocks[4] as MarkdownBlock.NumberedItem).number)
        assertTrue(blocks.any { it is MarkdownBlock.Quote })
        val table = blocks.filterIsInstance<MarkdownBlock.Table>().single()
        assertEquals(listOf("Item", "Anggaran"), table.headers)
        assertEquals(2, table.rows.size)
        assertTrue(blocks.any { it is MarkdownBlock.CodeBlock })
        assertTrue(blocks.last() is MarkdownBlock.Divider)
    }

    @Test
    fun inlineParser_stylesBoldItalicCodeTimestampAndPreservesSnakeCase() {
        val annotated = MarkdownParser.buildInlineAnnotatedString(
            raw = "Pada [04:00], **Budi** sebut *revisi* `api_v2` dan my_var_name.",
            codeBackground = Color.LightGray,
            codeTextColor = Color.Red,
            accentColor = Color.Red,
            linkColor = Color.Blue
        )
        val plain = annotated.text
        assertTrue(plain.contains("[04:00]"))
        assertTrue(plain.contains("Budi"))
        assertTrue(plain.contains("revisi"))
        assertTrue(plain.contains("api_v2"))
        assertTrue(plain.contains("my_var_name"))
        assertFalse(plain.contains("**"))
        assertFalse(plain.contains("`"))

        assertTrue(annotated.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(annotated.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    }

    @Test
    fun stripMarkdownToPlainText_removesRawFormattingTokensCleanly() {
        val raw = "### Judul\n- **Poin penting** dengan *catatan* `v2` dan [link](https://example.com)"
        val cleaned = MarkdownParser.stripMarkdownToPlainText(raw)
        assertEquals("Judul\n- Poin penting dengan catatan v2 dan link", cleaned)
    }

    @Test
    fun inlineParser_doesNotLetStrayAsteriskBreakBoldAndHandlesBrAndEscapes() {
        val annotated = MarkdownParser.buildInlineAnnotatedString(
            raw = "Rumus 2*3 lalu **Anggaran Final** dan \\*tanda bintang\\*",
            codeBackground = Color.LightGray,
            codeTextColor = Color.Red,
            accentColor = Color.Red,
            linkColor = Color.Blue
        )
        assertEquals("Rumus 2*3 lalu Anggaran Final dan *tanda bintang*", annotated.text)
        assertTrue(annotated.spanStyles.any { it.item.fontWeight == FontWeight.Bold })

        val blocks = MarkdownParser.parseBlocks("- Baris satu\n  lanjutan baris dua<br>baris tiga")
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.BulletItem)
        assertTrue((blocks[0] as MarkdownBlock.BulletItem).text.contains("lanjutan baris dua"))
    }
}
