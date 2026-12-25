package com.atol.meetary.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.ChunkStatus
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.recording.ChunkPlaybackState
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModernSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    containerColor: Color = MeetaryThemeTokens.colors.sheet,
    borderColor: Color = MeetaryThemeTokens.colors.rule,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedContainer = if (selected) colors.accentSoft else containerColor
    val resolvedBorder = if (selected) colors.terracotta else borderColor
    val borderWidth = if (selected) 1.5.dp else 1.dp

    val clickModifier = when {
        onLongClick != null -> Modifier
            .clip(shape)
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick
            )
        onClick != null -> Modifier
            .clip(shape)
            .clickable(onClick = onClick)
        else -> Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier),
        color = resolvedContainer,
        shape = shape,
        border = BorderStroke(borderWidth, resolvedBorder),
        shadowElevation = if (colors.isDark) 0.dp else 1.5.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SelectionCheckBadge(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    Surface(
        modifier = modifier.size(24.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.terracotta else colors.paper,
        border = BorderStroke(1.5.dp, if (selected) colors.terracotta else colors.rule)
    ) {
        if (selected) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopAppBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    TopAppBar(
        title = {
            Text(
                text = strings.selectedCountLabel(selectedCount),
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink
            )
        },
        navigationIcon = {
            Box(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
                ModernTonalIconButton(
                    icon = LucideIcons.X,
                    contentDescription = strings.cancelLabel,
                    onClick = onClose
                )
            }
        },
        actions = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 14.dp)
            ) {
                ModernTonalIconButton(
                    icon = LucideIcons.CheckSquare,
                    contentDescription = if (allSelected) strings.deselectAllLabel else strings.selectAllLabel,
                    onClick = onToggleSelectAll,
                    tint = if (allSelected) colors.terracotta else colors.ink,
                    containerColor = if (allSelected) colors.accentSoft else colors.sheet,
                    borderColor = if (allSelected) colors.terracotta.copy(alpha = 0.35f) else colors.rule
                )
                ModernTonalIconButton(
                    icon = LucideIcons.Trash2,
                    contentDescription = strings.confirmDeleteLabel,
                    onClick = onDelete,
                    enabled = selectedCount > 0,
                    tint = colors.error,
                    containerColor = colors.errorContainer,
                    borderColor = colors.error.copy(alpha = 0.3f)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.paper,
            titleContentColor = colors.ink
        )
    )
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

// Sleek bordered squircle header button housing crisp Lucide stroke icons (no chunky filled circles).
@Composable
fun ModernTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MeetaryThemeTokens.colors.ink,
    containerColor: Color = MeetaryThemeTokens.colors.sheet,
    borderColor: Color = MeetaryThemeTokens.colors.rule
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(38.dp),
        shape = RoundedCornerShape(11.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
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

// Segmented tab bar with spring-animated gliding active pill indicator.
@Composable
fun ModernSegmentedTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val reducedMotion = MeetaryThemeTokens.reducedMotion
    val count = tabs.size.coerceAtLeast(1)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.sheetTinted,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.rule.copy(alpha = 0.7f))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / count
            val targetOffset = segmentWidth * selectedIndex.coerceIn(0, count - 1)
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMedium
                    )
                },
                label = "segmented_tab_indicator"
            )

            Surface(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(10.dp),
                color = colors.sheet,
                border = BorderStroke(1.dp, colors.rule),
                shadowElevation = if (colors.isDark) 0.dp else 1.5.dp
            ) {}

            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                tabs.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (selected) colors.ink else colors.inkMuted,
                        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
                        label = "segmented_tab_text_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(index) }
                            )
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// Smooth directional slide + fade transition between peer tabs, respecting reduced motion.
@Composable
fun ModernTabAnimatedContent(
    targetTab: Int,
    modifier: Modifier = Modifier,
    label: String = "tab_content_transition",
    content: @Composable (Int) -> Unit
) {
    val reducedMotion = MeetaryThemeTokens.reducedMotion
    AnimatedContent(
        targetState = targetTab,
        modifier = modifier,
        label = label,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val forward = targetState > initialState
                val enterSlide = slideInHorizontally(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    initialOffsetX = { width -> if (forward) width / 8 else -width / 8 }
                ) + fadeIn(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing))
                val exitSlide = slideOutHorizontally(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    targetOffsetX = { width -> if (forward) -width / 10 else width / 10 }
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
                enterSlide togetherWith exitSlide
            }
        }
    ) { tab ->
        content(tab)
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
                        borderColor = colors.slateInk.copy(alpha = 0.25f),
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
            MarkdownInlineText(
                text = chunk.transcriptPreview.replace("\n", " "),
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
    icon: ImageVector = LucideIcons.AudioLines,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    ModernSurfaceCard(
        modifier = modifier.padding(vertical = 8.dp),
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
                size = 54.dp,
                iconSize = 24.dp,
                cornerRadius = 15.dp
            )
            Spacer(modifier = Modifier.height(16.dp))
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
        modifier = modifier.padding(vertical = 8.dp),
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
                icon = if (isError) LucideIcons.AlertCircle else LucideIcons.Info,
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

// Pixel-coupled NestedScroll controller that morphs a single header smoothly between expanded (0f) and compact (1f).
@Stable
class CollapsingHeaderState(
    private val maxCollapsePx: Float,
    private val canCollapse: () -> Boolean,
    private val isListAtTop: () -> Boolean
) {
    var collapseFraction by mutableFloatStateOf(0f)
        private set

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val deltaY = available.y
            if (maxCollapsePx <= 1f) return Offset.Zero
            if (deltaY < 0f && collapseFraction < 1f && (canCollapse() || collapseFraction > 0f)) {
                val prev = collapseFraction
                val next = (prev - deltaY / maxCollapsePx).coerceIn(0f, 1f)
                collapseFraction = next
                val consumedY = -(next - prev) * maxCollapsePx
                return Offset(0f, consumedY)
            }
            if (deltaY > 0f && collapseFraction > 0f && isListAtTop()) {
                val prev = collapseFraction
                val next = (prev - deltaY / maxCollapsePx).coerceIn(0f, 1f)
                collapseFraction = next
                val consumedY = -(next - prev) * maxCollapsePx
                return Offset(0f, consumedY)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (collapseFraction in 0.01f..0.99f) {
                val target = if (collapseFraction >= 0.45f) 1f else 0f
                animate(
                    initialValue = collapseFraction,
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { value, _ ->
                    collapseFraction = value
                }
            }
            return Velocity.Zero
        }
    }

    fun resetExpanded() {
        collapseFraction = 0f
    }
}

@Composable
fun rememberCollapsingHeaderState(
    collapseRange: Dp = 156.dp,
    canCollapse: () -> Boolean,
    isListAtTop: () -> Boolean
): CollapsingHeaderState {
    val maxPx = with(LocalDensity.current) { collapseRange.toPx() }
    return remember(maxPx) {
        CollapsingHeaderState(
            maxCollapsePx = maxPx,
            canCollapse = canCollapse,
            isListAtTop = isListAtTop
        )
    }
}
