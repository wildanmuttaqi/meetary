package com.atol.meetary.ui.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.atol.meetary.ui.components.MarkdownParser
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MermaidNodeShape {
    RECT,
    ROUNDED,
    DIAMOND
}

data class MermaidFlowNode(
    val id: String,
    val label: String,
    val shape: MermaidNodeShape = MermaidNodeShape.RECT,
    val groupId: String? = null
)

data class MermaidFlowEdge(
    val fromId: String,
    val toId: String,
    val label: String = "",
    val isDashed: Boolean = false
)

data class MermaidFlowGroup(
    val id: String,
    val title: String,
    val nodeIds: List<String>
)

data class MermaidFlowGraph(
    val groups: List<MermaidFlowGroup>,
    val nodes: Map<String, MermaidFlowNode>,
    val edges: List<MermaidFlowEdge>
)

// Pure Kotlin parser for Mermaid flowchart TD / LR syntax (including multi-role subgraphs, diamonds, and labeled edges).
object MermaidFlowchartParser {

    private val subgraphWithBracketRegex = Regex("""^subgraph\s+([A-Za-z0-9_-]+)\s*\["?([^"\]]+)"?\]\s*$""", RegexOption.IGNORE_CASE)
    private val subgraphSimpleRegex = Regex("""^subgraph\s+"?([^"]+)"?\s*$""", RegexOption.IGNORE_CASE)

    // Matches edge connectors: -->, -.->, ==>, -->|label|, -- label -->, -. label .->
    private val edgeRegex = Regex(
        """(-->\s*\|([^|]+)\||-\.->\s*\|([^|]+)\||--\s+([^->]+?)\s+-->|-\.\s+([^.-]+?)\s+\.->|-\.->|-->|==>)"""
    )

    // Android ICU-safe precompiled node token regexes (all literal braces and brackets escaped).
    private val diamondNodeRegex = Regex("""^([A-Za-z0-9_-]+)\s*\{\{?\s*"?([^"\{\}]+?)"?\s*\}\}?$""")
    private val roundedNodeRegex = Regex("""^([A-Za-z0-9_-]+)\s*\(\[?\(?\s*"?([^"()\[\]]+?)"?\s*\)?\]?\)$""")
    private val rectNodeRegex = Regex("""^([A-Za-z0-9_-]+)\s*\[\s*"?([^"\[\]]+?)"?\s*\]$""")
    private val plainNodeIdRegex = Regex("""^([A-Za-z0-9_-]+)$""")

    fun fallbackFromSteps(title: String, steps: List<String>): String {
        val cleaned = steps.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        return buildString {
            appendLine("flowchart TD")
            val safeTitle = title.replace("\"", "'").ifBlank { "Alur Proses" }
            appendLine("  subgraph Main [\"$safeTitle\"]")
            cleaned.forEachIndexed { idx, step ->
                val id = "S${idx + 1}"
                val safeLabel = MarkdownParser.stripMarkdownToPlainText(step)
                    .replace("\"", "'")
                    .replace("[", "(")
                    .replace("]", ")")
                appendLine("    $id[\"$safeLabel\"]")
                if (idx > 0) {
                    appendLine("    S$idx --> $id")
                }
            }
            appendLine("  end")
        }.trim()
    }

