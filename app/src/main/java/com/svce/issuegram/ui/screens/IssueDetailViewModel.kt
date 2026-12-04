package com.svce.issuegram.ui.screens

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.data.model.IssueReply
import com.svce.issuegram.domain.model.User
import com.svce.issuegram.domain.repository.IssueRepository
import com.svce.issuegram.domain.usecase.auth.ObserveCurrentUserUseCase
import com.svce.issuegram.domain.usecase.issue.GetIssueDetailUseCase
import com.svce.issuegram.domain.usecase.issue.ToggleLikeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class IssueDetailUiState(
    val issue: Issue? = null,
    val isLiked: Boolean = false,
    val isLoading: Boolean = false,
    val replies: List<IssueReply> = emptyList(),
    val isSendingReply: Boolean = false,
    val replyError: String? = null,
    val resolvedReporterName: String? = null,
    val isUpdatingStatus: Boolean = false,
    val statusError: String? = null
)

class IssueDetailViewModel(
    private val getIssueDetailUseCase: GetIssueDetailUseCase,
    private val toggleLikeUseCase: ToggleLikeUseCase,
    private val issueRepository: IssueRepository? = null,
    observeCurrentUserUseCase: ObserveCurrentUserUseCase? = null,
    initialTicketId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(IssueDetailUiState(isLoading = true))
    val uiState: StateFlow<IssueDetailUiState> = _uiState.asStateFlow()

    val currentUser: StateFlow<User?> = observeCurrentUserUseCase?.invoke()?.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    ) ?: MutableStateFlow(null).asStateFlow()

    private var loadJob: kotlinx.coroutines.Job? = null
    private var repliesJob: kotlinx.coroutines.Job? = null
    private var loadedTicketId: String? = null

    init {
        if (!initialTicketId.isNullOrBlank()) {
            loadIssue(initialTicketId)
        }
    }

    fun loadIssue(ticketId: String) {
        val cleanId = ticketId.removePrefix("#").trim()
        if (cleanId == loadedTicketId && loadJob?.isActive == true) {
            return
        }
        if (cleanId != loadedTicketId) {
            loadedTicketId = cleanId
            _uiState.value = IssueDetailUiState(isLoading = true)
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            var attemptedRefresh = false
            getIssueDetailUseCase(cleanId).collect { issue ->
                if (issue == null && !attemptedRefresh && issueRepository != null) {
                    attemptedRefresh = true
                    val fetchedDirect = runCatching { issueRepository.fetchIssueById(cleanId) }.getOrNull()
                    if (fetchedDirect != null) {
                        // fetchIssueById populates repository cache; collect will immediately emit it
                        return@collect
                    }
                    runCatching { issueRepository.refreshIssues() }
                }
                _uiState.update { prev ->
                    prev.copy(
                        issue = issue,
                        isLiked = issue?.isLikedByMe == true,
                        isLoading = false
                    )
                }
                if (issue != null && issueRepository != null) {
                    val author = issue.authorName.trim()
                    val isPlaceholder = author.isEmpty() ||
                        author.equals("Civic Reporter", ignoreCase = true) ||
                        author.equals("Citizen Reporter", ignoreCase = true)
                    val lookupUid = issue.reporterId.ifBlank { issue.authorId.orEmpty() }
                    if (isPlaceholder && lookupUid.isNotBlank() && _uiState.value.resolvedReporterName == null) {
                        val resolved = runCatching { issueRepository.resolveUserDisplayName(lookupUid) }.getOrNull()
                        if (!resolved.isNullOrBlank()) {
                            _uiState.update { prev -> prev.copy(resolvedReporterName = resolved) }
                        }
                    }
                }
            }
        }
        repliesJob?.cancel()
        if (issueRepository != null && cleanId.isNotBlank()) {
            repliesJob = viewModelScope.launch {
                issueRepository.observeReplies(cleanId).collect { replies ->
                    _uiState.update { prev -> prev.copy(replies = replies) }
                }
            }
        }
    }

    fun toggleLike(ticketId: String) {
        viewModelScope.launch {
            toggleLikeUseCase(ticketId)
        }
    }

    fun updateStatus(ticketId: String, status: com.svce.issuegram.data.model.IssueStatus) {
        val currentStatus = _uiState.value.issue?.status
        if (currentStatus != null && !currentStatus.canTransitionLinearlyTo(status)) {
            return
        }
        if (_uiState.value.isUpdatingStatus) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingStatus = true, statusError = null) }
            try {
                val result = issueRepository?.updateStatus(ticketId, status)
                if (result != null && result.isFailure) {
                    _uiState.update {
                        it.copy(statusError = result.exceptionOrNull()?.message ?: "Couldn't update status. Try again.")
                    }
                }
            } finally {
                _uiState.update { it.copy(isUpdatingStatus = false) }
            }
        }
    }

    fun sendReply(ticketId: String, message: String, onSent: () -> Unit = {}) {
        val trimmed = message.trim()
        if (trimmed.isEmpty() || _uiState.value.isSendingReply) return
        val repo = issueRepository ?: return
        val user = currentUser.value
        val issue = _uiState.value.issue
        val isAdmin = user?.isAdmin == true
        val isReporter = issue != null &&
            (
                issue.isMine ||
                    (user != null && user.id.isNotBlank() && issue.reporterId == user.id)
                )
        if (!isAdmin && !isReporter) {
            _uiState.update { it.copy(replyError = "Only admins or the issue reporter can reply.") }
            return
        }

        val senderName = user?.displayName?.takeIf { it.isNotBlank() }
            ?: if (isAdmin) "Civic Admin" else "Reporter"

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingReply = true, replyError = null) }
            try {
                val result = repo.postReply(
                    ticketId = ticketId.removePrefix("#").trim(),
                    message = trimmed.take(MAX_REPLY_LENGTH),
                    senderName = senderName,
                    isAdmin = isAdmin
                )
                if (result.isSuccess) {
                    onSent()
                } else {
                    _uiState.update {
                        it.copy(replyError = result.exceptionOrNull()?.message ?: "Failed to send reply")
                    }
                }
            } finally {
                _uiState.update { it.copy(isSendingReply = false) }
            }
        }
    }

    fun clearReplyError() {
        _uiState.update { it.copy(replyError = null) }
    }

    companion object {
        const val MAX_REPLY_LENGTH = 500
    }
}
