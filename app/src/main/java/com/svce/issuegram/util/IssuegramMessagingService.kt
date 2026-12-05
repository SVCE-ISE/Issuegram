package com.svce.issuegram.util

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.svce.issuegram.data.model.IssueStatus
import java.time.Instant

/**
 * Receives FCM status update & reply pushes even when the app is backgrounded or closed,
 * and keeps `users/{uid}.fcmToken` up to date on token rotation.
 */
class IssuegramMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        runCatching {
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .set(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to Instant.now().toString()
                    ),
                    SetOptions.merge()
                )
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val actorId = data["actorId"]
        val targetUserId = data["userId"]

        // Never show a notification when signed out, on the actor's own device, or for another account
        if (!actorId.isNullOrBlank() && actorId == currentUid) return
        if (!targetUserId.isNullOrBlank() && targetUserId != currentUid) return

        val ticketId = data["ticketId"]?.removePrefix("#")?.trim().orEmpty()
        if (ticketId.isBlank()) return

        val status = data["status"]?.let { raw ->
            IssueStatus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: IssueStatus.Open

        val issueTitle = data["issueTitle"]
            ?: message.notification?.title
            ?: ticketId
        val detail = data["message"] ?: message.notification?.body
        val kind = data["kind"]
        val notifId = data["notifId"]?.takeIf { it.isNotBlank() }
        val senderName = data["senderName"]?.takeIf { it.isNotBlank() }

        SystemNotificationHelper.showStatusUpdateNotification(
            context = applicationContext,
            ticketId = ticketId,
            issueTitle = issueTitle,
            status = status,
            milestoneTitle = detail,
            kind = kind,
            notificationKey = notifId,
            senderName = senderName
        )
    }
}