    fun parse(rawMermaid: String): MermaidFlowGraph {
        val cleaned = rawMermaid
            .replace("\r\n", "\n")
            .trim()
            .removePrefix("```mermaid")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val nodes = LinkedHashMap<String, MermaidFlowNode>()
        val edges = mutableListOf<MermaidFlowEdge>()
        val groupTitles = LinkedHashMap<String, String>()
        val groupNodes = LinkedHashMap<String, MutableList<String>>()
        val groupStack = ArrayDeque<String>()
        var autoGroupCounter = 0

        fun ensureNode(id: String, label: String?, shape: MermaidNodeShape?) {
            val currentGroup = groupStack.lastOrNull()
            val existing = nodes[id]
            val resolvedGroup = existing?.groupId ?: currentGroup
            val resolvedLabel = when {
                !label.isNullOrBlank() -> label.trim()
                existing != null -> existing.label
                else -> id
            }
            val resolvedShape = when {
                shape != null && (existing == null || existing.shape == MermaidNodeShape.RECT) -> shape
                existing != null -> existing.shape
                else -> MermaidNodeShape.RECT
            }
            nodes[id] = MermaidFlowNode(
                id = id,
                label = resolvedLabel,
                shape = resolvedShape,
                groupId = resolvedGroup
            )
            if (resolvedGroup != null) {
                val list = groupNodes.getOrPut(resolvedGroup) { mutableListOf() }
                if (id !in list) list += id
            }
        }

        cleaned.lines().forEach { rawLine ->
            val line = rawLine.trim().trimEnd(';')
            if (line.isEmpty() ||
                line.startsWith("%%") ||
                line.startsWith("flowchart ", ignoreCase = true) ||
                line.startsWith("graph ", ignoreCase = true) ||
                line.startsWith("direction ", ignoreCase = true) ||
                line.startsWith("classDef ", ignoreCase = true) ||
                line.startsWith("class ", ignoreCase = true) ||
                line.startsWith("style ", ignoreCase = true)
            ) {
                return@forEach
            }

            if (line.equals("end", ignoreCase = true)) {
                if (groupStack.isNotEmpty()) groupStack.removeLast()
                return@forEach
            }

            val sgBracket = subgraphWithBracketRegex.matchEntire(line)
            if (sgBracket != null) {
                val gId = sgBracket.groupValues[1].trim()
                val gTitle = sgBracket.groupValues[2].trim()
                groupTitles.putIfAbsent(gId, gTitle)
                groupNodes.getOrPut(gId) { mutableListOf() }
                groupStack.addLast(gId)
                return@forEach
            }

            val sgSimple = subgraphSimpleRegex.matchEntire(line)
            if (sgSimple != null) {
                autoGroupCounter += 1
                val rawTitle = sgSimple.groupValues[1].trim()
                val gId = "G$autoGroupCounter"
                groupTitles.putIfAbsent(gId, rawTitle)
                groupNodes.getOrPut(gId) { mutableListOf() }
                groupStack.addLast(gId)
                return@forEach
            }

            val matches = edgeRegex.findAll(line).toList()
            if (matches.isNotEmpty()) {
                var prevEnd = 0
                val segments = mutableListOf<String>()
                val connectors = mutableListOf<Pair<String, Boolean>>()
                for (m in matches) {
                    segments += line.substring(prevEnd, m.range.first).trim()
                    val full = m.value
                    val label = listOf(m.groupValues[2], m.groupValues[3], m.groupValues[4], m.groupValues[5])
                        .firstOrNull { it.isNotBlank() }
                        ?.trim()
                        ?.trim('"')
                        .orEmpty()
                    val dashed = full.startsWith("-.")
                    connectors += label to dashed
                    prevEnd = m.range.last + 1
                }
                segments += line.substring(prevEnd).trim()

                val parsedTokens = segments.mapNotNull { parseNodeToken(it) }
                if (parsedTokens.size == segments.size) {
                    parsedTokens.forEach { (id, label, shape) -> ensureNode(id, label, shape) }
                    for (i in connectors.indices) {
                        val (edgeLabel, isDashed) = connectors[i]
                        edges += MermaidFlowEdge(
                            fromId = parsedTokens[i].first,
                            toId = parsedTokens[i + 1].first,
                            label = edgeLabel,
                            isDashed = isDashed
                        )
                    }
                }
            } else {
                parseNodeToken(line)?.let { (id, label, shape) ->
                    ensureNode(id, label, shape)
                }
            }
        }

        val groups = groupTitles.mapNotNull { (gId, title) ->
            val ids = groupNodes[gId].orEmpty()
            if (ids.isEmpty()) null else MermaidFlowGroup(gId, title, ids)
        }.toMutableList()

        val groupedIds = groups.flatMap { it.nodeIds }.toSet()
        val ungrouped = nodes.keys.filter { it !in groupedIds }
        if (ungrouped.isNotEmpty()) {
            groups += MermaidFlowGroup(
                id = "_ungrouped",
                title = if (groups.isEmpty()) "" else "Alur Umum",
                nodeIds = ungrouped
            )
        }

        return MermaidFlowGraph(groups = groups, nodes = nodes, edges = edges)
    }

