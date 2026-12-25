package com.atol.meetary.ui.projects

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.DocumentBreakdownStatus
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.NotebookRule
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    viewModel: ProjectDetailViewModel,
    onBack: () -> Unit,
    onStartRecordingInProject: (String) -> Unit,
    onOpenMeeting: (String) -> Unit,
    onOpenDocument: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPasteDocDialog by remember { mutableStateOf(false) }

    var editNameDraft by remember { mutableStateOf("") }
    var editDescDraft by remember { mutableStateOf("") }
    var pasteTitleDraft by remember { mutableStateOf("") }
    var pasteBodyDraft by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAudioIntoProject(uri)
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.breakdownDocumentUri(uri)
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.events.collect { event ->
                when (event) {
                    ProjectDetailEvent.Deleted -> onBack()
                    is ProjectDetailEvent.OpenMeeting -> onOpenMeeting(event.meetingId)
                    is ProjectDetailEvent.OpenDocument -> onOpenDocument(event.docId)
                    is ProjectDetailEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    val ready = uiState as? ProjectDetailUiState.Ready

    if (showEditDialog && ready != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.editProjectTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editNameDraft,
                        onValueChange = { editNameDraft = it },
                        label = { Text(strings.projectNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDescDraft,
                        onValueChange = { editDescDraft = it },
                        label = { Text(strings.projectDescLabel) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateProject(editNameDraft, editDescDraft)
                        showEditDialog = false
                    },
                    enabled = editNameDraft.isNotBlank()
                ) {
                    Text(strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            title = { Text(strings.deleteProjectDialogTitle) },
            text = { Text(strings.deleteProjectDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteProject()
                    }
                ) {
                    Text(strings.confirmDeleteLabel, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showPasteDocDialog) {
        PasteDocumentDialog(
            title = pasteTitleDraft,
            body = pasteBodyDraft,
            onTitleChange = { pasteTitleDraft = it },
            onBodyChange = { pasteBodyDraft = it },
            onDismiss = { showPasteDocDialog = false },
            onSubmit = {
                viewModel.breakdownPastedText(pasteTitleDraft, pasteBodyDraft)
                pasteTitleDraft = ""
                pasteBodyDraft = ""
                showPasteDocDialog = false
            }
        )
    }

    Scaffold(
        containerColor = colors.paper,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.detailBackLabel,
                                tint = colors.ink
                            )
                        }
                    },
                    actions = {
                        if (ready != null) {
                            IconButton(
                                onClick = {
                                    editNameDraft = ready.project.name
                                    editDescDraft = ready.project.description
                                    showEditDialog = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = strings.editProjectTitle,
                                    tint = colors.ink
                                )
                            }
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.deleteProjectDialogTitle,
                                    tint = colors.error
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.paper,
                        titleContentColor = colors.ink
                    )
                )
                NotebookRule()
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val state = uiState) {
                ProjectDetailUiState.Loading -> {
                    EditorialLoadingState(
                        message = strings.loadingArchive,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                ProjectDetailUiState.NotFound -> {
                    EditorialEmptyState(
                        title = strings.projectNotFoundTitle,
                        body = strings.projectNotFoundBody,
                        actionLabel = strings.returnHomeCta,
                        onAction = onBack,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                is ProjectDetailUiState.Ready -> {
                    val project = state.project
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.ink,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (project.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = project.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted
                                )
                            }
                        }

                        if (state.isImporting) {
                            EditorialLoadingState(message = strings.analyzingDocumentLabel)
                        }

                        PrimaryTabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = colors.paper,
                            contentColor = colors.ink,
                            divider = { NotebookRule() }
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = {
                                    Text(
                                        text = "${strings.navMeetings} (${state.meetings.size})",
                                        color = if (selectedTab == 0) colors.terracotta else colors.inkMuted
                                    )
                                }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = {
                                    Text(
                                        text = "${strings.navDocuments} (${state.documents.size})",
                                        color = if (selectedTab == 1) colors.terracotta else colors.inkMuted
                                    )
                                }
                            )
                        }

                        if (selectedTab == 0) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "proj_rec_actions") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = { onStartRecordingInProject(project.id) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(24.dp),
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
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.recordInProjectCta)
                                        }
                                        OutlinedButton(
                                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                            shape = RoundedCornerShape(24.dp),
                                            border = BorderStroke(1.dp, colors.rule)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AudioFile,
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.importShortCta, color = colors.ink)
                                        }
                                    }
                                }

                                if (state.meetings.isEmpty()) {
                                    item(key = "proj_meetings_empty") {
                                        EditorialEmptyState(
                                            title = strings.projectMeetingsEmptyTitle,
                                            body = strings.projectMeetingsEmptyBody
                                        )
                                    }
                                } else {
                                    items(state.meetings, key = { it.meeting.id }) { item ->
                                        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenMeeting(item.meeting.id) }
                                                .padding(vertical = 12.dp)
                                        ) {
                                            Text(
                                                text = "${dateFmt.format(Date(item.meeting.createdAtMillis))}  ${MeetingRepository.formatTimestamp(item.meeting.durationMillis)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.inkMuted
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = item.meeting.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.ink
                                            )
                                            if (item.meeting.overview.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = item.meeting.overview,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.inkMuted,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        NotebookRule()
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "proj_doc_actions") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                documentPicker.launch(
                                                    arrayOf(
                                                        "application/pdf",
                                                        "text/plain",
                                                        "text/markdown",
                                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                                    )
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(24.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.terracotta,
                                                contentColor = colors.onTerracotta
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.UploadFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.uploadDocumentCta)
                                        }
                                        OutlinedButton(
                                            onClick = { showPasteDocDialog = true },
                                            shape = RoundedCornerShape(24.dp),
                                            border = BorderStroke(1.dp, colors.rule)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.pasteTextShortCta, color = colors.ink)
                                        }
                                    }
                                }

                                if (state.documents.isEmpty()) {
                                    item(key = "proj_docs_empty") {
                                        EditorialEmptyState(
                                            title = strings.emptyDocumentsTitle,
                                            body = strings.emptyDocumentsBody
                                        )
                                    }
                                } else {
                                    items(state.documents, key = { it.id }) { doc ->
                                        DocumentBreakdownRow(
                                            doc = doc,
                                            projectName = null,
                                            onClick = { onOpenDocument(doc.id) }
                                        )
                                        NotebookRule()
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
fun DocumentBreakdownRow(
    doc: DocumentBreakdownEntity,
    projectName: String?,
    onClick: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    val (badgeLabel, badgeColor, badgeBg) = when (doc.status) {
        DocumentBreakdownStatus.ANALYZING -> Triple(strings.docStatusAnalyzing, colors.slateInk, colors.sheetTinted)
        DocumentBreakdownStatus.FAILED -> Triple(strings.chunkStatusFailed, colors.error, colors.errorContainer)
        DocumentBreakdownStatus.COMPLETED -> Triple(
            strings.mindMapBranchesCount(doc.mindMapRoot.children.size),
            colors.success,
            colors.successContainer
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateFmt.format(Date(doc.createdAtMillis)),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted
            )
            Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = doc.title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (doc.documentSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = doc.documentSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (!doc.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = doc.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!projectName.isNullOrBlank()) {
                Surface(color = colors.sheetTinted, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.slateInk,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            if (doc.sourceFileName.isNotBlank()) {
                Text(
                    text = doc.sourceFileName,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted
                )
            }
        }
    }
}

@Composable
fun PasteDocumentDialog(
    title: String,
    body: String,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.sheet,
        titleContentColor = colors.ink,
        title = { Text(text = strings.pasteDocumentDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text(strings.documentTitleLabel) },
                    placeholder = { Text(strings.documentTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = onBodyChange,
                    label = { Text(strings.documentBodyLabel) },
                    placeholder = { Text(strings.documentBodyHint) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSubmit,
                enabled = body.isNotBlank()
            ) {
                Text(strings.analyzeDocumentCta, color = colors.terracotta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel, color = colors.inkMuted)
            }
        }
    )
}
