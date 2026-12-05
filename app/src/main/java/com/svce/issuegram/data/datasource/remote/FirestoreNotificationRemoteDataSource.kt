package com.svce.issuegram.data.datasource.remote

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.svce.issuegram.IssuegramApplication
import com.svce.issuegram.data.model.IssueStatus
import com.svce.issuegram.domain.model.AlertKind
import com.svce.issuegram.domain.model.Notification
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirestoreNotificationRemoteDataSource(
    private val context: Context = IssuegramApplication.instance,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : NotificationRemoteDataSource {

    private val prefs by lazy {
        context.getSharedPreferences("issuegram_read_notifications", Context.MODE_PRIVATE)
    }

    private val readIds: MutableSet<String> by lazy {
        prefs.getStringSet("read_ids", emptySet())?.toMutableSet() ?: mutableSetOf()
    }

    private fun isLocallyRead(id: String): Boolean = synchronized(readIds) { readIds.contains(id) }

    private fun parseNotification(id: String, data: Map<String, Any?>): Notification {
        val time = runCatching {
            Instant.parse(data["createdAt"] as? String)
        }.getOrNull() ?: Instant.now()

        val status = (data["status"] as? String)?.let { s ->
            IssueStatus.entries.firstOrNull { it.name.equals(s, ignoreCase = true) }
        } ?: IssueStatus.Open

        val kind = (data["kind"] as? String)?.let { k ->
            AlertKind.entries.firstOrNull { it.name.equals(k, ignoreCase = true) }
        } ?: AlertKind.Status

        val isRead = (data["isRead"] as? Boolean == true) || isLocallyRead(id)

        val rawMessage = (data["message"] as? String ?: "").trim()
        val cleanMessage = if (kind == AlertKind.Status) {
            rawMessage.removePrefix("Status updated:").trim()
        } else {
            rawMessage
        }

        return Notification(
            id = id,
            ticketId = (data["ticketId"] as? String ?: "").removePrefix("#"),
            issueTitle = data["issueTitle"] as? String ?: (data["title"] as? String ?: "Notification"),
            kind = kind,
            status = status,
            message = cleanMessage,
            createdAt = time,
            isUnread = !isRead
        )
    }

    override suspend fun fetchNotifications(): List<Notification> = withContext(Dispatchers.IO) {
        try {
            val currentUserId = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

            // 1. Fetch user-specific notifications from notifications collection if available
            val explicitNotifications = mutableListOf<Notification>()
            if (currentUserId != null) {
                val notifSnapshot = firestore.collection("notifications")
                    .whereEqualTo("userId", currentUserId)
                    .limit(NOTIFICATION_QUERY_LIMIT)
                    .get()
                    .await()

                for (doc in notifSnapshot.documents) {
                    val data = doc.data ?: continue
                    val actorId = data["actorId"] as? String
                    if (!actorId.isNullOrBlank() && actorId == currentUserId) continue
                    explicitNotifications.add(parseNotification(doc.id, data))
                }
            }

            if (explicitNotifications.isNotEmpty()) {
                return@withContext explicitNotifications.sortedByDescending { it.createdAt }
            }

            // 2. Fallback: Generate notifications ONLY from completed milestones on the current user's own issues
            if (currentUserId == null) {
                return@withContext emptyList()
            }
            val issuesSnapshot = firestore.collection("issues")
                .whereEqualTo("reporterId", currentUserId)
                .limit(FALLBACK_ISSUES_LIMIT)
                .get()
                .await()

            val milestoneNotifications = mutableListOf<Notification>()
            for (doc in issuesSnapshot.documents) {
                val data = doc.data ?: continue
                val ticketId = (data["ticketId"] as? String ?: doc.id).removePrefix("#")
                val issueTitle = data["title"] as? String ?: "Issue"
                val issueStatus = (data["status"] as? String)?.let { s ->
                    IssueStatus.entries.firstOrNull { it.name.equals(s, ignoreCase = true) }
                } ?: IssueStatus.Open

                @Suppress("UNCHECKED_CAST")
                val milestones = (data["milestones"] as? List<Map<String, Any?>>) ?: emptyList()

                milestones.forEach { m ->
                    if (m["isCompleted"] as? Boolean != true) return@forEach
                    val mId = (m["id"] as? Number)?.toLong() ?: 1L
                    val notifId = "milestone_${ticketId}_$mId"
                    val time = runCatching {
                        Instant.parse(m["timestamp"] as? String)
                    }.getOrNull() ?: Instant.now()

                    val mTitle = m["title"] as? String ?: ""
                    val mActor = m["actor"] as? String ?: ""

                    val mStatus = when {
                        mTitle.contains("resolved", ignoreCase = true) -> IssueStatus.Resolved
                        (m["stepOrder"] as? Number)?.toInt() == 1 -> IssueStatus.Open
                        else -> issueStatus
                    }

                    milestoneNotifications.add(
                        Notification(
                            id = notifId,
                            ticketId = ticketId,
                            issueTitle = issueTitle,
                            kind = AlertKind.Status,
                            status = mStatus,
                            message = if (mActor.isNotBlank()) "$mTitle - $mActor" else mTitle,
                            createdAt = time,
                            isUnread = !isLocallyRead(notifId)
                        )
                    )
                }
            }

            milestoneNotifications.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun observeNotifications(): Flow<List<Notification>> = callbackFlow {
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull()
        if (firebaseAuth == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        var listenerRegistration: ListenerRegistration? = null
        var subscribedUid: String? = null

        val authListener = FirebaseAuth.AuthStateListener { auth ->
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == subscribedUid && (currentUserId == null || listenerRegistration != null)) {
                return@AuthStateListener
            }
            listenerRegistration?.remove()
            listenerRegistration = null
            subscribedUid = currentUserId

            if (currentUserId == null) {
                trySend(emptyList())
                return@AuthStateListener
            }

            listenerRegistration = firestore.collection("notifications")
                .whereEqualTo("userId", currentUserId)
                .limit(NOTIFICATION_QUERY_LIMIT)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val list = snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val actorId = data["actorId"] as? String
                        if (!actorId.isNullOrBlank() && actorId == currentUserId) return@mapNotNull null
                        parseNotification(doc.id, data)
                    }
                    trySend(list.sortedByDescending { it.createdAt })
                }
        }

        firebaseAuth.addAuthStateListener(authListener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(authListener)
            listenerRegistration?.remove()
        }
    }

    override suspend fun markAsRead(notificationId: String) = withContext(Dispatchers.IO) {
        val cleanId = notificationId.trim()
        if (cleanId.isEmpty()) return@withContext
        val snapshotSet = synchronized(readIds) {
            readIds.add(cleanId)
            HashSet(readIds)
        }
        prefs.edit().putStringSet("read_ids", snapshotSet).apply()

        if (!cleanId.startsWith("milestone_")) {
            runCatching {
                firestore.collection("notifications")
                    .document(cleanId)
                    .update("isRead", true)
                    .await()
            }
        }
    }

    override suspend fun markAllAsRead() = withContext(Dispatchers.IO) {
        val currentUserId = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (currentUserId != null) {
            try {
                val unreadDocs = firestore.collection("notifications")
                    .whereEqualTo("userId", currentUserId)
                    .whereEqualTo("isRead", false)
                    .get()
                    .await()
                if (!unreadDocs.isEmpty) {
                    val ids = unreadDocs.documents.map { it.id }
                    val snapshotSet = synchronized(readIds) {
                        readIds.addAll(ids)
                        HashSet(readIds)
                    }
                    prefs.edit().putStringSet("read_ids", snapshotSet).apply()

                    // Chunk writes under Firestore's 500-operation batch limit
                    unreadDocs.documents.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                        val batch = firestore.batch()
                        for (doc in chunk) {
                            batch.update(doc.reference, "isRead", true)
                        }
                        batch.commit().await()
                    }
                    return@withContext
                }
            } catch (_: Exception) {
                // Fall back to marking locally below
            }
        }

        val currentList = fetchNotifications()
        val newReadIds = currentList.map { it.id }
        val snapshotSet = synchronized(readIds) {
            readIds.addAll(newReadIds)
            HashSet(readIds)
        }
        prefs.edit().putStringSet("read_ids", snapshotSet).apply()
    }

    override suspend fun clearAllNotifications() = withContext(Dispatchers.IO) {
        val currentUserId = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return@withContext
        val docs = firestore.collection("notifications")
            .whereEqualTo("userId", currentUserId)
            .get()
            .await()
        if (!docs.isEmpty) {
            docs.documents.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = firestore.batch()
                for (doc in chunk) {
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }
        }
        synchronized(readIds) {
            readIds.clear()
        }
        prefs.edit().remove("read_ids").apply()
    }

    companion object {
        private const val NOTIFICATION_QUERY_LIMIT = 200L
        private const val FALLBACK_ISSUES_LIMIT = 20L
        private const val FIRESTORE_BATCH_CHUNK_SIZE = 450
    }
}
