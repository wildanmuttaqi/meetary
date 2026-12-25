package com.atol.meetary.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atol.meetary.ui.theme.MeetaryThemeTokens

@Composable
fun MeetaryMonogram(
    modifier: Modifier = Modifier,
    boxSize: Dp = 36.dp
) {
    val colors = MeetaryThemeTokens.colors
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.sheet)
            .border(1.dp, colors.rule, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "M",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (boxSize.value * 0.56f).sp,
            color = colors.ink
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-5).dp, y = 5.dp)
                .size((boxSize.value * 0.2f).dp)
                .clip(CircleShape)
                .background(colors.terracotta)
        )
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
