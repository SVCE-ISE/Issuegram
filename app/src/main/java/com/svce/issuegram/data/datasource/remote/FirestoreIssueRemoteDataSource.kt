package com.svce.issuegram.data.datasource.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.data.model.IssueCategory
import com.svce.issuegram.data.model.IssueMilestone
import com.svce.issuegram.data.model.IssueReply
import com.svce.issuegram.data.model.IssueStatus
import com.svce.issuegram.util.DataUriCodec
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirestoreIssueRemoteDataSource(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : IssueRemoteDataSource {

    private val issuesCollection = firestore.collection("issues")
    private val reporterNameCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun String?.isGenericReporterPlaceholder(): Boolean {
        val trimmed = this?.trim().orEmpty()
        return trimmed.isEmpty() ||
            trimmed.equals("Civic Reporter", ignoreCase = true) ||
            trimmed.equals("Citizen Reporter", ignoreCase = true)
    }

    override suspend fun fetchUserDisplayName(userId: String): String? {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank() || cleanUid == "anonymous_user") return null
        reporterNameCache[cleanUid]?.let { return it }
        return try {
            val snap = firestore.collection("users").document(cleanUid).get().await()
            val name = snap.getString("displayName")?.takeIf { !it.isGenericReporterPlaceholder() }
                ?: snap.getString("username")?.takeIf { !it.isGenericReporterPlaceholder() }
            if (name != null) {
                reporterNameCache[cleanUid] = name
            }
            name
        } catch (_: Exception) {
            null
        }
    }

    override fun observeIssues(): Flow<List<Issue>> = callbackFlow {
        var latestSnapshot: QuerySnapshot? = null
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull()

        fun emitSnapshot(snapshot: QuerySnapshot) {
            val issues = snapshot.documents.mapNotNull { doc ->
                mapDocumentToIssue(doc.id, doc.data ?: emptyMap())
            }
            trySend(issues)
        }

        val registration = issuesCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot != null) {
                    latestSnapshot = snapshot
                    emitSnapshot(snapshot)
                }
            }

        val authListener = FirebaseAuth.AuthStateListener {
            latestSnapshot?.let(::emitSnapshot)
        }
        firebaseAuth?.addAuthStateListener(authListener)

        awaitClose {
            registration.remove()
            firebaseAuth?.removeAuthStateListener(authListener)
        }
    }

    override suspend fun fetchIssues(): List<Issue> {
        val snapshot = issuesCollection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .await()

        return snapshot.documents.mapNotNull { doc ->
            mapDocumentToIssue(doc.id, doc.data ?: emptyMap())
        }
    }

    override suspend fun fetchIssueById(ticketId: String): Issue? = try {
        val cleanTicketId = ticketId.removePrefix("#")
        // Try fetching by doc ID or ticketId field
        val doc = issuesCollection.document(cleanTicketId).get().await()
        if (doc.exists()) {
            mapDocumentToIssue(doc.id, doc.data ?: emptyMap())
        } else {
            val query = issuesCollection.whereEqualTo("ticketId", cleanTicketId).limit(1).get().await()
            query.documents.firstOrNull()?.let {
                mapDocumentToIssue(it.id, it.data ?: emptyMap())
            }
        }
    } catch (e: Exception) {
        null
    }

    override suspend fun postIssue(issue: Issue): Issue {
        val firebaseUser = Firebase.auth.currentUser
        val currentUserId = firebaseUser?.uid ?: "anonymous_user"
        val authorDisplayName = issue.authorName.takeIf { !it.isGenericReporterPlaceholder() && !it.contains("@") }
            ?: firebaseUser?.displayName?.takeIf { !it.isGenericReporterPlaceholder() }
            ?: fetchUserDisplayName(currentUserId)?.takeIf { !it.isGenericReporterPlaceholder() }
            ?: firebaseUser?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Civic Reporter"

        val ticketId = if (issue.ticketId.isBlank()) {
            "IG-${UUID.randomUUID().toString().take(6).uppercase()}"
        } else {
            issue.ticketId.removePrefix("#")
        }

        var remotePhotoUrl = issue.photoUri

        // Upload photo to Firebase Storage if it's a local file/content URI.
        // If Firebase Storage is unavailable (e.g. unprovisioned bucket on Spark plan),
        // fall back to a compact inline data:image/jpeg;base64,... URI so EVERY user on
        // every device can see the photo instead of saving an unreadable local file:// path.
        if (!issue.photoUri.isNullOrBlank() &&
            !issue.photoUri.startsWith("http://") &&
            !issue.photoUri.startsWith("https://") &&
            !issue.photoUri.startsWith("drawable://") &&
            !DataUriCodec.isDataUri(issue.photoUri)
        ) {
            val bytes = readPhotoBytes(issue.photoUri)
            if (bytes == null || bytes.isEmpty()) {
                throw IllegalStateException("Could not read attached photo. Please retake or select another photo.")
            }
            var uploadedUrl: String? = null
            try {
                val storageRef = storage.reference.child("issue_photos/${UUID.randomUUID()}.jpg")
                val metadata = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .build()
                storageRef.putBytes(bytes, metadata).await()
                uploadedUrl = storageRef.downloadUrl.await().toString()
            } catch (e: Exception) {
                android.util.Log.w(
                    "FirestoreIssueRemoteDS",
                    "Firebase Storage upload failed (${e.message}); falling back to inline Firestore photo"
                )
            }
            remotePhotoUrl = uploadedUrl
                ?: encodeInlineFallbackPhoto(issue.photoUri, bytes)
                ?: throw IllegalStateException("Photo could not be uploaded or encoded for sharing.")
        }

        val createdAtInstant = issue.createdAt
        val createdAtIso = createdAtInstant.toString()
        val nowIso = Instant.now().toString()
        val domainMilestones = listOf(
            IssueMilestone(1L, 1, "Issue Reported", authorDisplayName, createdAtInstant, true),
            IssueMilestone(2L, 2, "Acknowledged by Authority", "Civic Control", createdAtInstant, false),
            IssueMilestone(3L, 3, "Assigned to Department", "Public Works", createdAtInstant, false),
            IssueMilestone(4L, 4, "Work In Progress", "Field Operations", createdAtInstant, false),
            IssueMilestone(5L, 5, "Issue Resolved", "Civic Authority", createdAtInstant, false)
        )
        val defaultMilestones = domainMilestones.map { m ->
            mapOf<String, Any>(
                "id" to m.id,
                "stepOrder" to m.stepOrder,
                "title" to m.title,
                "actor" to m.actor,
                "timestamp" to m.timestamp.toString(),
                "isCompleted" to m.isCompleted
            )
        }

        val docData = hashMapOf<String, Any?>(
            "ticketId" to ticketId,
            "reporterId" to currentUserId,
            "authorName" to authorDisplayName,
            "authorUsername" to (issue.authorUsername ?: authorDisplayName),
            "title" to issue.title.trim(),
            "description" to (issue.description?.trim() ?: ""),
            "category" to issue.category.name,
            "status" to issue.status.name,
            "area" to issue.area,
            "locationName" to issue.locationName,
            "latitude" to issue.latitude,
            "longitude" to issue.longitude,
            "photoUri" to remotePhotoUrl,
            "likes" to issue.likes.coerceAtLeast(0),
            "confirmedUserIds" to emptyList<String>(),
            "milestones" to defaultMilestones,
            "createdAt" to createdAtIso,
            "updatedAt" to nowIso
        )

        val docRef = issuesCollection.document(ticketId)
        docRef.set(docData, SetOptions.merge()).await()

        return issue.copy(
            ticketId = ticketId,
            photoUri = remotePhotoUrl,
            isMine = true,
            authorName = authorDisplayName,
            authorId = currentUserId,
            reporterId = currentUserId,
            milestones = domainMilestones
        )
    }

    override suspend fun toggleLike(ticketId: String) {
        val cleanTicketId = ticketId.removePrefix("#")
        val currentUserId = Firebase.auth.currentUser?.uid ?: return
        val docRef = issuesCollection.document(cleanTicketId)

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            if (snapshot.exists()) {
                @Suppress("UNCHECKED_CAST")
                val confirmedUsers = (snapshot.get("confirmedUserIds") as? List<String>) ?: emptyList()
                val currentLikes = (snapshot.getLong("likes") ?: 0L).coerceAtLeast(0L)
                val hasLiked = confirmedUsers.contains(currentUserId)
                if (hasLiked) {
                    val newLikes = (currentLikes - 1L).coerceAtLeast(0L)
                    transaction.update(
                        docRef,
                        mapOf(
                            "likes" to newLikes,
                            "confirmedUserIds" to FieldValue.arrayRemove(currentUserId)
                        )
                    )
                } else {
                    transaction.update(
                        docRef,
                        mapOf(
                            "likes" to currentLikes + 1L,
                            "confirmedUserIds" to FieldValue.arrayUnion(currentUserId)
                        )
                    )
                }
            }
        }.await()
    }

    override suspend fun deleteIssue(ticketId: String): Result<Unit> = try {
        val cleanTicketId = ticketId.removePrefix("#").trim()
        val docRef = issuesCollection.document(cleanTicketId)
        // Best-effort cleanup of replies subcollection so deleted issues don't leave orphaned chats
        runCatching {
            val replies = docRef.collection("replies").get().await()
            if (!replies.isEmpty) {
                replies.documents.chunked(450).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
        }
        docRef.delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun editIssue(ticketId: String, title: String, description: String?, locationName: String?): Result<Issue> = try {
        val cleanTicketId = ticketId.removePrefix("#")
        val docRef = issuesCollection.document(cleanTicketId)

        val updates = mutableMapOf<String, Any>(
            "title" to title.trim(),
            "updatedAt" to Instant.now().toString()
        )
        if (description != null) {
            updates["description"] = description.trim()
        }
        if (!locationName.isNullOrBlank()) {
            val trimmedLocation = locationName.trim()
            updates["locationName"] = trimmedLocation
            updates["area"] = trimmedLocation.substringBefore(",").trim().ifBlank { trimmedLocation }
        }

        docRef.update(updates).await()
        val updatedDoc = docRef.get().await()
        val issue = mapDocumentToIssue(updatedDoc.id, updatedDoc.data ?: emptyMap())
        if (issue != null) {
            Result.success(issue)
        } else {
            Result.failure(IllegalStateException("Failed to parse updated issue"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateStatus(
        ticketId: String,
        status: com.svce.issuegram.data.model.IssueStatus,
        milestones: List<IssueMilestone>
    ): Result<Unit> = try {
        val cleanTicketId = ticketId.removePrefix("#")
        val docRef = issuesCollection.document(cleanTicketId)
        val nowIso = Instant.now().toString()
        val updateMap = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to nowIso
        )
        if (milestones.isNotEmpty()) {
            updateMap["milestones"] = milestones.map { m ->
                mapOf(
                    "id" to m.id,
                    "stepOrder" to m.stepOrder,
                    "title" to m.title,
                    "actor" to m.actor,
                    "timestamp" to m.timestamp.toString(),
                    "isCompleted" to m.isCompleted
                )
            }
        }

        // Read cached issue metadata (<1ms) to avoid extra network round-trips; server rules
        // still enforce strict linear forward-only isValidStatusTransition() atomically.
        val snapshot = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()?.takeIf { it.exists() }
            ?: docRef.get().await()
        if (!snapshot.exists()) {
            return Result.failure(IllegalStateException("Issue $cleanTicketId does not exist."))
        }
        val currentRemoteStatus = (snapshot.getString("status"))?.let { raw ->
            IssueStatus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: IssueStatus.Open
        if (!currentRemoteStatus.canTransitionLinearlyTo(status)) {
            return Result.failure(
                IllegalStateException(
                    "Status timeline is linear and locked; cannot move from ${currentRemoteStatus.name} to ${status.name}."
                )
            )
        }

        val currentActorId = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val reporterId = snapshot.getString("reporterId") ?: ""
        val issueTitle = snapshot.getString("title") ?: "Civic Issue"

        // Commit both the status update and the reporter notification in ONE atomic WriteBatch round-trip.
        val batch = firestore.batch()
        batch.update(docRef, updateMap)
        if (shouldNotifyReporterOnStatusUpdate(reporterId = reporterId, actorId = currentActorId)) {
            val statusMessage = when (status) {
                IssueStatus.Open -> "Report submitted"
                IssueStatus.Acknowledged -> "Acknowledged by authority"
                IssueStatus.Assigned -> "Assigned to field team"
                IssueStatus.InProgress -> "Work is now in progress"
                IssueStatus.Resolved -> "Marked as resolved"
                IssueStatus.Reopened -> "Reopened for review"
            }
            val notifDoc = hashMapOf<String, Any>(
                "ticketId" to cleanTicketId,
                "userId" to reporterId,
                "title" to issueTitle,
                "issueTitle" to issueTitle,
                "status" to status.name,
                "kind" to "Status",
                "message" to statusMessage,
                "createdAt" to nowIso,
                "isRead" to false
            )
            if (!currentActorId.isNullOrBlank()) {
                notifDoc["actorId"] = currentActorId
            }
            batch.set(firestore.collection("notifications").document(), notifDoc)
        }
        batch.commit().await()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeReplies(ticketId: String): Flow<List<IssueReply>> = callbackFlow {
        val cleanTicketId = ticketId.removePrefix("#").trim()
        if (cleanTicketId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val registration = issuesCollection.document(cleanTicketId)
            .collection("replies")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(REPLIES_QUERY_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val replies = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val message = (data["message"] as? String)?.trim().orEmpty()
                    if (message.isEmpty()) return@mapNotNull null
                    val createdAt = runCatching {
                        Instant.parse(data["createdAt"] as? String)
                    }.getOrNull() ?: Instant.now()
                    IssueReply(
                        id = doc.id,
                        senderId = data["senderId"] as? String ?: "",
                        senderName = (data["senderName"] as? String)?.takeIf { it.isNotBlank() }
                            ?: if (data["isAdmin"] as? Boolean == true) "Civic Admin" else "Reporter",
                        isAdmin = data["isAdmin"] as? Boolean == true,
                        message = message,
                        createdAt = createdAt
                    )
                }
                trySend(replies)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun postReply(
        ticketId: String,
        message: String,
        senderName: String,
        isAdmin: Boolean
    ): Result<IssueReply> = try {
        val cleanTicketId = ticketId.removePrefix("#").trim()
        val trimmed = message.trim().take(MAX_REPLY_LENGTH)
        val currentUser = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in to post a reply."))
        if (cleanTicketId.isBlank() || trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Reply message cannot be empty."))
        }

        val resolvedName = senderName.trim()
            .ifBlank { currentUser.displayName?.takeIf { it.isNotBlank() } ?: if (isAdmin) "Civic Admin" else "Reporter" }
            .take(MAX_SENDER_NAME_LENGTH)
        val nowInstant = Instant.now()
        val nowIso = nowInstant.toString()

        val replyDoc = hashMapOf<String, Any>(
            "senderId" to currentUser.uid,
            "senderName" to resolvedName,
            "isAdmin" to isAdmin,
            "message" to trimmed,
            "createdAt" to nowIso
        )

        val docRef = issuesCollection.document(cleanTicketId)
        val createdRef = docRef.collection("replies").document()

        // Commit the reply and (for admins) the reporter notification in ONE WriteBatch round-trip.
        val batch = firestore.batch()
        batch.set(createdRef, replyDoc)

        if (isAdmin) {
            val issueSnap = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()?.takeIf { it.exists() }
                ?: runCatching { docRef.get().await() }.getOrNull()
            val issueData = issueSnap?.data ?: emptyMap<String, Any?>()
            val reporterId = issueData["reporterId"] as? String ?: ""
            if (shouldNotifyReporterOnStatusUpdate(reporterId = reporterId, actorId = currentUser.uid)) {
                val issueTitle = issueData["title"] as? String ?: "Civic Issue"
                val issueStatus = issueData["status"] as? String ?: IssueStatus.Open.name
                val notifDoc = hashMapOf<String, Any>(
                    "ticketId" to cleanTicketId,
                    "userId" to reporterId,
                    "actorId" to currentUser.uid,
                    "senderName" to resolvedName,
                    "title" to issueTitle,
                    "issueTitle" to issueTitle,
                    "status" to issueStatus,
                    "kind" to "Reply",
                    "message" to "$resolvedName: ${trimmed.take(140)}",
                    "createdAt" to nowIso,
                    "isRead" to false
                )
                batch.set(firestore.collection("notifications").document(), notifDoc)
            }
        }
        batch.commit().await()

        Result.success(
            IssueReply(
                id = createdRef.id,
                senderId = currentUser.uid,
                senderName = resolvedName,
                isAdmin = isAdmin,
                message = trimmed,
                createdAt = nowInstant
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun mapDocumentToIssue(docId: String, data: Map<String, Any?>): Issue? = try {
        val currentUserId = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val reporterId = data["reporterId"] as? String ?: ""
        val ticketId = data["ticketId"] as? String ?: docId

        val category = (data["category"] as? String)?.let { catStr ->
            IssueCategory.entries.firstOrNull { it.name.equals(catStr, ignoreCase = true) }
        } ?: IssueCategory.Other

        val status = (data["status"] as? String)?.let { statusStr ->
            IssueStatus.entries.firstOrNull { it.name.equals(statusStr, ignoreCase = true) }
        } ?: IssueStatus.Open

        val createdAtInstant = runCatching {
            Instant.parse(data["createdAt"] as? String)
        }.getOrNull() ?: Instant.now()

        @Suppress("UNCHECKED_CAST")
        val milestonesList = (data["milestones"] as? List<Map<String, Any?>>)?.mapIndexed { index, m ->
            val time = runCatching {
                Instant.parse(m["timestamp"] as? String)
            }.getOrNull() ?: createdAtInstant
            IssueMilestone(
                id = (m["id"] as? Number)?.toLong() ?: (index + 1).toLong(),
                stepOrder = (m["stepOrder"] as? Number)?.toInt() ?: (index + 1),
                title = m["title"] as? String ?: "",
                actor = m["actor"] as? String ?: "",
                timestamp = time,
                isCompleted = m["isCompleted"] as? Boolean ?: false
            )
        } ?: emptyList()

        @Suppress("UNCHECKED_CAST")
        val confirmedUserIds = (data["confirmedUserIds"] as? List<String>) ?: emptyList()

        Issue(
            ticketId = ticketId,
            title = data["title"] as? String ?: "Civic Issue",
            description = data["description"] as? String,
            category = category,
            status = status,
            area = data["area"] as? String ?: "",
            locationName = data["locationName"] as? String ?: "",
            authorName = (data["authorName"] as? String)?.takeIf { !it.isGenericReporterPlaceholder() }
                ?: reporterNameCache[reporterId]
                ?: "Civic Reporter",
            createdAt = createdAtInstant,
            likes = ((data["likes"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            isLikedByMe = currentUserId != null && confirmedUserIds.contains(currentUserId),
            photoUri = data["photoUri"] as? String,
            isMine = (currentUserId != null && reporterId == currentUserId),
            latitude = (data["latitude"] as? Number)?.toDouble() ?: 12.9716,
            longitude = (data["longitude"] as? Number)?.toDouble() ?: 77.5946,
            authorId = reporterId.ifBlank { null },
            milestones = milestonesList,
            authorUsername = data["authorUsername"] as? String,
            reporterId = reporterId
        )
    } catch (e: Exception) {
        null
    }

    private suspend fun encodeInlineFallbackPhoto(uriStr: String, initialBytes: ByteArray): String? {
        DataUriCodec.encodeJpeg(initialBytes)?.let { return it }
        for ((maxDim, quality) in INLINE_FALLBACK_STEPS) {
            val candidate = readPhotoBytes(uriStr, maxDimensionPx = maxDim, jpegQuality = quality) ?: continue
            DataUriCodec.encodeJpeg(candidate)?.let { return it }
        }
        return null
    }

    private suspend fun readPhotoBytes(
        uriStr: String,
        maxDimensionPx: Int = MAX_UPLOAD_DIMENSION_PX,
        jpegQuality: Int = JPEG_UPLOAD_QUALITY
    ): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val openStream: () -> java.io.InputStream? = {
                if (uriStr.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(uriStr))
                } else {
                    val path = if (uriStr.startsWith("file://")) {
                        Uri.parse(uriStr).path ?: uriStr.removePrefix("file://")
                    } else {
                        uriStr
                    }
                    File(path).takeIf { it.exists() }?.inputStream()
                }
            }

            // 1. Read EXIF orientation without loading the full bitmap into memory
            val orientation = runCatching {
                openStream()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            // 2. Measure dimensions from stream without allocating pixel buffer.
            // Note: BitmapFactory.decodeStream ALWAYS returns null when inJustDecodeBounds = true;
            // only check that the stream itself opened and populated outWidth/outHeight.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = openStream() ?: return@runCatching null
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching openStream()?.use { it.readBytes() }
            }

            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }

            // 3. Decode subsampled bitmap directly from stream
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return@runCatching null

            val oriented = applyExifOrientation(decoded, orientation)
            try {
                ByteArrayOutputStream().use { out ->
                    oriented.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                    out.toByteArray()
                }
            } finally {
                if (oriented !== decoded) {
                    decoded.recycle()
                }
                oriented.recycle()
            }
        }.onFailure { err ->
            android.util.Log.e("FirestoreIssueRemoteDS", "readPhotoBytes failed for $uriStr", err)
        }.getOrNull()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    companion object {
        private const val MAX_UPLOAD_DIMENSION_PX = 1280
        private const val JPEG_UPLOAD_QUALITY = 80
        private const val REPLIES_QUERY_LIMIT = 100L
        private const val MAX_REPLY_LENGTH = 500
        private const val MAX_SENDER_NAME_LENGTH = 80
        private val INLINE_FALLBACK_STEPS = listOf(
            960 to 72,
            800 to 62,
            640 to 52,
            480 to 42,
            320 to 35
        )

        internal fun shouldNotifyReporterOnStatusUpdate(reporterId: String?, actorId: String?): Boolean {
            val target = reporterId?.trim().orEmpty()
            if (target.isBlank() || target == "anonymous_user") return false
            val actor = actorId?.trim().orEmpty()
            return actor.isBlank() || target != actor
        }
    }
}
