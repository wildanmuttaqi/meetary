package com.atol.meetary.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.local.ThemePreference
import com.atol.meetary.data.local.UserSettings
import com.atol.meetary.data.remote.GeminiModelCatalog
import com.atol.meetary.data.remote.GeminiPrompts
import com.atol.meetary.security.BiometricGate
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MeetarySnackbarHost
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.components.NotebookRule
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupDialogMode {
    EXPORT,
    RESTORE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val biometricAvailable = remember(context) { BiometricGate.isAvailable(context) }

    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var customModelDraft by remember(state.settings.modelId) { mutableStateOf(state.settings.modelId) }
    var glossaryDraft by remember(state.settings.glossaryTerms) { mutableStateOf(state.settings.glossaryTerms) }
    val effectiveBasePrompt = remember(state.settings.customBasePrompt) {
        GeminiPrompts.resolveBaseSystemPrompt(state.settings.customBasePrompt)
    }
    var basePromptDraft by remember(effectiveBasePrompt) { mutableStateOf(effectiveBasePrompt) }

    var backupDialogMode by remember { mutableStateOf<BackupDialogMode?>(null) }
    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }
    var passphraseDraft by remember { mutableStateOf("") }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingBackupUri = uri
            passphraseDraft = ""
            backupDialogMode = BackupDialogMode.EXPORT
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingBackupUri = uri
            passphraseDraft = ""
            backupDialogMode = BackupDialogMode.RESTORE
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.events.collect { event ->
                val message = when (event) {
                    is SettingsEvent.BackupExported -> strings.backupExportSuccess(event.count)
                    is SettingsEvent.BackupRestored -> strings.backupRestoreSuccess(event.count)
                    is SettingsEvent.Error -> event.message
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    backupDialogMode?.let { mode ->
        AlertDialog(
            onDismissRequest = {
                backupDialogMode = null
                pendingBackupUri = null
            },
            containerColor = colors.sheet,
            titleContentColor = colors.ink,
            title = {
                Text(
                    text = if (mode == BackupDialogMode.EXPORT) {
                        strings.backupPassphraseExportTitle
                    } else {
                        strings.backupPassphraseRestoreTitle
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = passphraseDraft,
                        onValueChange = { passphraseDraft = it },
                        label = { Text(text = strings.backupPassphraseLabel) },
                        placeholder = { Text(text = strings.backupPassphraseHint) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (passphraseDraft.isNotEmpty() && passphraseDraft.length < 6) {
                        Text(
                            text = strings.backupPassphraseTooShort,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingBackupUri
                        val pass = passphraseDraft
                        backupDialogMode = null
                        pendingBackupUri = null
                        passphraseDraft = ""
                        if (uri != null) {
                            if (mode == BackupDialogMode.EXPORT) {
                                viewModel.exportBackup(uri, pass)
                            } else {
                                viewModel.restoreBackup(uri, pass)
                            }
                        }
                    },
                    enabled = passphraseDraft.length >= 6
                ) {
                    Text(text = strings.saveLabel, color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        backupDialogMode = null
                        pendingBackupUri = null
                    }
                ) {
                    Text(text = strings.cancelLabel, color = colors.inkMuted)
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.paper,
        snackbarHost = { MeetarySnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.settingsTitle,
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "api_key_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                            Text(
                                text = strings.apiSectionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.apiSectionHelper,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = if (state.hasApiKey) {
                                    strings.apiKeySavedStatus(state.maskedApiKey)
                                } else {
                                    strings.apiKeyNotSetStatus
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.hasApiKey) colors.success else colors.warning
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(text = strings.apiKeyFieldLabel) },
                                placeholder = { Text(text = strings.apiKeyFieldHint) },
                                singleLine = true,
                                visualTransformation = if (showApiKey) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showApiKey) strings.hideKeyLabel else strings.showKeyLabel,
                                            tint = colors.inkMuted
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.slateInk,
                                    unfocusedBorderColor = colors.rule,
                                    focusedTextColor = colors.ink,
                                    unfocusedTextColor = colors.ink
                                )
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveApiKey(apiKeyDraft)
                                        apiKeyDraft = ""
                                        scope.launch {
                                            snackbarHostState.showSnackbar(strings.apiKeySavedSnackbar)
                                        }
                                    },
                                    enabled = apiKeyDraft.isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.terracotta,
                                        contentColor = colors.onTerracotta
                                    )
                                ) {
                                    Text(text = strings.saveApiKeyCta)
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.testConnection(apiKeyDraft, state.settings.modelId)
                                    },
                                    enabled = !state.isTestingConnection && (apiKeyDraft.isNotBlank() || state.hasApiKey),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.slateInk.copy(alpha = 0.6f))
                                ) {
                                    if (state.isTestingConnection) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.slateInk
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = strings.testingConnectionLabel, color = colors.slateInk)
                                    } else {
                                        Text(text = strings.testConnectionCta, color = colors.slateInk)
                                    }
                                }

                                if (state.hasApiKey) {
                                    TextButton(
                                        onClick = {
                                            viewModel.clearApiKey()
                                            apiKeyDraft = ""
                                            scope.launch {
                                                snackbarHostState.showSnackbar(strings.apiKeyClearedSnackbar)
                                            }
                                        }
                                    ) {
                                        Text(text = strings.clearApiKeyCta, color = colors.error)
                                    }
                                }
                            }

                            state.connectionResult?.let { result ->
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    color = if (result.success) colors.successContainer else colors.errorContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (result.success) Icons.Rounded.CheckCircleOutline else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (result.success) colors.success else colors.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (result.success) {
                                                strings.connectionSuccessLabel(result.resolvedModelName)
                                            } else {
                                                strings.connectionFailedLabel(result.errorMessage)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (result.success) colors.success else colors.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                item(key = "model_section") {
                    var modelMenuExpanded by remember { mutableStateOf(false) }
                    val activeModelOption = remember(state.settings.modelId, state.availableModels) {
                        state.availableModels.firstOrNull {
                            it.id.equals(state.settings.modelId, ignoreCase = true)
                        } ?: GeminiModelCatalog.findById(state.settings.modelId)
                    }
                    val activeNote = if (state.settings.appLanguage == AppLanguage.EN) {
                        activeModelOption.tierNoteEn
                    } else {
                        activeModelOption.tierNoteId
                    }

                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = strings.modelSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        ExposedDropdownMenuBox(
                            expanded = modelMenuExpanded,
                            onExpandedChange = { modelMenuExpanded = !modelMenuExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = "${activeModelOption.displayName} (${activeModelOption.id})",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = strings.modelDropdownLabel) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuExpanded)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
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

                            ExposedDropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false },
                                containerColor = colors.sheet
                            ) {
                                state.availableModels.forEach { option ->
                                    val isSelected = option.id.equals(state.settings.modelId, ignoreCase = true)
                                    val usedToday = state.todayRequestsByModel[option.id.lowercase()] ?: 0
                                    DropdownMenuItem(
                                        text = {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = option.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (isSelected) colors.terracotta else colors.ink
                                                )
                                                Text(
                                                    text = option.id,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkMuted
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = if (option.freeTierAvailable) {
                                                            colors.successContainer
                                                        } else {
                                                            colors.warningContainer
                                                        },
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = option.rateLimitCompactLabel(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (option.freeTierAvailable) {
                                                                colors.success
                                                            } else {
                                                                colors.warning
                                                            },
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    if (usedToday > 0) {
                                                        val capLabel = option.rpdLimit?.let { "$usedToday/$it" } ?: "$usedToday req"
                                                        Surface(
                                                            color = colors.slateSoft,
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                text = capLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = colors.slateInk,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onClick = {
                                            viewModel.setModelId(option.id)
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = colors.sheetTinted,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = activeModelOption.rateLimitCompactLabel(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeModelOption.freeTierAvailable) colors.success else colors.warning
                                    )
                                }
                                Text(
                                    text = activeNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.ink
                                )
                                Text(
                                    text = strings.rateLimitUsageLabel(
                                        state.todayModelRequests,
                                        activeModelOption.rpdLimit,
                                        state.minuteModelRequests,
                                        activeModelOption.rpmLimit
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.slateInk
                                )
                                Text(
                                    text = strings.rateLimitTokenUsageLabel(
                                        state.minuteModelTokens,
                                        activeModelOption.tpmLimitLabel,
                                        state.todayModelTokens
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted
                                )
                                activeModelOption.rpdLimit?.takeIf { it > 0 }?.let { rpd ->
                                    val ratio = (state.todayModelRequests.toFloat() / rpd.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp),
                                        color = if (ratio > 0.85f) colors.error else colors.slateInk,
                                        trackColor = colors.sheet
                                    )
                                }
                                activeModelOption.rpmLimit?.takeIf { it > 0 }?.let { rpm ->
                                    val rpmRatio = (state.minuteModelRequests.toFloat() / rpm.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { rpmRatio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp),
                                        color = if (rpmRatio > 0.85f) colors.warning else colors.terracotta,
                                        trackColor = colors.sheet
                                    )
                                }
                                Text(
                                    text = strings.rateLimitDisclaimer,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.syncModelsFromAiStudio(apiKeyDraft) },
                                enabled = !state.isSyncingModels && (state.hasApiKey || apiKeyDraft.isNotBlank()),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.slateInk.copy(alpha = 0.6f))
                            ) {
                                if (state.isSyncingModels) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.slateInk
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = strings.syncingModelsLabel, color = colors.slateInk)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = colors.slateInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = strings.syncModelsCta, color = colors.slateInk)
                                }
                            }
                        }

                        state.syncedModelsCount?.let { count ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.modelsSyncedStatus(count),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.success
                            )
                        }
                        state.modelSyncError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = customModelDraft,
                                onValueChange = { customModelDraft = it },
                                modifier = Modifier.weight(1f),
                                label = { Text(text = strings.customModelLabel) },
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
                            OutlinedButton(
                                onClick = { viewModel.setModelId(customModelDraft) },
                                enabled = customModelDraft.isNotBlank() && customModelDraft.trim() != state.settings.modelId,
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.rule)
                            ) {
                                Text(text = strings.applyModelCta, color = colors.ink)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.defaultTemplateSectionTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MeetingTemplate.entries.forEach { tmpl ->
                                EditorialChoiceChip(
                                    label = strings.templateName(tmpl),
                                    selected = state.settings.defaultTemplate == tmpl,
                                    onClick = { viewModel.setDefaultTemplate(tmpl) }
                                )
                            }
                        }
                    }
                }

                item(key = "base_prompt_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = strings.basePromptSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.basePromptHelper,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = basePromptDraft,
                            onValueChange = { basePromptDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.paper,
                                unfocusedContainerColor = colors.paper,
                                focusedBorderColor = colors.slateInk,
                                unfocusedBorderColor = colors.rule,
                                focusedTextColor = colors.ink,
                                unfocusedTextColor = colors.ink
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.setCustomBasePrompt(basePromptDraft)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(strings.basePromptSavedSnackbar)
                                    }
                                },
                                enabled = basePromptDraft.trim().isNotEmpty() &&
                                    basePromptDraft.trim() != effectiveBasePrompt.trim(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.terracotta,
                                    contentColor = colors.onTerracotta
                                )
                            ) {
                                Text(text = strings.saveBasePromptCta)
                            }
                            if (state.settings.customBasePrompt.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.resetBasePrompt()
                                        basePromptDraft = GeminiPrompts.DEFAULT_BASE_SYSTEM_PROMPT
                                        scope.launch {
                                            snackbarHostState.showSnackbar(strings.basePromptResetSnackbar)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.rule)
                                ) {
                                    Text(text = strings.resetBasePromptCta, color = colors.ink)
                                }
                            }
                        }
                    }
                }

                item(key = "chunk_and_vad_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = strings.chunkSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.chunkSectionHelper,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserSettings.CHUNK_MINUTE_OPTIONS.forEach { minutes ->
                                EditorialChoiceChip(
                                    label = strings.minutesUnit(minutes),
                                    selected = state.settings.chunkDurationMinutes == minutes,
                                    onClick = { viewModel.setChunkDurationMinutes(minutes) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    text = strings.skipSilentTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.skipSilentSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            }
                            Switch(
                                checked = state.settings.skipSilentChunks,
                                onCheckedChange = viewModel::setSkipSilentChunks,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = colors.slateInk,
                                    checkedThumbColor = colors.onSlateInk
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = strings.glossarySectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.glossaryHelper,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = glossaryDraft,
                            onValueChange = { glossaryDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(text = strings.glossaryHint, color = colors.inkMuted) },
                            minLines = 2,
                            maxLines = 4,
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
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.setGlossaryTerms(glossaryDraft)
                                scope.launch {
                                    snackbarHostState.showSnackbar(strings.glossarySavedSnackbar)
                                }
                            },
                            enabled = glossaryDraft.trim() != state.settings.glossaryTerms,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, colors.rule)
                        ) {
                            Text(text = strings.saveGlossaryCta, color = colors.ink)
                        }
                    }
                }

                item(key = "token_usage_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = strings.tokenUsageSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = colors.sheet,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.rule),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.allTimeTokenUsage.requestCount == 0) {
                                    Text(
                                        text = strings.tokenUsageEmpty,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMuted
                                    )
                                } else {
                                    Text(
                                        text = strings.tokenUsageMonthLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.slateInk
                                    )
                                    Text(
                                        text = strings.tokenUsageSummary(
                                            state.monthlyTokenUsage.totalTokens,
                                            state.monthlyTokenUsage.promptTokens,
                                            state.monthlyTokenUsage.outputTokens,
                                            state.monthlyTokenUsage.requestCount
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.ink
                                    )
                                    NotebookRule()
                                    Text(
                                        text = strings.tokenUsageAllTimeLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkMuted
                                    )
                                    Text(
                                        text = strings.tokenUsageSummary(
                                            state.allTimeTokenUsage.totalTokens,
                                            state.allTimeTokenUsage.promptTokens,
                                            state.allTimeTokenUsage.outputTokens,
                                            state.allTimeTokenUsage.requestCount
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "language_and_theme_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = strings.languageSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.uiLanguageLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialChoiceChip(
                                label = "Bahasa Indonesia",
                                selected = state.settings.appLanguage == AppLanguage.ID,
                                onClick = { viewModel.setAppLanguage(AppLanguage.ID) }
                            )
                            EditorialChoiceChip(
                                label = "English",
                                selected = state.settings.appLanguage == AppLanguage.EN,
                                onClick = { viewModel.setAppLanguage(AppLanguage.EN) }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.summaryLanguageLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialChoiceChip(
                                label = strings.summaryLangFollowUi,
                                selected = state.settings.summaryLanguage == SummaryLanguage.FOLLOW_UI,
                                onClick = { viewModel.setSummaryLanguage(SummaryLanguage.FOLLOW_UI) }
                            )
                            EditorialChoiceChip(
                                label = strings.summaryLangIndonesian,
                                selected = state.settings.summaryLanguage == SummaryLanguage.ID,
                                onClick = { viewModel.setSummaryLanguage(SummaryLanguage.ID) }
                            )
                            EditorialChoiceChip(
                                label = strings.summaryLangEnglish,
                                selected = state.settings.summaryLanguage == SummaryLanguage.EN,
                                onClick = { viewModel.setSummaryLanguage(SummaryLanguage.EN) }
                            )
                            EditorialChoiceChip(
                                label = strings.summaryLangAuto,
                                selected = state.settings.summaryLanguage == SummaryLanguage.AUTO,
                                onClick = { viewModel.setSummaryLanguage(SummaryLanguage.AUTO) }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.appearanceSectionTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialChoiceChip(
                                label = strings.themeSystem,
                                selected = state.settings.themePreference == ThemePreference.SYSTEM,
                                onClick = { viewModel.setThemePreference(ThemePreference.SYSTEM) }
                            )
                            EditorialChoiceChip(
                                label = strings.themeLight,
                                selected = state.settings.themePreference == ThemePreference.LIGHT,
                                onClick = { viewModel.setThemePreference(ThemePreference.LIGHT) }
                            )
                            EditorialChoiceChip(
                                label = strings.themeDark,
                                selected = state.settings.themePreference == ThemePreference.DARK,
                                onClick = { viewModel.setThemePreference(ThemePreference.DARK) }
                            )
                        }
                    }
                }

                item(key = "privacy_and_backup_section") {
                    ModernSurfaceCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                        Text(
                            text = strings.privacyBackupSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            modifier = Modifier.semantics { heading() }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    text = strings.biometricLockTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (biometricAvailable) {
                                        strings.biometricLockSubtitle
                                    } else {
                                        strings.biometricUnavailableNote
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            }
                            Switch(
                                checked = state.settings.biometricLockEnabled,
                                onCheckedChange = viewModel::setBiometricLockEnabled,
                                enabled = biometricAvailable,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = colors.slateInk,
                                    checkedThumbColor = colors.onSlateInk
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    text = strings.keepAudioTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.keepAudioSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            }
                            Switch(
                                checked = state.settings.keepAudioFiles,
                                onCheckedChange = viewModel::setKeepAudioFiles,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = colors.slateInk,
                                    checkedThumbColor = colors.onSlateInk
                                )
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                    exportBackupLauncher.launch("meetary-backup-$stamp.meetary.enc")
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.slateInk.copy(alpha = 0.6f))
                            ) {
                                Text(text = strings.backupExportCta, color = colors.slateInk)
                            }
                            OutlinedButton(
                                onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.rule)
                            ) {
                                Text(text = strings.backupRestoreCta, color = colors.ink)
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
private fun EditorialChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.paper,
            labelColor = colors.ink,
            selectedContainerColor = colors.slateInk,
            selectedLabelColor = colors.onSlateInk
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.rule,
            selectedBorderColor = colors.slateInk
        )
    )
}
