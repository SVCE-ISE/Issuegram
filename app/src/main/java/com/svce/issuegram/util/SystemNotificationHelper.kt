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

    fun showStatusUpdateNotification(
        context: Context,
        ticketId: String,
        issueTitle: String,
        status: IssueStatus,
        milestoneTitle: String? = null,
        kind: String? = null,
        notificationKey: String? = null
    ) {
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

        val isReply = kind.equals("Reply", ignoreCase = true)
        val statusName = status.name
        val detail = milestoneTitle?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notif_default_milestone)

        val contentTitle = if (isReply) {
            if (cleanTicket.isNotBlank()) "New reply · #$cleanTicket" else "New reply"
        } else {
            context.getString(R.string.notif_status_updated_title, statusName)
        }
        val contentText = if (isReply) {
            detail
        } else {
            context.getString(R.string.notif_content_format, cleanTicket, detail, statusName)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_report_alert)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$issueTitle\n$contentText"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            val stableId = if (!notificationKey.isNullOrBlank()) {
                (notificationKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
            } else {
                ((cleanTicket.hashCode() * 31 + status.ordinal) and 0x7FFFFFFF).coerceAtLeast(1)
            }
            if (!notificationKey.isNullOrBlank()) {
                notificationManager.notify(notificationKey, stableId, builder.build())
            } else {
                notificationManager.notify(stableId, builder.build())
            }
        } catch (_: SecurityException) {
            // Permission might be denied on Android 13+, fail gracefully without crashing
        } catch (_: Exception) {
            // Graceful fallback
        }
    }
}
