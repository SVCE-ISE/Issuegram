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
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.svce.issuegram.data.mapper.UserMapper
import com.svce.issuegram.domain.model.User
import com.svce.issuegram.util.DataUriCodec
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class FirebaseAuthRemoteDataSource(
    private val context: Context? = null,
    private val auth: FirebaseAuth = Firebase.auth,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : AuthRemoteDataSource {

    @Volatile
    private var cachedIsAdmin: Boolean = false

    @Volatile
    private var cachedUid: String? = null

    override fun observeAuthState(): Flow<User?> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            firestoreListener?.remove()
            firestoreListener = null

            if (user == null) {
                cachedIsAdmin = false
                cachedUid = null
                trySend(null)
            } else {
                val knownAdminForUser = if (cachedUid == user.uid) cachedIsAdmin else false
                cachedUid = user.uid
                cachedIsAdmin = knownAdminForUser
                firestoreListener = firestore.collection("users").document(user.uid)
                    .addSnapshotListener { snapshot, error ->
                        val activeUser = auth.currentUser ?: return@addSnapshotListener
                        if (activeUser.uid != user.uid) return@addSnapshotListener
                        if (error != null) {
                            trySend(UserMapper.toDomain(activeUser, isAdmin = cachedIsAdmin))
                            return@addSnapshotListener
                        }
                        val isAdmin = snapshot?.getBoolean("isAdmin") == true
                        cachedUid = activeUser.uid
                        cachedIsAdmin = isAdmin
                        val baseUser = UserMapper.toDomain(activeUser, isAdmin = isAdmin) ?: return@addSnapshotListener
                        val remoteName = snapshot?.getString("displayName")?.takeIf { it.isNotBlank() }
                        val remoteAvatar = snapshot?.getString("avatarUrl")
                        val hasAvatarField = snapshot?.contains("avatarUrl") == true
                        trySend(
                            baseUser.copy(
                                displayName = remoteName ?: baseUser.displayName,
                                avatarUrl = if (hasAvatarField) remoteAvatar else baseUser.avatarUrl,
                                isAdmin = isAdmin
                            )
                        )
                    }
                // Only emit immediately if we already know this user's cached admin flag;
                // otherwise wait for the initial users/{uid} snapshot so admins never flash citizen UI.
                if (knownAdminForUser) {
                    trySend(UserMapper.toDomain(user, isAdmin = true))
                }
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            firestoreListener?.remove()
        }
    }

    override fun getCurrentUser(): User? = UserMapper.toDomain(auth.currentUser, isAdmin = cachedIsAdmin)

    override suspend fun updateDisplayName(name: String) {
        val user = auth.currentUser ?: return
        val trimmed = name.trim()
        val profileUpdates = userProfileChangeRequest {
            displayName = trimmed
        }
        user.updateProfile(profileUpdates).await()
        firestore.collection("users").document(user.uid)
            .set(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to Instant.now().toString()
                ),
                SetOptions.merge()
            )
            .await()
    }

    override suspend fun updatePhotoUri(uri: String?) {
        val user = auth.currentUser ?: return
        val resolvedUrl = if (!uri.isNullOrBlank() &&
            !uri.startsWith("http://") &&
            !uri.startsWith("https://") &&
            !DataUriCodec.isDataUri(uri)
        ) {
            uploadAvatarOrInline(user.uid, uri)
                ?: throw IllegalStateException("Could not process profile photo.")
        } else {
            uri
        }

        // Firebase Auth rejects oversized data: URIs in photoUri; store those in Firestore only.
        if (resolvedUrl == null || !DataUriCodec.isDataUri(resolvedUrl)) {
            val profileUpdates = userProfileChangeRequest {
                photoUri = resolvedUrl?.let { Uri.parse(it) }
            }
            user.updateProfile(profileUpdates).await()
        }
        firestore.collection("users").document(user.uid)
            .set(
                hashMapOf<String, Any?>(
                    "avatarUrl" to resolvedUrl,
                    "updatedAt" to Instant.now().toString()
                ),
                SetOptions.merge()
            )
            .await()
    }

    private suspend fun uploadAvatarOrInline(uid: String, uriStr: String): String? = withContext(Dispatchers.IO) {
        val appContext = context ?: return@withContext null
        val jpegBytes = compressAvatarJpeg(appContext, uriStr, MAX_AVATAR_DIMENSION_PX, AVATAR_JPEG_QUALITY)
            ?: return@withContext null

        val storageUrl = runCatching {
            val ref = storage.reference.child("issue_photos/avatars/$uid.jpg")
            val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
            ref.putBytes(jpegBytes, metadata).await()
            ref.downloadUrl.await().toString()
        }.getOrNull()
        if (storageUrl != null) return@withContext storageUrl

        // Storage unavailable: fall back to a compact inline avatar stored in Firestore
        val inlineBytes = if (jpegBytes.size <= MAX_INLINE_AVATAR_BYTES) {
            jpegBytes
        } else {
            compressAvatarJpeg(appContext, uriStr, INLINE_AVATAR_DIMENSION_PX, INLINE_AVATAR_JPEG_QUALITY)
        }
        inlineBytes?.let { DataUriCodec.encodeJpeg(it) }
    }

    private fun compressAvatarJpeg(
        appContext: Context,
        uriStr: String,
        maxDimensionPx: Int,
        jpegQuality: Int
    ): ByteArray? = runCatching {
        val openStream: () -> java.io.InputStream? = {
            if (uriStr.startsWith("content://")) {
                appContext.contentResolver.openInputStream(Uri.parse(uriStr))
            } else {
                val path = if (uriStr.startsWith("file://")) {
                    Uri.parse(uriStr).path ?: uriStr.removePrefix("file://")
                } else {
                    uriStr
                }
                File(path).takeIf { it.exists() }?.inputStream()
            }
        }
        val orientation = runCatching {
            openStream()?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = openStream() ?: return@runCatching null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }
        val decoded = openStream()?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        } ?: return@runCatching null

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
    }.getOrNull()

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

    override suspend fun deleteAccount() {
        val user = auth.currentUser ?: return
        val uid = user.uid
        // Guard against stale sessions BEFORE deleting users/{uid} so admins and citizens
        // never lose their Firestore profile doc when Firebase Auth requires a recent login.
        val lastSignInMs = user.metadata?.lastSignInTimestamp ?: 0L
        if (lastSignInMs > 0L && System.currentTimeMillis() - lastSignInMs > RECENT_LOGIN_WINDOW_MS) {
            throw IllegalStateException("Please sign out and sign back in before deleting your account.")
        }

        val userDocRef = firestore.collection("users").document(uid)
        val backupProfile = runCatching { userDocRef.get().await().data }.getOrNull()
        val wasAdmin = backupProfile?.get("isAdmin") == true

        // Delete Firestore profile (including fcmToken and isAdmin) while still authenticated.
        runCatching { userDocRef.delete().await() }
        try {
            user.delete().await()
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            if (!wasAdmin && backupProfile != null) {
                val safeRestore = backupProfile.filterKeys { it != "isAdmin" }
                if (safeRestore.isNotEmpty()) {
                    runCatching { userDocRef.set(safeRestore, SetOptions.merge()).await() }
                }
            }
            throw IllegalStateException("Please sign out and sign back in before deleting your account.", e)
        } catch (e: Exception) {
            if (!wasAdmin && backupProfile != null) {
                val safeRestore = backupProfile.filterKeys { it != "isAdmin" }
                if (safeRestore.isNotEmpty()) {
                    runCatching { userDocRef.set(safeRestore, SetOptions.merge()).await() }
                }
            }
            throw e
        }
        cachedIsAdmin = false
        cachedUid = null
    }

    override fun signOut() {
        val uid = auth.currentUser?.uid
        cachedIsAdmin = false
        cachedUid = null
        if (uid.isNullOrBlank()) {
            auth.signOut()
            return
        }
        signOutScope.launch {
            runCatching {
                withTimeoutOrNull(SIGN_OUT_FCM_CLEANUP_TIMEOUT_MS) {
                    firestore.collection("users").document(uid)
                        .update("fcmToken", FieldValue.delete())
                        .await()
                }
            }
            auth.signOut()
        }
    }

    companion object {
        private val signOutScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private const val SIGN_OUT_FCM_CLEANUP_TIMEOUT_MS = 3_000L
        private const val RECENT_LOGIN_WINDOW_MS = 4 * 60 * 1000L
        private const val MAX_AVATAR_DIMENSION_PX = 512
        private const val AVATAR_JPEG_QUALITY = 85
        private const val MAX_INLINE_AVATAR_BYTES = 64 * 1024
        private const val INLINE_AVATAR_DIMENSION_PX = 256
        private const val INLINE_AVATAR_JPEG_QUALITY = 72
    }
}
