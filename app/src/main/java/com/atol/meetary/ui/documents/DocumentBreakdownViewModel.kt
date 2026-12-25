package com.atol.meetary.ui.documents

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.ProjectListItem
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DocumentDetailUiState {
    data object Loading : DocumentDetailUiState
    data object NotFound : DocumentDetailUiState
    data class Ready(
        val document: DocumentBreakdownEntity,
        val projects: List<ProjectListItem>
    ) : DocumentDetailUiState
}

sealed interface DocumentDetailEvent {
    data object Deleted : DocumentDetailEvent
    data class ShowMessage(val message: String) : DocumentDetailEvent
    data class SharePdfUri(val uri: Uri, val title: String) : DocumentDetailEvent
}

class DocumentBreakdownViewModel(
    private val docId: String,
    private val container: AppContainer
) : ViewModel() {

    private val eventsChannel = Channel<DocumentDetailEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    private val _isEditingBrainstorm = MutableStateFlow(false)
    val isEditingBrainstorm: StateFlow<Boolean> = _isEditingBrainstorm.asStateFlow()

    private val _brainstormEditError = MutableStateFlow<String?>(null)
    val brainstormEditError: StateFlow<String?> = _brainstormEditError.asStateFlow()

    val uiState: StateFlow<DocumentDetailUiState> = combine(
        container.repository.observeDocumentBreakdown(docId),
        container.repository.observeProjects()
    ) { doc, projects ->
        if (doc == null) {
            DocumentDetailUiState.NotFound
        } else {
            DocumentDetailUiState.Ready(doc, projects)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocumentDetailUiState.Loading
    )

    fun addChildNode(parentNodeId: String, label: String, note: String) {
        viewModelScope.launch {
            container.repository.addMindMapChildNode(docId, parentNodeId, label, note)
        }
    }

    fun assignToProject(projectId: String?) {
        viewModelScope.launch {
            container.repository.assignDocumentToProject(docId, projectId)
        }
    }

    fun retryAnalysis() {
        viewModelScope.launch {
            container.repository.retryDocumentBreakdown(docId)
        }
    }

    fun clearBrainstormEditError() {
        _brainstormEditError.value = null
    }

    fun applyAiEditBrainstorming(instruction: String, onSuccessClose: () -> Unit) {
        if (_isEditingBrainstorm.value || instruction.isBlank()) return
        viewModelScope.launch {
            _isEditingBrainstorm.value = true
            _brainstormEditError.value = null
            container.repository.applyAiEditToDocumentBrainstorming(docId, instruction)
                .onSuccess { summary ->
                    onSuccessClose()
                    eventsChannel.send(DocumentDetailEvent.ShowMessage(summary))
                }
                .onFailure { err ->
                    _brainstormEditError.value = err.localizedMessage ?: "AI edit failed"
                }
            _isEditingBrainstorm.value = false
        }
    }

    fun exportMindMapPdf(uri: Uri, successMessage: String) {
        viewModelScope.launch {
            runCatching { container.repository.exportMindMapPdf(uri, docId) }
                .onSuccess { eventsChannel.send(DocumentDetailEvent.ShowMessage(successMessage)) }
                .onFailure { err ->
                    eventsChannel.send(DocumentDetailEvent.ShowMessage(err.localizedMessage ?: "PDF export failed"))
                }
        }
    }

    fun shareMindMapPdf() {
        viewModelScope.launch {
            runCatching {
                val doc = container.repository.getDocumentBreakdown(docId) ?: error("Document not found")
                val pdfUri = container.repository.createShareableMindMapPdfUri(docId)
                pdfUri to doc.title
            }.onSuccess { (uri, title) ->
                eventsChannel.send(DocumentDetailEvent.SharePdfUri(uri, title))
            }.onFailure { err ->
                eventsChannel.send(DocumentDetailEvent.ShowMessage(err.localizedMessage ?: "PDF share failed"))
            }
        }
    }

    fun formatMarkdown(doc: DocumentBreakdownEntity): String =
        container.repository.formatMindMapAsMarkdown(doc)

    fun deleteDocument() {
        viewModelScope.launch {
            container.repository.deleteDocumentBreakdown(docId)
            eventsChannel.send(DocumentDetailEvent.Deleted)
        }
    }

    class Factory(
        private val docId: String,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DocumentBreakdownViewModel(docId, container) as T
    }
}
