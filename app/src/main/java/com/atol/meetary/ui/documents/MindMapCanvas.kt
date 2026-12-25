package com.atol.meetary.ui.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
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
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = colors.onTerracotta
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
            .height(440.dp),
        color = colors.sheetTinted.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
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
                            color = if (item.depth == 1) colors.slateInk.copy(alpha = 0.65f) else colors.rule,
                            style = Stroke(width = if (item.depth == 1) 2.5f else 1.8f)
                        )
                    }

                    positionedNodes.forEach { item ->
                        val fillColor: Color
                        val strokeColor: Color
                        val style: TextStyle

                        when {
                            item.depth == 0 -> {
                                fillColor = colors.terracotta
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
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(item.x, item.y),
                            size = Size(item.width, item.height),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = if (item.depth == 1) 2.2f else 1.4f)
                        )

                        val measured = textMeasurer.measure(
                            text = item.node.label,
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

            // Accessible zoom & reset controls as non-gesture alternatives.
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                color = colors.sheet,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.rule)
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
        0 -> 210f to 66f
        1 -> 205f to 58f
        else -> 215f to 52f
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

        // Reserve placeholder first, then center vertically over its children.
        val stub = PositionedNode(node, depth, x, 0f, w, h, parent)
        val childNodes = visibleChildren.map { child -> place(child, depth + 1, stub) }
        val minY = childNodes.minOf { it.y }
        val maxY = childNodes.maxOf { it.y + it.height }
        val centeredY = ((minY + maxY) / 2f) - (h / 2f)
        val finalNode = stub.copy(y = centeredY)

        // Update children's parent reference to the finalized coordinates.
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
