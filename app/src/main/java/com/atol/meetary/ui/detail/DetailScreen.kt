package com.atol.meetary.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.MeetingPhotoEntity
import com.atol.meetary.data.local.MeetingStatus
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.remote.GeminiPrompts
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.media.PhotoWatermarkManager
import com.atol.meetary.ui.components.ChunkRow
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownContent
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSegmentedTabBar
import com.atol.meetary.ui.components.ModernTabAnimatedContent
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.components.NotebookRule
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.tasks.ReminderPresetDialog
import com.atol.meetary.ui.tasks.openCalendarInsertIntent
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isAsking by viewModel.isAskingQuestion.collectAsStateWithLifecycle()
    val askError by viewModel.askError.collectAsStateWithLifecycle()
    val isApplyingAiEdit by viewModel.isApplyingAiEdit.collectAsStateWithLifecycle()
    val aiEditError by viewModel.aiEditError.collectAsStateWithLifecycle()
    val isSavingPhoto by viewModel.isSavingPhoto.collectAsStateWithLifecycle()

    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showProjectTagDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showAiEditDialog by remember { mutableStateOf(false) }
    var showEditOverviewDialog by remember { mutableStateOf(false) }
    var showEditDecisionsDialog by remember { mutableStateOf(false) }
    var showEditParticipantsDialog by remember { mutableStateOf(false) }
    var showEditAgendaDialog by remember { mutableStateOf(false) }
    var showEditOpenIssuesDialog by remember { mutableStateOf(false) }
    var showAddActionDialog by remember { mutableStateOf(false) }
    var reminderTarget by remember { mutableStateOf<ActionItemEntity?>(null) }
    var previewPhoto by remember { mutableStateOf<MeetingPhotoEntity?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    var renameDraft by remember { mutableStateOf("") }
    var locationDraft by remember { mutableStateOf("") }
    var aiEditInstructionDraft by remember { mutableStateOf("") }
    var tagDraft by remember { mutableStateOf("") }
    var overviewDraft by remember { mutableStateOf("") }
    var decisionsDraft by remember { mutableStateOf("") }
    var participantsDraft by remember { mutableStateOf("") }
    var agendaDraft by remember { mutableStateOf("") }
    var openIssuesDraft by remember { mutableStateOf("") }
    var actionDescDraft by remember { mutableStateOf("") }
    var actionOwnerDraft by remember { mutableStateOf("") }
    var actionDueDraft by remember { mutableStateOf("") }
    var transcriptQuery by remember { mutableStateOf("") }
    var askQuestionDraft by remember { mutableStateOf("") }

    val readyDetails = (uiState as? DetailUiState.Ready)?.details

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMarkdown(uri, strings.exportedSnackbar)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdf(uri, strings.exportedSnackbar)
        }
    }

    val photoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPhotosFromUris(uris, strings.photoAddedSnackbar)
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            viewModel.addPhotoFromCameraFile(file, strings.photoAddedSnackbar)
        } else if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val (file, uri) = PhotoWatermarkManager.createTempCameraCapture(context)
            pendingCameraFile = file
            takePhotoLauncher.launch(uri)
        }.onFailure { err ->
            scope.launch {
                snackbarHostState.showSnackbar(err.localizedMessage ?: "Kamera tidak tersedia")
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopAudioPlayback() }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.navEvents.collect { event ->
                when (event) {
                    DetailNavEvent.Deleted -> onBack()
                    is DetailNavEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                    is DetailNavEvent.SharePdfUri -> {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            putExtra(Intent.EXTRA_STREAM, event.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, strings.sharePdfCta))
                    }
                }
            }
        }
    }

    if (showDeleteDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            title = { Text(text = strings.deleteDialogTitle) },
            text = { Text(text = strings.deleteDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteMeeting()
                    }
                ) {
                    Text(text = strings.confirmDeleteLabel, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showRenameDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.renameDialogTitle) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameMeeting(renameDraft)
                        showRenameDialog = false
                    },
                    enabled = renameDraft.isNotBlank()
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showLocationDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.editLocationCta) },
            text = {
                OutlinedTextField(
                    value = locationDraft,
                    onValueChange = { locationDraft = it },
                    placeholder = { Text(text = strings.meetingLocationHint) },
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
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateLocation(locationDraft)
                        showLocationDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showAiEditDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isApplyingAiEdit) {
                    viewModel.clearAiEditError()
                    showAiEditDialog = false
                }
            },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Sparkles,
                        contentDescription = null,
                        tint = colors.terracotta,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(text = strings.aiEditDialogTitle)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.aiEditDialogHelper,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            strings.aiEditQuickTasksChip,
                            strings.aiEditQuickDetailsChip,
                            strings.aiEditQuickDecisionsChip
                        ).forEach { chipPrompt ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    aiEditInstructionDraft = chipPrompt
                                    viewModel.clearAiEditError()
                                },
                                label = { Text(text = chipPrompt, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.paper,
                                    labelColor = colors.ink
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = aiEditInstructionDraft,
                        onValueChange = {
                            aiEditInstructionDraft = it
                            if (aiEditError != null) viewModel.clearAiEditError()
                        },
                        placeholder = { Text(text = strings.aiEditInputPlaceholder) },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isApplyingAiEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isApplyingAiEdit) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.terracotta
                            )
                            Text(
                                text = strings.aiEditApplyingLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.slateInk
                            )
                        }
                    }
                    aiEditError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.applyAiEdit(aiEditInstructionDraft) {
                            aiEditInstructionDraft = ""
                            showAiEditDialog = false
                        }
                    },
                    enabled = !isApplyingAiEdit && aiEditInstructionDraft.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta
                    )
                ) {
                    Text(text = strings.aiEditApplyCta)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAiEditError()
                        showAiEditDialog = false
                    },
                    enabled = !isApplyingAiEdit
                ) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    previewPhoto?.let { photo ->
        if (readyDetails != null) {
            WatermarkedPhotoPreviewDialog(
                photo = photo,
                meetingTitle = readyDetails.meeting.title,
                location = readyDetails.meeting.location,
                createdAtMillis = readyDetails.meeting.createdAtMillis,
                durationMillis = readyDetails.meeting.durationMillis,
                onDismiss = { previewPhoto = null },
                onDelete = {
                    viewModel.deletePhoto(photo.id)
                    previewPhoto = null
                }
            )
        }
    }

    if (showProjectTagDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showProjectTagDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.editProjectTagCta) },
            text = {
                OutlinedTextField(
                    value = tagDraft,
                    onValueChange = { tagDraft = it },
                    placeholder = { Text(text = strings.projectTagHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateProjectTag(tagDraft)
                        showProjectTagDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProjectTagDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showTemplateDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.changeTemplateCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MeetingTemplate.entries.forEach { tmpl ->
                        TextButton(
                            onClick = {
                                showTemplateDialog = false
                                viewModel.regenerateSummary(tmpl)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.templateName(tmpl),
                                color = if (readyDetails.meeting.template == tmpl) colors.terracotta else colors.ink
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditOverviewDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showEditOverviewDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.overviewSectionTitle) },
            text = {
                OutlinedTextField(
                    value = overviewDraft,
                    onValueChange = { overviewDraft = it },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateOverview(overviewDraft)
                        showEditOverviewDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditOverviewDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditDecisionsDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showEditDecisionsDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.decisionsSectionTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.editDecisionsHelper,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    OutlinedTextField(
                        value = decisionsDraft,
                        onValueChange = { decisionsDraft = it },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateDecisions(decisionsDraft)
                        showEditDecisionsDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDecisionsDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditParticipantsDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showEditParticipantsDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.editParticipantsCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.editParticipantsHelper,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    OutlinedTextField(
                        value = participantsDraft,
                        onValueChange = { participantsDraft = it },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateParticipants(participantsDraft)
                        showEditParticipantsDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditParticipantsDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditAgendaDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showEditAgendaDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.editAgendaCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.editAgendaHelper,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    OutlinedTextField(
                        value = agendaDraft,
                        onValueChange = { agendaDraft = it },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateAgenda(agendaDraft)
                        showEditAgendaDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditAgendaDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditOpenIssuesDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showEditOpenIssuesDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.editOpenIssuesCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.editOpenIssuesHelper,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                    OutlinedTextField(
                        value = openIssuesDraft,
                        onValueChange = { openIssuesDraft = it },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateOpenIssues(openIssuesDraft)
                        showEditOpenIssuesDialog = false
                    }
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditOpenIssuesDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showAddActionDialog && readyDetails != null) {
        AlertDialog(
            onDismissRequest = { showAddActionDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.addActionItemCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = actionDescDraft,
                        onValueChange = { actionDescDraft = it },
                        label = { Text(text = strings.actionDescLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = actionOwnerDraft,
                        onValueChange = { actionOwnerDraft = it },
                        label = { Text(text = strings.actionOwnerLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = actionDueDraft,
                        onValueChange = { actionDueDraft = it },
                        label = { Text(text = strings.actionDueLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addActionItem(actionDescDraft, actionOwnerDraft, actionDueDraft)
                        actionDescDraft = ""
                        actionOwnerDraft = ""
                        actionDueDraft = ""
                        showAddActionDialog = false
                    },
                    enabled = actionDescDraft.isNotBlank()
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddActionDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    reminderTarget?.let { target ->
        if (readyDetails != null) {
            ReminderPresetDialog(
                hasExistingReminder = target.reminderAtMillis != null,
                onDismiss = { reminderTarget = null },
                onSelectMillis = { triggerAt ->
                    viewModel.scheduleReminder(target, readyDetails.meeting.title, triggerAt)
                    reminderTarget = null
                    scope.launch { snackbarHostState.showSnackbar(strings.reminderScheduledSnackbar) }
                },
                onClear = {
                    viewModel.clearReminder(target.id)
                    reminderTarget = null
                    scope.launch { snackbarHostState.showSnackbar(strings.reminderClearedSnackbar) }
                }
            )
        }
    }

    Scaffold(
        containerColor = colors.paper,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 12.dp)) {
                        ModernTonalIconButton(
                            icon = LucideIcons.ArrowLeft,
                            contentDescription = strings.detailBackLabel,
                            onClick = onBack
                        )
                    }
                },
                actions = {
                    if (readyDetails != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            ModernTonalIconButton(
                                icon = LucideIcons.Copy,
                                contentDescription = strings.copySummaryCta,
                                onClick = {
                                    val markdown = viewModel.formatShareText(readyDetails)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText(readyDetails.meeting.title, markdown)
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar(strings.copiedSnackbar)
                                    }
                                }
                            )
                            ModernTonalIconButton(
                                icon = LucideIcons.FileDown,
                                contentDescription = strings.sharePdfCta,
                                onClick = { viewModel.sharePdfDirectly() },
                                tint = colors.terracotta,
                                containerColor = colors.accentSoft,
                                borderColor = colors.terracotta.copy(alpha = 0.25f)
                            )
                            ModernTonalIconButton(
                                icon = LucideIcons.Share2,
                                contentDescription = strings.shareSummaryCta,
                                onClick = {
                                    val markdown = viewModel.formatShareText(readyDetails)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, readyDetails.meeting.title)
                                        putExtra(Intent.EXTRA_TEXT, markdown)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareSummaryCta))
                                }
                            )
                            Box {
                                ModernTonalIconButton(
                                    icon = LucideIcons.MoreVertical,
                                    contentDescription = strings.moreActionsLabel,
                                    onClick = { showOverflowMenu = true }
                                )
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    containerColor = colors.sheet
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.aiEditButtonLabel, color = colors.terracotta) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.clearAiEditError()
                                            showAiEditDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.renameMeetingCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            renameDraft = readyDetails.meeting.title
                                            showRenameDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editLocationCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            locationDraft = readyDetails.meeting.location
                                            showLocationDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editProjectTagCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            tagDraft = readyDetails.meeting.projectTag
                                            showProjectTagDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editParticipantsCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            participantsDraft = readyDetails.meeting.participants.joinToString("\n")
                                            showEditParticipantsDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editAgendaCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            agendaDraft = readyDetails.meeting.agenda.joinToString("\n")
                                            showEditAgendaDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editOpenIssuesCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            openIssuesDraft = readyDetails.meeting.openIssues.joinToString("\n")
                                            showEditOpenIssuesDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.changeTemplateCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showTemplateDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.exportMarkdownCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            val slug = sanitizeFileName(readyDetails.meeting.title)
                                            exportMarkdownLauncher.launch("$slug.md")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.exportPdfCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            val slug = sanitizeFileName(readyDetails.meeting.title)
                                            exportPdfLauncher.launch("$slug.pdf")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.sharePdfCta, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.sharePdfDirectly()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.deleteMeetingCta, color = colors.error) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDeleteDialog = true
                                        }
                                    )
                                }
                            }
                        }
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
            when (val state = uiState) {
                DetailUiState.Loading -> {
                    EditorialLoadingState(
                        message = strings.detailLoading,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                DetailUiState.NotFound -> {
                    EditorialEmptyState(
                        title = strings.detailNotFoundTitle,
                        body = strings.detailNotFoundBody,
                        actionLabel = strings.returnHomeCta,
                        onAction = onBack,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                is DetailUiState.Ready -> {
                    val details = state.details
                    val meeting = details.meeting
                    val sortedActions = remember(details.actionItems) {
                        details.actionItems.sortedBy { it.sortOrder }
                    }
                    val sortedChunks = remember(details.chunks) {
                        details.chunks.sortedBy { it.sequenceIndex }
                    }
                    val sortedBookmarks = remember(details.bookmarks) {
                        details.bookmarks.sortedBy { it.offsetMillis }
                    }
                    val sortedQa = remember(details.qaHistory) {
                        details.qaHistory.sortedByDescending { it.createdAtMillis }
                    }
                    val totalTokens = remember(details.tokenUsages) {
                        details.tokenUsages.sumOf { it.totalTokens }
                    }
                    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
                    val formattedDate = remember(meeting.createdAtMillis) {
                        dateFormatter.format(Date(meeting.createdAtMillis))
                    }

                    val tabs = listOf(
                        strings.tabSummary,
                        strings.tabTranscript,
                        strings.tabAsk,
                        "${strings.tabSegments} (${sortedChunks.size})"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            val metaParts = buildList {
                                add(formattedDate)
                                add(MeetingRepository.formatTimestamp(meeting.durationMillis))
                                if (totalTokens > 0) add(strings.tokensUsedLabel(totalTokens))
                            }
                            Text(
                                text = metaParts.joinToString("  ·  "),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = meeting.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.ink,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (meeting.location.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.MapPin,
                                        contentDescription = null,
                                        tint = colors.terracotta,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = meeting.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ModernPillBadge(
                                    text = strings.templateName(meeting.template),
                                    textColor = colors.slateInk,
                                    containerColor = colors.slateSoft
                                )
                                if (meeting.projectTag.isNotBlank()) {
                                    ModernPillBadge(
                                        text = meeting.projectTag,
                                        textColor = colors.ink,
                                        containerColor = colors.sheetTinted
                                    )
                                }
                                ModernPillBadge(
                                    text = meeting.modelUsed,
                                    textColor = colors.inkMuted,
                                    containerColor = colors.sheetTinted
                                )
                            }
                        }

                        ModernSegmentedTabBar(
                            tabs = listOf(
                                strings.tabSummary,
                                strings.tabTranscript,
                                strings.tabAsk,
                                "${strings.tabSegments} (${sortedChunks.size})"
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        ModernTabAnimatedContent(
                            targetTab = selectedTab,
                            modifier = Modifier.weight(1f),
                            label = "detail_tab_transition"
                        ) { tab ->
                            when (tab) {
                            0 -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
                                ) {
                                    if (meeting.status == MeetingStatus.FINALIZING) {
                                        item(key = "finalizing_banner") {
                                            Surface(
                                                color = colors.sheetTinted,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 16.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        strokeWidth = 2.dp,
                                                        color = colors.slateInk
                                                    )
                                                    Spacer(modifier = Modifier.width(14.dp))
                                                    Column {
                                                        Text(
                                                            text = strings.finalizingBannerTitle,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = colors.ink
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(
                                                            text = strings.finalizingBannerBody,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = colors.inkMuted
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (meeting.status == MeetingStatus.ATTENTION_NEEDED) {
                                        item(key = "attention_banner") {
                                            EditorialAlertBanner(
                                                title = strings.attentionBannerTitle,
                                                body = meeting.lastError ?: strings.attentionBannerTitle,
                                                isError = true,
                                                actionLabel = strings.retryAllCta,
                                                onAction = viewModel::retryAllFailed,
                                                modifier = Modifier.padding(bottom = 16.dp)
                                            )
                                        }
                                    }

                                    item(key = "ai_edit_toolbar") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.clearAiEditError()
                                                    showAiEditDialog = true
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                                            ) {
                                                Icon(
                                                    imageVector = LucideIcons.Sparkles,
                                                    contentDescription = null,
                                                    tint = colors.terracotta,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = strings.aiEditButtonLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.terracotta
                                                )
                                            }
                                            if (meeting.location.isBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        locationDraft = meeting.location
                                                        showLocationDialog = true
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, colors.rule),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = LucideIcons.MapPin,
                                                        contentDescription = null,
                                                        tint = colors.inkMuted,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = strings.editLocationCta,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.ink
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (meeting.participants.isNotEmpty() || meeting.agenda.isNotEmpty()) {
                                        item(key = "mom_header_block") {
                                            Surface(
                                                color = colors.sheetTinted,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 18.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    if (meeting.participants.isNotEmpty()) {
                                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                            Text(
                                                                text = strings.momParticipantsTitle,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = colors.slateInk
                                                            )
                                                            Text(
                                                                text = meeting.participants.joinToString(", "),
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = colors.ink
                                                            )
                                                        }
                                                    }
                                                    if (meeting.agenda.isNotEmpty()) {
                                                        if (meeting.participants.isNotEmpty()) NotebookRule()
                                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Text(
                                                                text = strings.momAgendaTitle,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = colors.slateInk
                                                            )
                                                            meeting.agenda.forEachIndexed { idx, agendaItem ->
                                                                MarkdownInlineText(
                                                                    text = "${idx + 1}. $agendaItem",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = colors.ink
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item(key = "overview_section") {
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = strings.overviewSectionTitle,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = colors.ink,
                                                    modifier = Modifier.semantics { heading() }
                                                )
                                                TextButton(
                                                    onClick = {
                                                        overviewDraft = meeting.overview
                                                        showEditOverviewDialog = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                        tint = colors.slateInk
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(text = strings.editOverviewCta, color = colors.slateInk)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            if (meeting.overview.isBlank()) {
                                                Text(
                                                    text = strings.finalizingBannerBody,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = colors.inkMuted
                                                )
                                            } else {
                                                MarkdownContent(
                                                    markdown = meeting.overview,
                                                    bodyStyle = MaterialTheme.typography.bodyLarge,
                                                    bodyColor = colors.ink,
                                                    blockSpacing = 8.dp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(20.dp))
                                            NotebookRule()
                                        }
                                    }

                                    if (meeting.discussionTopics.isNotEmpty()) {
                                        item(key = "discussion_topics_header") {
                                            Text(
                                                text = strings.momDiscussionTitle,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = colors.ink,
                                                modifier = Modifier
                                                    .padding(top = 18.dp, bottom = 10.dp)
                                                    .semantics { heading() }
                                            )
                                        }
                                        itemsIndexed(
                                            items = meeting.discussionTopics,
                                            key = { idx, _ -> "topic_$idx" }
                                        ) { idx, topic ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.Top) {
                                                    Text(
                                                        text = "%02d".format(idx + 1),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.slateInk,
                                                        modifier = Modifier.padding(top = 3.dp, end = 10.dp)
                                                    )
                                                    MarkdownInlineText(
                                                        text = topic.topic,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = colors.ink,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (topic.summary.isNotBlank()) {
                                                    MarkdownContent(
                                                        markdown = topic.summary,
                                                        bodyStyle = MaterialTheme.typography.bodyMedium,
                                                        bodyColor = colors.ink,
                                                        blockSpacing = 5.dp,
                                                        modifier = Modifier.padding(start = 26.dp)
                                                    )
                                                }
                                                if (topic.outcome.isNotBlank()) {
                                                    MarkdownInlineText(
                                                        text = "${strings.momOutcomeLabel} ${topic.outcome}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.slateInk,
                                                        modifier = Modifier.padding(start = 26.dp)
                                                    )
                                                }
                                            }
                                        }
                                        item(key = "discussion_topics_rule") {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            NotebookRule()
                                        }
                                    }

                                    item(key = "decisions_header") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 18.dp, bottom = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = strings.decisionsSectionTitle,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = colors.ink,
                                                modifier = Modifier.semantics { heading() }
                                            )
                                            TextButton(
                                                onClick = {
                                                    decisionsDraft = meeting.decisions.joinToString("\n")
                                                    showEditDecisionsDialog = true
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                    tint = colors.slateInk
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(text = strings.editDecisionsCta, color = colors.slateInk)
                                            }
                                        }
                                    }

                                    if (meeting.decisions.isEmpty()) {
                                        item(key = "decisions_empty") {
                                            Text(
                                                text = strings.noDecisionsText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkMuted,
                                                modifier = Modifier.padding(bottom = 18.dp)
                                            )
                                            NotebookRule()
                                        }
                                    } else {
                                        itemsIndexed(
                                            items = meeting.decisions,
                                            key = { idx, _ -> "decision_$idx" }
                                        ) { idx, decision ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 7.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = "%02d".format(idx + 1),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.terracotta,
                                                    modifier = Modifier.padding(top = 3.dp, end = 12.dp)
                                                )
                                                MarkdownContent(
                                                    markdown = decision,
                                                    bodyStyle = MaterialTheme.typography.bodyMedium,
                                                    bodyColor = colors.ink,
                                                    blockSpacing = 4.dp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        item(key = "decisions_rule") {
                                            Spacer(modifier = Modifier.height(14.dp))
                                            NotebookRule()
                                        }
                                    }

                                    item(key = "actions_header") {
                                        val doneCount = sortedActions.count { it.isCompleted }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 18.dp, bottom = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = strings.actionItemsSectionTitle,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = colors.ink,
                                                    modifier = Modifier.semantics { heading() }
                                                )
                                                if (sortedActions.isNotEmpty()) {
                                                    Text(
                                                        text = strings.actionsCountLabel(doneCount, sortedActions.size),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.slateInk
                                                    )
                                                }
                                            }
                                            TextButton(onClick = { showAddActionDialog = true }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = colors.terracotta
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(text = strings.addActionItemCta, color = colors.terracotta)
                                            }
                                        }
                                    }

                                    if (sortedActions.isEmpty()) {
                                        item(key = "actions_empty") {
                                            Text(
                                                text = strings.noActionItemsText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkMuted,
                                                modifier = Modifier.padding(bottom = 18.dp)
                                            )
                                        }
                                    } else {
                                        items(
                                            items = sortedActions,
                                            key = { it.id }
                                        ) { actionItem ->
                                            ActionItemRow(
                                                item = actionItem,
                                                onToggle = { checked ->
                                                    viewModel.toggleActionItem(actionItem.id, checked)
                                                },
                                                onRemind = { reminderTarget = actionItem },
                                                onAddCalendar = {
                                                    openCalendarInsertIntent(
                                                        context = context,
                                                        title = actionItem.description,
                                                        meetingTitle = meeting.title,
                                                        owner = actionItem.owner,
                                                        dueHint = actionItem.dueHint
                                                    )
                                                },
                                                onDelete = { viewModel.deleteActionItem(actionItem.id) }
                                            )
                                        }
                                    }

                                    if (meeting.openIssues.isNotEmpty()) {
                                        item(key = "open_issues_section") {
                                            Spacer(modifier = Modifier.height(16.dp))
                                            NotebookRule()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 18.dp, bottom = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = strings.momOpenIssuesTitle,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = colors.ink,
                                                    modifier = Modifier.semantics { heading() }
                                                )
                                                TextButton(
                                                    onClick = {
                                                        openIssuesDraft = meeting.openIssues.joinToString("\n")
                                                        showEditOpenIssuesDialog = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                        tint = colors.slateInk
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(text = strings.editOverviewCta, color = colors.slateInk)
                                                }
                                            }
                                            meeting.openIssues.forEach { issue ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 5.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = "•",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = colors.warning,
                                                        modifier = Modifier.padding(end = 10.dp)
                                                    )
                                                    MarkdownContent(
                                                        markdown = issue,
                                                        bodyStyle = MaterialTheme.typography.bodyMedium,
                                                        bodyColor = colors.ink,
                                                        blockSpacing = 4.dp,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (sortedBookmarks.isNotEmpty()) {
                                        item(key = "bookmarks_section") {
                                            Spacer(modifier = Modifier.height(16.dp))
                                            NotebookRule()
                                            Spacer(modifier = Modifier.height(18.dp))
                                            Text(
                                                text = strings.bookmarksTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.ink,
                                                modifier = Modifier.semantics { heading() }
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            sortedBookmarks.forEach { bm ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Text(
                                                            text = MeetingRepository.formatTimestamp(bm.offsetMillis),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = colors.terracotta
                                                        )
                                                        Text(
                                                            text = bm.note.ifBlank { strings.markMomentCta },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = colors.ink
                                                        )
                                                    }
                                                    IconButton(onClick = { viewModel.deleteBookmark(bm.id) }) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = strings.deleteItemLabel,
                                                            tint = colors.inkMuted,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item(key = "meeting_photos_section") {
                                        val sortedPhotos = remember(details.photos) {
                                            details.photos.sortedBy { it.createdAtMillis }
                                        }
                                        Spacer(modifier = Modifier.height(18.dp))
                                        NotebookRule()
                                        Spacer(modifier = Modifier.height(18.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (sortedPhotos.isEmpty()) {
                                                    strings.photosSectionTitle
                                                } else {
                                                    "${strings.photosSectionTitle} (${sortedPhotos.size})"
                                                },
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = colors.ink,
                                                modifier = Modifier.semantics { heading() }
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = { photoGalleryLauncher.launch(arrayOf("image/*")) },
                                                    enabled = !isSavingPhoto,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, colors.rule),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = LucideIcons.Image,
                                                        contentDescription = null,
                                                        tint = colors.ink,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = strings.addPhotoGalleryCta,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.ink
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = ::launchCameraCapture,
                                                    enabled = !isSavingPhoto,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, colors.rule),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = LucideIcons.Camera,
                                                        contentDescription = null,
                                                        tint = colors.ink,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = strings.addPhotoCameraCta,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.ink
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (sortedPhotos.isEmpty()) strings.photosEmptyHint else strings.photosWatermarkHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkMuted
                                        )
                                        if (isSavingPhoto) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = colors.terracotta
                                            )
                                        }
                                        if (sortedPhotos.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                items(sortedPhotos, key = { it.id }) { photo ->
                                                    WatermarkedPhotoThumbnail(
                                                        photo = photo,
                                                        meetingTitle = meeting.title,
                                                        location = meeting.location,
                                                        createdAtMillis = meeting.createdAtMillis,
                                                        durationMillis = meeting.durationMillis,
                                                        onClick = { previewPhoto = photo }
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(18.dp))
                                    }
                                }
                            }

                            1 -> {
                                val transcriptEntries = remember(sortedChunks, transcriptQuery) {
                                    val q = transcriptQuery.trim().lowercase()
                                    sortedChunks.mapNotNull { chunk ->
                                        val payload = GeminiPrompts.parseChunkExtractionOrNull(chunk.extractedJson)
                                            ?: return@mapNotNull null
                                        val body = payload.transcript.ifBlank { payload.summaryNotes }
                                        if (body.isBlank()) return@mapNotNull null
                                        if (q.isNotEmpty() && !body.lowercase().contains(q)) return@mapNotNull null
                                        Triple(chunk, MeetingRepository.formatTimestamp(chunk.startOffsetMillis), body)
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
                                ) {
                                    item(key = "transcript_search") {
                                        OutlinedTextField(
                                            value = transcriptQuery,
                                            onValueChange = { transcriptQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 14.dp),
                                            placeholder = {
                                                Text(text = strings.transcriptSearchPlaceholder, color = colors.inkMuted)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Search,
                                                    contentDescription = null,
                                                    tint = colors.inkMuted
                                                )
                                            },
                                            trailingIcon = {
                                                if (transcriptQuery.isNotEmpty()) {
                                                    IconButton(onClick = { transcriptQuery = "" }) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = strings.clearSearch,
                                                            tint = colors.inkMuted
                                                        )
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = colors.sheet,
                                                unfocusedContainerColor = colors.sheet,
                                                focusedBorderColor = colors.slateInk,
                                                unfocusedBorderColor = colors.rule,
                                                focusedTextColor = colors.ink,
                                                unfocusedTextColor = colors.ink
                                            )
                                        )
                                    }

                                    if (transcriptEntries.isEmpty()) {
                                        item(key = "transcript_empty") {
                                            EditorialEmptyState(
                                                title = strings.transcriptEmptyTitle,
                                                body = strings.transcriptEmptyBody
                                            )
                                        }
                                    } else {
                                        items(
                                            items = transcriptEntries,
                                            key = { it.first.id }
                                        ) { (chunk, timestamp, text) ->
                                            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                                Text(
                                                    text = strings.segmentLabel(chunk.sequenceIndex, timestamp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.slateInk
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                MarkdownContent(
                                                    markdown = text,
                                                    bodyStyle = MaterialTheme.typography.bodyMedium,
                                                    bodyColor = colors.ink,
                                                    blockSpacing = 6.dp
                                                )
                                            }
                                            NotebookRule()
                                        }
                                    }
                                }
                            }

                            2 -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    item(key = "ask_box") {
                                        Surface(
                                            color = colors.sheet,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, colors.rule)
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                OutlinedTextField(
                                                    value = askQuestionDraft,
                                                    onValueChange = {
                                                        askQuestionDraft = it
                                                        if (askError != null) viewModel.clearAskError()
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    enabled = !isAsking,
                                                    placeholder = {
                                                        Text(text = strings.askPlaceholder, color = colors.inkMuted)
                                                    },
                                                    minLines = 2,
                                                    maxLines = 4,
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = colors.slateInk,
                                                        unfocusedBorderColor = colors.rule,
                                                        focusedTextColor = colors.ink,
                                                        unfocusedTextColor = colors.ink
                                                    )
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            val q = askQuestionDraft.trim()
                                                            viewModel.askQuestion(q) {
                                                                askQuestionDraft = ""
                                                            }
                                                        },
                                                        enabled = !isAsking && askQuestionDraft.isNotBlank(),
                                                        shape = RoundedCornerShape(8.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = colors.terracotta,
                                                            contentColor = colors.onTerracotta
                                                        )
                                                    ) {
                                                        if (isAsking) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(16.dp),
                                                                strokeWidth = 2.dp,
                                                                color = colors.onTerracotta
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(text = strings.askThinkingLabel)
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(text = strings.askSendCta)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    askError?.let { err ->
                                        item(key = "ask_error") {
                                            EditorialAlertBanner(
                                                title = strings.statusAttention,
                                                body = err,
                                                isError = true,
                                                actionLabel = if (askQuestionDraft.isNotBlank() && !isAsking) {
                                                    strings.retryChunkCta
                                                } else {
                                                    null
                                                },
                                                onAction = if (askQuestionDraft.isNotBlank() && !isAsking) {
                                                    {
                                                        val q = askQuestionDraft.trim()
                                                        viewModel.askQuestion(q) {
                                                            askQuestionDraft = ""
                                                        }
                                                    }
                                                } else {
                                                    null
                                                }
                                            )
                                        }
                                    }

                                    if (sortedQa.isEmpty() && !isAsking) {
                                        item(key = "ask_empty") {
                                            EditorialEmptyState(
                                                title = strings.askEmptyTitle,
                                                body = strings.askEmptyBody
                                            )
                                        }
                                    } else {
                                        items(sortedQa, key = { it.id }) { qa ->
                                            Surface(
                                                color = colors.sheet,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, colors.rule),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Text(
                                                        text = qa.question,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = colors.slateInk
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    NotebookRule()
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    MarkdownContent(
                                                        markdown = qa.answer,
                                                        bodyStyle = MaterialTheme.typography.bodyMedium,
                                                        bodyColor = colors.ink,
                                                        blockSpacing = 8.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            3 -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
                                ) {
                                    items(
                                        items = sortedChunks,
                                        key = { it.id }
                                    ) { chunk ->
                                        ChunkRow(
                                            chunk = chunk,
                                            onRetry = { viewModel.retryChunk(chunk.id) },
                                            playbackState = playbackState,
                                            onTogglePlay = {
                                                viewModel.togglePlayChunk(chunk.id, chunk.filePath)
                                            }
                                        )
                                        NotebookRule()
                                    }

                                    if (sortedChunks.isNotEmpty() && meeting.status != MeetingStatus.RECORDING) {
                                        item(key = "regenerate_action") {
                                            Spacer(modifier = Modifier.height(20.dp))
                                            OutlinedButton(
                                                onClick = { viewModel.regenerateSummary() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.rule)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    tint = colors.slateInk,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = strings.regenerateSummaryCta,
                                                    color = colors.slateInk
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionItemRow(
    item: ActionItemEntity,
    onToggle: (Boolean) -> Unit,
    onRemind: () -> Unit,
    onAddCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val reminderFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val meta = listOf(item.owner, item.dueHint)
        .filter { it.isNotBlank() }
        .joinToString("  |  ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!item.isCompleted) }
            .padding(vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = onToggle,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.slateInk,
                    uncheckedColor = colors.inkMuted,
                    checkmarkColor = colors.onSlateInk
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 10.dp, end = 4.dp)
            ) {
                MarkdownInlineText(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.isCompleted) colors.inkMuted else colors.ink,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                if (meta.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted
                    )
                }
                item.reminderAtMillis?.let { ts ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = reminderFmt.format(Date(ts)),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.terracotta
                    )
                }
            }
            IconButton(onClick = onRemind) {
                Icon(
                    imageVector = if (item.reminderAtMillis != null) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsNone
                    },
                    contentDescription = strings.setReminderCta,
                    tint = if (item.reminderAtMillis != null) colors.terracotta else colors.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onAddCalendar) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = strings.addToCalendarCta,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = strings.deleteItemLabel,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private fun sanitizeFileName(raw: String): String =
    raw.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { "meetary-summary" }
        .take(48)

@Composable
private fun WatermarkedPhotoThumbnail(
    photo: MeetingPhotoEntity,
    meetingTitle: String,
    location: String,
    createdAtMillis: Long,
    durationMillis: Long,
    onClick: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = photo.filePath,
        key2 = "$meetingTitle|$location|$createdAtMillis|$durationMillis"
    ) {
        value = withContext(Dispatchers.IO) {
            PhotoWatermarkManager.renderWatermarkedBitmap(
                sourceFile = File(photo.filePath),
                title = meetingTitle,
                location = location,
                createdAtMillis = createdAtMillis,
                durationMillis = durationMillis,
                maxDimension = 640
            )
        }
    }

    Surface(
        modifier = Modifier
            .width(196.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.sheetTinted,
        border = BorderStroke(1.dp, colors.rule)
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = meetingTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = colors.inkMuted
                )
            }
        }
    }
}

@Composable
private fun WatermarkedPhotoPreviewDialog(
    photo: MeetingPhotoEntity,
    meetingTitle: String,
    location: String,
    createdAtMillis: Long,
    durationMillis: Long,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = photo.filePath,
        key2 = "preview|$meetingTitle|$location|$createdAtMillis|$durationMillis"
    ) {
        value = withContext(Dispatchers.IO) {
            PhotoWatermarkManager.renderWatermarkedBitmap(
                sourceFile = File(photo.filePath),
                title = meetingTitle,
                location = location,
                createdAtMillis = createdAtMillis,
                durationMillis = durationMillis,
                maxDimension = 1440
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = colors.sheet,
            border = BorderStroke(1.dp, colors.rule)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.photoPreviewTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink
                    )
                    ModernTonalIconButton(
                        icon = LucideIcons.X,
                        contentDescription = strings.cancelLabel,
                        onClick = onDismiss
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val loaded = bitmap
                    if (loaded != null) {
                        Image(
                            bitmap = loaded.asImageBitmap(),
                            contentDescription = meetingTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = colors.terracotta
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            imageVector = LucideIcons.Trash2,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = strings.photoDeleteCta, color = colors.error)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(text = strings.cancelLabel, color = colors.inkMuted)
                    }
                }
            }
        }
    }
}
