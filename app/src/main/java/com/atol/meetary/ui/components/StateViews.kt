package com.atol.meetary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.ChunkStatus
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.recording.ChunkPlaybackState
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import java.io.File

@Composable
fun ModernSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MeetaryThemeTokens.colors.sheet,
    borderColor: Color = MeetaryThemeTokens.colors.rule,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (MeetaryThemeTokens.colors.isDark) 0.dp else 1.5.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun ModernIconBadge(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 12.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ModernTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MeetaryThemeTokens.colors.ink,
    containerColor: Color = MeetaryThemeTokens.colors.sheetTinted
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ModernPillBadge(
    text: String,
    textColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ModernSegmentedTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.sheetTinted,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Surface(
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.sheet else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, colors.rule) else null,
                    shadowElevation = if (selected && !colors.isDark) 1.dp else 0.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.ink else colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChunkRow(
    chunk: AudioChunkEntity,
    onRetry: (() -> Unit)? = null,
    playbackState: ChunkPlaybackState? = null,
    onTogglePlay: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val hasLocalAudio = remember(chunk.filePath, chunk.updatedAtMillis) {
        chunk.filePath.isNotBlank() && File(chunk.filePath).let { it.exists() && it.length() > 256L }
    }
    val isThisPlaying = playbackState?.activeChunkId == chunk.id && playbackState.isPlaying
    val isThisActive = playbackState?.activeChunkId == chunk.id

    val (statusLabel, statusColor, statusBg) = when (chunk.status) {
        ChunkStatus.QUEUED -> Triple(strings.chunkStatusQueued, colors.inkMuted, colors.sheetTinted)
        ChunkStatus.PROCESSING -> Triple(strings.chunkStatusProcessing, colors.slateInk, colors.slateSoft)
        ChunkStatus.DONE -> Triple(strings.chunkStatusDone, colors.success, colors.successContainer)
        ChunkStatus.FAILED -> Triple(strings.chunkStatusFailed, colors.error, colors.errorContainer)
        ChunkStatus.SKIPPED_SILENT -> Triple(strings.chunkStatusSkippedSilent, colors.inkMuted, colors.sheetTinted)
    }

    ModernSurfaceCard(
        modifier = modifier.padding(vertical = 5.dp),
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusBg),
                    contentAlignment = Alignment.Center
                ) {
                    when (chunk.status) {
                        ChunkStatus.PROCESSING -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.slateInk
                        )
                        ChunkStatus.DONE -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(18.dp)
                        )
                        ChunkStatus.FAILED -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(18.dp)
                        )
                        ChunkStatus.QUEUED -> Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        ChunkStatus.SKIPPED_SILENT -> Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.segmentLabel(
                        chunk.sequenceIndex,
                        MeetingRepository.formatTimestamp(chunk.startOffsetMillis)
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasLocalAudio && onTogglePlay != null) {
                    ModernTonalIconButton(
                        icon = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isThisPlaying) strings.pauseChunkLabel else strings.playChunkLabel,
                        onClick = onTogglePlay,
                        tint = colors.slateInk,
                        containerColor = colors.slateSoft,
                        modifier = Modifier.size(34.dp)
                    )
                }
                ModernPillBadge(
                    text = statusLabel,
                    textColor = statusColor,
                    containerColor = statusBg
                )
            }
        }

        if (isThisActive && playbackState.durationMillis > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            val fraction = (playbackState.positionMillis.toFloat() / playbackState.durationMillis.toFloat())
                .coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = colors.slateInk,
                trackColor = colors.sheetTinted
            )
        }

        if (chunk.transcriptPreview.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = chunk.transcriptPreview,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (chunk.status == ChunkStatus.SKIPPED_SILENT && onRetry != null && hasLocalAudio) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = strings.processSilentChunkCta)
            }
        }

        if (chunk.status == ChunkStatus.FAILED && !chunk.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = chunk.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = strings.retryChunkCta)
                }
            }
        }
    }
}

@Composable
fun EditorialEmptyState(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    icon: ImageVector = Icons.Rounded.AutoAwesome,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    ModernSurfaceCard(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 20.dp),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ModernIconBadge(
                icon = icon,
                tint = colors.terracotta,
                containerColor = colors.accentSoft,
                size = 56.dp,
                iconSize = 26.dp,
                cornerRadius = 16.dp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.terracotta,
                            contentColor = colors.onTerracotta
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.rule),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = secondaryActionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditorialLoadingState(
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    ModernSurfaceCard(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = colors.terracotta
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink
            )
        }
    }
}

@Composable
fun EditorialAlertBanner(
    title: String,
    body: String,
    isError: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val container = if (isError) colors.errorContainer else colors.warningContainer
    val accent = if (isError) colors.error else colors.warning

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = container,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            ModernIconBadge(
                icon = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Info,
                tint = accent,
                containerColor = accent.copy(alpha = 0.14f),
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.ink
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun NotebookRule(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = MeetaryThemeTokens.colors.rule.copy(alpha = 0.7f)
    )
}
