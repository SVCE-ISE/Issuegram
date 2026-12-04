package com.svce.issuegram.data.datasource.local

import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.data.model.IssueMilestone
import com.svce.issuegram.data.model.IssueStatus
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class IssueLocalDataSource {
    private val mutex = Mutex()
    private val _issuesFlow = MutableStateFlow<List<Issue>>(emptyList())
    val issuesFlow: StateFlow<List<Issue>> = _issuesFlow.asStateFlow()

    private fun matchesTicket(issueTicketId: String, targetTicketId: String): Boolean {
        val cleanTarget = targetTicketId.removePrefix("#").trim()
        if (cleanTarget.isEmpty()) return false
        return issueTicketId.removePrefix("#").equals(cleanTarget, ignoreCase = true)
    }

    suspend fun updateIssues(newIssues: List<Issue>) = mutex.withLock {
        _issuesFlow.value = newIssues.distinctBy { it.ticketId.removePrefix("#").uppercase() }
    }

    suspend fun addIssue(issue: Issue) = mutex.withLock {
        val updated = listOf(issue) + _issuesFlow.value.filterNot {
            matchesTicket(it.ticketId, issue.ticketId)
        }
        _issuesFlow.value = updated
    }

    suspend fun toggleLike(ticketId: String) = mutex.withLock {
        val updated = _issuesFlow.value.map {
            if (matchesTicket(it.ticketId, ticketId)) {
                val newLiked = !it.isLikedByMe
                val newLikes = if (newLiked) it.likes + 1 else (it.likes - 1).coerceAtLeast(0)
                it.copy(isLikedByMe = newLiked, likes = newLikes)
            } else {
                it
            }
        }
        _issuesFlow.value = updated
    }

    suspend fun deleteIssue(ticketId: String) = mutex.withLock {
        _issuesFlow.value = _issuesFlow.value.filterNot {
            matchesTicket(it.ticketId, ticketId)
        }
    }

    /**
     * Updates an issue's status and milestones:
     * - Only the newly transitioned step is stamped with Instant.now().
     * - All previously completed steps keep their original timestamp.
     * - Future steps have isCompleted = false.
     */
    suspend fun updateStatus(
        ticketId: String,
        status: IssueStatus
    ): Issue? = mutex.withLock {
        val now = Instant.now()
        var updatedIssueResult: Issue? = null

        _issuesFlow.value = _issuesFlow.value.map { issue ->
            if (matchesTicket(issue.ticketId, ticketId)) {
                if (!issue.status.canTransitionLinearlyTo(status)) {
                    return@map issue
                }
                val updatedMilestones = buildAdvancedMilestones(issue, status, now)
                val updated = issue.copy(status = status, milestones = updatedMilestones)
                updatedIssueResult = updated
                updated
            } else {
                issue
            }
        }
        updatedIssueResult
    }

    suspend fun updateIssue(updatedIssue: Issue) = mutex.withLock {
        _issuesFlow.value = _issuesFlow.value.map {
            if (matchesTicket(it.ticketId, updatedIssue.ticketId)) {
                updatedIssue
            } else {
                it
            }
        }
    }

    suspend fun getIssue(ticketId: String): Issue? = mutex.withLock {
        _issuesFlow.value.find { matchesTicket(it.ticketId, ticketId) }
    }

    companion object {
        fun buildAdvancedMilestones(
            issue: Issue,
            status: IssueStatus,
            now: Instant = Instant.now()
        ): List<IssueMilestone> {
            val targetStep = status.timelineIndex + 1
            val existingByStep = issue.milestones.associateBy { it.stepOrder }
            val template = listOf(
                IssueMilestone(1, 1, "Issue Reported", issue.authorName, issue.createdAt, true),
                IssueMilestone(2, 2, "Acknowledged by Authority", "Civic Control", issue.createdAt, false),
                IssueMilestone(3, 3, "Assigned to Department", "Public Works", issue.createdAt, false),
                IssueMilestone(4, 4, "Work In Progress", "Field Operations", issue.createdAt, false),
                IssueMilestone(5, 5, "Issue Resolved", "Civic Authority", issue.createdAt, false)
            )
            // Preserve existing completed milestone timestamps even if < 5 milestones were stored
            val merged = template.map { step -> existingByStep[step.stepOrder] ?: step }
            return merged.map { m ->
                when {
                    m.stepOrder == 1 -> m.copy(isCompleted = true, timestamp = issue.createdAt)
                    m.stepOrder < targetStep -> {
                        val time = if (m.isCompleted) m.timestamp else now
                        m.copy(isCompleted = true, timestamp = time)
                    }
                    m.stepOrder == targetStep -> m.copy(isCompleted = true, timestamp = now)
                    else -> m.copy(isCompleted = false)
                }
            }
        }
    }
}
