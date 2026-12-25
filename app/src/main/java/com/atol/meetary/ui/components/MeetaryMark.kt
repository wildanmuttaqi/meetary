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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atol.meetary.ui.theme.HeroSurfaceLight
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import com.atol.meetary.ui.theme.OnHeroSurfaceLight
import com.atol.meetary.ui.theme.TerracottaLight

// Unified obsidian squircle + crisp geometric M + vermilion recording dot, 1:1 with launcher icon.
@Composable
fun MeetaryMonogram(
    modifier: Modifier = Modifier,
    boxSize: Dp = 36.dp
) {
    val colors = MeetaryThemeTokens.colors
    val tileShape = RoundedCornerShape((boxSize.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(tileShape)
            .background(HeroSurfaceLight)
            .border(
                width = 1.dp,
                color = if (colors.isDark) Color(0xFF2D3648) else Color(0xFF273042),
                shape = tileShape
            )
            .padding((boxSize.value * 0.08f).dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / 64f
            val sy = size.height / 64f

            val mPath = Path().apply {
                moveTo(14f * sx, 47f * sy)
                lineTo(14f * sx, 18f * sy)
                lineTo(20.6f * sx, 18f * sy)
                lineTo(32f * sx, 35.4f * sy)
                lineTo(43.4f * sx, 18f * sy)
                lineTo(50f * sx, 18f * sy)
                lineTo(50f * sx, 47f * sy)
                lineTo(43.8f * sx, 47f * sy)
                lineTo(43.8f * sx, 28.6f * sy)
                lineTo(33.8f * sx, 43.8f * sy)
                lineTo(30.2f * sx, 43.8f * sy)
                lineTo(20.2f * sx, 28.6f * sy)
                lineTo(20.2f * sx, 47f * sy)
                close()
            }
            drawPath(path = mPath, color = OnHeroSurfaceLight)

            drawCircle(
                color = TerracottaLight,
                radius = 4.6f * minOf(sx, sy),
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
        MeetaryMonogram(boxSize = 36.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Meetary",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            ),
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
    val activeBarColor = if (isActive && !isPaused) colors.terracotta else colors.inkMuted.copy(alpha = 0.4f)
    val baselineColor = colors.rule.copy(alpha = 0.7f)

    Canvas(modifier = modifier) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 4.5.dp.toPx()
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
                rawLevel.coerceIn(0.08f, 1f)
            }
            val barHeight = (size.height * 0.88f * level).coerceAtLeast(6.dp.toPx())
            val left = index * (barWidth + gap)
            val top = centerY - (barHeight / 2f)
            val alpha = 0.45f + (0.55f * (index.toFloat() / count.toFloat()))
            drawRoundRect(
                color = activeBarColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
