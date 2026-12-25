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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.ui.components.MarkdownParser
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens

private data class PositionedNode(
    val node: MindMapNode,
    val depth: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val parent: PositionedNode?
)

@Composable
fun InteractiveMindMapCanvas(
    root: MindMapNode,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val textMeasurer = rememberTextMeasurer()

    var scale by remember(root) { mutableFloatStateOf(0.85f) }
    var offset by remember(root) { mutableStateOf(Offset(28f, 36f)) }

    val positionedNodes = remember(root) { layoutMindMapTree(root) }

    val rootTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = Color.White
    )
    val branchTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        color = colors.ink
    )
    val leafTextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        color = colors.ink
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(450.dp),
        color = colors.sheetTinted.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.rule)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .pointerInput(root) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.35f, 2.2f)
                            offset += pan
                        }
                    }
            ) {
                // Subtle dot-grid canvas background like modern whiteboard tools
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
                    // Draw smooth Bezier connectors first so nodes sit cleanly on top.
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
                            color = if (item.depth == 1) colors.slateInk.copy(alpha = 0.7f) else colors.inkMuted.copy(alpha = 0.4f),
                            style = Stroke(width = if (item.depth == 1) 2.6f else 1.8f)
                        )
                    }

                    positionedNodes.forEach { item ->
                        val fillColor: Color
                        val strokeColor: Color
                        val style: TextStyle

                        when {
                            item.depth == 0 -> {
                                fillColor = colors.heroSurface
                                strokeColor = colors.terracotta
                                style = rootTextStyle
                            }
                            item.depth == 1 -> {
                                fillColor = colors.sheet
                                strokeColor = categoryBorderColor(item.node.category, colors.slateInk, colors.error, colors.warning, colors.success)
                                style = branchTextStyle
                            }
                            else -> {
                                fillColor = colors.sheet
                                strokeColor = colors.rule
                                style = leafTextStyle
                            }
                        }

                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(item.x, item.y),
                            size = Size(item.width, item.height),
                            cornerRadius = CornerRadius(16f, 16f)
                        )
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(item.x, item.y),
                            size = Size(item.width, item.height),
                            cornerRadius = CornerRadius(16f, 16f),
                            style = Stroke(width = if (item.depth <= 1) 2.2f else 1.4f)
                        )

                        val styledLabel = MarkdownParser.buildInlineAnnotatedString(
                            raw = item.node.label,
                            codeBackground = if (item.depth == 0) Color.White.copy(alpha = 0.14f) else colors.sheetTinted,
                            codeTextColor = if (item.depth == 0) Color.White else colors.terracotta,
                            accentColor = colors.terracotta,
                            linkColor = colors.slateInk
                        )
                        val measured = textMeasurer.measure(
                            text = styledLabel,
                            style = style,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(
                                maxWidth = (item.width - 24f).toInt().coerceAtLeast(40),
                                maxHeight = (item.height - 12f).toInt().coerceAtLeast(24)
                            )
                        )
                        val textY = item.y + ((item.height - measured.size.height) / 2f)
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(item.x + 12f, textY)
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
                    IconButton(onClick = { scale = (scale - 0.2f).coerceAtLeast(0.35f) }) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = strings.mindMapZoomOut,
                            tint = colors.ink
                        )
                    }
                    IconButton(
                        onClick = {
                            scale = 0.85f
                            offset = Offset(28f, 36f)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = strings.mindMapResetView,
                            tint = colors.slateInk
                        )
                    }
                    IconButton(onClick = { scale = (scale + 0.2f).coerceAtMost(2.2f) }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = strings.mindMapZoomIn,
                            tint = colors.ink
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

private fun layoutMindMapTree(root: MindMapNode): List<PositionedNode> {
    if (root.label.isBlank()) return emptyList()
    val result = mutableListOf<PositionedNode>()
    val columnGap = 68f
    val rowGap = 20f
    var nextLeafY = 16f

    fun nodeDimensions(depth: Int): Pair<Float, Float> = when (depth) {
        0 -> 215f to 68f
        1 -> 208f to 58f
        else -> 218f to 52f
    }

    fun place(node: MindMapNode, depth: Int, parent: PositionedNode?): PositionedNode {
        val (w, h) = nodeDimensions(depth)
        val x = if (parent == null) 16f else parent.x + parent.width + columnGap

        val visibleChildren = node.children.filter { it.label.isNotBlank() }
        if (visibleChildren.isEmpty()) {
            val y = nextLeafY
            nextLeafY += h + rowGap
            val placed = PositionedNode(node, depth, x, y, w, h, parent)
            result += placed
            return placed
        }

        val stub = PositionedNode(node, depth, x, 0f, w, h, parent)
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
