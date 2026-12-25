package com.atol.meetary

import com.atol.meetary.ui.documents.MermaidFlowchartParser
import com.atol.meetary.ui.documents.MermaidNodeShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MermaidFlowchartParserTest {

    @Test
    fun parse_extractsMultiRoleSubgraphsDiamondsAndCrossRoleEdges() {
        val mermaid = """
            flowchart TD
              subgraph Pengendara ["Pengendara"]
                U1(["Buka Aplikasi & Cari Slot"]) --> U2["Pre-Booking Slot Parkir"]
                U2 --> U3["Scan QR di Gate In"]
                U3 --> U4{"Saldo Digital Cukup?"}
                U4 -->|Ya| U5["Bayar & Keluar Gate Out"]
                U4 -->|Tidak| U6["Top-Up atau Minta Bantuan"]
              end
              subgraph Petugas ["Petugas Parkir"]
                P1["Terima Alert Kendala Gate"] --> P2["Verifikasi Manual Kendaraan"]
              end
              subgraph Admin ["Admin Pengelola Lahan"]
                A1["Pantau Okupansi Real-Time"] --> A2["Rekonsiliasi Laporan Harian"]
              end
              U6 -.->|Notifikasi| P1
              U5 --> A1
        """.trimIndent()

        val graph = MermaidFlowchartParser.parse(mermaid)
        assertEquals(3, graph.groups.size)
        assertEquals(listOf("Pengendara", "Petugas Parkir", "Admin Pengelola Lahan"), graph.groups.map { it.title })
        assertEquals(10, graph.nodes.size)
        assertEquals(MermaidNodeShape.ROUNDED, graph.nodes["U1"]?.shape)
        assertEquals(MermaidNodeShape.DIAMOND, graph.nodes["U4"]?.shape)
        assertEquals(MermaidNodeShape.RECT, graph.nodes["P1"]?.shape)

        val yesEdge = graph.edges.firstOrNull { it.fromId == "U4" && it.toId == "U5" }
        assertEquals("Ya", yesEdge?.label)
        val crossDashed = graph.edges.firstOrNull { it.fromId == "U6" && it.toId == "P1" }
        assertTrue(crossDashed != null && crossDashed.isDashed && crossDashed.label == "Notifikasi")
    }

    @Test
    fun fallbackFromSteps_generatesParseableFlowchart() {
        val fallback = MermaidFlowchartParser.fallbackFromSteps(
            title = "SOP SmartPark",
            steps = listOf("Buka aplikasi", "Scan QR masuk", "Bayar digital")
        )
        assertTrue(fallback.startsWith("flowchart TD"))
        val parsed = MermaidFlowchartParser.parse(fallback)
        assertEquals(1, parsed.groups.size)
        assertEquals(3, parsed.nodes.size)
        assertEquals(2, parsed.edges.size)
    }

    @Test
    fun allMermaidRegexPatterns_escapeBracesAndBracketsForAndroidIcu() {
        val fields = MermaidFlowchartParser::class.java.declaredFields
            .filter { it.type == Regex::class.java }
        assertTrue(fields.size >= 6)
        fields.forEach { field ->
            field.isAccessible = true
            val pattern = (field.get(MermaidFlowchartParser) as Regex).pattern
            // Android ICU rejects unescaped literal '}' outside numeric quantifiers like {1,6}.
            val unescapedCloseBrace = Regex("""(?<!\\)(?<!\d)(?<!,\d)(?<!,)\}""")
            assertTrue(
                "Pattern '${field.name}' has unescaped '}' unsafe on Android ICU: $pattern",
                !unescapedCloseBrace.containsMatchIn(pattern)
            )
        }
    }
}
