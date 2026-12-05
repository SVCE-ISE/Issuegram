package com.svce.issuegram.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.svce.issuegram.MainActivity
import com.svce.issuegram.R
import com.svce.issuegram.data.model.IssueStatus

object SystemNotificationHelper {

    const val CHANNEL_ID = "civic_status_updates"
    private val shownNotificationKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun createNotificationChannel(context: Context) {
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channelName = context.getString(R.string.notif_channel_name)
        val channelDesc = context.getString(R.string.notif_channel_desc)
        val channel = NotificationChannel(CHANNEL_ID, channelName, importance).apply {
            description = channelDesc
            enableVibration(true)
            enableLights(true)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    data class NotificationContent(
        val title: String,
        val body: String,
        val subText: String?,
        val isReply: Boolean
    )

    internal fun formatNotificationContent(
        ticketId: String,
        issueTitle: String,
        status: IssueStatus,
        statusHeading: String,
        defaultBody: String,
        defaultReplyTitle: String,
        milestoneTitle: String? = null,
        kind: String? = null,
        senderName: String? = null
    ): NotificationContent {
        val cleanTicket = ticketId.removePrefix("#").trim()
        val subText = cleanTicket.takeIf { it.isNotEmpty() }?.let { "#$it" }
        val isReply = kind.equals("Reply", ignoreCase = true)

        if (isReply) {
            val rawMessage = milestoneTitle?.trim().orEmpty()
            val explicitSender = senderName?.trim().orEmpty()

            // Support both explicit senderName and legacy "Sender: message" payloads without duplicating the name.
            val (resolvedSender, cleanMessage) = if (explicitSender.isNotEmpty()) {
                val stripped = rawMessage.removePrefix("$explicitSender:").trim()
                explicitSender to stripped.ifEmpty { rawMessage }
            } else {
                val colonIndex = rawMessage.indexOf(':')
                if (colonIndex in 1..40) {
                    val parsedSender = rawMessage.substring(0, colonIndex).trim()
                    val parsedBody = rawMessage.substring(colonIndex + 1).trim()
                    if (parsedSender.isNotEmpty() && parsedBody.isNotEmpty()) {
                        parsedSender to parsedBody
                    } else {
                        defaultReplyTitle to rawMessage
                    }
                } else {
                    defaultReplyTitle to rawMessage
                }
            }

            return NotificationContent(
                title = resolvedSender.ifBlank { defaultReplyTitle },
                body = cleanMessage.ifBlank { issueTitle.trim().ifBlank { defaultBody } },
                subText = subText,
                isReply = true
            )
        }

        val cleanIssueTitle = issueTitle.trim().takeIf {
            it.isNotEmpty() && !it.equals(cleanTicket, ignoreCase = true)
        }
        val fallbackBody = milestoneTitle?.trim()?.removePrefix("Status updated:")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: defaultBody

        return NotificationContent(
            title = statusHeading,
            body = cleanIssueTitle ?: fallbackBody,
            subText = subText,
            isReply = false
        )
    }

    private fun statusHeadingRes(status: IssueStatus): Int = when (status) {
        IssueStatus.Open -> R.string.notif_status_open
        IssueStatus.Acknowledged -> R.string.notif_status_acknowledged
        IssueStatus.Assigned -> R.string.notif_status_assigned
        IssueStatus.InProgress -> R.string.notif_status_in_progress
        IssueStatus.Resolved -> R.string.notif_status_resolved
        IssueStatus.Reopened -> R.string.notif_status_reopened
    }

    fun showStatusUpdateNotification(
        context: Context,
        ticketId: String,
        issueTitle: String,
        status: IssueStatus,
        milestoneTitle: String? = null,
        kind: String? = null,
        notificationKey: String? = null,
        senderName: String? = null
    ) {
        val cleanKey = notificationKey?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanKey != null && !shownNotificationKeys.add(cleanKey)) {
            return
        }

        createNotificationChannel(context)

        val cleanTicket = ticketId.removePrefix("#").trim()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("ticketId", cleanTicket)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            cleanTicket.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formatted = formatNotificationContent(
            ticketId = cleanTicket,
            issueTitle = issueTitle,
            status = status,
            statusHeading = context.getString(statusHeadingRes(status)),
            defaultBody = context.getString(R.string.notif_default_milestone),
            defaultReplyTitle = context.getString(R.string.notif_reply_default_title),
            milestoneTitle = milestoneTitle,
            kind = kind,
            senderName = senderName
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_report_alert)
            .setColor(0xFFA8330F.toInt())
            .setContentTitle(formatted.title)
            .setContentText(formatted.body)
            .setCategory(
                if (formatted.isReply) {
                    NotificationCompat.CATEGORY_MESSAGE
                } else {
                    NotificationCompat.CATEGORY_STATUS
                }
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        formatted.subText?.let { builder.setSubText(it) }
        if (formatted.body.length > 48 || formatted.body.contains('\n')) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(formatted.body))
        }

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            if (cleanKey != null) {
                // Match Android FCM's (tag = notifId, id = 0) slot to prevent duplicate cards
                notificationManager.notify(cleanKey, 0, builder.build())
            } else {
                val stableId = ((cleanTicket.hashCode() * 31 + status.ordinal) and 0x7FFFFFFF).coerceAtLeast(1)
                notificationManager.notify(stableId, builder.build())
            }
        } catch (_: SecurityException) {
            // Permission might be denied on Android 13+, fail gracefully without crashing
        } catch (_: Exception) {
            // Graceful fallback
        }
    }
}
