package com.atol.meetary.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.ProjectListItem
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.AudioImportTemplateBottomSheet
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.MeetaryMastheadTitle
import com.atol.meetary.ui.components.MeetarySnackbarHost
import com.atol.meetary.ui.components.ModernIconBadge
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTabAnimatedContent
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.components.SelectionCheckBadge
import com.atol.meetary.ui.components.SelectionTopAppBar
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var showPasteDocDialog by remember { mutableStateOf(false) }
    var showImportTemplateSheet by remember { mutableStateOf(false) }
    var pendingImportTemplate by remember { mutableStateOf(MeetingTemplate.GENERAL) }
    var showCompactMeetingSearch by remember { mutableStateOf(false) }
    var showCompactDocSearch by remember { mutableStateOf(false) }
    var projectNameDraft by remember { mutableStateOf("") }
    var projectDescDraft by remember { mutableStateOf("") }
    var pasteTitleDraft by remember { mutableStateOf("") }
    var pasteBodyDraft by remember { mutableStateOf("") }
    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }

    val meetingsListState = rememberLazyListState()
    val docsListState = rememberLazyListState()
    val projectsListState = rememberLazyListState()

    val isMeetingsScrolled by remember {
        derivedStateOf {
            meetingsListState.firstVisibleItemIndex > 0 || meetingsListState.firstVisibleItemScrollOffset > 110
        }
    }
    val isDocsScrolled by remember {
        derivedStateOf {
            docsListState.firstVisibleItemIndex > 0 || docsListState.firstVisibleItemScrollOffset > 96
        }
    }
    val isProjectsScrolled by remember {
        derivedStateOf {
            projectsListState.firstVisibleItemIndex > 0 || projectsListState.firstVisibleItemScrollOffset > 72
        }
    }

    val inSelectionMode = selectedIds.isNotEmpty()

    BackHandler(enabled = inSelectionMode) {
        selectedIds = emptySet()
    }

    LaunchedEffect(activeTab) {
        selectedIds = emptySet()
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun openAudioImportFlow() {
        pendingImportTemplate = state.defaultTemplate
        showImportTemplateSheet = true
    }

    val currentTabAllIds = when (activeTab) {
        0 -> state.filteredMeetings.map { it.meeting.id }
        1 -> state.filteredDocuments.map { it.id }
        else -> state.projects.map { it.project.id }
    }
    val allSelectedInTab = currentTabAllIds.isNotEmpty() && currentTabAllIds.all { it in selectedIds }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotifOnce &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askedNotifOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ensureNotificationPermissionIfNeeded()
            viewModel.importAudioFile(uri, pendingImportTemplate)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ensureNotificationPermissionIfNeeded()
            viewModel.breakdownDocumentUri(uri)
        }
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

    if (showBatchDeleteDialog && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        val (dialogTitle, dialogBody) = when (activeTab) {
            0 -> strings.batchDeleteMeetingsTitle(count) to strings.batchDeleteMeetingsBody
            1 -> strings.batchDeleteDocumentsTitle(count) to strings.batchDeleteDocumentsBody
            else -> strings.batchDeleteProjectsTitle(count) to strings.batchDeleteProjectsBody
        }
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = dialogTitle) },
            text = { Text(text = dialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targets = selectedIds
                        val msg = strings.batchDeletedSnackbar(targets.size)
                        selectedIds = emptySet()
                        showBatchDeleteDialog = false
                        when (activeTab) {
                            0 -> viewModel.deleteMeetingsBatch(targets, msg)
                            1 -> viewModel.deleteDocumentsBatch(targets, msg)
                            else -> viewModel.deleteProjectsBatch(targets, msg)
                        }
                    }
                ) {
                    Text(text = strings.confirmDeleteLabel, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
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
                ensureNotificationPermissionIfNeeded()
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
                    title = { MeetaryMastheadTitle() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.paper,
                        titleContentColor = colors.ink
                    ),
                    actions = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 14.dp)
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
                                    icon = LucideIcons.ListChecks,
                                    contentDescription = strings.openTasksLabel,
                                    onClick = onOpenTasks
                                )
                            }
                            ModernTonalIconButton(
                                icon = if (colors.isDark) LucideIcons.Sun else LucideIcons.Moon,
                                contentDescription = strings.toggleThemeLabel,
                                onClick = { viewModel.toggleLightDark(colors.isDark) }
                            )
                            ModernTonalIconButton(
                                icon = LucideIcons.SlidersHorizontal,
                                contentDescription = strings.settingsLabel,
                                onClick = onOpenSettings
                            )
                        }
                    }
                )
            }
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
            ModernTabAnimatedContent(
                targetTab = activeTab,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                label = "home_tab_transition"
            ) { tab ->
                when (tab) {
                    0 -> {
                        val reducedMotion = MeetaryThemeTokens.reducedMotion
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = isMeetingsScrolled && !inSelectionMode && !state.isLoading,
                                enter = expandVertically(
                                    animationSpec = if (reducedMotion) tween(0) else spring(
                                        dampingRatio = 0.84f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(if (reducedMotion) 0 else 180)),
                                exit = shrinkVertically(tween(if (reducedMotion) 0 else 150)) +
                                    fadeOut(tween(if (reducedMotion) 0 else 120))
                            ) {
                                CompactMeetingsStickyBar(
                                    recordingState = state.recordingState,
                                    isImporting = state.isImportingAudio,
                                    searchQuery = state.searchQuery,
                                    searchExpanded = showCompactMeetingSearch || state.searchQuery.isNotEmpty(),
                                    onToggleSearch = {
                                        if (showCompactMeetingSearch && state.searchQuery.isNotEmpty()) {
                                            viewModel.onSearchQueryChanged("")
                                        }
                                        showCompactMeetingSearch = !showCompactMeetingSearch
                                    },
                                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                                    onStartRecording = onStartRecording,
                                    onImportAudio = ::openAudioImportFlow
                                )
                            }

                            LazyColumn(
                                state = meetingsListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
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
                                            onImportAudio = ::openAudioImportFlow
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
                                                    imageVector = LucideIcons.Search,
                                                    contentDescription = null,
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(18.dp)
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
                                                icon = LucideIcons.AudioLines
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
                                                icon = LucideIcons.Search
                                            )
                                        }
                                    }

                                    else -> {
                                        items(state.filteredMeetings, key = { it.meeting.id }) { item ->
                                            val isSelected = item.meeting.id in selectedIds
                                            MeetingArchiveRow(
                                                item = item,
                                                selectionMode = inSelectionMode,
                                                selected = isSelected,
                                                onClick = {
                                                    if (inSelectionMode) {
                                                        toggleSelection(item.meeting.id)
                                                    } else {
                                                        onOpenMeeting(item.meeting.id)
                                                    }
                                                },
                                                onLongClick = { toggleSelection(item.meeting.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val reducedMotion = MeetaryThemeTokens.reducedMotion
                        val launchDocumentPicker = {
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
                                visible = isDocsScrolled && !inSelectionMode && !state.isLoading,
                                enter = expandVertically(
                                    animationSpec = if (reducedMotion) tween(0) else spring(
                                        dampingRatio = 0.84f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(if (reducedMotion) 0 else 180)),
                                exit = shrinkVertically(tween(if (reducedMotion) 0 else 150)) +
                                    fadeOut(tween(if (reducedMotion) 0 else 120))
                            ) {
                                CompactDocumentsStickyBar(
                                    isAnalyzing = state.isAnalyzingDocument,
                                    searchQuery = state.documentSearchQuery,
                                    searchExpanded = showCompactDocSearch || state.documentSearchQuery.isNotEmpty(),
                                    onToggleSearch = {
                                        if (showCompactDocSearch && state.documentSearchQuery.isNotEmpty()) {
                                            viewModel.onDocumentSearchQueryChanged("")
                                        }
                                        showCompactDocSearch = !showCompactDocSearch
                                    },
                                    onSearchQueryChanged = viewModel::onDocumentSearchQueryChanged,
                                    onUploadDocument = launchDocumentPicker,
                                    onPasteText = { showPasteDocDialog = true }
                                )
                            }

                            LazyColumn(
                                state = docsListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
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
                                                icon = LucideIcons.Network,
                                                tint = colors.slateInk,
                                                containerColor = colors.slateSoft,
                                                size = 44.dp,
                                                iconSize = 20.dp,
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
                                                onClick = launchDocumentPicker,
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
                                                    imageVector = LucideIcons.Upload,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(7.dp))
                                                Text(text = strings.uploadDocumentCta, style = MaterialTheme.typography.labelLarge)
                                            }
                                            OutlinedButton(
                                                onClick = { showPasteDocDialog = true },
                                                enabled = !state.isAnalyzingDocument,
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                                border = BorderStroke(1.dp, colors.rule)
                                            ) {
                                                Icon(
                                                    imageVector = LucideIcons.FileText,
                                                    contentDescription = null,
                                                    tint = colors.ink,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(7.dp))
                                                Text(text = strings.pasteTextShortCta, color = colors.ink)
                                            }
                                        }
                                    }
                                }

                                if (state.documents.isNotEmpty()) {
                                    item(key = "doc_search_bar") {
                                        OutlinedTextField(
                                            value = state.documentSearchQuery,
                                            onValueChange = viewModel::onDocumentSearchQueryChanged,
                                            modifier = Modifier.fillMaxWidth(),
                                            placeholder = {
                                                Text(
                                                    text = strings.searchDocumentsPlaceholder,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.inkMuted
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = LucideIcons.Search,
                                                    contentDescription = null,
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                if (state.documentSearchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { viewModel.onDocumentSearchQueryChanged("") }) {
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

                                if (state.isAnalyzingDocument) {
                                    item(key = "doc_loading") {
                                        EditorialLoadingState(message = strings.analyzingDocumentLabel)
                                    }
                                }

                                when {
                                    state.documents.isEmpty() && !state.isLoading -> {
                                        item(key = "docs_empty") {
                                            EditorialEmptyState(
                                                title = strings.emptyDocumentsTitle,
                                                body = strings.emptyDocumentsBody,
                                                icon = LucideIcons.Network
                                            )
                                        }
                                    }

                                    state.filteredDocuments.isEmpty() -> {
                                        item(key = "docs_empty_search") {
                                            EditorialEmptyState(
                                                title = strings.emptySearchTitle,
                                                body = strings.emptySearchBody,
                                                actionLabel = strings.clearSearch,
                                                onAction = { viewModel.onDocumentSearchQueryChanged("") },
                                                icon = LucideIcons.Search
                                            )
                                        }
                                    }

                                    else -> {
                                        items(state.filteredDocuments, key = { it.id }) { doc ->
                                            val isSelected = doc.id in selectedIds
                                            DocumentBreakdownRow(
                                                doc = doc,
                                                projectName = doc.projectId?.let { projectNamesById[it] },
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

                    2 -> {
                        val reducedMotion = MeetaryThemeTokens.reducedMotion
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = isProjectsScrolled && !inSelectionMode && !state.isLoading,
                                enter = expandVertically(
                                    animationSpec = if (reducedMotion) tween(0) else spring(
                                        dampingRatio = 0.84f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(if (reducedMotion) 0 else 180)),
                                exit = shrinkVertically(tween(if (reducedMotion) 0 else 150)) +
                                    fadeOut(tween(if (reducedMotion) 0 else 120))
                            ) {
                                CompactProjectsStickyBar(
                                    projectCount = state.projects.size,
                                    onCreateProject = { showCreateProjectDialog = true }
                                )
                            }

                            LazyColumn(
                                state = projectsListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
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
                                                icon = LucideIcons.Folder,
                                                tint = colors.slateInk,
                                                containerColor = colors.slateSoft,
                                                size = 44.dp,
                                                iconSize = 20.dp,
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
                                                imageVector = LucideIcons.Plus,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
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
                                        icon = LucideIcons.Folder
                                    )
                                }
                            } else {
                                items(state.projects, key = { it.project.id }) { proj ->
                                    val isSelected = proj.project.id in selectedIds
                                    ProjectRow(
                                        item = proj,
                                        selectionMode = inSelectionMode,
                                        selected = isSelected,
                                        onClick = {
                                            if (inSelectionMode) {
                                                toggleSelection(proj.project.id)
                                            } else {
                                                onOpenProject(proj.project.id)
                                            }
                                        },
                                            onLongClick = { toggleSelection(proj.project.id) }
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

@Composable
private fun CompactMeetingsStickyBar(
    recordingState: com.atol.meetary.recording.RecordingSessionState,
    isImporting: Boolean,
    searchQuery: String,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onStartRecording: () -> Unit,
    onImportAudio: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val reducedMotion = MeetaryThemeTokens.reducedMotion

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        color = colors.sheet,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.rule),
        shadowElevation = if (colors.isDark) 2.dp else 4.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (recordingState.isActive) {
                    Button(
                        onClick = onStartRecording,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.terracotta,
                            contentColor = Color.White
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${MeetingRepository.formatTimestamp(recordingState.elapsedMillis)} · ${strings.openActiveSession}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = onStartRecording,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.terracotta,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = LucideIcons.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.compactRecordShortCta,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    Surface(
                        onClick = onImportAudio,
                        enabled = !isImporting,
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.sheetTinted,
                        border = BorderStroke(1.dp, colors.rule)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LucideIcons.FileAudio,
                                contentDescription = strings.importAudioCta,
                                tint = colors.ink,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.importShortCta,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.ink
                            )
                        }
                    }
                }

                Surface(
                    onClick = onToggleSearch,
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (searchExpanded || searchQuery.isNotEmpty()) colors.accentSoft else colors.sheetTinted,
                    border = BorderStroke(
                        1.dp,
                        if (searchExpanded || searchQuery.isNotEmpty()) colors.terracotta.copy(alpha = 0.4f) else colors.rule
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchExpanded && searchQuery.isEmpty()) LucideIcons.X else LucideIcons.Search,
                            contentDescription = strings.searchPlaceholder,
                            tint = if (searchExpanded || searchQuery.isNotEmpty()) colors.terracotta else colors.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = searchExpanded,
                enter = expandVertically(tween(if (reducedMotion) 0 else 160)) + fadeIn(tween(if (reducedMotion) 0 else 150)),
                exit = shrinkVertically(tween(if (reducedMotion) 0 else 130)) + fadeOut(tween(if (reducedMotion) 0 else 100))
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    placeholder = {
                        Text(
                            text = strings.searchPlaceholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = LucideIcons.Search,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.clearSearch,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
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
            }
        }
    }
}

@Composable
private fun CompactDocumentsStickyBar(
    isAnalyzing: Boolean,
    searchQuery: String,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onUploadDocument: () -> Unit,
    onPasteText: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val reducedMotion = MeetaryThemeTokens.reducedMotion

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        color = colors.sheet,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.rule),
        shadowElevation = if (colors.isDark) 2.dp else 4.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onUploadDocument,
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = LucideIcons.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.compactUploadShortCta,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                Surface(
                    onClick = onPasteText,
                    enabled = !isAnalyzing,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.sheetTinted,
                    border = BorderStroke(1.dp, colors.rule)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.FileText,
                            contentDescription = strings.pasteTextShortCta,
                            tint = colors.ink,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.pasteTextShortCta,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink
                        )
                    }
                }
                Surface(
                    onClick = onToggleSearch,
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (searchExpanded || searchQuery.isNotEmpty()) colors.accentSoft else colors.sheetTinted,
                    border = BorderStroke(
                        1.dp,
                        if (searchExpanded || searchQuery.isNotEmpty()) colors.terracotta.copy(alpha = 0.4f) else colors.rule
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchExpanded && searchQuery.isEmpty()) LucideIcons.X else LucideIcons.Search,
                            contentDescription = strings.searchDocumentsPlaceholder,
                            tint = if (searchExpanded || searchQuery.isNotEmpty()) colors.terracotta else colors.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = searchExpanded,
                enter = expandVertically(tween(if (reducedMotion) 0 else 160)) + fadeIn(tween(if (reducedMotion) 0 else 150)),
                exit = shrinkVertically(tween(if (reducedMotion) 0 else 130)) + fadeOut(tween(if (reducedMotion) 0 else 100))
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    placeholder = {
                        Text(
                            text = strings.searchDocumentsPlaceholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = LucideIcons.Search,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.clearSearch,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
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
            }
        }
    }
}

@Composable
private fun CompactProjectsStickyBar(
    projectCount: Int,
    onCreateProject: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        color = colors.sheet,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.rule),
        shadowElevation = if (colors.isDark) 2.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = LucideIcons.Folder,
                    contentDescription = null,
                    tint = colors.slateInk,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${strings.navProjects} ($projectCount)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.ink
                )
            }
            Button(
                onClick = onCreateProject,
                modifier = Modifier.height(36.dp),
                shape = RoundedCornerShape(11.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = LucideIcons.Plus,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(text = strings.createProjectCta, style = MaterialTheme.typography.labelMedium)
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
            Text(
                text = strings.homeSubtitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onHeroSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color.White.copy(alpha = 0.09f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = strings.projectMeetingsCount(meetingCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onHeroMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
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
                        imageVector = LucideIcons.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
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
                    color = Color.White.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.FileAudio,
                            contentDescription = strings.importAudioCta,
                            tint = colors.onHeroSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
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

// Floating pill dock with spring-animated gliding active highlight and crisp Lucide icons.
@Composable
private fun FloatingBottomNavDock(
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    meetingsLabel: String,
    documentsLabel: String,
    projectsLabel: String
) {
    val colors = MeetaryThemeTokens.colors
    val reducedMotion = MeetaryThemeTokens.reducedMotion
    val items = listOf(
        Triple(0, meetingsLabel, LucideIcons.Mic),
        Triple(1, documentsLabel, LucideIcons.Network),
        Triple(2, projectsLabel, LucideIcons.Folder)
    )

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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(6.dp)
            ) {
                val itemWidth = maxWidth / items.size
                val targetOffset = itemWidth * activeTab.coerceIn(0, items.lastIndex)
                val indicatorOffset by animateDpAsState(
                    targetValue = targetOffset,
                    animationSpec = if (reducedMotion) {
                        tween(0)
                    } else {
                        spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    },
                    label = "dock_pill_offset"
                )

                Surface(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.22f))
                ) {}

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEach { (index, label, icon) ->
                        DockNavItem(
                            label = label,
                            icon = icon,
                            selected = activeTab == index,
                            reducedMotion = reducedMotion,
                            onClick = { onSelectTab(index) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.terracotta else colors.inkMuted,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
        label = "dock_item_color_$label"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.09f else 1f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
        },
        label = "dock_item_scale_$label"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(19.dp)
                .scale(iconScale)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProjectRow(
    item: ProjectListItem,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    ModernSurfaceCard(
        onClick = onClick,
        onLongClick = onLongClick,
        selected = selected
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                SelectionCheckBadge(selected = selected)
                Spacer(modifier = Modifier.width(12.dp))
            }
            ModernIconBadge(
                icon = LucideIcons.Folder,
                tint = colors.slateInk,
                containerColor = colors.slateSoft,
                size = 44.dp,
                iconSize = 20.dp,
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
            if (!selectionMode) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = LucideIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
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
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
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
                icon = LucideIcons.AudioLines,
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
                        text = buildList {
                            add(dateLabel)
                            add(durationLabel)
                            if (item.meeting.location.isNotBlank()) add(item.meeting.location)
                        }.joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (statusChip != null) {
                        Spacer(modifier = Modifier.width(6.dp))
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

        if (item.meeting.overview.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            MarkdownInlineText(
                text = item.meeting.overview.replace("\n", " "),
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
