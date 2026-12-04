package com.svce.issuegram.data.repository

import com.svce.issuegram.IssuegramApplication
import com.svce.issuegram.data.datasource.remote.NotificationRemoteDataSource
import com.svce.issuegram.domain.model.Notification
import com.svce.issuegram.domain.repository.NotificationRepository
import com.svce.issuegram.util.SystemNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotificationRepositoryImpl(
    private val remoteDataSource: NotificationRemoteDataSource,
    private val repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val onNewUnreadNotification: (Notification) -> Unit = { notif ->
        runCatching {
            SystemNotificationHelper.showStatusUpdateNotification(
                context = IssuegramApplication.instance,
                ticketId = notif.ticketId,
                issueTitle = notif.issueTitle,
                status = notif.status ?: com.svce.issuegram.data.model.IssueStatus.Open,
                milestoneTitle = notif.message,
                kind = notif.kind.name,
                notificationKey = notif.id
            )
        }
    }
) : NotificationRepository {

    private val _notifications = MutableStateFlow<List<Notification>>(emptyList())
    val notificationsFlow: Flow<List<Notification>> = _notifications.asStateFlow()
    private val seenNotificationIds = mutableSetOf<String>()
    private var hasLoadedInitial = false

    init {
        repositoryScope.launch {
            remoteDataSource.observeNotifications().collect { updatedList ->
                if (!hasLoadedInitial) {
                    hasLoadedInitial = true
                    synchronized(seenNotificationIds) {
                        seenNotificationIds.addAll(updatedList.map { it.id })
                    }
                } else {
                    for (notif in updatedList) {
                        val isNew = synchronized(seenNotificationIds) { seenNotificationIds.add(notif.id) }
                        if (notif.isUnread && isNew) {
                            onNewUnreadNotification(notif)
                        }
                    }
                }
                _notifications.value = updatedList
            }
        }
    }

    override fun getNotifications(): Flow<List<Notification>> = notificationsFlow

    override suspend fun markAsRead(notificationId: String): Result<Unit> = runCatching {
        _notifications.update { list ->
            list.map { if (it.id == notificationId) it.copy(isUnread = false) else it }
        }
        remoteDataSource.markAsRead(notificationId)
    }

    override suspend fun markAllAsRead(): Result<Unit> = runCatching {
        remoteDataSource.markAllAsRead()
        _notifications.update { list -> list.map { it.copy(isUnread = false) } }
    }

    override suspend fun clearAllNotifications(): Result<Unit> = runCatching {
        remoteDataSource.clearAllNotifications()
        synchronized(seenNotificationIds) {
            seenNotificationIds.clear()
        }
        _notifications.value = emptyList()
    }
}
