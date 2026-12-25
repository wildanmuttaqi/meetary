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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.atol.meetary.ui.components.ModernIconBadge
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTonalIconButton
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
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.createProjectTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = projectNameDraft,
                        onValueChange = { projectNameDraft = it },
                        label = { Text(strings.projectNameLabel) },
                        placeholder = { Text(strings.projectTagHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = projectDescDraft,
                        onValueChange = { projectDescDraft = it },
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
                        viewModel.createProject(projectNameDraft, projectDescDraft)
                        projectNameDraft = ""
                        projectDescDraft = ""
                        showCreateProjectDialog = false
                    },
                    enabled = projectNameDraft.isNotBlank(),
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
            TopAppBar(
                title = { MeetaryMastheadTitle() },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.paper,
                    titleContentColor = colors.ink
                ),
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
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
                            ModernTonalIconButton(
                                icon = Icons.Rounded.Checklist,
                                contentDescription = strings.openTasksLabel,
                                onClick = onOpenTasks
                            )
                        }
                        ModernTonalIconButton(
                            icon = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = strings.toggleThemeLabel,
                            onClick = { viewModel.toggleLightDark(colors.isDark) }
                        )
                        ModernTonalIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = strings.settingsLabel,
                            onClick = onOpenSettings
                        )
                    }
                }
            )
        },
        bottomBar = {
            FloatingBottomNavDock(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                meetingsLabel = strings.navMeetings,
                documentsLabel = strings.navDocuments,
                projectsLabel = strings.navProjects
            )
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
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.recordingState.isActive) {
                            item(key = "active_recording_banner") {
                                ActiveRecordingBanner(
                                    title = state.recordingState.meetingTitle,
                                    elapsed = MeetingRepository.formatTimestamp(state.recordingState.elapsedMillis),
                                    chunkIndex = state.recordingState.currentChunkIndex,
                                    onOpen = onStartRecording
                                )
                            }
                        } else if (!state.isLoading) {
                            item(key = "studio_hero_card") {
                                StudioCaptureHeroCard(
                                    meetingCount = state.meetings.size,
                                    openTasksCount = state.openTasksCount,
                                    isImporting = state.isImportingAudio,
                                    onStartRecording = onStartRecording,
                                    onImportAudio = { audioPicker.launch(arrayOf("audio/*")) }
                                )
                            }
                        }

                        if (state.isImportingAudio) {
                            item(key = "importing_audio") {
                                EditorialLoadingState(message = strings.importingAudioLabel)
                            }
                        }

                        if (!state.hasApiKey && !state.isLoading) {
                            item(key = "missing_key_banner") {
                                EditorialAlertBanner(
                                    title = strings.apiKeyMissingTitle,
                                    body = strings.apiKeyMissingBody,
                                    isError = false,
                                    actionLabel = strings.configureApiKeyCta,
                                    onAction = onOpenSettings
                                )
                            }
                        }

                        if (state.meetings.isNotEmpty()) {
                            item(key = "search_bar") {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChanged,
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(
                                            text = strings.searchPlaceholder,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.inkMuted
                                        )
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
                                    shape = RoundedCornerShape(14.dp),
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
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item(key = "tag_all") {
                                        FilterChip(
                                            selected = state.selectedTag.isEmpty(),
                                            onClick = { viewModel.onSelectProjectTag("") },
                                            label = { Text(text = strings.allProjectsChip) },
                                            shape = RoundedCornerShape(10.dp),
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
                                            shape = RoundedCornerShape(10.dp),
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
                                        icon = Icons.Rounded.GraphicEq,
                                        modifier = Modifier.padding(horizontal = 0.dp)
                                    )
                                }
                            }

                            state.filteredMeetings.isEmpty() -> {
                                item(key = "empty_search") {
                                    EditorialEmptyState(
                                        title = strings.emptySearchTitle,
                                        body = strings.emptySearchBody,
                                        actionLabel = strings.clearSearch,
                                        onAction = viewModel::clearFilters,
                                        icon = Icons.Rounded.Search,
                                        modifier = Modifier.padding(horizontal = 0.dp)
                                    )
                                }
                            }

                            else -> {
                                items(state.filteredMeetings, key = { it.meeting.id }) { item ->
                                    MeetingArchiveRow(
                                        item = item,
                                        onClick = { onOpenMeeting(item.meeting.id) }
                                    )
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
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            ModernSurfaceCard(
                                cornerRadius = 20.dp,
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ModernIconBadge(
                                        icon = Icons.Rounded.AccountTree,
                                        tint = colors.slateInk,
                                        containerColor = colors.slateSoft,
                                        size = 44.dp,
                                        iconSize = 22.dp,
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.navDocuments,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.ink
                                        )
                                        Text(
                                            text = strings.projectDocumentsCount(state.documents.size),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.inkMuted
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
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
                                        Text(text = strings.uploadDocumentCta, style = MaterialTheme.typography.labelLarge)
                                    }
                                    OutlinedButton(
                                        onClick = { showPasteDocDialog = true },
                                        enabled = !state.isImportingAudio,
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
                                    body = strings.emptyDocumentsBody,
                                    icon = Icons.Rounded.AccountTree,
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            }
                        } else {
                            items(state.documents, key = { it.id }) { doc ->
                                DocumentBreakdownRow(
                                    doc = doc,
                                    projectName = doc.projectId?.let { projectNamesById[it] },
                                    onClick = { onOpenDocument(doc.id) }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "projects_header_card") {
                            ModernSurfaceCard(
                                cornerRadius = 20.dp,
                                contentPadding = PaddingValues(18.dp)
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
                                        ModernIconBadge(
                                            icon = Icons.Rounded.FolderOpen,
                                            tint = colors.slateInk,
                                            containerColor = colors.slateSoft,
                                            size = 44.dp,
                                            iconSize = 22.dp,
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = strings.navProjects,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.ink
                                            )
                                            Text(
                                                text = "${state.projects.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.inkMuted
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { showCreateProjectDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.terracotta,
                                            contentColor = colors.onTerracotta
                                        ),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = strings.createProjectCta, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        if (state.projects.isEmpty() && !state.isLoading) {
                            item(key = "projects_empty") {
                                EditorialEmptyState(
                                    title = strings.emptyProjectsTitle,
                                    body = strings.emptyProjectsBody,
                                    actionLabel = strings.createProjectCta,
                                    onAction = { showCreateProjectDialog = true },
                                    icon = Icons.Rounded.FolderOpen,
                                    modifier = Modifier.padding(horizontal = 0.dp)
                                )
                            }
                        } else {
                            items(state.projects, key = { it.project.id }) { proj ->
                                ProjectRow(
                                    item = proj,
                                    onClick = { onOpenProject(proj.project.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioCaptureHeroCard(
    meetingCount: Int,
    openTasksCount: Int,
    isImporting: Boolean,
    onStartRecording: () -> Unit,
    onImportAudio: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.heroSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, if (colors.isDark) colors.rule else Color(0xFF252E3E)),
        shadowElevation = if (colors.isDark) 0.dp else 4.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.homeSubtitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onHeroSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = strings.projectMeetingsCount(meetingCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onHeroMuted,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        if (openTasksCount > 0) {
                            Surface(
                                color = colors.terracotta.copy(alpha = 0.24f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = "$openTasksCount ${strings.openTasksLabel.lowercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFC1B8),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartRecording,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.startRecordingCta,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Surface(
                    onClick = onImportAudio,
                    enabled = !isImporting,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = strings.importAudioCta,
                            tint = colors.onHeroSurface,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.importShortCta,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onHeroSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBottomNavDock(
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    meetingsLabel: String,
    documentsLabel: String,
    projectsLabel: String
) {
    val colors = MeetaryThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            color = colors.sheet,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, colors.rule),
            shadowElevation = if (colors.isDark) 2.dp else 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DockNavItem(
                    label = meetingsLabel,
                    icon = Icons.Rounded.Mic,
                    selected = activeTab == 0,
                    onClick = { onSelectTab(0) },
                    modifier = Modifier.weight(1f)
                )
                DockNavItem(
                    label = documentsLabel,
                    icon = Icons.Rounded.AccountTree,
                    selected = activeTab == 1,
                    onClick = { onSelectTab(1) },
                    modifier = Modifier.weight(1f)
                )
                DockNavItem(
                    label = projectsLabel,
                    icon = Icons.Rounded.FolderOpen,
                    selected = activeTab == 2,
                    onClick = { onSelectTab(2) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DockNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.accentSoft else Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) colors.terracotta else colors.inkMuted,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) colors.terracotta else colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

    ModernSurfaceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModernIconBadge(
                icon = Icons.Rounded.FolderOpen,
                tint = colors.slateInk,
                containerColor = colors.slateSoft,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (item.project.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.project.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernPillBadge(
                text = strings.projectMeetingsCount(item.meetingCount),
                textColor = colors.slateInk,
                containerColor = colors.slateSoft
            )
            ModernPillBadge(
                text = strings.projectDocumentsCount(item.documentCount),
                textColor = colors.inkMuted,
                containerColor = colors.sheetTinted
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
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen),
        color = colors.heroSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, colors.terracotta)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(colors.terracotta)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title.ifBlank { strings.resumeRecordingBanner },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onHeroSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$elapsed  #$chunkIndex",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFF8F7F)
                    )
                }
            }
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(text = strings.openActiveSession, style = MaterialTheme.typography.labelLarge)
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
    val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val dateLabel = remember(item.meeting.createdAtMillis) {
        dateFormatter.format(Date(item.meeting.createdAtMillis))
    }
    val durationLabel = remember(item.meeting.durationMillis) {
        MeetingRepository.formatTimestamp(item.meeting.durationMillis)
    }

    val statusChip = when (item.meeting.status) {
        MeetingStatus.RECORDING -> Triple(strings.statusRecording, colors.terracotta, colors.accentSoft)
        MeetingStatus.FINALIZING -> Triple(strings.statusFinalizing, colors.slateInk, colors.slateSoft)
        MeetingStatus.ATTENTION_NEEDED -> Triple(strings.statusAttention, colors.error, colors.errorContainer)
        MeetingStatus.COMPLETED -> null
    }

    ModernSurfaceCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            ModernIconBadge(
                icon = Icons.Rounded.GraphicEq,
                tint = when (item.meeting.status) {
                    MeetingStatus.RECORDING -> colors.terracotta
                    MeetingStatus.ATTENTION_NEEDED -> colors.error
                    else -> colors.slateInk
                },
                containerColor = when (item.meeting.status) {
                    MeetingStatus.RECORDING -> colors.accentSoft
                    MeetingStatus.ATTENTION_NEEDED -> colors.errorContainer
                    else -> colors.slateSoft
                },
                size = 42.dp,
                iconSize = 20.dp,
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
                        text = "$dateLabel  ·  $durationLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                    if (statusChip != null) {
                        ModernPillBadge(
                            text = statusChip.first,
                            textColor = statusChip.second,
                            containerColor = statusChip.third
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.meeting.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(20.dp)
            )
        }

        if (item.meeting.overview.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.meeting.overview,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (!item.meeting.lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.meeting.lastError,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (item.meeting.projectTag.isNotBlank() || item.totalChunks > 0 || item.totalActionItems > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.meeting.projectTag.isNotBlank()) {
                    ModernPillBadge(
                        text = item.meeting.projectTag,
                        textColor = colors.slateInk,
                        containerColor = colors.slateSoft
                    )
                }
                if (item.totalChunks > 0) {
                    ModernPillBadge(
                        text = strings.chunksCountLabel(item.completedChunks, item.totalChunks),
                        textColor = if (item.failedChunks > 0) colors.error else colors.inkMuted,
                        containerColor = if (item.failedChunks > 0) colors.errorContainer else colors.sheetTinted
                    )
                }
                if (item.totalActionItems > 0) {
                    ModernPillBadge(
                        text = strings.actionsCountLabel(item.completedActionItems, item.totalActionItems),
                        textColor = colors.success,
                        containerColor = colors.successContainer
                    )
                }
            }
        }
    }
}