    private fun parseNodeToken(rawToken: String): Triple<String, String?, MermaidNodeShape?>? {
        val token = rawToken.trim().substringBefore(":::").trim()
        if (token.isEmpty()) return null

        // Diamond: ID{"Label"} or ID{Label}
        diamondNodeRegex.matchEntire(token)?.let { m ->
            return Triple(m.groupValues[1], m.groupValues[2].trim(), MermaidNodeShape.DIAMOND)
        }
        // Stadium / Rounded: ID(["Label"]) or ID("Label") or ID((Label))
        roundedNodeRegex.matchEntire(token)?.let { m ->
            return Triple(m.groupValues[1], m.groupValues[2].trim(), MermaidNodeShape.ROUNDED)
        }
        // Rectangle: ID["Label"] or ID[Label]
        rectNodeRegex.matchEntire(token)?.let { m ->
            return Triple(m.groupValues[1], m.groupValues[2].trim(), MermaidNodeShape.RECT)
        }
        // Plain reference ID
        plainNodeIdRegex.matchEntire(token)?.let { m ->
            return Triple(m.groupValues[1], null, null)
        }
        return null
    }
}

private data class PositionedFlowNode(
    val node: MermaidFlowNode,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val textLayout: TextLayoutResult,
    val laneIndex: Int
)

private data class PositionedFlowLane(
    val group: MermaidFlowGroup,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val headerLayout: TextLayoutResult?,
    val laneIndex: Int
)

@Composable
fun InteractiveMermaidCanvas(
    mermaidCode: String,
    modifier: Modifier = Modifier
) {
    var showFullscreen by remember { mutableStateOf(false) }

    MermaidCanvasSurface(
        mermaidCode = mermaidCode,
        modifier = modifier
            .fillMaxWidth()
            .height(500.dp),
        isFullscreen = false,
        onToggleFullscreen = { showFullscreen = true }
    )

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            MermaidCanvasSurface(
                mermaidCode = mermaidCode,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                isFullscreen = true,
                onToggleFullscreen = { showFullscreen = false }
            )
        }
    }
}

