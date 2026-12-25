package com.atol.meetary.ui.projects

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.AudioImportTemplateBottomSheet
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.MeetarySnackbarHost
import com.atol.meetary.ui.components.ModernIconBadge
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSegmentedTabBar
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTabAnimatedContent
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.components.SelectionCheckBadge
import com.atol.meetary.ui.components.SelectionTopAppBar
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
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPasteDocDialog by remember { mutableStateOf(false) }
    var showImportTemplateSheet by remember { mutableStateOf(false) }
    var pendingImportTemplate by remember { mutableStateOf(MeetingTemplate.GENERAL) }

    val projMeetingsListState = rememberLazyListState()
    val projDocsListState = rememberLazyListState()
    val isProjMeetingsScrolled by remember {
        derivedStateOf {
            projMeetingsListState.firstVisibleItemIndex > 0 || projMeetingsListState.firstVisibleItemScrollOffset > 72
        }
    }
    val isProjDocsScrolled by remember {
        derivedStateOf {
            projDocsListState.firstVisibleItemIndex > 0 || projDocsListState.firstVisibleItemScrollOffset > 72
        }
    }

    val inSelectionMode = selectedIds.isNotEmpty()
    BackHandler(enabled = inSelectionMode) {
        selectedIds = emptySet()
    }
    LaunchedEffect(selectedTab) {
        selectedIds = emptySet()
    }
    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    var editNameDraft by remember { mutableStateOf("") }
    var editDescDraft by remember { mutableStateOf("") }
    var pasteTitleDraft by remember { mutableStateOf("") }
    var pasteBodyDraft by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAudioIntoProject(uri, pendingImportTemplate)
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
    val currentTabAllIds = remember(ready, selectedTab) {
        if (ready == null) {
            emptyList()
        } else if (selectedTab == 0) {
            ready.meetings.map { it.meeting.id }
        } else {
            ready.documents.map { it.id }
        }
    }
    val allSelectedInTab = currentTabAllIds.isNotEmpty() && currentTabAllIds.all { it in selectedIds }

    if (showBatchDeleteDialog && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        val (dialogTitle, dialogBody) = if (selectedTab == 0) {
            strings.batchDeleteMeetingsTitle(count) to strings.batchDeleteMeetingsBody
        } else {
            strings.batchDeleteDocumentsTitle(count) to strings.batchDeleteDocumentsBody
        }
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(dialogTitle) },
            text = { Text(dialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targets = selectedIds
                        val msg = strings.batchDeletedSnackbar(targets.size)
                        selectedIds = emptySet()
                        showBatchDeleteDialog = false
                        if (selectedTab == 0) {
                            viewModel.deleteMeetingsBatch(targets, msg)
                        } else {
                            viewModel.deleteDocumentsBatch(targets, msg)
                        }
                    }
                ) {
                    Text(strings.confirmDeleteLabel, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) {
                    Text(strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showEditDialog && ready != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.editProjectTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editNameDraft,
                        onValueChange = { editNameDraft = it },
                        label = { Text(strings.projectNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDescDraft,
                        onValueChange = { editDescDraft = it },
                        label = { Text(strings.projectDescLabel) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProject(editNameDraft, editDescDraft)
                        showEditDialog = false
                    },
                    enabled = editNameDraft.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta
                    )
                ) {
                    Text(strings.saveLabel)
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
            shape = RoundedCornerShape(20.dp),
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

    if (showImportTemplateSheet) {
        AudioImportTemplateBottomSheet(
            selectedTemplate = pendingImportTemplate,
            onSelectTemplate = { pendingImportTemplate = it },
            onDismiss = { showImportTemplateSheet = false },
            onConfirmChooseFile = {
                showImportTemplateSheet = false
                audioPicker.launch(arrayOf("audio/*", "video/*"))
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
        snackbarHost = { MeetarySnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (inSelectionMode) {
                SelectionTopAppBar(
                    selectedCount = selectedIds.size,
                    allSelected = allSelectedInTab,
                    onClose = { selectedIds = emptySet() },
                    onToggleSelectAll = {
                        selectedIds = if (allSelectedInTab) emptySet() else currentTabAllIds.toSet()
                    },
                    onDelete = { showBatchDeleteDialog = true }
                )
            } else {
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
                        if (ready != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                ModernTonalIconButton(
                                    icon = LucideIcons.Pencil,
                                    contentDescription = strings.editProjectTitle,
                                    onClick = {
                                        editNameDraft = ready.project.name
                                        editDescDraft = ready.project.description
                                        showEditDialog = true
                                    }
                                )
                                ModernTonalIconButton(
                                    icon = LucideIcons.Trash2,
                                    contentDescription = strings.deleteProjectDialogTitle,
                                    onClick = { showDeleteDialog = true },
                                    tint = colors.error,
                                    containerColor = colors.errorContainer,
                                    borderColor = colors.error.copy(alpha = 0.25f)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.paper,
                        titleContentColor = colors.ink
                    )
                )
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
                        icon = Icons.Rounded.FolderOpen,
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
                        ModernSurfaceCard(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ModernIconBadge(
                                    icon = LucideIcons.Folder,
                                    tint = colors.slateInk,
                                    containerColor = colors.slateSoft,
                                    size = 46.dp,
                                    iconSize = 21.dp,
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colors.ink,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    if (project.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = project.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkMuted
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModernPillBadge(
                                    text = strings.projectMeetingsCount(state.meetings.size),
                                    textColor = colors.slateInk,
                                    containerColor = colors.slateSoft
                                )
                                ModernPillBadge(
                                    text = strings.projectDocumentsCount(state.documents.size),
                                    textColor = colors.inkMuted,
                                    containerColor = colors.sheetTinted
                                )
                            }
                        }

                        ModernSegmentedTabBar(
                            tabs = listOf(
                                "${strings.navMeetings} (${state.meetings.size})",
                                "${strings.navDocuments} (${state.documents.size})"
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        ModernTabAnimatedContent(
                            targetTab = selectedTab,
                            modifier = Modifier.weight(1f),
                            label = "project_tab_transition"
                        ) { tab ->
                        val reducedMotion = MeetaryThemeTokens.reducedMotion
                        if (tab == 0) {
                            val openProjAudioImport = {
                                pendingImportTemplate = state.defaultTemplate
                                showImportTemplateSheet = true
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                AnimatedVisibility(
                                    visible = isProjMeetingsScrolled && !inSelectionMode,
                                    enter = expandVertically(
                                        animationSpec = if (reducedMotion) tween(0) else spring(
                                            dampingRatio = 0.84f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn(tween(if (reducedMotion) 0 else 160)),
                                    exit = shrinkVertically(tween(if (reducedMotion) 0 else 140)) +
                                        fadeOut(tween(if (reducedMotion) 0 else 110))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onStartRecordingInProject(project.id) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.terracotta,
                                                contentColor = colors.onTerracotta
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Mic,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.compactRecordShortCta, style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = openProjAudioImport,
                                            enabled = !state.isImportingAudio,
                                            modifier = Modifier.height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            border = BorderStroke(1.dp, colors.rule)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AudioFile,
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.importShortCta, color = colors.ink, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                LazyColumn(
                                    state = projMeetingsListState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item(key = "proj_rec_actions") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = { onStartRecordingInProject(project.id) },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(vertical = 12.dp),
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
                                                onClick = openProjAudioImport,
                                                enabled = !state.isImportingAudio,
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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

                                if (state.isImportingAudio) {
                                    item(key = "proj_audio_loading") {
                                        EditorialLoadingState(message = strings.importingAudioLabel)
                                    }
                                }

                                if (state.meetings.isEmpty()) {
                                    item(key = "proj_meetings_empty") {
                                        EditorialEmptyState(
                                            title = strings.projectMeetingsEmptyTitle,
                                            body = strings.projectMeetingsEmptyBody,
                                            icon = Icons.Rounded.GraphicEq,
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                } else {
                                    items(state.meetings, key = { it.meeting.id }) { item ->
                                        val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
                                        val isSelected = item.meeting.id in selectedIds
                                        ModernSurfaceCard(
                                            onClick = {
                                                if (inSelectionMode) {
                                                    toggleSelection(item.meeting.id)
                                                } else {
                                                    onOpenMeeting(item.meeting.id)
                                                }
                                            },
                                            onLongClick = { toggleSelection(item.meeting.id) },
                                            selected = isSelected
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (inSelectionMode) {
                                                    SelectionCheckBadge(selected = isSelected)
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                }
                                                ModernIconBadge(
                                                    icon = LucideIcons.AudioLines,
                                                    tint = colors.slateInk,
                                                    containerColor = colors.slateSoft,
                                                    size = 40.dp,
                                                    iconSize = 19.dp
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = buildList {
                                                            add(dateFmt.format(Date(item.meeting.createdAtMillis)))
                                                            add(MeetingRepository.formatTimestamp(item.meeting.durationMillis))
                                                            if (item.meeting.location.isNotBlank()) add(item.meeting.location)
                                                        }.joinToString("  ·  "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.inkMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = item.meeting.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = colors.ink,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (!inSelectionMode) {
                                                    Icon(
                                                        imageVector = LucideIcons.ChevronRight,
                                                        contentDescription = null,
                                                        tint = colors.inkMuted,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            if (item.meeting.overview.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                MarkdownInlineText(
                                                    text = item.meeting.overview.replace("\n", " "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.inkMuted,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        }
                                    }
                                }
                            }
                        } else {
                            val launchProjDocPicker = {
                                documentPicker.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "text/plain",
                                        "text/markdown",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                    )
                                )
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                AnimatedVisibility(
                                    visible = isProjDocsScrolled && !inSelectionMode,
                                    enter = expandVertically(
                                        animationSpec = if (reducedMotion) tween(0) else spring(
                                            dampingRatio = 0.84f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn(tween(if (reducedMotion) 0 else 160)),
                                    exit = shrinkVertically(tween(if (reducedMotion) 0 else 140)) +
                                        fadeOut(tween(if (reducedMotion) 0 else 110))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = launchProjDocPicker,
                                            enabled = !state.isAnalyzingDocument,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.terracotta,
                                                contentColor = colors.onTerracotta
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.UploadFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.compactUploadShortCta, style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { showPasteDocDialog = true },
                                            enabled = !state.isAnalyzingDocument,
                                            modifier = Modifier.height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            border = BorderStroke(1.dp, colors.rule)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(text = strings.pasteTextShortCta, color = colors.ink, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                LazyColumn(
                                    state = projDocsListState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item(key = "proj_doc_actions") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = launchProjDocPicker,
                                                enabled = !state.isAnalyzingDocument,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(vertical = 12.dp),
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
                                                enabled = !state.isAnalyzingDocument,
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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

                                if (state.isAnalyzingDocument) {
                                    item(key = "proj_doc_loading") {
                                        EditorialLoadingState(message = strings.analyzingDocumentLabel)
                                    }
                                }

                                if (state.documents.isEmpty()) {
                                    item(key = "proj_docs_empty") {
                                        EditorialEmptyState(
                                            title = strings.emptyDocumentsTitle,
                                            body = strings.emptyDocumentsBody,
                                            icon = Icons.Rounded.AccountTree,
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                } else {
                                    items(state.documents, key = { it.id }) { doc ->
                                        val isSelected = doc.id in selectedIds
                                        DocumentBreakdownRow(
                                            doc = doc,
                                            projectName = null,
                                            selectionMode = inSelectionMode,
                                            selected = isSelected,
                                            onClick = {
                                                if (inSelectionMode) {
                                                    toggleSelection(doc.id)
                                                } else {
                                                    onOpenDocument(doc.id)
                                                }
                                            },
                                                onLongClick = { toggleSelection(doc.id) }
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

@Composable
fun DocumentBreakdownRow(
    doc: DocumentBreakdownEntity,
    projectName: String?,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    val (badgeLabel, badgeColor, badgeBg) = when (doc.status) {
        DocumentBreakdownStatus.ANALYZING -> Triple(strings.docStatusAnalyzing, colors.slateInk, colors.slateSoft)
        DocumentBreakdownStatus.FAILED -> Triple(strings.chunkStatusFailed, colors.error, colors.errorContainer)
        DocumentBreakdownStatus.COMPLETED -> Triple(
            strings.mindMapBranchesCount(doc.mindMapRoot.children.size),
            colors.success,
            colors.successContainer
        )
    }

    ModernSurfaceCard(
        onClick = onClick,
        onLongClick = onLongClick,
        selected = selected
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            if (selectionMode) {
                Box(modifier = Modifier.padding(top = 8.dp, end = 10.dp)) {
                    SelectionCheckBadge(selected = selected)
                }
            }
            ModernIconBadge(
                icon = LucideIcons.Network,
                tint = colors.slateInk,
                containerColor = colors.slateSoft,
                size = 42.dp,
                iconSize = 19.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateFmt.format(Date(doc.createdAtMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                    ModernPillBadge(
                        text = badgeLabel,
                        textColor = badgeColor,
                        containerColor = badgeBg
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = LucideIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .size(18.dp)
                )
            }
        }

        if (doc.documentSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            MarkdownInlineText(
                text = doc.documentSummary.replace("\n", " "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (!doc.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = doc.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!projectName.isNullOrBlank() || doc.sourceFileName.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!projectName.isNullOrBlank()) {
                    ModernPillBadge(
                        text = projectName,
                        textColor = colors.slateInk,
                        containerColor = colors.slateSoft
                    )
                }
                if (doc.sourceFileName.isNotBlank()) {
                    ModernPillBadge(
                        text = doc.sourceFileName,
                        textColor = colors.inkMuted,
                        containerColor = colors.sheetTinted
                    )
                }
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
        shape = RoundedCornerShape(20.dp),
        title = { Text(text = strings.pasteDocumentDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text(strings.documentTitleLabel) },
                    placeholder = { Text(strings.documentTitleHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = onBodyChange,
                    label = { Text(strings.documentBodyLabel) },
                    placeholder = { Text(strings.documentBodyHint) },
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = body.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = colors.onTerracotta
                )
            ) {
                Text(strings.analyzeDocumentCta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel, color = colors.inkMuted)
            }
        }
    )
}
