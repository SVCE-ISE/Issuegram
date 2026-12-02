package com.svce.issuegram.data.repository

import com.svce.issuegram.data.datasource.remote.AuthRemoteDataSource
import com.svce.issuegram.domain.model.User
import com.svce.issuegram.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn

class AuthRepositoryImpl(
    private val authRemoteDataSource: AuthRemoteDataSource,
    repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : AuthRepository {

    // Single shared upstream listener so all ViewModels and screens share one auth/user Firestore subscription.
    private val sharedCurrentUser: Flow<User?> = authRemoteDataSource.observeAuthState()
        .shareIn(
            scope = repositoryScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            replay = 1
        )

    override fun observeCurrentUser(): Flow<User?> = sharedCurrentUser

    override fun getCurrentUser(): User? = authRemoteDataSource.getCurrentUser()

    override suspend fun updateDisplayName(name: String): Result<Unit> = runCatching {
        authRemoteDataSource.updateDisplayName(name)
    }

    override suspend fun updateAvatarUri(uri: String?): Result<Unit> = runCatching {
        authRemoteDataSource.updatePhotoUri(uri)
    }

    override suspend fun deleteAccount(): Result<Unit> = runCatching {
        authRemoteDataSource.deleteAccount()
    }

    override fun signOut() {
        authRemoteDataSource.signOut()
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
