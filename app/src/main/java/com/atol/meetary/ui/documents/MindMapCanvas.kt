package com.atol.meetary.ui.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.MarkdownParser
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlin.math.max
import kotlin.math.min

private data class PositionedMindNode(
    val node: MindMapNode,
    val depth: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val textLayout: TextLayoutResult,
    val padX: Float,
    val parent: PositionedMindNode?
)

@Composable
fun InteractiveMindMapCanvas(
    root: MindMapNode,
    modifier: Modifier = Modifier,
    onAddChildToNode: ((String) -> Unit)? = null,
    onDeleteNode: ((MindMapNode) -> Unit)? = null
) {
    var showFullscreen by remember { mutableStateOf(false) }

    MindMapCanvasSurface(
        root = root,
        modifier = modifier
            .fillMaxWidth()
            .height(500.dp),
        isFullscreen = false,
        onToggleFullscreen = { showFullscreen = true },
        onAddChildToNode = onAddChildToNode,
        onDeleteNode = onDeleteNode
    )

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            MindMapCanvasSurface(
                root = root,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                isFullscreen = true,
                onToggleFullscreen = { showFullscreen = false },
                onAddChildToNode = onAddChildToNode,
                onDeleteNode = onDeleteNode
            )
        }
    }
}

@Composable
private fun MindMapCanvasSurface(
    root: MindMapNode,
    modifier: Modifier,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onAddChildToNode: ((String) -> Unit)?,
    onDeleteNode: ((MindMapNode) -> Unit)?
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(root) { mutableFloatStateOf(0.9f) }
    var offset by remember(root) { mutableStateOf(Offset.Zero) }
    var hasAutoFitted by remember(root) { mutableStateOf(false) }
    var selectedNode by remember(root) { mutableStateOf<MindMapNode?>(null) }

    val rootTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = Color.White
    )
    val branchTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = colors.ink
    )
    val leafTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = colors.ink
    )

    // Pre-measure every node dynamically in px (derived from dp) so text NEVER truncates on any DPI.
    val positionedNodes = remember(root, colors.isDark, density.density) {
        val px = { dp: Dp -> with(density) { dp.toPx() } }
        layoutDynamicMindMapTree(
            root = root,
            columnGap = px(54.dp),
            rowGap = px(14.dp),
            padX = px(16.dp),
            padY = px(10.dp),
            minNodeWidth = px(110.dp),
            maxWidthForDepth = { depth ->
                when (depth) {
                    0 -> px(220.dp)
                    1 -> px(215.dp)
                    else -> px(250.dp)
                }
            },
            measureNode = { node, depth, maxTextWidth ->
                val style = when (depth) {
                    0 -> rootTextStyle
                    1 -> branchTextStyle
                    else -> leafTextStyle
                }
                val styledLabel = MarkdownParser.buildInlineAnnotatedString(
                    raw = node.label,
                    codeBackground = if (depth == 0) Color.White.copy(alpha = 0.14f) else colors.sheetTinted,
                    codeTextColor = if (depth == 0) Color.White else colors.terracotta,
                    accentColor = colors.terracotta,
                    linkColor = colors.slateInk
                )
                textMeasurer.measure(
                    text = styledLabel,
                    style = style,
                    constraints = Constraints(maxWidth = maxTextWidth.toInt().coerceAtLeast(80))
                )
            }
        )
    }

    fun fitToViewport() {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || positionedNodes.isEmpty()) return
        val minX = positionedNodes.minOf { it.x }
        val maxX = positionedNodes.maxOf { it.x + it.width }
        val minY = positionedNodes.minOf { it.y }
        val maxY = positionedNodes.maxOf { it.y + it.height }
        val contentW = (maxX - minX).coerceAtLeast(1f)
        val contentH = (maxY - minY).coerceAtLeast(1f)
        val margin = with(density) { 28.dp.toPx() }
        val availW = (viewportSize.width - margin * 2f).coerceAtLeast(120f)
        val availH = (viewportSize.height - margin * 2f).coerceAtLeast(120f)
        val fitScale = min(availW / contentW, availH / contentH).coerceIn(0.45f, 1.15f)
        scale = fitScale
        val scaledW = contentW * fitScale
        val scaledH = contentH * fitScale
        offset = Offset(
            x = ((viewportSize.width - scaledW) / 2f) - (minX * fitScale),
            y = ((viewportSize.height - scaledH) / 2f) - (minY * fitScale)
        )
    }

    LaunchedEffect(viewportSize, positionedNodes) {
        if (!hasAutoFitted && viewportSize.width > 0 && viewportSize.height > 0 && positionedNodes.isNotEmpty()) {
            fitToViewport()
            hasAutoFitted = true
        }
    }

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
                    .pointerInput(root) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val oldScale = scale
                            val newScale = (oldScale * zoom).coerceIn(0.3f, 2.4f)
                            val scaleRatio = newScale / oldScale
                            // Zoom smoothly around pinch centroid
                            offset = Offset(
                                x = centroid.x - (centroid.x - offset.x) * scaleRatio + pan.x,
                                y = centroid.y - (centroid.y - offset.y) * scaleRatio + pan.y
                            )
                            scale = newScale
                        }
                    }
                    .pointerInput(positionedNodes, scale, offset) {
                        detectTapGestures { tap ->
                            val worldX = (tap.x - offset.x) / scale
                            val worldY = (tap.y - offset.y) / scale
                            val hit = positionedNodes.firstOrNull { item ->
                                worldX in item.x..(item.x + item.width) &&
                                    worldY in item.y..(item.y + item.height)
                            }
                            selectedNode = hit?.node
                        }
                    }
            ) {
                val dotGap = 28.dp.toPx()
                val dotColor = colors.inkMuted.copy(alpha = 0.16f)
                var gx = dotGap / 2f
                while (gx < size.width) {
                    var gy = dotGap / 2f
                    while (gy < size.height) {
                        drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(gx, gy))
                        gy += dotGap
                    }
                    gx += dotGap
                }

                withTransform({
                    translate(left = offset.x, top = offset.y)
                    scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                }) {
                    positionedNodes.forEach { item ->
                        val parent = item.parent ?: return@forEach
                        val startX = parent.x + parent.width
                        val startY = parent.y + (parent.height / 2f)
                        val endX = item.x
                        val endY = item.y + (item.height / 2f)
                        val midX = (startX + endX) / 2f
                        val path = Path().apply {
                            moveTo(startX, startY)
                            cubicTo(midX, startY, midX, endY, endX, endY)
                        }
                        drawPath(
                            path = path,
                            color = if (item.depth == 1) colors.slateInk.copy(alpha = 0.72f) else colors.inkMuted.copy(alpha = 0.45f),
                            style = Stroke(width = if (item.depth == 1) 2.4.dp.toPx() else 1.6.dp.toPx())
                        )
                    }

                    val cornerPx = 12.dp.toPx()
                    positionedNodes.forEach { item ->
                        val isSelected = selectedNode?.id == item.node.id
                        val fillColor: Color
                        val strokeColor: Color
                        when {
                            item.depth == 0 -> {
                                fillColor = colors.heroSurface
                                strokeColor = colors.terracotta
                            }
                            item.depth == 1 -> {
                                fillColor = colors.sheet
                                strokeColor = categoryBorderColor(
                                    item.node.category,
                                    colors.slateInk,
                                    colors.error,
                                    colors.warning,
                                    colors.success
                                )
                            }
                            else -> {
                                fillColor = colors.sheet
                                strokeColor = if (isSelected) colors.terracotta else colors.rule
                            }
                        }

                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(item.x, item.y),
                            size = Size(item.width, item.height),
                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                        )
                        drawRoundRect(
                            color = if (isSelected) colors.terracotta else strokeColor,
                            topLeft = Offset(item.x, item.y),
                            size = Size(item.width, item.height),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                            style = Stroke(width = if (isSelected || item.depth <= 1) 2.dp.toPx() else 1.2.dp.toPx())
                        )

                        val textY = item.y + ((item.height - item.textLayout.size.height) / 2f)
                        drawText(
                            textLayoutResult = item.textLayout,
                            topLeft = Offset(item.x + item.padX, textY)
                        )
                    }
                }
            }

            selectedNode?.let { picked ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 12.dp, end = 176.dp),
                    color = colors.sheet,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.5f)),
                    shadowElevation = if (colors.isDark) 0.dp else 4.dp
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MarkdownInlineText(
                                text = picked.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { selectedNode = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.cancelLabel,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (picked.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            MarkdownInlineText(
                                text = picked.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted
                            )
                        }
                        val canDeletePicked = onDeleteNode != null && picked.id != root.id
                        if (onAddChildToNode != null || canDeletePicked) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onAddChildToNode != null) {
                                    Surface(
                                        onClick = { onAddChildToNode(picked.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.accentSoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = colors.terracotta,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = strings.addNodeShortCta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.terracotta,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                if (canDeletePicked) {
                                    Surface(
                                        onClick = {
                                            selectedNode = null
                                            onDeleteNode?.invoke(picked)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.errorContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = LucideIcons.Trash2,
                                                contentDescription = strings.deleteMindMapNodeCta,
                                                tint = colors.error,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = strings.deleteMindMapNodeCta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.error,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
                    IconButton(onClick = { scale = (scale - 0.18f).coerceAtLeast(0.3f) }) {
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
                    IconButton(onClick = { scale = (scale + 0.18f).coerceAtMost(2.4f) }) {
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

private fun categoryBorderColor(
    category: String,
    slate: Color,
    error: Color,
    warning: Color,
    success: Color
): Color = when (category.lowercase()) {
    "risk" -> error
    "idea", "question" -> warning
    "role" -> success
    else -> slate
}

private fun layoutDynamicMindMapTree(
    root: MindMapNode,
    columnGap: Float,
    rowGap: Float,
    padX: Float,
    padY: Float,
    minNodeWidth: Float,
    maxWidthForDepth: (Int) -> Float,
    measureNode: (MindMapNode, Int, Float) -> TextLayoutResult
): List<PositionedMindNode> {
    if (root.label.isBlank()) return emptyList()

    // First pass: measure each node and compute the maximum box width per depth column so columns align cleanly.
    val measuredMap = HashMap<String, Pair<TextLayoutResult, Pair<Float, Float>>>()
    val maxWidthByDepth = HashMap<Int, Float>()

    fun measureRec(node: MindMapNode, depth: Int) {
        val textMaxW = (maxWidthForDepth(depth) - padX * 2f).coerceAtLeast(80f)
        val layout = measureNode(node, depth, textMaxW)
        val boxW = max(minNodeWidth, layout.size.width + padX * 2f)
        val boxH = layout.size.height + padY * 2f
        measuredMap[node.id] = layout to (boxW to boxH)
        maxWidthByDepth[depth] = max(maxWidthByDepth[depth] ?: 0f, boxW)
        node.children.filter { it.label.isNotBlank() }.forEach { child ->
            measureRec(child, depth + 1)
        }
    }
    measureRec(root, 0)

    val depthStartX = HashMap<Int, Float>()
    var runningX = 24f
    val maxDepth = maxWidthByDepth.keys.maxOrNull() ?: 0
    for (d in 0..maxDepth) {
        depthStartX[d] = runningX
        runningX += (maxWidthByDepth[d] ?: minNodeWidth) + columnGap
    }

    val result = mutableListOf<PositionedMindNode>()
    var nextLeafY = 24f

    fun place(node: MindMapNode, depth: Int, parent: PositionedMindNode?): PositionedMindNode {
        val (layout, dims) = measuredMap[node.id]!!
        val (w, h) = dims
        val x = depthStartX[depth] ?: 24f

        val visibleChildren = node.children.filter { it.label.isNotBlank() }
        if (visibleChildren.isEmpty()) {
            val y = nextLeafY
            nextLeafY += h + rowGap
            val placed = PositionedMindNode(node, depth, x, y, w, h, layout, padX, parent)
            result += placed
            return placed
        }

        val stub = PositionedMindNode(node, depth, x, 0f, w, h, layout, padX, parent)
        val childNodes = visibleChildren.map { child -> place(child, depth + 1, stub) }
        val minY = childNodes.minOf { it.y }
        val maxY = childNodes.maxOf { it.y + it.height }
        val centeredY = ((minY + maxY) / 2f) - (h / 2f)
        val finalNode = stub.copy(y = centeredY)

        for (i in result.indices) {
            if (result[i].parent === stub) {
                result[i] = result[i].copy(parent = finalNode)
            }
        }
        result += finalNode
        return finalNode
    }

    place(root, 0, null)
    return result
}
