package com.svce.issuegram.data.datasource.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseAuthRemoteDataSource(
    private val context: Context? = null,
    private val auth: FirebaseAuth = Firebase.auth,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : AuthRemoteDataSource {

    @Volatile
    private var cachedIsAdmin: Boolean = false

    override fun observeAuthState(): Flow<User?> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null

        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            firestoreListener?.remove()
            firestoreListener = null

            if (user == null) {
                cachedIsAdmin = false
                trySend(null)
            } else {
                cachedIsAdmin = false
                firestoreListener = firestore.collection("users").document(user.uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) return@addSnapshotListener
                        val activeUser = auth.currentUser ?: return@addSnapshotListener
                        if (activeUser.uid != user.uid) return@addSnapshotListener
                        val isAdmin = snapshot?.getBoolean("isAdmin") == true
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
                trySend(UserMapper.toDomain(user, isAdmin = false))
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
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = openStream() ?: return@runCatching null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }
        val bitmap = openStream()?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        } ?: return@runCatching null

        try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()

    override suspend fun deleteAccount() {
        val user = auth.currentUser ?: return
        val uid = user.uid
        // Delete auth account first (requires recent login); then remove profile document best-effort
        try {
            user.delete().await()
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            throw IllegalStateException("Please sign out and sign back in before deleting your account.", e)
        }
        runCatching {
            firestore.collection("users").document(uid).delete().await()
        }
        cachedIsAdmin = false
    }

    override fun signOut() {
        val uid = auth.currentUser?.uid
        if (!uid.isNullOrBlank()) {
            runCatching {
                firestore.collection("users").document(uid)
                    .update("fcmToken", com.google.firebase.firestore.FieldValue.delete())
            }
        }
        cachedIsAdmin = false
        auth.signOut()
    }

    companion object {
        private const val MAX_AVATAR_DIMENSION_PX = 512
        private const val AVATAR_JPEG_QUALITY = 85
        private const val MAX_INLINE_AVATAR_BYTES = 64 * 1024
        private const val INLINE_AVATAR_DIMENSION_PX = 256
        private const val INLINE_AVATAR_JPEG_QUALITY = 72
    }
}
