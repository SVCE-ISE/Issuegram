@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.svce.issuegram

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.svce.issuegram.ui.navigation.IssuegramApp
import com.svce.issuegram.ui.screens.LoginScreen
import com.svce.issuegram.ui.theme.IssuegramTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

private val ValidTicketIdRegex = Regex("^[A-Za-z0-9_-]{2,32}$")

internal fun sanitizeTicketId(raw: String?): String? {
    val cleaned = raw?.trim()?.removePrefix("#") ?: return null
    return cleaned.takeIf { ValidTicketIdRegex.matches(it) }
}

internal fun extractValidTicketId(intent: android.content.Intent?): String? = sanitizeTicketId(intent?.getStringExtra("ticketId"))

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            cont.resume(task.result) { _, _, _ -> }
        } else {
            cont.resumeWith(Result.failure(task.exception ?: RuntimeException("Firebase task failed")))
        }
    }
}

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* best-effort granted or denied */ }

    private var deepLinkTicketId by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractValidTicketId(intent)?.let { validId ->
            deepLinkTicketId = validId
        } ?: run {
            if (intent.hasExtra("ticketId")) {
                Log.w("MainActivity", "Rejected malformed ticketId deep link in onNewIntent")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        deepLinkTicketId = extractValidTicketId(intent)

        // Initialize Google Maps SDK with Activity Context to prevent visual service WindowManager warnings
        try {
            com.google.android.gms.maps.MapsInitializer.initialize(
                this,
                com.google.android.gms.maps.MapsInitializer.Renderer.LATEST,
                null
            )
        } catch (e: Exception) {
            Log.w("MainActivity", "Failed to initialize Google Maps LATEST renderer", e)
        }

        // Initialize system notification channel and request permission if on Android 13+
        com.svce.issuegram.util.SystemNotificationHelper.createNotificationChannel(this)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        setContent {
            // Calm utility product: no bounce on routine actions.
            // Dynamic colour on Android 12+; brand palette below that.
            IssuegramTheme(
                motionScheme = MotionScheme.standard(),
                dynamicColor = true
            ) {
                val context = LocalContext.current
                val webClientId = stringResource(R.string.default_web_client_id)
                val credentialManager = remember { CredentialManager.create(context) }
                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                DisposableEffect(Unit) {
                    val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose {
                        Firebase.auth.removeAuthStateListener(listener)
                    }
                }
                var isSigningIn by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                // Firebase profile synchronization helper (preserves any custom profile fields)
                fun syncUserProfile(user: com.google.firebase.auth.FirebaseUser) {
                    val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@') ?: "Citizen Reporter"
                    val username = user.email?.substringBefore('@')?.replace('.', '_')?.replace('-', '_') ?: "user_${user.uid.take(8)}"
                    val avatarUrl = user.photoUrl?.toString()

                    lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            val docRef = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                .collection("users")
                                .document(user.uid)
                            val existing = docRef.get().awaitResult()
                            val profileData = hashMapOf<String, Any?>(
                                "id" to user.uid,
                                "updatedAt" to java.time.Instant.now().toString()
                            )
                            if (existing.getString("displayName").isNullOrBlank()) {
                                profileData["displayName"] = displayName
                            }
                            if (existing.getString("username").isNullOrBlank()) {
                                profileData["username"] = username
                            }
                            if (!existing.contains("avatarUrl") && avatarUrl != null) {
                                profileData["avatarUrl"] = avatarUrl
                            }
                            val fcmToken = runCatching {
                                com.google.firebase.messaging.FirebaseMessaging.getInstance().token.awaitResult()
                            }.getOrNull()
                            if (!fcmToken.isNullOrBlank()) {
                                profileData["fcmToken"] = fcmToken
                            }
                            docRef.set(profileData, com.google.firebase.firestore.SetOptions.merge()).awaitResult()
                        }
                    }
                }

                // Keep profile displayName & fcmToken synced even when already signed in on launch
                androidx.compose.runtime.LaunchedEffect(currentUser?.uid) {
                    currentUser?.let { syncUserProfile(it) }
                }

                val authMissingIdTokenMsg = stringResource(R.string.auth_missing_id_token)
                val authUnknownErrorMsg = stringResource(R.string.auth_unknown_error)
                // Legacy Google Sign-In Intent Fallback launcher
                val legacyGoogleSignInLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { activityResult ->
                    isSigningIn = true
                    scope.launch {
                        try {
                            val task = GoogleSignIn.getSignedInAccountFromIntent(activityResult.data)
                            val account = task.getResult(ApiException::class.java)
                            val idToken = account.idToken
                            if (idToken != null) {
                                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                                val authResult = Firebase.auth.signInWithCredential(authCredential).awaitResult()
                                authResult.user?.let { syncUserProfile(it) }
                            } else {
                                Toast.makeText(context, authMissingIdTokenMsg, Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: ApiException) {
                            Log.w("IssuegramAuth", "Legacy Google Sign-In failed or cancelled: statusCode=${e.statusCode}")
                            if (e.statusCode != 12501) { // 12501 = SIGN_IN_CANCELLED
                                Toast.makeText(
                                    this@MainActivity,
                                    this@MainActivity.getString(R.string.auth_sign_in_error, e.statusCode),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } catch (e: Exception) {
                            Log.e("IssuegramAuth", "Legacy Sign-In error: ${e.message}", e)
                            Toast.makeText(
                                this@MainActivity,
                                this@MainActivity.getString(R.string.auth_sign_in_failed, e.localizedMessage ?: authUnknownErrorMsg),
                                Toast.LENGTH_SHORT
                            ).show()
                        } finally {
                            isSigningIn = false
                        }
                    }
                }

                fun launchLegacyGoogleSignIn() {
                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(webClientId)
                        .requestEmail()
                        .build()
                    val client = GoogleSignIn.getClient(this@MainActivity, gso)
                    legacyGoogleSignInLauncher.launch(client.signInIntent)
                }

                if (currentUser == null) {
                    LoginScreen(
                        isSigningIn = isSigningIn,
                        onGoogleSignIn = {
                            scope.launch {
                                isSigningIn = true
                                var handedOffToLegacy = false
                                try {
                                    // Modern Credential Manager Bottom Sheet option:
                                    // setFilterByAuthorizedAccounts(false) surfaces the native bottom sheet with all Google accounts on device
                                    val googleIdOption = GetGoogleIdOption.Builder()
                                        .setServerClientId(webClientId)
                                        .setFilterByAuthorizedAccounts(false)
                                        .setAutoSelectEnabled(false)
                                        .build()

                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()

                                    Log.d("IssuegramAuth", "Triggering modern Credential Manager bottom sheet (GetGoogleIdOption)...")
                                    val result = credentialManager.getCredential(request = request, context = context)
                                    val credential = result.credential
                                    val idToken = when {
                                        credential is CustomCredential &&
                                            (
                                                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                                                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
                                                ) -> {
                                            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                                            googleIdTokenCredential.idToken
                                        }
                                        else -> throw IllegalStateException("Unexpected credential: ${credential.type}")
                                    }

                                    val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                                    val authResult = Firebase.auth.signInWithCredential(authCredential).awaitResult()
                                    authResult.user?.let { syncUserProfile(it) }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: GetCredentialCancellationException) {
                                    Log.w("IssuegramAuth", "User dismissed Credential Manager bottom sheet")
                                } catch (e: NoCredentialException) {
                                    Log.i("IssuegramAuth", "No Credential Manager accounts; falling back to GoogleSignInClient...")
                                    handedOffToLegacy = true
                                    launchLegacyGoogleSignIn()
                                } catch (e: Exception) {
                                    Log.w(
                                        "IssuegramAuth",
                                        "Credential Manager encountered ${e::class.java.simpleName}: ${e.message}. Triggering fallback..."
                                    )
                                    handedOffToLegacy = true
                                    launchLegacyGoogleSignIn()
                                } finally {
                                    if (!handedOffToLegacy) {
                                        isSigningIn = false
                                    }
                                }
                            }
                        }
                    )
                } else {
                    IssuegramApp(
                        initialTicketId = deepLinkTicketId,
                        onDeepLinkConsumed = { deepLinkTicketId = null }
                    )
                }
            }
        }
    }
}
