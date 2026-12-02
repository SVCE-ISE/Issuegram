package com.svce.issuegram.data.model

import androidx.compose.runtime.Immutable
import java.time.Instant

@Immutable
data class IssueReply(
    val id: String,
    val senderId: String,
    val senderName: String,
    val isAdmin: Boolean,
    val message: String,
    val createdAt: Instant
)
