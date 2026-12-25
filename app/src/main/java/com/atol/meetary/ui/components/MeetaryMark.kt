package com.atol.meetary.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atol.meetary.R
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import com.atol.meetary.ui.theme.PaperLight

// Uses the exact same vector mark and warm paper tile as the Android adaptive launcher icon.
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
        Image(
            painter = painterResource(id = R.drawable.ic_meetary_mark),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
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
