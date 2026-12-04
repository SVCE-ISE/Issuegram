package com.svce.issuegram.domain.repository

import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.data.model.IssueCategory
import com.svce.issuegram.data.model.IssueReply
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface IssueRepository {
    fun getFeedIssues(): Flow<List<Issue>>
    fun getIssueById(ticketId: String): Flow<Issue?>
    fun getUserIssues(userId: String, authorName: String): Flow<List<Issue>>
    suspend fun createIssue(
        title: String,
        description: String?,
        category: IssueCategory,
        locationName: String,
        photoUri: String?,
        latitude: Double = 12.9716,
        longitude: Double = 77.5946,
        authorName: String = "Civic Reporter",
        authorUsername: String? = null
    ): Result<Issue>
    suspend fun toggleLike(ticketId: String): Result<Unit>
    suspend fun deleteIssue(ticketId: String): Result<Unit>
    suspend fun editIssue(ticketId: String, title: String, description: String?, locationName: String?): Result<Issue>
    suspend fun updateStatus(ticketId: String, status: com.svce.issuegram.data.model.IssueStatus): Result<Unit>
    suspend fun refreshIssues(): Result<Unit>
    suspend fun fetchIssueById(ticketId: String): Issue? = null
    fun observeReplies(ticketId: String): Flow<List<IssueReply>> = flowOf(emptyList())
    suspend fun postReply(
        ticketId: String,
        message: String,
        senderName: String,
        isAdmin: Boolean
    ): Result<IssueReply> = Result.failure(UnsupportedOperationException("Replies not implemented"))
    suspend fun resolveUserDisplayName(userId: String): String? = null
}
