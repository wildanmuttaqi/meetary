package com.atol.meetary.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atol.meetary.ui.theme.InkLight
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import com.atol.meetary.ui.theme.PaperLight
import com.atol.meetary.ui.theme.TerracottaLight

// Draws the exact 64x64 vector geometry as ic_launcher_foreground.xml directly on Canvas.
@Composable
fun MeetaryMonogram(
    modifier: Modifier = Modifier,
    boxSize: Dp = 36.dp
) {
    val colors = MeetaryThemeTokens.colors
    val tileShape = RoundedCornerShape((boxSize.value * 0.24f).dp)
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(tileShape)
            .background(PaperLight)
            .border(1.dp, if (colors.isDark) Color(0xFF4A433B) else colors.rule, tileShape)
            .padding((boxSize.value * 0.08f).dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / 64f
            val sy = size.height / 64f

            val mPath = Path().apply {
                moveTo(14f * sx, 47f * sy)
                lineTo(14f * sx, 18f * sy)
                lineTo(20.2f * sx, 18f * sy)
                lineTo(32f * sx, 35.8f * sy)
                lineTo(43.8f * sx, 18f * sy)
                lineTo(50f * sx, 18f * sy)
                lineTo(50f * sx, 47f * sy)
                lineTo(44.2f * sx, 47f * sy)
                lineTo(44.2f * sx, 28.4f * sy)
                lineTo(33.8f * sx, 43.8f * sy)
                lineTo(30.2f * sx, 43.8f * sy)
                lineTo(19.8f * sx, 28.4f * sy)
                lineTo(19.8f * sx, 47f * sy)
                close()
            }
            drawPath(path = mPath, color = InkLight)

            // Serif terminals matching ic_launcher_foreground.xml
            drawRect(InkLight, Offset(11.5f * sx, 17f * sy), Size(10f * sx, 2.4f * sy))
            drawRect(InkLight, Offset(42.5f * sx, 17f * sy), Size(10f * sx, 2.4f * sy))
            drawRect(InkLight, Offset(11.5f * sx, 45.6f * sy), Size(10.8f * sx, 2.4f * sy))
            drawRect(InkLight, Offset(41.7f * sx, 45.6f * sy), Size(10.8f * sx, 2.4f * sy))

            // Terracotta recording dot
            drawCircle(
                color = TerracottaLight,
                radius = 4.3f * minOf(sx, sy),
                center = Offset(50.5f * sx, 12.5f * sy)
            )
        }
    }
}

@Composable
fun MeetaryMastheadTitle(
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MeetaryMonogram(boxSize = 34.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Meetary",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink
        )
    }
}

@Composable
fun AcousticMeter(
    bars: List<Float>,
    isActive: Boolean,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val reducedMotion = MeetaryThemeTokens.reducedMotion
    val activeBarColor = if (isActive && !isPaused) colors.terracotta else colors.inkMuted.copy(alpha = 0.45f)
    val baselineColor = colors.rule

    Canvas(modifier = modifier) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 5.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f

        drawLine(
            color = baselineColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 1.dp.toPx()
        )

        bars.forEachIndexed { index, rawLevel ->
            val level = if (reducedMotion && isActive && !isPaused) {
                0.28f + ((index % 4) * 0.12f)
            } else {
                rawLevel.coerceIn(0.06f, 1f)
            }
            val barHeight = (size.height * 0.86f * level).coerceAtLeast(6.dp.toPx())
            val left = index * (barWidth + gap)
            val top = centerY - (barHeight / 2f)
            val alpha = 0.42f + (0.58f * (index.toFloat() / count.toFloat()))
            drawRoundRect(
                color = activeBarColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
