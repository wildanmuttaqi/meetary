package com.atol.meetary.ui.documents

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.BrainstormItem
import com.atol.meetary.data.local.DocumentBreakdownStatus
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.ui.components.AiEditBottomSheet
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownContent
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.MeetarySnackbarHost
import com.atol.meetary.ui.components.ModernIconBadge
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSegmentedTabBar
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTabAnimatedContent
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentBreakdownScreen(
    viewModel: DocumentBreakdownViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEditingBrainstorm by viewModel.isEditingBrainstorm.collectAsStateWithLifecycle()
    val brainstormEditError by viewModel.brainstormEditError.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var useVisualCanvas by remember { mutableStateOf(true) }
    var workflowViewMode by remember { mutableIntStateOf(0) } // 0 = Diagram, 1 = Mermaid Code, 2 = Steps List
    var showOverflow by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAssignProjectDialog by remember { mutableStateOf(false) }
    var showBrainstormAiSheet by remember { mutableStateOf(false) }
    var brainstormInstructionDraft by remember { mutableStateOf("") }
    var addNodeParentId by remember { mutableStateOf<String?>(null) }
    var deleteNodeConfirmTarget by remember { mutableStateOf<MindMapNode?>(null) }
    var newNodeLabel by remember { mutableStateOf("") }
    var newNodeNote by remember { mutableStateOf("") }
    val collapsedMap = remember { mutableStateMapOf<String, Boolean>() }

    fun handleDeleteMindMapNode(node: MindMapNode) {
        if (node.children.isNotEmpty()) {
            deleteNodeConfirmTarget = node
        } else {
            viewModel.deleteMindMapNode(node.id, strings.deletedMindMapNodeSnackbar)
        }
    }

    val ready = uiState as? DocumentDetailUiState.Ready

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMindMapPdf(uri, strings.exportedSnackbar)
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.events.collect { event ->
                when (event) {
                    DocumentDetailEvent.Deleted -> onBack()
                    is DocumentDetailEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                    is DocumentDetailEvent.SharePdfUri -> {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            putExtra(Intent.EXTRA_STREAM, event.uri)
                            clipData = ClipData.newRawUri(event.title, event.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.sharePdfCta))
                    }
                    is DocumentDetailEvent.OpenSourceFile -> {
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(event.uri, event.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(viewIntent, strings.openSourceFileCta))
                        }.onFailure {
                            snackbarHostState.showSnackbar(strings.noAppToOpenFileError)
                        }
                    }
                }
            }
        }
    }

    addNodeParentId?.let { parentId ->
        AlertDialog(
            onDismissRequest = { addNodeParentId = null },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.addBrainstormNodeTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newNodeLabel,
                        onValueChange = { newNodeLabel = it },
                        label = { Text(text = strings.mindMapNodeLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newNodeNote,
                        onValueChange = { newNodeNote = it },
                        label = { Text(text = strings.mindMapNodeNote) },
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
                        viewModel.addChildNode(parentId, newNodeLabel, newNodeNote)
                        newNodeLabel = ""
                        newNodeNote = ""
                        addNodeParentId = null
                    },
                    enabled = newNodeLabel.isNotBlank(),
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
                TextButton(onClick = { addNodeParentId = null }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    deleteNodeConfirmTarget?.let { target ->
        val descendantCount = remember(target) { MeetingRepository.countDescendants(target) }
        AlertDialog(
            onDismissRequest = { deleteNodeConfirmTarget = null },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.deleteMindMapBranchTitle) },
            text = { Text(text = strings.deleteMindMapBranchBody(descendantCount)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteNodeConfirmTarget = null
                        viewModel.deleteMindMapNode(target.id, strings.deletedMindMapNodeSnackbar)
                    }
                ) {
                    Text(text = strings.confirmDeleteLabel, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteNodeConfirmTarget = null }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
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
            title = { Text(text = strings.deleteDocumentDialogTitle) },
            text = { Text(text = strings.deleteDocumentDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteDocument()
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

    if (showAssignProjectDialog && ready != null) {
        AlertDialog(
            onDismissRequest = { showAssignProjectDialog = false },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            shape = RoundedCornerShape(20.dp),
            title = { Text(text = strings.assignProjectCta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.assignToProject(null)
                            showAssignProjectDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.standaloneOption,
                            color = if (ready.document.projectId == null) colors.terracotta else colors.ink
                        )
                    }
                    ready.projects.forEach { proj ->
                        TextButton(
                            onClick = {
                                viewModel.assignToProject(proj.project.id)
                                showAssignProjectDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = proj.project.name,
                                color = if (ready.document.projectId == proj.project.id) colors.terracotta else colors.ink
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAssignProjectDialog = false }) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    if (showBrainstormAiSheet && ready != null) {
        AiEditBottomSheet(
            title = strings.brainstormEditDialogTitle,
            subtitle = strings.brainstormEditDialogHelper,
            placeholder = strings.brainstormEditPlaceholder,
            quickSuggestions = listOf(
                strings.brainstormQuickImproveChip,
                strings.brainstormQuickRiskChip,
                strings.brainstormQuickReplaceChip
            ),
            instruction = brainstormInstructionDraft,
            onInstructionChange = {
                brainstormInstructionDraft = it
                if (brainstormEditError != null) viewModel.clearBrainstormEditError()
            },
            isApplying = isEditingBrainstorm,
            applyingLabel = strings.brainstormApplyingLabel,
            applyButtonLabel = strings.aiEditApplyCta,
            errorMessage = brainstormEditError,
            onDismiss = {
                viewModel.clearBrainstormEditError()
                showBrainstormAiSheet = false
            },
            onApply = {
                viewModel.applyAiEditBrainstorming(brainstormInstructionDraft) {
                    brainstormInstructionDraft = ""
                    showBrainstormAiSheet = false
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.paper,
        snackbarHost = { MeetarySnackbarHost(hostState = snackbarHostState) },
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        if (ready != null && ready.document.status == DocumentBreakdownStatus.COMPLETED) {
                            ModernTonalIconButton(
                                icon = LucideIcons.Copy,
                                contentDescription = strings.copySummaryCta,
                                onClick = {
                                    val md = viewModel.formatMarkdown(ready.document)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText(ready.document.title, md))
                                    scope.launch { snackbarHostState.showSnackbar(strings.copiedSnackbar) }
                                }
                            )
                            ModernTonalIconButton(
                                icon = LucideIcons.FileDown,
                                contentDescription = strings.sharePdfCta,
                                onClick = { viewModel.shareMindMapPdf() },
                                tint = colors.terracotta,
                                containerColor = colors.accentSoft,
                                borderColor = colors.terracotta.copy(alpha = 0.25f)
                            )
                        }
                        if (ready != null) {
                            Box {
                                ModernTonalIconButton(
                                    icon = LucideIcons.MoreVertical,
                                    contentDescription = strings.moreActionsLabel,
                                    onClick = { showOverflow = true }
                                )
                                DropdownMenu(
                                    expanded = showOverflow,
                                    onDismissRequest = { showOverflow = false },
                                    containerColor = colors.sheet
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.openSourceFileCta, color = colors.ink) },
                                        onClick = {
                                            showOverflow = false
                                            viewModel.openSourceDocument()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.assignProjectCta, color = colors.ink) },
                                        onClick = {
                                            showOverflow = false
                                            showAssignProjectDialog = true
                                        }
                                    )
                                    if (ready.document.status == DocumentBreakdownStatus.COMPLETED) {
                                        DropdownMenuItem(
                                            text = { Text(strings.exportPdfCta, color = colors.ink) },
                                            onClick = {
                                                showOverflow = false
                                                val slug = ready.document.title.lowercase()
                                                    .replace(Regex("[^a-z0-9]+"), "-")
                                                    .trim('-')
                                                    .ifBlank { "mindmap" }
                                                    .take(40)
                                                exportPdfLauncher.launch("$slug-mindmap.pdf")
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.deleteDocumentCta, color = colors.error) },
                                        onClick = {
                                            showOverflow = false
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
                DocumentDetailUiState.Loading -> {
                    EditorialLoadingState(
                        message = strings.detailLoading,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .padding(horizontal = 16.dp)
                    )
                }

                DocumentDetailUiState.NotFound -> {
                    EditorialEmptyState(
                        title = strings.documentNotFoundTitle,
                        body = strings.documentNotFoundBody,
                        actionLabel = strings.returnHomeCta,
                        onAction = onBack,
                        icon = Icons.Rounded.AccountTree,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .padding(horizontal = 16.dp)
                    )
                }

                is DocumentDetailUiState.Ready -> {
                    val doc = state.document
                    val linkedProject = state.projects.firstOrNull { it.project.id == doc.projectId }?.project
                    val tabs = listOf(strings.tabMindMap, strings.tabWorkflowSop, strings.tabBrainstorm)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        ModernSurfaceCard(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    if (linkedProject != null) {
                                        Spacer(modifier = Modifier.height(5.dp))
                                        ModernPillBadge(
                                            text = linkedProject.name,
                                            textColor = colors.slateInk,
                                            containerColor = colors.slateSoft
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.rule, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.FileText,
                                        contentDescription = null,
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = doc.sourceFileName.ifBlank { doc.title },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    onClick = { viewModel.openSourceDocument() },
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.slateSoft,
                                    border = BorderStroke(1.dp, colors.slateInk.copy(alpha = 0.22f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.ExternalLink,
                                            contentDescription = null,
                                            tint = colors.slateInk,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = strings.openSourceFileCta,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.slateInk
                                        )
                                    }
                                }
                            }
                        }

                        when (doc.status) {
                            DocumentBreakdownStatus.ANALYZING -> {
                                EditorialLoadingState(
                                    message = strings.analyzingDocumentLabel,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            DocumentBreakdownStatus.FAILED -> {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    EditorialAlertBanner(
                                        title = strings.documentAnalysisFailedTitle,
                                        body = doc.errorMessage ?: strings.documentAnalysisFailedTitle,
                                        isError = true,
                                        actionLabel = strings.retryChunkCta,
                                        onAction = viewModel::retryAnalysis
                                    )
                                }
                            }

                            DocumentBreakdownStatus.COMPLETED -> {
                                ModernSegmentedTabBar(
                                    tabs = tabs,
                                    selectedIndex = selectedTab,
                                    onSelect = { selectedTab = it },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )

                                ModernTabAnimatedContent(
                                    targetTab = selectedTab,
                                    modifier = Modifier.weight(1f),
                                    label = "document_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                    0 -> {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(key = "mindmap_mode_bar") {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    FilterChip(
                                                        selected = useVisualCanvas,
                                                        onClick = { useVisualCanvas = true },
                                                        label = { Text(strings.mindMapCanvasMode, maxLines = 1, softWrap = false) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = colors.sheet,
                                                            labelColor = colors.ink,
                                                            selectedContainerColor = colors.slateInk,
                                                            selectedLabelColor = colors.onSlateInk
                                                        )
                                                    )
                                                    FilterChip(
                                                        selected = !useVisualCanvas,
                                                        onClick = { useVisualCanvas = false },
                                                        label = { Text(strings.mindMapOutlineMode, maxLines = 1, softWrap = false) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = colors.sheet,
                                                            labelColor = colors.ink,
                                                            selectedContainerColor = colors.slateInk,
                                                            selectedLabelColor = colors.onSlateInk
                                                        )
                                                    )
                                                    Surface(
                                                        onClick = { addNodeParentId = doc.mindMapRoot.id },
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = colors.accentSoft,
                                                        border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.3f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Add,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = colors.terracotta
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = strings.addNodeShortCta,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = colors.terracotta,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (useVisualCanvas) {
                                                item(key = "mindmap_canvas") {
                                                    InteractiveMindMapCanvas(
                                                        root = doc.mindMapRoot,
                                                        onAddChildToNode = { parentId -> addNodeParentId = parentId },
                                                        onDeleteNode = ::handleDeleteMindMapNode
                                                    )
                                                }
                                                item(key = "mindmap_canvas_hint") {
                                                    Text(
                                                        text = strings.mindMapCanvasHint,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.inkMuted,
                                                        modifier = Modifier.padding(horizontal = 4.dp)
                                                    )
                                                }
                                            } else {
                                                item(key = "mindmap_outline_tree") {
                                                    MindMapOutlineTree(
                                                        node = doc.mindMapRoot,
                                                        depth = 0,
                                                        collapsedMap = collapsedMap,
                                                        onAddChild = { parentId -> addNodeParentId = parentId },
                                                        onDeleteNode = ::handleDeleteMindMapNode
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    1 -> {
                                        val effectiveMermaid = remember(doc.workflowMermaid, doc.processSteps, doc.title) {
                                            doc.workflowMermaid.trim().ifBlank {
                                                MermaidFlowchartParser.fallbackFromSteps(doc.title, doc.processSteps)
                                            }
                                        }
                                        val hasNativeMermaid = doc.workflowMermaid.isNotBlank()

                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (doc.documentSummary.isNotBlank()) {
                                                item(key = "doc_summary") {
                                                    ModernSurfaceCard {
                                                        Text(
                                                            text = strings.overviewSectionTitle,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = colors.ink,
                                                            modifier = Modifier.semantics { heading() }
                                                        )
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                        MarkdownContent(
                                                            markdown = doc.documentSummary,
                                                            bodyStyle = MaterialTheme.typography.bodyMedium,
                                                            bodyColor = colors.inkMuted,
                                                            blockSpacing = 6.dp
                                                        )
                                                    }
                                                }
                                            }

                                            item(key = "workflow_mode_bar") {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    listOf(
                                                        0 to strings.workflowDiagramMode,
                                                        1 to strings.workflowMermaidCodeMode,
                                                        2 to strings.workflowListMode
                                                    ).forEach { (mode, label) ->
                                                        FilterChip(
                                                            selected = workflowViewMode == mode,
                                                            onClick = { workflowViewMode = mode },
                                                            label = { Text(label, maxLines = 1, softWrap = false) },
                                                            shape = RoundedCornerShape(10.dp),
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                containerColor = colors.sheet,
                                                                labelColor = colors.ink,
                                                                selectedContainerColor = colors.slateInk,
                                                                selectedLabelColor = colors.onSlateInk
                                                            )
                                                        )
                                                    }
                                                    if (effectiveMermaid.isNotBlank()) {
                                                        Surface(
                                                            onClick = {
                                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                                clipboard.setPrimaryClip(ClipData.newPlainText("${doc.title} Mermaid", effectiveMermaid))
                                                                scope.launch { snackbarHostState.showSnackbar(strings.copiedMermaidSnackbar) }
                                                            },
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = colors.accentSoft,
                                                            border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.3f))
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(
                                                                    imageVector = LucideIcons.Copy,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp),
                                                                    tint = colors.terracotta
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = strings.copyMermaidCta,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = colors.terracotta,
                                                                    maxLines = 1,
                                                                    softWrap = false
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            if (!hasNativeMermaid && doc.sourceTextExcerpt.isNotBlank()) {
                                                item(key = "upgrade_mermaid_hint") {
                                                    Surface(
                                                        onClick = viewModel::retryAnalysis,
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = colors.slateSoft,
                                                        border = BorderStroke(1.dp, colors.slateInk.copy(alpha = 0.25f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = strings.regenerateWorkflowCta,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = colors.slateInk
                                                            )
                                                            Icon(
                                                                imageVector = LucideIcons.Sparkles,
                                                                contentDescription = null,
                                                                tint = colors.slateInk,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            when (workflowViewMode) {
                                                0 -> {
                                                    if (effectiveMermaid.isNotBlank()) {
                                                        item(key = "mermaid_visual_canvas") {
                                                            InteractiveMermaidCanvas(mermaidCode = effectiveMermaid)
                                                        }
                                                        item(key = "mermaid_visual_hint") {
                                                            Text(
                                                                text = strings.workflowDiagramHint,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = colors.inkMuted,
                                                                modifier = Modifier.padding(horizontal = 4.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                1 -> {
                                                    if (effectiveMermaid.isNotBlank()) {
                                                        item(key = "mermaid_code_card") {
                                                            ModernSurfaceCard(
                                                                cornerRadius = 16.dp,
                                                                contentPadding = PaddingValues(16.dp)
                                                            ) {
                                                                Text(
                                                                    text = "MERMAID FLOWCHART",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = colors.terracotta
                                                                )
                                                                Spacer(modifier = Modifier.height(10.dp))
                                                                Text(
                                                                    text = effectiveMermaid,
                                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                                        fontFamily = FontFamily.Monospace,
                                                                        lineHeight = 19.sp
                                                                    ),
                                                                    color = colors.ink,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .horizontalScroll(rememberScrollState())
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                else -> {
                                                    item(key = "workflow_hdr") {
                                                        Text(
                                                            text = strings.workflowStepsTitle,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = colors.ink,
                                                            modifier = Modifier
                                                                .padding(top = 4.dp, start = 4.dp)
                                                                .semantics { heading() }
                                                        )
                                                    }

                                                    itemsIndexed(doc.processSteps, key = { i, _ -> "step_$i" }) { idx, step ->
                                                        ModernSurfaceCard(
                                                            cornerRadius = 14.dp,
                                                            contentPadding = PaddingValues(14.dp)
                                                        ) {
                                                            Row(verticalAlignment = Alignment.Top) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(28.dp)
                                                                        .clip(CircleShape)
                                                                        .background(colors.accentSoft),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = "%02d".format(idx + 1),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = colors.terracotta
                                                                    )
                                                                }
                                                                Spacer(modifier = Modifier.width(12.dp))
                                                                MarkdownContent(
                                                                    markdown = step,
                                                                    bodyStyle = MaterialTheme.typography.bodyMedium,
                                                                    bodyColor = colors.ink,
                                                                    blockSpacing = 4.dp,
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .padding(top = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    2 -> {
                                        val resolvedBrainstormItems = remember(doc.brainstormItems, doc.brainstormPrompts) {
                                            doc.brainstormItems.ifEmpty {
                                                doc.brainstormPrompts.map { BrainstormItem(question = it) }
                                            }
                                        }
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(key = "brainstorm_hdr") {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = strings.brainstormPromptsTitle,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = colors.ink,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .semantics { heading() }
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Surface(
                                                        onClick = {
                                                            if (!isEditingBrainstorm) {
                                                                viewModel.clearBrainstormEditError()
                                                            }
                                                            showBrainstormAiSheet = true
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = colors.accentSoft,
                                                        border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.35f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (isEditingBrainstorm) {
                                                                CircularProgressIndicator(
                                                                    modifier = Modifier.size(13.dp),
                                                                    strokeWidth = 2.dp,
                                                                    color = colors.terracotta
                                                                )
                                                            } else {
                                                                Icon(
                                                                    imageVector = LucideIcons.Sparkles,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp),
                                                                    tint = colors.terracotta
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = if (isEditingBrainstorm) strings.brainstormApplyingLabel else strings.brainstormEditAiCta,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = colors.terracotta,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            itemsIndexed(resolvedBrainstormItems, key = { i, item -> "bp_${i}_${item.question.hashCode()}" }) { idx, item ->
                                                val nodeLabel = remember(item.question) { item.question.take(64) }
                                                val linkedMindMapNodeId = remember(doc.mindMapRoot, nodeLabel) {
                                                    MeetingRepository.findNodeIdByLabel(doc.mindMapRoot, nodeLabel)
                                                }
                                                ModernSurfaceCard(
                                                    cornerRadius = 16.dp,
                                                    contentPadding = PaddingValues(16.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(26.dp)
                                                                    .clip(CircleShape)
                                                                    .background(colors.slateSoft),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(
                                                                    text = "%02d".format(idx + 1),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = colors.slateInk
                                                                )
                                                            }
                                                            if (item.focusArea.isNotBlank()) {
                                                                ModernPillBadge(
                                                                    text = item.focusArea,
                                                                    textColor = colors.terracotta,
                                                                    containerColor = colors.accentSoft
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                viewModel.deleteBrainstormItem(idx, strings.deletedBrainstormItemSnackbar)
                                                            },
                                                            modifier = Modifier.size(30.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = LucideIcons.Trash2,
                                                                contentDescription = strings.deleteBrainstormItemCta,
                                                                tint = colors.inkMuted,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(10.dp))

                                                    MarkdownContent(
                                                        markdown = item.question,
                                                        bodyStyle = MaterialTheme.typography.titleSmall,
                                                        bodyColor = colors.ink,
                                                        blockSpacing = 4.dp
                                                    )

                                                    if (item.purpose.isNotBlank()) {
                                                        Spacer(modifier = Modifier.height(10.dp))
                                                        Surface(
                                                            color = colors.sheetTinted,
                                                            shape = RoundedCornerShape(12.dp),
                                                            border = BorderStroke(1.dp, colors.rule.copy(alpha = 0.7f)),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = strings.brainstormPurposeLabel,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = colors.slateInk
                                                                )
                                                                MarkdownContent(
                                                                    markdown = item.purpose,
                                                                    bodyStyle = MaterialTheme.typography.bodySmall,
                                                                    bodyColor = colors.inkMuted,
                                                                    blockSpacing = 3.dp
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End
                                                    ) {
                                                        if (linkedMindMapNodeId != null) {
                                                            Surface(
                                                                onClick = {
                                                                    viewModel.deleteMindMapNode(
                                                                        linkedMindMapNodeId,
                                                                        strings.removedFromMindMapSnackbar
                                                                    )
                                                                },
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = colors.errorContainer,
                                                                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.28f))
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(
                                                                        imageVector = LucideIcons.Trash2,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(14.dp),
                                                                        tint = colors.error
                                                                    )
                                                                    Spacer(modifier = Modifier.width(5.dp))
                                                                    Text(
                                                                        text = strings.removeFromMindMapCta,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = colors.error,
                                                                        maxLines = 1,
                                                                        softWrap = false
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            Surface(
                                                                onClick = {
                                                                    val noteText = if (item.purpose.isNotBlank()) {
                                                                        "${item.question}\n${strings.brainstormPurposeLabel}: ${item.purpose}"
                                                                    } else {
                                                                        item.question
                                                                    }
                                                                    viewModel.addChildNode(doc.mindMapRoot.id, nodeLabel, noteText)
                                                                    scope.launch {
                                                                        snackbarHostState.showSnackbar(strings.addedToMindMapSnackbar)
                                                                    }
                                                                },
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = colors.accentSoft,
                                                                border = BorderStroke(1.dp, colors.terracotta.copy(alpha = 0.3f))
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Add,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(15.dp),
                                                                        tint = colors.terracotta
                                                                    )
                                                                    Spacer(modifier = Modifier.width(4.dp))
                                                                    Text(
                                                                        text = strings.addToMindMapCta,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = colors.terracotta,
                                                                        maxLines = 1,
                                                                        softWrap = false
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
                }
            }
        }
    }
}

@Composable
private fun MindMapOutlineTree(
    node: MindMapNode,
    depth: Int,
    collapsedMap: MutableMap<String, Boolean>,
    onAddChild: (String) -> Unit,
    onDeleteNode: (MindMapNode) -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val isCollapsed = collapsedMap[node.id] == true
    val hasChildren = node.children.isNotEmpty()
    val startPad = (depth * 14).coerceAtMost(42).dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = if (depth == 0) colors.heroSurface else colors.sheet,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (depth == 0) colors.terracotta else colors.rule),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasChildren) { collapsedMap[node.id] = !isCollapsed }
                    .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasChildren) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = null,
                        tint = if (depth == 0) colors.onHeroSurface else colors.slateInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    MarkdownInlineText(
                        text = node.label,
                        style = if (depth <= 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        color = if (depth == 0) colors.onHeroSurface else colors.ink
                    )
                    if (node.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        MarkdownInlineText(
                            text = node.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (depth == 0) colors.onHeroMuted else colors.inkMuted
                        )
                    }
                }
                if (depth > 0) {
                    IconButton(
                        onClick = { onDeleteNode(node) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Trash2,
                            contentDescription = strings.deleteMindMapNodeCta,
                            tint = colors.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { onAddChild(node.id) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.addBrainstormNodeTitle,
                        tint = colors.terracotta,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!isCollapsed) {
            node.children.forEach { child ->
                MindMapOutlineTree(
                    node = child,
                    depth = depth + 1,
                    collapsedMap = collapsedMap,
                    onAddChild = onAddChild,
                    onDeleteNode = onDeleteNode
                )
            }
        }
    }
}
