package com.atol.meetary.ui.documents

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.DocumentBreakdownStatus
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.ui.components.EditorialAlertBanner
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.NotebookRule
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
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var useVisualCanvas by remember { mutableStateOf(true) }
    var showOverflow by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAssignProjectDialog by remember { mutableStateOf(false) }
    var addNodeParentId by remember { mutableStateOf<String?>(null) }
    var newNodeLabel by remember { mutableStateOf("") }
    var newNodeNote by remember { mutableStateOf("") }
    val collapsedMap = remember { mutableStateMapOf<String, Boolean>() }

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
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.sharePdfCta))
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
            title = { Text(text = strings.addBrainstormNodeTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newNodeLabel,
                        onValueChange = { newNodeLabel = it },
                        label = { Text(text = strings.mindMapNodeLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newNodeNote,
                        onValueChange = { newNodeNote = it },
                        label = { Text(text = strings.mindMapNodeNote) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addChildNode(parentId, newNodeLabel, newNodeNote)
                        newNodeLabel = ""
                        newNodeNote = ""
                        addNodeParentId = null
                    },
                    enabled = newNodeLabel.isNotBlank()
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { addNodeParentId = null }) {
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
                        if (ready != null && ready.document.status == DocumentBreakdownStatus.COMPLETED) {
                            IconButton(
                                onClick = {
                                    val md = viewModel.formatMarkdown(ready.document)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText(ready.document.title, md))
                                    scope.launch { snackbarHostState.showSnackbar(strings.copiedSnackbar) }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = strings.copySummaryCta,
                                    tint = colors.ink
                                )
                            }
                            IconButton(onClick = { viewModel.shareMindMapPdf() }) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = strings.sharePdfCta,
                                    tint = colors.ink
                                )
                            }
                        }
                        if (ready != null) {
                            Box {
                                IconButton(onClick = { showOverflow = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = strings.moreActionsLabel,
                                        tint = colors.ink
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflow,
                                    onDismissRequest = { showOverflow = false },
                                    containerColor = colors.sheet
                                ) {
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
                DocumentDetailUiState.Loading -> {
                    EditorialLoadingState(
                        message = strings.detailLoading,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                DocumentDetailUiState.NotFound -> {
                    EditorialEmptyState(
                        title = strings.documentNotFoundTitle,
                        body = strings.documentNotFoundBody,
                        actionLabel = strings.returnHomeCta,
                        onAction = onBack,
                        modifier = Modifier.widthIn(max = 720.dp)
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = listOf(doc.sourceFileName, doc.modelUsed)
                                    .filter { it.isNotBlank() }
                                    .joinToString("  |  "),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.ink,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (linkedProject != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = colors.sheetTinted,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = linkedProject.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.slateInk,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        when (doc.status) {
                            DocumentBreakdownStatus.ANALYZING -> {
                                EditorialLoadingState(message = strings.analyzingDocumentLabel)
                            }

                            DocumentBreakdownStatus.FAILED -> {
                                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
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
                                PrimaryTabRow(
                                    selectedTabIndex = selectedTab,
                                    containerColor = colors.paper,
                                    contentColor = colors.ink,
                                    divider = { NotebookRule() }
                                ) {
                                    tabs.forEachIndexed { idx, label ->
                                        Tab(
                                            selected = selectedTab == idx,
                                            onClick = { selectedTab = idx },
                                            text = {
                                                Text(
                                                    text = label,
                                                    color = if (selectedTab == idx) colors.terracotta else colors.inkMuted
                                                )
                                            }
                                        )
                                    }
                                }

                                when (selectedTab) {
                                    0 -> {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(key = "mindmap_mode_bar") {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        FilterChip(
                                                            selected = useVisualCanvas,
                                                            onClick = { useVisualCanvas = true },
                                                            label = { Text(strings.mindMapCanvasMode) },
                                                            shape = RoundedCornerShape(8.dp),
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
                                                            label = { Text(strings.mindMapOutlineMode) },
                                                            shape = RoundedCornerShape(8.dp),
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                containerColor = colors.sheet,
                                                                labelColor = colors.ink,
                                                                selectedContainerColor = colors.slateInk,
                                                                selectedLabelColor = colors.onSlateInk
                                                            )
                                                        )
                                                    }
                                                    TextButton(onClick = { addNodeParentId = doc.mindMapRoot.id }) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Add,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                            tint = colors.terracotta
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(strings.addNodeShortCta, color = colors.terracotta)
                                                    }
                                                }
                                            }

                                            if (useVisualCanvas) {
                                                item(key = "mindmap_canvas") {
                                                    InteractiveMindMapCanvas(root = doc.mindMapRoot)
                                                }
                                                item(key = "mindmap_canvas_hint") {
                                                    Text(
                                                        text = strings.mindMapCanvasHint,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.inkMuted
                                                    )
                                                }
                                            } else {
                                                item(key = "mindmap_outline_tree") {
                                                    MindMapOutlineTree(
                                                        node = doc.mindMapRoot,
                                                        depth = 0,
                                                        collapsedMap = collapsedMap,
                                                        onAddChild = { parentId -> addNodeParentId = parentId }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    1 -> {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
                                        ) {
                                            if (doc.documentSummary.isNotBlank()) {
                                                item(key = "doc_summary") {
                                                    Text(
                                                        text = strings.overviewSectionTitle,
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        color = colors.ink,
                                                        modifier = Modifier.semantics { heading() }
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = doc.documentSummary,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = colors.ink
                                                    )
                                                    Spacer(modifier = Modifier.height(18.dp))
                                                    NotebookRule()
                                                    Spacer(modifier = Modifier.height(18.dp))
                                                }
                                            }

                                            item(key = "workflow_hdr") {
                                                Text(
                                                    text = strings.workflowStepsTitle,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = colors.ink,
                                                    modifier = Modifier
                                                        .padding(bottom = 10.dp)
                                                        .semantics { heading() }
                                                )
                                            }

                                            itemsIndexed(doc.processSteps, key = { i, _ -> "step_$i" }) { idx, step ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = "%02d".format(idx + 1),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.terracotta,
                                                        modifier = Modifier.padding(top = 3.dp, end = 12.dp)
                                                    )
                                                    Text(
                                                        text = step,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = colors.ink,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                NotebookRule()
                                            }
                                        }
                                    }

                                    2 -> {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .navigationBarsPadding(),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(key = "brainstorm_hdr") {
                                                Text(
                                                    text = strings.brainstormPromptsTitle,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = colors.ink,
                                                    modifier = Modifier.semantics { heading() }
                                                )
                                            }
                                            itemsIndexed(doc.brainstormPrompts, key = { i, _ -> "bp_$i" }) { idx, prompt ->
                                                Surface(
                                                    color = colors.sheet,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, colors.rule),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp)) {
                                                        Row(verticalAlignment = Alignment.Top) {
                                                            Text(
                                                                text = "%02d".format(idx + 1),
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = colors.slateInk,
                                                                modifier = Modifier.padding(top = 2.dp, end = 10.dp)
                                                            )
                                                            Text(
                                                                text = prompt,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = colors.ink,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.End
                                                        ) {
                                                            TextButton(
                                                                onClick = {
                                                                    viewModel.addChildNode(doc.mindMapRoot.id, prompt.take(64), prompt)
                                                                    scope.launch {
                                                                        snackbarHostState.showSnackbar(strings.addedToMindMapSnackbar)
                                                                    }
                                                                }
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Add,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(15.dp),
                                                                    tint = colors.terracotta
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(strings.addToMindMapCta, color = colors.terracotta)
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
    onAddChild: (String) -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val isCollapsed = collapsedMap[node.id] == true
    val hasChildren = node.children.isNotEmpty()
    val startPad = (depth * 16).coerceAtMost(48).dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = if (depth == 0) colors.sheetTinted else colors.sheet,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (depth == 0) colors.terracotta.copy(alpha = 0.5f) else colors.rule),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasChildren) { collapsedMap[node.id] = !isCollapsed }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasChildren) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = null,
                        tint = colors.slateInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.label,
                        style = if (depth <= 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        color = colors.ink
                    )
                    if (node.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = node.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }
                }
                IconButton(onClick = { onAddChild(node.id) }) {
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
                    onAddChild = onAddChild
                )
            }
        }
    }
}
