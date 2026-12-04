package com.svce.issuegram.ui.profile

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.domain.model.User
import com.svce.issuegram.domain.repository.IssueRepository
import com.svce.issuegram.domain.usecase.auth.ObserveCurrentUserUseCase
import com.svce.issuegram.domain.usecase.auth.UpdateUserProfileUseCase
import com.svce.issuegram.domain.usecase.issue.GetUserIssuesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Immutable
data class ProfileUiState(
    val user: User? = null,
    val postedIssues: List<Issue> = emptyList(),
    val isBusy: Boolean = false,
    val errorMessage: String? = null
)

class ProfileViewModel(
    observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val getUserIssuesUseCase: GetUserIssuesUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val issueRepository: IssueRepository,
    private val authRepository: com.svce.issuegram.domain.repository.AuthRepository? = null
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val currentUser: StateFlow<User?> = observeCurrentUserUseCase().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val allIssues: StateFlow<List<Issue>> = issueRepository.getFeedIssues().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val userPostedIssues: StateFlow<List<Issue>> = currentUser.flatMapLatest { user ->
        if (user != null) {
            getUserIssuesUseCase(user.id, user.displayName)
        } else {
            getUserIssuesUseCase("user_me", "You")
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun clearError() {
        _errorMessage.value = null
    }

    fun updateDisplayName(newName: String, onComplete: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                updateUserProfileUseCase.updateName(newName)
            } finally {
                _isBusy.value = false
            }
            if (result.isSuccess) {
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun updateAvatar(uri: Uri) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                updateUserProfileUseCase.updateAvatar(uri.toString())
            } finally {
                _isBusy.value = false
            }
            if (result.isFailure) {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun removeAvatar() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                updateUserProfileUseCase.updateAvatar(null)
            } finally {
                _isBusy.value = false
            }
            if (result.isFailure) {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun deleteIssue(ticketId: String, onComplete: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                issueRepository.deleteIssue(ticketId)
            } finally {
                _isBusy.value = false
            }
            if (result.isSuccess) {
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Could not delete report. Please try again."
            }
        }
    }

    fun editIssue(ticketId: String, title: String, description: String?, locationName: String?, onComplete: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                issueRepository.editIssue(ticketId, title, description, locationName)
            } finally {
                _isBusy.value = false
            }
            if (result.isSuccess) {
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun setUserAdminStatus(targetUid: String, makeAdmin: Boolean, onComplete: (Result<Unit>) -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                runCatching {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("users").document(targetUid)
                        .set(mapOf("isAdmin" to makeAdmin), com.google.firebase.firestore.SetOptions.merge())
                        .await()
                    Unit
                }
            } finally {
                _isBusy.value = false
            }
            if (result.isFailure) {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
            onComplete(result)
        }
    }

    fun deleteAccount(onComplete: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _errorMessage.value = null
            _isBusy.value = true
            val result = try {
                authRepository?.deleteAccount() ?: Result.failure(IllegalStateException("Auth repository unavailable"))
            } finally {
                _isBusy.value = false
            }
            if (result.isSuccess) {
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun signOut() {
        authRepository?.signOut() ?: com.google.firebase.Firebase.auth.signOut()
    }
}