@Composable
private fun MermaidCanvasSurface(
    mermaidCode: String,
    modifier: Modifier,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(mermaidCode) { mutableFloatStateOf(0.85f) }
    var offset by remember(mermaidCode) { mutableStateOf(Offset.Zero) }
    var hasAutoFitted by remember(mermaidCode) { mutableStateOf(false) }

    val graph = remember(mermaidCode) { MermaidFlowchartParser.parse(mermaidCode) }

    val laneTitleStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = colors.ink
    )
    val nodeTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        textAlign = TextAlign.Center,
        color = colors.ink
    )
    val edgeLabelStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        color = colors.ink
    )

    val layoutResult = remember(graph, colors.isDark, density.density) {
        val px = { dp: Dp -> with(density) { dp.toPx() } }
        layoutFlowchartLanes(
            graph = graph,
            laneGap = px(32.dp),
            lanePadX = px(18.dp),
            lanePadBottom = px(20.dp),
            headerHeight = px(40.dp),
            nodeGapY = px(34.dp),
            nodePadX = px(16.dp),
            nodePadY = px(11.dp),
            minNodeW = px(150.dp),
            maxNodeW = px(230.dp),
            measureHeader = { title, maxW ->
                textMeasurer.measure(
                    text = title,
                    style = laneTitleStyle,
                    constraints = Constraints(maxWidth = maxW.toInt().coerceAtLeast(100))
                )
            },
            measureNode = { label, maxW ->
                val styled = MarkdownParser.buildInlineAnnotatedString(
                    raw = label,
                    codeBackground = colors.sheetTinted,
                    codeTextColor = colors.terracotta,
                    accentColor = colors.terracotta,
                    linkColor = colors.slateInk
                )
                textMeasurer.measure(
                    text = styled,
                    style = nodeTextStyle,
                    constraints = Constraints(maxWidth = maxW.toInt().coerceAtLeast(80))
                )
            }
        )
    }

    val lanes = layoutResult.first
    val positionedMap = layoutResult.second
    val edgeLabelsMeasured = remember(graph.edges, colors.isDark, density.density) {
        graph.edges.associateWith { edge ->
            if (edge.label.isBlank()) {
                null
            } else {
                textMeasurer.measure(
                    text = edge.label,
                    style = edgeLabelStyle,
                    constraints = Constraints(maxWidth = with(density) { 120.dp.toPx().toInt() })
                )
            }
        }
    }

    fun fitToViewport() {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || lanes.isEmpty()) return
        val minX = lanes.minOf { it.x }
        val maxX = lanes.maxOf { it.x + it.width }
        val minY = lanes.minOf { it.y }
        val maxY = lanes.maxOf { it.y + it.height }
        val contentW = (maxX - minX).coerceAtLeast(1f)
        val contentH = (maxY - minY).coerceAtLeast(1f)
        val margin = with(density) { 24.dp.toPx() }
        val availW = (viewportSize.width - margin * 2f).coerceAtLeast(120f)
        val availH = (viewportSize.height - margin * 2f).coerceAtLeast(120f)
        val fitScale = min(availW / contentW, availH / contentH).coerceIn(0.38f, 1.05f)
        scale = fitScale
        val scaledW = contentW * fitScale
        offset = Offset(
            x = ((viewportSize.width - scaledW) / 2f) - (minX * fitScale),
            y = margin - (minY * fitScale)
        )
    }

    LaunchedEffect(viewportSize, lanes) {
        if (!hasAutoFitted && viewportSize.width > 0 && viewportSize.height > 0 && lanes.isNotEmpty()) {
            fitToViewport()
            hasAutoFitted = true
        }
    }

    val lanePalette = listOf(
        colors.terracotta,
        colors.slateInk,
        colors.success,
        colors.warning
    )

    Surface(
        modifier = modifier,
        color = if (isFullscreen) colors.paper else colors.sheetTinted.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.rule)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewportSize = it }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .pointerInput(mermaidCode) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val oldScale = scale
                            val newScale = (oldScale * zoom).coerceIn(0.28f, 2.3f)
                            val ratio = newScale / oldScale
                            offset = Offset(
                                x = centroid.x - (centroid.x - offset.x) * ratio + pan.x,
                                y = centroid.y - (centroid.y - offset.y) * ratio + pan.y
                            )
                            scale = newScale
                        }
                    }
            ) {
                val dotGap = 28.dp.toPx()
                val dotColor = colors.inkMuted.copy(alpha = 0.15f)
                var gx = dotGap / 2f
                while (gx < size.width) {
                    var gy = dotGap / 2f
                    while (gy < size.height) {
                        drawCircle(color = dotColor, radius = 1.3.dp.toPx(), center = Offset(gx, gy))
                        gy += dotGap
                    }
                    gx += dotGap
                }

                withTransform({
                    translate(left = offset.x, top = offset.y)
                    scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                }) {
                    val laneRadius = 16.dp.toPx()
                    val nodeRadius = 12.dp.toPx()
                    val headerH = 40.dp.toPx()
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                    // 1. Draw role swimlanes / subgraph containers
                    lanes.forEach { lane ->
                        val accent = lanePalette[lane.laneIndex % lanePalette.size]
                        if (lane.group.title.isNotBlank()) {
                            drawRoundRect(
                                color = colors.sheet.copy(alpha = if (colors.isDark) 0.52f else 0.78f),
                                topLeft = Offset(lane.x, lane.y),
                                size = Size(lane.width, lane.height),
                                cornerRadius = CornerRadius(laneRadius, laneRadius)
                            )
                            drawRoundRect(
                                color = accent.copy(alpha = 0.45f),
                                topLeft = Offset(lane.x, lane.y),
                                size = Size(lane.width, lane.height),
                                cornerRadius = CornerRadius(laneRadius, laneRadius),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            // Accent header strip
                            drawRoundRect(
                                color = accent.copy(alpha = if (colors.isDark) 0.2f else 0.12f),
                                topLeft = Offset(lane.x, lane.y),
                                size = Size(lane.width, headerH),
                                cornerRadius = CornerRadius(laneRadius, laneRadius)
                            )
                            lane.headerLayout?.let { hl ->
                                drawText(
                                    textLayoutResult = hl,
                                    topLeft = Offset(
                                        lane.x + (lane.width - hl.size.width) / 2f,
                                        lane.y + (headerH - hl.size.height) / 2f
                                    )
                                )
                            }
                        }
                    }

                    // 2. Draw edges & arrowheads
                    val arrowLen = 9.dp.toPx()
                    graph.edges.forEach { edge ->
                        val from = positionedMap[edge.fromId] ?: return@forEach
                        val to = positionedMap[edge.toId] ?: return@forEach

                        val sameLane = from.laneIndex == to.laneIndex
                        val start: Offset
                        val end: Offset
                        val c1: Offset
                        val c2: Offset
                        val labelPoint: Offset

                        if (sameLane && to.y >= from.y) {
                            start = Offset(from.x + from.width / 2f, from.y + from.height)
                            end = Offset(to.x + to.width / 2f, to.y)
                            val midY = (start.y + end.y) / 2f
                            c1 = Offset(start.x, midY)
                            c2 = Offset(end.x, midY)
                            labelPoint = Offset((start.x + end.x) / 2f, midY)
                        } else if (sameLane && to.y < from.y) {
                            // Back-edge loop inside the same lane: route cleanly along the right edge
                            val loopX = max(from.x + from.width, to.x + to.width) + 22.dp.toPx()
                            start = Offset(from.x + from.width, from.y + from.height / 2f)
                            end = Offset(to.x + to.width, to.y + to.height / 2f)
                            c1 = Offset(loopX, start.y)
                            c2 = Offset(loopX, end.y)
                            labelPoint = Offset(loopX - 4.dp.toPx(), (start.y + end.y) / 2f)
                        } else {
                            // Cross-role handoff arrow
                            val goingRight = to.x >= from.x
                            start = Offset(
                                if (goingRight) from.x + from.width else from.x,
                                from.y + from.height / 2f
                            )
                            end = Offset(
                                if (goingRight) to.x else to.x + to.width,
                                to.y + to.height / 2f
                            )
                            val midX = (start.x + end.x) / 2f
                            c1 = Offset(midX, start.y)
                            c2 = Offset(midX, end.y)
                            labelPoint = Offset(midX, (start.y + end.y) / 2f)
                        }

                        val edgeColor = if (sameLane) {
                            colors.slateInk.copy(alpha = 0.75f)
                        } else {
                            colors.terracotta.copy(alpha = 0.85f)
                        }

                        val path = Path().apply {
                            moveTo(start.x, start.y)
                            cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
                        }
                        drawPath(
                            path = path,
                            color = edgeColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = if (edge.isDashed) dashEffect else null
                            )
                        )

                        // Arrowhead tangent from c2 -> end
                        val angle = atan2((end.y - c2.y).toDouble(), (end.x - c2.x).toDouble())
                        val spread = Math.toRadians(28.0)
                        val p1 = Offset(
                            (end.x - arrowLen * cos(angle - spread)).toFloat(),
                            (end.y - arrowLen * sin(angle - spread)).toFloat()
                        )
                        val p2 = Offset(
                            (end.x - arrowLen * cos(angle + spread)).toFloat(),
                            (end.y - arrowLen * sin(angle + spread)).toFloat()
                        )
                        val arrowPath = Path().apply {
                            moveTo(end.x, end.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            close()
                        }
                        drawPath(path = arrowPath, color = edgeColor)

                        edgeLabelsMeasured[edge]?.let { lbl ->
                            val padH = 6.dp.toPx()
                            val padV = 3.dp.toPx()
                            val boxW = lbl.size.width + padH * 2f
                            val boxH = lbl.size.height + padV * 2f
                            val topLeft = Offset(labelPoint.x - boxW / 2f, labelPoint.y - boxH / 2f)
                            drawRoundRect(
                                color = colors.sheet,
                                topLeft = topLeft,
                                size = Size(boxW, boxH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                            drawRoundRect(
                                color = edgeColor.copy(alpha = 0.5f),
                                topLeft = topLeft,
                                size = Size(boxW, boxH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawText(
                                textLayoutResult = lbl,
                                topLeft = Offset(topLeft.x + padH, topLeft.y + padV)
                            )
                        }
                    }

                    // 3. Draw flow nodes cleanly on top
                    positionedMap.values.forEach { item ->
                        val accent = lanePalette[item.laneIndex % lanePalette.size]
                        when (item.node.shape) {
                            MermaidNodeShape.DIAMOND -> {
                                val cx = item.x + item.width / 2f
                                val cy = item.y + item.height / 2f
                                val inset = 14.dp.toPx()
                                val hexPath = Path().apply {
                                    moveTo(item.x + inset, item.y)
                                    lineTo(item.x + item.width - inset, item.y)
                                    lineTo(item.x + item.width, cy)
                                    lineTo(item.x + item.width - inset, item.y + item.height)
                                    lineTo(item.x + inset, item.y + item.height)
                                    lineTo(item.x, cy)
                                    close()
                                }
                                drawPath(path = hexPath, color = colors.warningContainer)
                                drawPath(
                                    path = hexPath,
                                    color = colors.warning,
                                    style = Stroke(width = 1.8.dp.toPx())
                                )
                            }

                            MermaidNodeShape.ROUNDED -> {
                                val pillR = item.height / 2f
                                drawRoundRect(
                                    color = accent.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                    topLeft = Offset(item.x, item.y),
                                    size = Size(item.width, item.height),
                                    cornerRadius = CornerRadius(pillR, pillR)
                                )
                                drawRoundRect(
                                    color = accent,
                                    topLeft = Offset(item.x, item.y),
                                    size = Size(item.width, item.height),
                                    cornerRadius = CornerRadius(pillR, pillR),
                                    style = Stroke(width = 1.8.dp.toPx())
                                )
                            }

                            MermaidNodeShape.RECT -> {
                                drawRoundRect(
                                    color = colors.sheet,
                                    topLeft = Offset(item.x, item.y),
                                    size = Size(item.width, item.height),
                                    cornerRadius = CornerRadius(nodeRadius, nodeRadius)
                                )
                                drawRoundRect(
                                    color = colors.rule,
                                    topLeft = Offset(item.x, item.y),
                                    size = Size(item.width, item.height),
                                    cornerRadius = CornerRadius(nodeRadius, nodeRadius),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )
                            }
                        }

                        drawText(
                            textLayoutResult = item.textLayout,
                            topLeft = Offset(
                                item.x + (item.width - item.textLayout.size.width) / 2f,
                                item.y + (item.height - item.textLayout.size.height) / 2f
                            )
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                color = colors.sheet,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.rule),
                shadowElevation = if (colors.isDark) 0.dp else 4.dp
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scale = (scale - 0.18f).coerceAtLeast(0.28f) }) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = strings.mindMapZoomOut,
                            tint = colors.ink
                        )
                    }
                    IconButton(onClick = ::fitToViewport) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = strings.mindMapResetView,
                            tint = colors.slateInk
                        )
                    }
                    IconButton(onClick = { scale = (scale + 0.18f).coerceAtMost(2.3f) }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = strings.mindMapZoomIn,
                            tint = colors.ink
                        )
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = strings.mindMapFullscreenCta,
                            tint = colors.terracotta
                        )
                    }
                }
            }
        }
    }
}

