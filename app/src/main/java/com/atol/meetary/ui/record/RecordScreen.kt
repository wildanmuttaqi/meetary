package com.atol.meetary.ui.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.AcousticMeter
import com.atol.meetary.ui.components.ChunkRow
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.ModernIconBadge
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import com.atol.meetary.ui.theme.TabularTimerStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordScreen(
    viewModel: RecordViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMeetingFinished: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkNoteDraft by remember { mutableStateOf("") }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    var askedNotificationOnce by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startRecording()
    }

    fun startRecordingWithNotificationCheck() {
        val needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationOnce &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotifPerm) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startRecording()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.navEvents.collect { event ->
                when (event) {
                    is RecordNavEvent.OpenCompletedMeeting -> onMeetingFinished(event.meetingId)
                }
            }
        }
    }

    if (showBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.bookmarkDialogTitle) },
            text = {
                OutlinedTextField(
                    value = bookmarkNoteDraft,
                    onValueChange = { bookmarkNoteDraft = it },
                    placeholder = { Text(text = strings.bookmarkNoteHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addBookmark(bookmarkNoteDraft)
                        bookmarkNoteDraft = ""
                        showBookmarkDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta
                    )
                ) {
                    Text(text = strings.saveLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    fun requestRequiredPermissions() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    Scaffold(
        containerColor = colors.paper,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.recordScreenTitle,
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
                        ModernTonalIconButton(
                            icon = LucideIcons.ArrowLeft,
                            contentDescription = strings.detailBackLabel,
                            onClick = onBack
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.paper,
                    titleContentColor = colors.ink
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!state.hasApiKey) {
                    item(key = "key_warning") {
                        EditorialAlertBanner(
                            title = strings.apiKeyMissingTitle,
                            body = strings.apiKeyWarningDuringRecord,
                            isError = false,
                            actionLabel = strings.configureApiKeyCta,
                            onAction = onOpenSettings
                        )
                    }
                }

                state.session.errorMessage?.let { errorMsg ->
                    item(key = "rec_error") {
                        EditorialAlertBanner(
                            title = strings.statusAttention,
                            body = errorMsg,
                            isError = true
                        )
                    }
                }

                if (!hasMicPermission) {
                    item(key = "mic_permission") {
                        ModernSurfaceCard(
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(22.dp)
                        ) {
                            ModernIconBadge(
                                icon = Icons.Rounded.Mic,
                                tint = colors.terracotta,
                                containerColor = colors.accentSoft,
                                size = 48.dp,
                                iconSize = 24.dp,
                                cornerRadius = 14.dp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = strings.micPermissionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.micPermissionBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = { requestRequiredPermissions() },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.terracotta,
                                    contentColor = colors.onTerracotta
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = strings.grantMicPermissionCta)
                            }
                        }
                    }
                } else if (!state.session.isActive) {
                    item(key = "pre_record_console") {
                        ModernSurfaceCard(
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Text(
                                text = strings.meetingTitleLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.draftTitle,
                                onValueChange = viewModel::onDraftTitleChanged,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = strings.meetingTitleHint,
                                        color = colors.inkMuted
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.paper,
                                    unfocusedContainerColor = colors.paper,
                                    focusedBorderColor = colors.slateInk,
                                    unfocusedBorderColor = colors.rule,
                                    focusedTextColor = colors.ink,
                                    unfocusedTextColor = colors.ink
                                )
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = strings.meetingLocationLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.draftLocation,
                                onValueChange = viewModel::onDraftLocationChanged,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = strings.meetingLocationHint,
                                        color = colors.inkMuted
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LucideIcons.MapPin,
                                        contentDescription = null,
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.paper,
                                    unfocusedContainerColor = colors.paper,
                                    focusedBorderColor = colors.slateInk,
                                    unfocusedBorderColor = colors.rule,
                                    focusedTextColor = colors.ink,
                                    unfocusedTextColor = colors.ink
                                )
                            )

                            if (state.projects.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = strings.assignProjectCta,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = state.selectedProjectId == null,
                                        onClick = { viewModel.onProjectSelected(null) },
                                        label = { Text(text = strings.standaloneOption) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = colors.paper,
                                            labelColor = colors.ink,
                                            selectedContainerColor = colors.slateInk,
                                            selectedLabelColor = colors.onSlateInk
                                        )
                                    )
                                    state.projects.forEach { proj ->
                                        FilterChip(
                                            selected = state.selectedProjectId == proj.project.id,
                                            onClick = { viewModel.onProjectSelected(proj.project.id) },
                                            label = { Text(text = proj.project.name) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = colors.paper,
                                                labelColor = colors.ink,
                                                selectedContainerColor = colors.slateInk,
                                                selectedLabelColor = colors.onSlateInk
                                            )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = strings.projectTagLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.draftProjectTag,
                                onValueChange = viewModel::onDraftProjectTagChanged,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = strings.projectTagHint,
                                        color = colors.inkMuted
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.paper,
                                    unfocusedContainerColor = colors.paper,
                                    focusedBorderColor = colors.slateInk,
                                    unfocusedBorderColor = colors.rule,
                                    focusedTextColor = colors.ink,
                                    unfocusedTextColor = colors.ink
                                )
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = strings.templateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MeetingTemplate.entries.forEach { tmpl ->
                                    FilterChip(
                                        selected = state.selectedTemplate == tmpl,
                                        onClick = { viewModel.onTemplateSelected(tmpl) },
                                        label = { Text(text = strings.templateName(tmpl)) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = colors.paper,
                                            labelColor = colors.ink,
                                            selectedContainerColor = colors.slateInk,
                                            selectedLabelColor = colors.onSlateInk
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                color = colors.sheetTinted,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.readyToRecordHint(state.chunkMinutesSetting),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = ::startRecordingWithNotificationCheck,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.terracotta,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.beginCaptureCta,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                } else {
                    item(key = "live_console") {
                        LiveCaptureConsole(
                            title = state.session.meetingTitle,
                            isPaused = state.session.isPaused,
                            elapsedMillis = state.session.elapsedMillis,
                            chunkIndex = state.session.currentChunkIndex,
                            chunkElapsedMillis = state.session.currentChunkElapsedMillis,
                            chunkTargetMillis = state.session.chunkTargetMillis,
                            bars = state.session.amplitudeBars,
                            onPause = viewModel::pauseRecording,
                            onResume = viewModel::resumeRecording,
                            onFlushChunk = viewModel::sendChunkNow,
                            onMarkMoment = { showBookmarkDialog = true },
                            onStop = viewModel::stopAndSummarize
                        )
                    }

                    if (state.bookmarks.isNotEmpty()) {
                        item(key = "bookmarks_section") {
                            ModernSurfaceCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = strings.bookmarksTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                state.bookmarks.forEach { bm ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ModernPillBadge(
                                            text = MeetingRepository.formatTimestamp(bm.offsetMillis),
                                            textColor = colors.terracotta,
                                            containerColor = colors.accentSoft
                                        )
                                        Text(
                                            text = bm.note.ifBlank { strings.markMomentCta },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.ink
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "chunks_header") {
                        Text(
                            text = strings.liveChunkFeedTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }

                    if (state.chunks.isEmpty()) {
                        item(key = "chunks_empty") {
                            ModernSurfaceCard(cornerRadius = 14.dp, contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = strings.liveChunkFeedEmpty,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            }
                        }
                    } else {
                        items(
                            items = state.chunks.sortedByDescending { it.sequenceIndex },
                            key = { it.id }
                        ) { chunk ->
                            ChunkRow(
                                chunk = chunk,
                                onRetry = { viewModel.retryChunk(chunk.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCaptureConsole(
    title: String,
    isPaused: Boolean,
    elapsedMillis: Long,
    chunkIndex: Int,
    chunkElapsedMillis: Long,
    chunkTargetMillis: Long,
    bars: List<Float>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFlushChunk: () -> Unit,
    onMarkMoment: () -> Unit,
    onStop: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val reducedMotion = MeetaryThemeTokens.reducedMotion

    val pulseAlpha = if (!isPaused && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "record_dot_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        ).value
    } else {
        1f
    }

    val chunkProgress = (chunkElapsedMillis.toFloat() / chunkTargetMillis.coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)

    Surface(
        color = colors.heroSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, if (isPaused) colors.warning.copy(alpha = 0.5f) else colors.terracotta.copy(alpha = 0.55f)),
        shadowElevation = if (colors.isDark) 0.dp else 6.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = if (isPaused) colors.warning.copy(alpha = 0.18f) else colors.terracotta.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(if (isPaused) colors.warning else colors.terracotta)
                        )
                        Text(
                            text = if (isPaused) strings.recordingPausedState else strings.recordingActiveState,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPaused) Color(0xFFFBD38D) else Color(0xFFFFB4A8)
                        )
                    }
                }

                Surface(
                    onClick = onMarkMoment,
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.10f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = colors.onHeroSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.markMomentCta,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onHeroSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onHeroMuted
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = MeetingRepository.formatTimestamp(elapsedMillis),
                style = TabularTimerStyle,
                color = colors.onHeroSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = Color.Black.copy(alpha = 0.25f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AcousticMeter(
                    bars = bars,
                    isActive = true,
                    isPaused = isPaused,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .height(64.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.activeChunkProgress(
                    chunkIndex,
                    MeetingRepository.formatTimestamp(chunkElapsedMillis),
                    MeetingRepository.formatTimestamp(chunkTargetMillis)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onHeroMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { chunkProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = colors.terracotta,
                trackColor = Color.White.copy(alpha = 0.12f)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = if (isPaused) onResume else onPause,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = colors.onHeroSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPaused) strings.resumeCta else strings.pauseCta,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onHeroSurface
                        )
                    }
                }

                Surface(
                    onClick = onFlushChunk,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = null,
                            tint = colors.onHeroSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.sendChunkNowCta,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onHeroSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.stopAndSummarizeCta,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
