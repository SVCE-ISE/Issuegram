package com.svce.issuegram.data

import androidx.compose.runtime.Immutable
import com.svce.issuegram.data.model.IssueStatus
import java.time.Instant

enum class AlertKind { Status, Reply }

@Immutable
data class AppNotification(
    val id: String,
    val ticketId: String,
    val issueTitle: String,
    val kind: AlertKind,
    val status: IssueStatus? = null,
    val message: String,
    val at: Instant,
    val unread: Boolean
)