private fun layoutFlowchartLanes(
    graph: MermaidFlowGraph,
    laneGap: Float,
    lanePadX: Float,
    lanePadBottom: Float,
    headerHeight: Float,
    nodeGapY: Float,
    nodePadX: Float,
    nodePadY: Float,
    minNodeW: Float,
    maxNodeW: Float,
    measureHeader: (String, Float) -> TextLayoutResult,
    measureNode: (String, Float) -> TextLayoutResult
): Pair<List<PositionedFlowLane>, Map<String, PositionedFlowNode>> {
    val lanes = mutableListOf<PositionedFlowLane>()
    val positionedNodes = LinkedHashMap<String, PositionedFlowNode>()
    var currentX = 24f
    val topY = 24f

    graph.groups.forEachIndexed { laneIdx, group ->
        val nodeLayouts = group.nodeIds.mapNotNull { id ->
            val node = graph.nodes[id] ?: return@mapNotNull null
            val extraDiamondPad = if (node.shape == MermaidNodeShape.DIAMOND) nodePadX * 1.1f else 0f
            val textMaxW = (maxNodeW - nodePadX * 2f - extraDiamondPad).coerceAtLeast(90f)
            val measured = measureNode(node.label, textMaxW)
            val boxW = max(minNodeW, measured.size.width + nodePadX * 2f + extraDiamondPad)
            val boxH = measured.size.height + nodePadY * 2f
            Triple(node, measured, boxW to boxH)
        }
        if (nodeLayouts.isEmpty()) return@forEachIndexed

        val maxContentW = nodeLayouts.maxOf { it.third.first }
        val laneW = maxContentW + lanePadX * 2f
        val headerLayout = if (group.title.isNotBlank()) {
            measureHeader(group.title, laneW - lanePadX)
        } else {
            null
        }
        var cursorY = topY + (if (group.title.isNotBlank()) headerHeight + 18f else 14f)

        nodeLayouts.forEach { (node, measured, dims) ->
            val (boxW, boxH) = dims
            val nodeX = currentX + (laneW - boxW) / 2f
            positionedNodes[node.id] = PositionedFlowNode(
                node = node,
                x = nodeX,
                y = cursorY,
                width = boxW,
                height = boxH,
                textLayout = measured,
                laneIndex = laneIdx
            )
            cursorY += boxH + nodeGapY
        }

        val laneH = (cursorY - nodeGapY + lanePadBottom) - topY
        lanes += PositionedFlowLane(
            group = group,
            x = currentX,
            y = topY,
            width = laneW,
            height = laneH,
            headerLayout = headerLayout,
            laneIndex = laneIdx
        )
        currentX += laneW + laneGap
    }

    return lanes to positionedNodes
}
