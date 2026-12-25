package com.atol.meetary.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.MeetingListItem
import com.atol.meetary.data.local.MeetingStatus
import com.atol.meetary.data.local.ProjectListItem
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.MeetaryMastheadTitle
import com.atol.meetary.ui.components.NotebookRule
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.projects.DocumentBreakdownRow
import com.atol.meetary.ui.projects.PasteDocumentDialog
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStartRecording: () -> Unit,
    onOpenMeeting: (String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var showPasteDocDialog by remember { mutableStateOf(false) }
    var projectNameDraft by remember { mutableStateOf("") }
    var projectDescDraft by remember { mutableStateOf("") }
    var pasteTitleDraft by remember { mutableStateOf("") }
    var pasteBodyDraft by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAudioFile(uri)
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
                    is HomeNavEvent.OpenImportedMeeting -> onOpenMeeting(event.meetingId)
                    is HomeNavEvent.OpenDocumentBreakdown -> onOpenDocument(event.docId)
                    is HomeNavEvent.OpenProject -> onOpenProject(event.projectId)
                    is HomeNavEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    if (showCreateProjectDialog) {
        AlertDialog(
            onDismissRequest = { showCreateProjectDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = { Text(text = strings.createProjectTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = projectNameDraft,
                        onValueChange = { projectNameDraft = it },
                        label = { Text(strings.projectNameLabel) },
                        placeholder = { Text(strings.projectTagHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = projectDescDraft,
                        onValueChange = { projectDescDraft = it },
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
                        viewModel.createProject(projectNameDraft, projectDescDraft)
                        projectNameDraft = ""
                        projectDescDraft = ""
                        showCreateProjectDialog = false
                    },
                    enabled = projectNameDraft.isNotBlank()
                ) {
                    Text(strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProjectDialog = false }) {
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
                viewModel.breakdownPastedDocument(pasteTitleDraft, pasteBodyDraft)
                pasteTitleDraft = ""
                pasteBodyDraft = ""
                showPasteDocDialog = false
            }
        )
    }

    val projectNamesById = remember(state.projects) {
        state.projects.associate { it.project.id to it.project.name }
    }

    Scaffold(
        containerColor = colors.paper,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = { MeetaryMastheadTitle() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.paper,
                        titleContentColor = colors.ink
                    ),
                    actions = {
                        IconButton(onClick = onOpenTasks) {
                            BadgedBox(
                                badge = {
                                    if (state.openTasksCount > 0) {
                                        Badge(
                                            containerColor = colors.terracotta,
                                            contentColor = colors.onTerracotta
                                        ) {
                                            Text(text = state.openTasksCount.coerceAtMost(99).toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = strings.openTasksLabel,
                                    tint = colors.ink
                                )
                            }
                        }
                        if (activeTab == 0) {
                            IconButton(
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                enabled = !state.isImportingAudio
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = strings.importAudioCta,
                                    tint = colors.ink
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.toggleLightDark(colors.isDark) }) {
                            Icon(
                                imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = strings.toggleThemeLabel,
                                tint = colors.ink
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settingsLabel,
                                tint = colors.ink
                            )
                        }
                    }
                )
                NotebookRule()
            }
        },
        bottomBar = {
            Column {
                NotebookRule()
                NavigationBar(
                    containerColor = colors.sheet,
                    contentColor = colors.ink
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                        label = { Text(strings.navMeetings) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.terracotta,
                            selectedTextColor = colors.terracotta,
                            indicatorColor = colors.sheetTinted,
                            unselectedIconColor = colors.inkMuted,
                            unselectedTextColor = colors.inkMuted
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Rounded.AccountTree, contentDescription = null) },
                        label = { Text(strings.navDocuments) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.terracotta,
                            selectedTextColor = colors.terracotta,
                            indicatorColor = colors.sheetTinted,
                            unselectedIconColor = colors.inkMuted,
                            unselectedTextColor = colors.inkMuted
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                        label = { Text(strings.navProjects) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.terracotta,
                            selectedTextColor = colors.terracotta,
                            indicatorColor = colors.sheetTinted,
                            unselectedIconColor = colors.inkMuted,
                            unselectedTextColor = colors.inkMuted
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            when {
                activeTab == 0 && !state.isLoading && state.meetings.isNotEmpty() && !state.recordingState.isActive -> {
                    ExtendedFloatingActionButton(
                        onClick = onStartRecording,
                        shape = RoundedCornerShape(24.dp),
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta,
                        icon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                        text = { Text(text = strings.startRecordingCta) }
                    )
                }
                activeTab == 2 && !state.isLoading -> {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateProjectDialog = true },
                        shape = RoundedCornerShape(24.dp),
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(text = strings.createProjectCta) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (activeTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        if (state.isImportingAudio) {
                            item(key = "importing_audio") {
                                EditorialLoadingState(message = strings.importingAudioLabel)
                            }
                        }

                        if (state.recordingState.isActive) {
                            item(key = "active_recording_banner") {
                                ActiveRecordingBanner(
                                    title = state.recordingState.meetingTitle,
                                    elapsed = MeetingRepository.formatTimestamp(state.recordingState.elapsedMillis),
                                    chunkIndex = state.recordingState.currentChunkIndex,
                                    onOpen = onStartRecording,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                )
                            }
                        }

                        if (!state.hasApiKey && !state.isLoading) {
                            item(key = "missing_key_banner") {
                                EditorialAlertBanner(
                                    title = strings.apiKeyMissingTitle,
                                    body = strings.apiKeyMissingBody,
                                    isError = false,
                                    actionLabel = strings.configureApiKeyCta,
                                    onAction = onOpenSettings,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                        }

                        if (state.meetings.isNotEmpty()) {
                            item(key = "search_bar") {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChanged,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    placeholder = {
                                        Text(text = strings.searchPlaceholder, color = colors.inkMuted)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = colors.inkMuted
                                        )
                                    },
                                    trailingIcon = {
                                        if (state.searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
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
                        }

                        if (state.projectTags.isNotEmpty()) {
                            item(key = "project_tags_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "tag_all") {
                                        FilterChip(
                                            selected = state.selectedTag.isEmpty(),
                                            onClick = { viewModel.onSelectProjectTag("") },
                                            label = { Text(text = strings.allProjectsChip) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = colors.sheet,
                                                labelColor = colors.ink,
                                                selectedContainerColor = colors.slateInk,
                                                selectedLabelColor = colors.onSlateInk
                                            )
                                        )
                                    }
                                    items(state.projectTags, key = { "tag_$it" }) { tag ->
                                        FilterChip(
                                            selected = state.selectedTag.equals(tag, ignoreCase = true),
                                            onClick = { viewModel.onSelectProjectTag(tag) },
                                            label = { Text(text = tag) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = colors.sheet,
                                                labelColor = colors.ink,
                                                selectedContainerColor = colors.slateInk,
                                                selectedLabelColor = colors.onSlateInk
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        when {
                            state.isLoading -> {
                                item(key = "loading") {
                                    EditorialLoadingState(message = strings.loadingArchive)
                                }
                            }

                            state.meetings.isEmpty() -> {
                                item(key = "empty_meetings") {
                                    EditorialEmptyState(
                                        title = strings.emptyMeetingsTitle,
                                        body = strings.emptyMeetingsBody,
                                        actionLabel = strings.startRecordingCta,
                                        onAction = onStartRecording,
                                        secondaryActionLabel = strings.importAudioCta,
                                        onSecondaryAction = { audioPicker.launch(arrayOf("audio/*")) }
                                    )
                                }
                            }

                            state.filteredMeetings.isEmpty() -> {
                                item(key = "empty_search") {
                                    EditorialEmptyState(
                                        title = strings.emptySearchTitle,
                                        body = strings.emptySearchBody,
                                        actionLabel = strings.clearSearch,
                                        onAction = viewModel::clearFilters
                                    )
                                }
                            }

                            else -> {
                                items(state.filteredMeetings, key = { it.meeting.id }) { item ->
                                    MeetingArchiveRow(
                                        item = item,
                                        onClick = { onOpenMeeting(item.meeting.id) }
                                    )
                                    NotebookRule(modifier = Modifier.padding(horizontal = 20.dp))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!state.hasApiKey && !state.isLoading) {
                            item(key = "doc_missing_key") {
                                EditorialAlertBanner(
                                    title = strings.apiKeyMissingTitle,
                                    body = strings.apiKeyMissingBody,
                                    isError = false,
                                    actionLabel = strings.configureApiKeyCta,
                                    onAction = onOpenSettings
                                )
                            }
                        }

                        item(key = "doc_actions_bar") {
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
                                    enabled = !state.isImportingAudio,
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
                                    enabled = !state.isImportingAudio,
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

                        if (state.isImportingAudio) {
                            item(key = "doc_loading") {
                                EditorialLoadingState(message = strings.analyzingDocumentLabel)
                            }
                        }

                        if (state.documents.isEmpty() && !state.isLoading) {
                            item(key = "docs_empty") {
                                EditorialEmptyState(
                                    title = strings.emptyDocumentsTitle,
                                    body = strings.emptyDocumentsBody
                                )
                            }
                        } else {
                            items(state.documents, key = { it.id }) { doc ->
                                DocumentBreakdownRow(
                                    doc = doc,
                                    projectName = doc.projectId?.let { projectNamesById[it] },
                                    onClick = { onOpenDocument(doc.id) }
                                )
                                NotebookRule()
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp)
                    ) {
                        if (state.projects.isEmpty() && !state.isLoading) {
                            item(key = "projects_empty") {
                                EditorialEmptyState(
                                    title = strings.emptyProjectsTitle,
                                    body = strings.emptyProjectsBody,
                                    actionLabel = strings.createProjectCta,
                                    onAction = { showCreateProjectDialog = true }
                                )
                            }
                        } else {
                            items(state.projects, key = { it.project.id }) { proj ->
                                ProjectRow(
                                    item = proj,
                                    onClick = { onOpenProject(proj.project.id) }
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

@Composable
private fun ProjectRow(
    item: ProjectListItem,
    onClick: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp)
    ) {
        Text(
            text = item.project.name,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
            modifier = Modifier.semantics { heading() }
        )
        if (item.project.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.project.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = strings.projectMeetingsCount(item.meetingCount),
                style = MaterialTheme.typography.labelMedium,
                color = colors.slateInk
            )
            Text(
                text = strings.projectDocumentsCount(item.documentCount),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted
            )
        }
    }
}

@Composable
private fun ActiveRecordingBanner(
    title: String,
    elapsed: String,
    chunkIndex: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.sheet,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.terracotta)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title.ifBlank { strings.resumeRecordingBanner },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$elapsed  #$chunkIndex",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.terracotta
                    )
                }
            }
            TextButton(onClick = onOpen) {
                Text(text = strings.openActiveSession, color = colors.terracotta)
            }
        }
    }
}

@Composable
private fun MeetingArchiveRow(
    item: MeetingListItem,
    onClick: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val dateLabel = remember(item.meeting.createdAtMillis) {
        dateFormatter.format(Date(item.meeting.createdAtMillis))
    }
    val durationLabel = remember(item.meeting.durationMillis) {
        MeetingRepository.formatTimestamp(item.meeting.durationMillis)
    }

    val statusChip = when (item.meeting.status) {
        MeetingStatus.RECORDING -> Triple(strings.statusRecording, colors.terracotta, colors.errorContainer)
        MeetingStatus.FINALIZING -> Triple(strings.statusFinalizing, colors.slateInk, colors.sheetTinted)
        MeetingStatus.ATTENTION_NEEDED -> Triple(strings.statusAttention, colors.error, colors.errorContainer)
        MeetingStatus.COMPLETED -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$dateLabel  $durationLabel",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted
            )
            if (statusChip != null) {
                Surface(
                    color = statusChip.third,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusChip.first,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusChip.second,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.meeting.title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )

        if (item.meeting.overview.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.meeting.overview,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (!item.meeting.lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.meeting.lastError,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.meeting.projectTag.isNotBlank()) {
                Surface(
                    color = colors.sheetTinted,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = item.meeting.projectTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.slateInk,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            if (item.totalChunks > 0) {
                Text(
                    text = strings.chunksCountLabel(item.completedChunks, item.totalChunks),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.failedChunks > 0) colors.error else colors.slateInk
                )
            }
            if (item.totalActionItems > 0) {
                Text(
                    text = strings.actionsCountLabel(item.completedActionItems, item.totalActionItems),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted
                )
            }
        }
    }
}
