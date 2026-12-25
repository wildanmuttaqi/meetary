package com.atol.meetary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.ChunkStatus
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.recording.ChunkPlaybackState
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import java.io.File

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
        ChunkStatus.PROCESSING -> Triple(strings.chunkStatusProcessing, colors.slateInk, colors.sheetTinted)
        ChunkStatus.DONE -> Triple(strings.chunkStatusDone, colors.success, colors.successContainer)
        ChunkStatus.FAILED -> Triple(strings.chunkStatusFailed, colors.error, colors.errorContainer)
        ChunkStatus.SKIPPED_SILENT -> Triple(strings.chunkStatusSkippedSilent, colors.inkMuted, colors.sheetTinted)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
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
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.segmentLabel(
                        chunk.sequenceIndex,
                        MeetingRepository.formatTimestamp(chunk.startOffsetMillis)
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasLocalAudio && onTogglePlay != null) {
                    IconButton(onClick = onTogglePlay) {
                        Icon(
                            imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isThisPlaying) strings.pauseChunkLabel else strings.playChunkLabel,
                            tint = colors.slateInk
                        )
                    }
                }
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (isThisActive && playbackState.durationMillis > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            val fraction = (playbackState.positionMillis.toFloat() / playbackState.durationMillis.toFloat())
                .coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = colors.slateInk,
                trackColor = colors.sheetTinted
            )
        }

        if (chunk.transcriptPreview.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = chunk.transcriptPreview,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (chunk.status == ChunkStatus.SKIPPED_SILENT && onRetry != null && hasLocalAudio) {
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = onRetry) {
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
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = chunk.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onRetry) {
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
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(colors.terracotta)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta
                    )
                ) {
                    Text(
                        text = actionLabel,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, colors.rule)
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            color = colors.ink,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = colors.terracotta
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted
        )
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
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onAction,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(text = actionLabel, color = accent)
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
        color = MeetaryThemeTokens.colors.rule
    )
}
