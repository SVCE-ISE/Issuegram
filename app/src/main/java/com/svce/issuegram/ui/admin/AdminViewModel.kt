package com.svce.issuegram.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminViewModel(
    private val updateAdminFlag: suspend (String, Boolean) -> Unit = { uid, isAdmin ->
        val db = FirebaseFirestore.getInstance()
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val userRef = db.collection("users").document(uid)
        val existing = userRef.get().await()
        if (!existing.exists() && uid != currentUid) {
            throw IllegalArgumentException("No registered user found with that UID. Have them sign in first.")
        }
        userRef.set(mapOf("isAdmin" to isAdmin), SetOptions.merge()).await()
    }
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun setAdminStatus(
        targetUid: String,
        isAdmin: Boolean,
        currentUid: String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull(),
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleanUid = targetUid.trim()
        if (cleanUid.isBlank() || !VALID_UID_REGEX.matches(cleanUid)) {
            onResult(Result.failure(IllegalArgumentException("Enter a valid Firebase User UID (no spaces or slashes)")))
            return
        }
        if (!isAdmin && !currentUid.isNullOrBlank() && cleanUid == currentUid) {
            onResult(Result.failure(IllegalArgumentException("You cannot demote your own account")))
            return
        }
        if (_isBusy.value) return

        viewModelScope.launch {
            _isBusy.value = true
            try {
                updateAdminFlag(cleanUid, isAdmin)
                onResult(Result.success(Unit))
            } catch (e: Exception) {
                onResult(Result.failure(e))
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private val VALID_UID_REGEX = Regex("^[A-Za-z0-9_-]{3,128}$")
    }
}
