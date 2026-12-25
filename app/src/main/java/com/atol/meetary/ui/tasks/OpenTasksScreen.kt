package com.atol.meetary.ui.tasks

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.OpenActionTaskItem
import com.atol.meetary.ui.components.EditorialEmptyState
import com.atol.meetary.ui.components.EditorialLoadingState
import com.atol.meetary.ui.components.LucideIcons
import com.atol.meetary.ui.components.MarkdownInlineText
import com.atol.meetary.ui.components.MeetarySnackbarHost
import com.atol.meetary.ui.components.ModernPillBadge
import com.atol.meetary.ui.components.ModernSurfaceCard
import com.atol.meetary.ui.components.ModernTonalIconButton
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenTasksScreen(
    viewModel: OpenTasksViewModel,
    onBack: () -> Unit,
    onOpenMeeting: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var reminderTarget by remember { mutableStateOf<OpenActionTaskItem?>(null) }

    reminderTarget?.let { target ->
        ReminderPresetDialog(
            hasExistingReminder = target.actionItem.reminderAtMillis != null,
            onDismiss = { reminderTarget = null },
            onSelectMillis = { triggerAt ->
                viewModel.scheduleReminder(target.actionItem, target.meetingTitle, triggerAt)
                reminderTarget = null
                scope.launch { snackbarHostState.showSnackbar(strings.reminderScheduledSnackbar) }
            },
            onClear = {
                viewModel.clearReminder(target.actionItem.id)
                reminderTarget = null
                scope.launch { snackbarHostState.showSnackbar(strings.reminderClearedSnackbar) }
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
                        text = strings.openTasksTitle,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.projectTags.isNotEmpty()) {
                    item(key = "task_tags") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "all_tag") {
                                FilterChip(
                                    selected = state.selectedTag.isEmpty(),
                                    onClick = { viewModel.selectTag("") },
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
                            items(state.projectTags, key = { it }) { tag ->
                                FilterChip(
                                    selected = state.selectedTag.equals(tag, ignoreCase = true),
                                    onClick = { viewModel.selectTag(tag) },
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

                    state.tasks.isEmpty() -> {
                        item(key = "empty") {
                            EditorialEmptyState(
                                title = strings.openTasksEmptyTitle,
                                body = strings.openTasksEmptyBody,
                                icon = LucideIcons.CheckCircle2,
                                modifier = Modifier.padding(horizontal = 0.dp)
                            )
                        }
                    }

                    else -> {
                        items(state.tasks, key = { it.actionItem.id }) { task ->
                            OpenTaskRow(
                                task = task,
                                onComplete = { viewModel.markCompleted(task.actionItem.id) },
                                onOpenMeeting = { onOpenMeeting(task.actionItem.meetingId) },
                                onAddToCalendar = {
                                    openCalendarInsertIntent(
                                        context = context,
                                        title = task.actionItem.description,
                                        meetingTitle = task.meetingTitle,
                                        owner = task.actionItem.owner,
                                        dueHint = task.actionItem.dueHint
                                    )
                                },
                                onRemind = { reminderTarget = task }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenTaskRow(
    task: OpenActionTaskItem,
    onComplete: () -> Unit,
    onOpenMeeting: () -> Unit,
    onAddToCalendar: () -> Unit,
    onRemind: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val reminderFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    ModernSurfaceCard(
        onClick = onOpenMeeting,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Checkbox(
                checked = false,
                onCheckedChange = { if (it) onComplete() },
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.slateInk,
                    uncheckedColor = colors.inkMuted
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp)
            ) {
                MarkdownInlineText(
                    text = task.actionItem.description,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModernPillBadge(
                        text = task.meetingTitle,
                        textColor = colors.slateInk,
                        containerColor = colors.slateSoft
                    )
                    if (task.actionItem.owner.isNotBlank()) {
                        ModernPillBadge(
                            text = task.actionItem.owner,
                            textColor = colors.inkMuted,
                            containerColor = colors.sheetTinted
                        )
                    }
                    if (task.actionItem.dueHint.isNotBlank()) {
                        ModernPillBadge(
                            text = task.actionItem.dueHint,
                            textColor = colors.warning,
                            containerColor = colors.warningContainer
                        )
                    }
                }
                task.actionItem.reminderAtMillis?.let { ts ->
                    Spacer(modifier = Modifier.height(6.dp))
                    ModernPillBadge(
                        text = reminderFmt.format(Date(ts)),
                        textColor = colors.terracotta,
                        containerColor = colors.accentSoft
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.padding(start = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onRemind,
                shape = RoundedCornerShape(10.dp),
                color = colors.sheetTinted
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (task.actionItem.reminderAtMillis != null) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsNone
                        },
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = colors.slateInk
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.setReminderCta,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink
                    )
                }
            }
            Surface(
                onClick = onAddToCalendar,
                shape = RoundedCornerShape(10.dp),
                color = colors.sheetTinted
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = colors.slateInk
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.addToCalendarCta,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink
                    )
                }
            }
        }
    }
}

@Composable
fun ReminderPresetDialog(
    hasExistingReminder: Boolean,
    onDismiss: () -> Unit,
    onSelectMillis: (Long) -> Unit,
    onClear: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.sheet,
        titleContentColor = colors.ink,
        shape = RoundedCornerShape(20.dp),
        title = { Text(text = strings.reminderDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { onSelectMillis(System.currentTimeMillis() + 3_600_000L) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = strings.reminderIn1Hour, color = colors.ink)
                }
                TextButton(
                    onClick = { onSelectMillis(System.currentTimeMillis() + 10_800_000L) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = strings.reminderIn3Hours, color = colors.ink)
                }
                TextButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, 1)
                            set(Calendar.HOUR_OF_DAY, 9)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                        }
                        onSelectMillis(cal.timeInMillis)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = strings.reminderTomorrowMorning, color = colors.ink)
                }
                if (hasExistingReminder) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = strings.clearReminderCta, color = colors.error)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = strings.cancelLabel, color = colors.inkMuted)
            }
        }
    )
}

fun openCalendarInsertIntent(
    context: Context,
    title: String,
    meetingTitle: String,
    owner: String,
    dueHint: String
) {
    val description = buildString {
        append("Meeting: $meetingTitle")
        if (owner.isNotBlank()) append("\nOwner: $owner")
        if (dueHint.isNotBlank()) append("\nDue: $dueHint")
    }
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, title)
        putExtra(CalendarContract.Events.DESCRIPTION, description)
    }
    runCatching { context.startActivity(intent) }
}
