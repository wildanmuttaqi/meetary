package com.atol.meetary.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.OpenActionTaskItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OpenTasksUiState(
    val isLoading: Boolean = true,
    val tasks: List<OpenActionTaskItem> = emptyList(),
    val projectTags: List<String> = emptyList(),
    val selectedTag: String = ""
)

class OpenTasksViewModel(private val container: AppContainer) : ViewModel() {

    private val selectedTag = MutableStateFlow("")

    val uiState: StateFlow<OpenTasksUiState> = combine(
        container.repository.observeOpenActionTasks(),
        selectedTag
    ) { allTasks, tag ->
        val tags = allTasks.map { it.projectTag }.filter { it.isNotBlank() }.distinct().sorted()
        val filtered = if (tag.isEmpty()) {
            allTasks
        } else {
            allTasks.filter { it.projectTag.equals(tag, ignoreCase = true) }
        }
        OpenTasksUiState(
            isLoading = false,
            tasks = filtered,
            projectTags = tags,
            selectedTag = tag
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OpenTasksUiState()
    )

    fun selectTag(tag: String) {
        selectedTag.value = if (selectedTag.value == tag) "" else tag
    }

    fun markCompleted(actionItemId: String) {
        viewModelScope.launch {
            container.repository.toggleActionItem(actionItemId, true)
        }
    }

    fun scheduleReminder(item: ActionItemEntity, meetingTitle: String, triggerAtMillis: Long) {
        viewModelScope.launch {
            container.repository.scheduleActionItemReminder(item, meetingTitle, triggerAtMillis)
        }
    }

    fun clearReminder(actionItemId: String) {
        viewModelScope.launch {
            container.repository.clearActionItemReminder(actionItemId)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OpenTasksViewModel(container) as T
    }
}
