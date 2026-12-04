package com.svce.issuegram.data.repository

import com.svce.issuegram.data.datasource.local.IssueLocalDataSource
import com.svce.issuegram.data.datasource.remote.IssueRemoteDataSource
import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.data.model.IssueCategory
import com.svce.issuegram.data.model.IssueStatus
import com.svce.issuegram.domain.repository.IssueRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IssueRepositoryImpl(
    private val remoteDataSource: IssueRemoteDataSource,
    private val localDataSource: IssueLocalDataSource = IssueLocalDataSource(),
    private val repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : IssueRepository {

    // Stores issues fetched directly by ticketId (e.g., deep links or alerts for issues older than the top-50 feed)
    private val fetchedByIdCache = MutableStateFlow<Map<String, Issue>>(emptyMap())

    private fun normalizeTicketKey(ticketId: String): String = ticketId.removePrefix("#").trim().uppercase()

    init {
        // Real-time feed synchronization across all users + fallback initial fetch
        repositoryScope.launch {
            var receivedRealtime = false
            try {
                remoteDataSource.observeIssues().collect { remote ->
                    receivedRealtime = true
                    localDataSource.updateIssues(remote)
                }
            } catch (_: Exception) {
                // Ignore listener errors
            }
            if (!receivedRealtime) {
                try {
                    val remote = remoteDataSource.fetchIssues()
                    if (remote.isNotEmpty()) {
                        localDataSource.updateIssues(remote)
                    }
                } catch (_: Exception) {
                    // Ignore network errors on startup
                }
            }
        }
    }

    override fun getFeedIssues(): Flow<List<Issue>> = localDataSource.issuesFlow

    override fun getIssueById(ticketId: String): Flow<Issue?> {
        val cleanKey = normalizeTicketKey(ticketId)
        return combine(localDataSource.issuesFlow, fetchedByIdCache) { list, extra ->
            if (cleanKey.isEmpty()) {
                null
            } else {
                list.firstOrNull { normalizeTicketKey(it.ticketId) == cleanKey }
                    ?: extra[cleanKey]
            }
        }
    }

    override suspend fun fetchIssueById(ticketId: String): Issue? {
        val cleanId = ticketId.removePrefix("#").trim()
        if (cleanId.isEmpty()) return null
        val fetched = runCatching { remoteDataSource.fetchIssueById(cleanId) }.getOrNull() ?: return null
        val key = normalizeTicketKey(fetched.ticketId)
        fetchedByIdCache.update { it + (key to fetched) }
        return fetched
    }

    override fun getUserIssues(userId: String, authorName: String): Flow<List<Issue>> = localDataSource.issuesFlow.map { list ->
        list.filter { issue ->
            if (issue.reporterId.isNotBlank() && userId.isNotBlank()) {
                issue.reporterId == userId
            } else {
                issue.isMine
            }
        }
    }

    override suspend fun createIssue(
        title: String,
        description: String?,
        category: IssueCategory,
        locationName: String,
        photoUri: String?,
        latitude: Double,
        longitude: Double,
        authorName: String,
        authorUsername: String?
    ): Result<Issue> = try {
        val draft = Issue(
            ticketId = "IG-${UUID.randomUUID().toString().take(6).uppercase()}",
            title = title.trim(),
            description = description?.trim()?.ifBlank { null },
            category = category,
            status = IssueStatus.Open,
            area = locationName.trim(),
            locationName = locationName.trim(),
            authorName = authorName,
            authorUsername = authorUsername,
            createdAt = Instant.now(),
            likes = 0,
            photoUri = photoUri,
            isMine = true,
            latitude = latitude,
            longitude = longitude
        )
        // Persist to Supabase remote & local cache
        val posted = remoteDataSource.postIssue(draft)
        val finalIssue = posted.copy(
            isMine = true,
            photoUri = posted.photoUri ?: draft.photoUri,
            authorName = authorName,
            authorUsername = authorUsername ?: posted.authorUsername
        )
        localDataSource.addIssue(finalIssue)
        Result.success(finalIssue)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun toggleLike(ticketId: String): Result<Unit> {
        val key = normalizeTicketKey(ticketId)
        // Immediate optimistic local flip for instant, zero-lag UI reaction
        localDataSource.toggleLike(ticketId)
        fetchedByIdCache.update { cache ->
            val existing = cache[key] ?: return@update cache
            val newLiked = !existing.isLikedByMe
            val newLikes = if (newLiked) existing.likes + 1 else (existing.likes - 1).coerceAtLeast(0)
            cache + (key to existing.copy(isLikedByMe = newLiked, likes = newLikes))
        }
        return try {
            remoteDataSource.toggleLike(ticketId)
            Result.success(Unit)
        } catch (e: Exception) {
            // Revert on remote failure
            localDataSource.toggleLike(ticketId)
            fetchedByIdCache.update { cache ->
                val existing = cache[key] ?: return@update cache
                val revertedLiked = !existing.isLikedByMe
                val revertedLikes = if (revertedLiked) existing.likes + 1 else (existing.likes - 1).coerceAtLeast(0)
                cache + (key to existing.copy(isLikedByMe = revertedLiked, likes = revertedLikes))
            }
            Result.failure(e)
        }
    }

    override suspend fun deleteIssue(ticketId: String): Result<Unit> {
        val key = normalizeTicketKey(ticketId)
        val previousLocal = localDataSource.getIssue(ticketId)
        val previousExtra = fetchedByIdCache.value[key]
        localDataSource.deleteIssue(ticketId)
        fetchedByIdCache.update { it - key }
        val result = runCatching { remoteDataSource.deleteIssue(ticketId) }
            .fold(onSuccess = { it }, onFailure = { Result.failure(it) })
        if (result.isFailure) {
            if (previousLocal != null) {
                localDataSource.addIssue(previousLocal)
            }
            if (previousExtra != null) {
                fetchedByIdCache.update { it + (key to previousExtra) }
            }
        }
        return result
    }

    override suspend fun editIssue(ticketId: String, title: String, description: String?, locationName: String?): Result<Issue> = try {
        val result = remoteDataSource.editIssue(ticketId, title, description, locationName)
        val updated = result.getOrNull()
        if (updated != null) {
            localDataSource.updateIssue(updated)
            val key = normalizeTicketKey(updated.ticketId)
            fetchedByIdCache.update { if (key in it) it + (key to updated) else it }
            Result.success(updated)
        } else {
            result
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateStatus(ticketId: String, status: com.svce.issuegram.data.model.IssueStatus): Result<Unit> {
        val key = normalizeTicketKey(ticketId)
        val currentIssue = localDataSource.getIssue(ticketId) ?: fetchedByIdCache.value[key]
        if (currentIssue != null && !currentIssue.status.canTransitionLinearlyTo(status)) {
            return Result.failure(
                IllegalStateException("Status timeline is linear and locked; cannot move from ${currentIssue.status.name} to ${status.name}.")
            )
        }
        val updatedIssue = localDataSource.updateStatus(ticketId, status)
        // Always build full milestones even when the issue lives only in fetchedByIdCache (outside top-50 feed)
        val milestones = updatedIssue?.milestones
            ?: currentIssue?.let { IssueLocalDataSource.buildAdvancedMilestones(it, status) }
            ?: emptyList()
        val optimisticTarget = updatedIssue ?: currentIssue?.copy(status = status, milestones = milestones)
        if (optimisticTarget != null && key in fetchedByIdCache.value) {
            fetchedByIdCache.update { it + (key to optimisticTarget) }
        }
        val result = remoteDataSource.updateStatus(ticketId, status, milestones)
        if (result.isFailure && currentIssue != null) {
            // Re-fetch authoritative remote state on conflict so we never overwrite a newer concurrent
            // admin transition with our stale pre-advance snapshot.
            val authoritative = runCatching { remoteDataSource.fetchIssueById(ticketId) }.getOrNull()
            val fallbackIssue = authoritative ?: currentIssue
            val latestLocal = localDataSource.getIssue(ticketId)
            if (authoritative != null || latestLocal?.status == status) {
                localDataSource.updateIssue(fallbackIssue)
            }
            if (key in fetchedByIdCache.value) {
                fetchedByIdCache.update { it + (key to fallbackIssue) }
            }
        } else if (result.isSuccess && updatedIssue == null && optimisticTarget != null) {
            fetchedByIdCache.update { it + (key to optimisticTarget) }
        }
        return result
    }

    override suspend fun refreshIssues(): Result<Unit> = try {
        val remote = remoteDataSource.fetchIssues()
        localDataSource.updateIssues(remote)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeReplies(ticketId: String): Flow<List<com.svce.issuegram.data.model.IssueReply>> = remoteDataSource.observeReplies(ticketId)

    override suspend fun postReply(
        ticketId: String,
        message: String,
        senderName: String,
        isAdmin: Boolean
    ): Result<com.svce.issuegram.data.model.IssueReply> = remoteDataSource.postReply(ticketId, message, senderName, isAdmin)

    override suspend fun resolveUserDisplayName(userId: String): String? = remoteDataSource.fetchUserDisplayName(userId)
}
