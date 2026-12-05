package com.svce.issuegram.ui.camera

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil.compose.AsyncImage
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.svce.issuegram.R
import com.svce.issuegram.data.local.ReportDraft
import com.svce.issuegram.data.local.ReportDraftStore
import com.svce.issuegram.data.location.currentDeviceLocation
import com.svce.issuegram.data.location.reverseGeocode
import com.svce.issuegram.ui.components.StatusBarIconContrast
import com.svce.issuegram.ui.motion.IconMotion
import com.svce.issuegram.ui.motion.iconMotion
import com.svce.issuegram.ui.motion.statePulse
import com.svce.issuegram.ui.theme.ExpressiveTextStyles
import com.svce.issuegram.ui.theme.GoogleSans
import com.svce.issuegram.ui.theme.Spacing
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val REPORT_CATEGORIES = listOf(
    "Pothole",
    "Streetlight",
    "Garbage",
    "Water",
    "Drainage",
    "Road",
    "Safety",
    "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelCameraScreen(
    modifier: Modifier = Modifier,
    isPosting: Boolean = false,
    initialPickedUri: String? = null,
    initialPickedRequestId: Int = 0,
    onConsumeInitialPickedUri: () -> Unit = {},
    onBack: () -> Unit = {},
    pickedLatitude: Double? = null,
    pickedLongitude: Double? = null,
    pickedLocationRequestId: Int = 0,
    onCaptureStageChanged: (Boolean) -> Unit = {},
    onClearPickedLocation: () -> Unit = {},
    onRequestPickLocationOnMap: () -> Unit = {},
    bottomBarPadding: Dp = 0.dp,
    onPostIssue: (
        title: String,
        description: String,
        category: String,
        locationName: String,
        subLocation: String,
        latitude: Double,
        longitude: Double,
        capturedFile: File?,
        pickedUri: Uri?,
        onPosted: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val draftStore = remember(context) { ReportDraftStore(context) }
    val restoredDraft = remember { draftStore.read() }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraMounted by remember { mutableStateOf(true) }
    var takingPhoto by remember { mutableStateOf(false) }
    var confirmingDraftDiscard by remember { mutableStateOf(false) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var lensFacing by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var canSwitchLens by remember { mutableStateOf(false) }

    var isShutterTriggered by remember { mutableStateOf(false) }
    var startedFromGallery by rememberSaveable { mutableStateOf(!initialPickedUri.isNullOrBlank()) }
    var isPhotoCaptured by rememberSaveable {
        mutableStateOf(
            !initialPickedUri.isNullOrBlank() ||
                restoredDraft.photoPath != null ||
                restoredDraft.pickedUri != null
        )
    }
    var capturedPhotoPath by rememberSaveable {
        mutableStateOf(if (!initialPickedUri.isNullOrBlank()) null else restoredDraft.photoPath)
    }
    val capturedPhotoFile = remember(capturedPhotoPath) { capturedPhotoPath?.let(::File) }
    var pickedGalleryPath by rememberSaveable {
        mutableStateOf(initialPickedUri?.takeIf { it.isNotBlank() } ?: restoredDraft.pickedUri)
    }
    val pickedGalleryUri = remember(pickedGalleryPath) { pickedGalleryPath?.let(Uri::parse) }

    LaunchedEffect(initialPickedUri, initialPickedRequestId) {
        if (!initialPickedUri.isNullOrBlank()) {
            pickedGalleryPath = initialPickedUri
            capturedPhotoPath = null
            startedFromGallery = true
            isPhotoCaptured = true
            onConsumeInitialPickedUri()
        }
    }

    LaunchedEffect(context, isPhotoCaptured) {
        if (isPhotoCaptured || cameraProvider != null) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (cameraMounted) {
                runCatching {
                    val provider = future.get()
                    cameraProvider = provider
                    val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
                    val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
                    canSwitchLens = hasBack && hasFront
                    if (!hasBack && hasFront) {
                        lensFacing = CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                }.onFailure {
                    cameraError = "The camera couldn't start. Try again or choose a photo."
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraMounted = false
            cameraProvider?.unbindAll()
        }
    }

    var latestGalleryUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(isPhotoCaptured, pickedGalleryPath, capturedPhotoPath) {
        if (isPhotoCaptured) return@LaunchedEffect
        latestGalleryUri = withContext(Dispatchers.IO) {
            runCatching {
                val projection = arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DATE_ADDED
                )
                val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    null,
                    null,
                    sortOrder
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                        val id = cursor.getLong(idColumn)
                        ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }
    }

    val galleryThumbnailUri = pickedGalleryUri
        ?: capturedPhotoFile?.takeIf { it.exists() }?.let { Uri.fromFile(it) }
        ?: latestGalleryUri

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(isPhotoCaptured) {
        if (!isPhotoCaptured && !hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            pickedGalleryPath = uri.toString()
            capturedPhotoPath = null
            isPhotoCaptured = true
        }
    }

    var issueTitle by rememberSaveable { mutableStateOf(restoredDraft.title) }
    var issueText by rememberSaveable { mutableStateOf(restoredDraft.caption) }
    var selectedCategory by rememberSaveable { mutableStateOf(restoredDraft.category) }
    var currentLocationText by rememberSaveable { mutableStateOf(restoredDraft.locationName) }
    var subLocationText by rememberSaveable { mutableStateOf(restoredDraft.detail) }
    var detectedLat by rememberSaveable { mutableStateOf(restoredDraft.latitude) }
    var detectedLon by rememberSaveable { mutableStateOf(restoredDraft.longitude) }
    val mapLocationLabel = stringResource(R.string.camera_location_chosen_on_map)
    LaunchedEffect(pickedLatitude, pickedLongitude, pickedLocationRequestId) {
        if (pickedLatitude != null && pickedLongitude != null) {
            detectedLat = pickedLatitude
            detectedLon = pickedLongitude
            val coordinates = String.format(Locale.US, "%.5f, %.5f", pickedLatitude, pickedLongitude)
            currentLocationText = coordinates
            subLocationText = mapLocationLabel
            onClearPickedLocation()
            val resolved = reverseGeocode(context, pickedLatitude, pickedLongitude)
            if (!resolved.isNullOrBlank() && currentLocationText == coordinates) {
                currentLocationText = resolved
            }
        }
    }
    LaunchedEffect(
        issueTitle,
        issueText,
        selectedCategory,
        currentLocationText,
        subLocationText,
        detectedLat,
        detectedLon,
        capturedPhotoPath,
        pickedGalleryPath
    ) {
        delay(350)
        val hasDraft = capturedPhotoPath != null || pickedGalleryPath != null || issueTitle.isNotBlank() || issueText.isNotBlank()
        val draftSnapshot = if (hasDraft) {
            ReportDraft(
                issueTitle,
                issueText,
                selectedCategory,
                currentLocationText,
                subLocationText,
                detectedLat,
                detectedLon,
                capturedPhotoPath,
                pickedGalleryPath
            )
        } else {
            null
        }
        withContext(Dispatchers.IO) {
            if (draftSnapshot != null) {
                draftStore.save(draftSnapshot)
            } else {
                draftStore.clear()
            }
        }
    }
    fun resetCameraScreenState() {
        val fileToDelete = capturedPhotoFile?.takeIf { it.parentFile?.name == "drafts" }
        capturedPhotoPath = null
        pickedGalleryPath = null
        issueTitle = ""
        issueText = ""
        selectedCategory = "Road"
        currentLocationText = ""
        subLocationText = ""
        detectedLat = null
        detectedLon = null
        startedFromGallery = false
        isPhotoCaptured = false
        onClearPickedLocation()
        // Clear SharedPreferences synchronously before navigation disposes this composable's scope
        draftStore.clear()
        if (fileToDelete != null) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                fileToDelete.delete()
            }
        }
    }
    LaunchedEffect(isPhotoCaptured) {
        onCaptureStageChanged(isPhotoCaptured)
    }
    DisposableEffect(Unit) {
        onDispose {
            onCaptureStageChanged(false)
        }
    }
    val backNavState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backNavState,
        isBackEnabled = isPhotoCaptured && !startedFromGallery,
        onBackCompleted = {
            if (!isPosting) {
                isPhotoCaptured = false
            }
        }
    )
    LaunchedEffect(isPhotoCaptured) { if (isPhotoCaptured) cameraProvider?.unbindAll() }
    if (confirmingDraftDiscard) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmingDraftDiscard = false },
            title = { Text(stringResource(R.string.camera_discard_title), fontFamily = GoogleSans, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.camera_discard_body), fontFamily = GoogleSans) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        resetCameraScreenState()
                        confirmingDraftDiscard = false
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.camera_discard_confirm), fontFamily = GoogleSans) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmingDraftDiscard = false }) {
                    Text(stringResource(R.string.camera_discard_keep), fontFamily = GoogleSans)
                }
            }
        )
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val shutterFlashAlpha by animateFloatAsState(
        targetValue = if (isShutterTriggered) 0.85f else 0.0f,
        animationSpec = tween(durationMillis = 80),
        label = "shutterFlash"
    )

    LaunchedEffect(isShutterTriggered) {
        if (isShutterTriggered) {
            delay(100)
            isShutterTriggered = false
        }
    }

    // Bind CameraX only when camera provider, lens, or capture state actually changes
    LaunchedEffect(cameraProvider, lensFacing, lifecycleOwner, isPhotoCaptured, hasCameraPermission) {
        val provider = cameraProvider ?: return@LaunchedEffect
        if (!cameraMounted || isPhotoCaptured || !hasCameraPermission) {
            surfaceRequest = null
            provider.unbindAll()
            return@LaunchedEffect
        }
        runCatching {
            val activeSelector = when {
                provider.hasCamera(lensFacing) -> lensFacing
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> error("No camera available on this device")
            }
            cameraError = null
            provider.unbindAll()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider { request -> surfaceRequest = request }
            }
            provider.bindToLifecycle(
                lifecycleOwner,
                activeSelector,
                preview,
                imageCapture
            )
        }.onFailure {
            cameraError = "The camera couldn't start. Try again or choose a photo."
        }
    }

    StatusBarIconContrast(darkTopSurface = !isPhotoCaptured)

    val modePillBg = MaterialTheme.colorScheme.primaryContainer
    val modePillContent = MaterialTheme.colorScheme.onPrimaryContainer
    val controlBg = Color(0xFF1E2022)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isPhotoCaptured) MaterialTheme.colorScheme.surface else Color.Black)
    ) {
        AnimatedContent(
            targetState = isPhotoCaptured,
            transitionSpec = {
                if (targetState) {
                    slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(320)) togetherWith
                        slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(320))
                } else {
                    slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(320)) togetherWith
                        slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(320))
                }
            },
            label = "CameraScreenSlideTransition"
        ) { captured ->
            if (!captured) {
                // Camera Screen
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Viewfinder Area (Takes remaining space with elegant rounded corners)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        // Fallback background while CameraX initialises
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF16181A))
                        )

                        if (hasCameraPermission) {
                            surfaceRequest?.let { request ->
                                CameraXViewfinder(
                                    surfaceRequest = request,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Shutter Flash Overlay
                        if (shutterFlashAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = shutterFlashAlpha))
                            )
                        }

                        // Close / Back button on viewfinder
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                                .size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.btn_back),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Bottom Control Deck (Pure Black Background)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = bottomBarPadding + 14.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        cameraError?.let { Text(it, color = Color.White, modifier = Modifier.padding(horizontal = 20.dp), fontSize = 12.sp) }

                        // Mode Switcher Pill (Centered ABOVE Shutter Row)
                        Surface(
                            shape = CircleShape,
                            color = controlBg,
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = modePillBg,
                                    modifier = Modifier
                                        .height(32.dp)
                                        .width(44.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_cam_photo),
                                            contentDescription = stringResource(R.string.camera_photo_mode_desc),
                                            tint = modePillContent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Shutter Row: Gallery Thumbnail on Left, Centered Shutter Button, Switch Camera on Right
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Gallery Thumbnail Preview (opens Photo Picker)
                            Surface(
                                onClick = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = CircleShape,
                                color = Color(0xFF2C2C2E),
                                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                if (galleryThumbnailUri != null) {
                                    AsyncImage(
                                        model = galleryThumbnailUri,
                                        contentDescription = stringResource(R.string.camera_gallery_thumbnail_desc),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = stringResource(R.string.camera_open_gallery_desc),
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            // Center: Pixel Camera Shutter Button (Outer Ring + Solid Inner Circle)
                            val takePhotoDesc = stringResource(R.string.camera_take_photo_desc)
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = takePhotoDesc
                                        role = Role.Button
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (takingPhoto) return@clickable
                                        isShutterTriggered = true
                                        val photoFile = File(
                                            File(context.noBackupFilesDir, "drafts").apply { mkdirs() },
                                            "capture_${System.currentTimeMillis()}.jpg"
                                        )
                                        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                                        if (hasCameraPermission) {
                                            takingPhoto = true
                                            imageCapture.takePicture(
                                                outputOptions,
                                                ContextCompat.getMainExecutor(context),
                                                object : ImageCapture.OnImageSavedCallback {
                                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                        takingPhoto = false
                                                        val previousDraft = capturedPhotoFile?.takeIf { it.parentFile?.name == "drafts" }
                                                        capturedPhotoPath = photoFile.path
                                                        pickedGalleryPath = null
                                                        isPhotoCaptured = true
                                                        if (previousDraft != null) {
                                                            scope.launch(Dispatchers.IO) { previousDraft.delete() }
                                                        }
                                                    }

                                                    override fun onError(exception: ImageCaptureException) {
                                                        takingPhoto = false
                                                        scope.launch(Dispatchers.IO) { photoFile.delete() }
                                                        cameraError = "Couldn't take the photo. Please try again or choose a photo."
                                                    }
                                                }
                                            )
                                        } else {
                                            cameraError = "Allow camera access or choose a photo from your gallery."
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Outer white circular ring
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(3.5.dp, Color.White),
                                    modifier = Modifier.fillMaxSize()
                                ) {}

                                // Inner solid shutter circle
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .statePulse(isShutterTriggered, squash = 0.84f)
                                        .background(Color.White, CircleShape)
                                )
                            }

                            // Right: Switch / Flip Camera Button
                            var lensFlipTrigger by remember { mutableStateOf(0) }
                            Surface(
                                onClick = {
                                    val targetSelector = if (lensFacing == CameraSelector.DEFAULT_BACK_CAMERA) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    val supported = runCatching {
                                        cameraProvider?.hasCamera(targetSelector) == true
                                    }.getOrDefault(false)
                                    if (supported) {
                                        lensFlipTrigger++
                                        lensFacing = targetSelector
                                    }
                                },
                                enabled = canSwitchLens,
                                shape = CircleShape,
                                color = Color(0xFF2C2C2E),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = if (canSwitchLens) 0.25f else 0.1f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cameraswitch,
                                        contentDescription = stringResource(R.string.camera_switch_desc),
                                        tint = Color.White.copy(alpha = if (canSwitchLens) 1f else 0.38f),
                                        modifier = Modifier
                                            .size(24.dp)
                                            .iconMotion(lensFlipTrigger, IconMotion.Flip)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Issue Details Screen
                val categories = REPORT_CATEGORIES

                var isLocationLoading by remember { mutableStateOf(false) }
                var locationError by remember { mutableStateOf<String?>(null) }
                var locationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                fun fetchLocation() {
                    if (isLocationLoading) return
                    locationJob?.cancel()
                    locationJob = scope.launch {
                        isLocationLoading = true
                        locationError = null
                        try {
                            val loc = currentDeviceLocation(context)
                            detectedLat = loc.latitude
                            detectedLon = loc.longitude
                            val coordinates = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                            currentLocationText = reverseGeocode(context, loc.latitude, loc.longitude) ?: coordinates
                            subLocationText = ""
                        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                            locationError = "Location lookup timed out. Choose it on the map or retry."
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            locationError = "Couldn't get your location. Choose it on the map or retry."
                        } finally {
                            isLocationLoading = false
                        }
                    }
                }

                val locationPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    if (permissions.values.any { it }) {
                        fetchLocation()
                    } else {
                        locationError = "Location permission denied. Choose it on the map or retry."
                    }
                }

                LaunchedEffect(Unit) {
                    val fineGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val coarseGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (detectedLat != null && detectedLon != null) return@LaunchedEffect
                    if (fineGranted || coarseGranted) {
                        fetchLocation()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }

                val effectiveDescription = issueText.trim().ifBlank { issueTitle.trim() }
                val isPostEnabled = issueTitle.trim().length in 3..100 &&
                    effectiveDescription.length in 5..500 &&
                    !isPosting &&
                    (capturedPhotoFile?.exists() == true || pickedGalleryUri != null)

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "New report",
                                    fontFamily = GoogleSans,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            },
                            navigationIcon = {
                                Surface(
                                    onClick = {
                                        if (!isPosting) {
                                            if (startedFromGallery) {
                                                onBack()
                                            } else {
                                                isPhotoCaptured = false
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .padding(start = Spacing.space3)
                                        .size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                            contentDescription = stringResource(R.string.camera_back_desc),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (issueTitle.isNotBlank() || issueText.isNotBlank() || capturedPhotoPath != null || pickedGalleryPath != null) {
                                    TextButton(
                                        onClick = { confirmingDraftDiscard = true },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier.padding(end = Spacing.space1)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.camera_discard_short),
                                            fontFamily = GoogleSans,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        Surface(
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = Spacing.space4,
                                        end = Spacing.space4,
                                        top = Spacing.space2,
                                        bottom = Spacing.space3 + bottomBarPadding
                                    )
                            ) {
                                Button(
                                    onClick = {
                                        val title = issueTitle.trim()
                                        val desc = effectiveDescription
                                        val cat = selectedCategory
                                        val locName = currentLocationText.ifBlank { mapLocationLabel }
                                        val subLoc = subLocationText
                                        val lat = detectedLat ?: 12.9716
                                        val lon = detectedLon ?: 77.5946
                                        val photoFile = capturedPhotoFile
                                        val galleryUri = pickedGalleryUri

                                        scope.launch {
                                            // Copy photo off the main thread; only clear draft after submission succeeds
                                            val permanentPhotoFile = if (photoFile != null && photoFile.exists()) {
                                                withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        val permanentDir = File(context.filesDir, "issue_photos").apply { mkdirs() }
                                                        val target = File(permanentDir, "issue_${System.currentTimeMillis()}.jpg")
                                                        photoFile.copyTo(target, overwrite = true)
                                                        target
                                                    }.getOrNull() ?: photoFile
                                                }
                                            } else {
                                                null
                                            }

                                            onPostIssue(
                                                title,
                                                desc,
                                                cat,
                                                locName,
                                                subLoc,
                                                lat,
                                                lon,
                                                permanentPhotoFile ?: photoFile,
                                                galleryUri,
                                                ::resetCameraScreenState
                                            )
                                        }
                                    },
                                    enabled = isPostEnabled,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    if (isPosting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(Spacing.space2))
                                        Text(
                                            text = stringResource(R.string.camera_submitting),
                                            fontFamily = GoogleSans,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    } else {
                                        Text(
                                            text = "Submit report",
                                            fontFamily = GoogleSans,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding()
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Spacing.space4),
                        verticalArrangement = Arrangement.spacedBy(Spacing.space4)
                    ) {
                        // 1. Photo Preview with docked Change / Retake pill
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                capturedPhotoFile != null -> {
                                    AsyncImage(
                                        model = capturedPhotoFile,
                                        contentDescription = stringResource(R.string.camera_captured_photo_desc),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                pickedGalleryUri != null -> {
                                    AsyncImage(
                                        model = pickedGalleryUri,
                                        contentDescription = stringResource(R.string.camera_selected_photo_desc),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    )
                                }
                            }

                            val isGalleryPhoto = startedFromGallery && pickedGalleryUri != null
                            Surface(
                                onClick = {
                                    if (!isPosting) {
                                        if (isGalleryPhoto) {
                                            galleryPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        } else {
                                            val oldDraft = capturedPhotoFile?.takeIf { it.parentFile?.name == "drafts" }
                                            capturedPhotoPath = null
                                            pickedGalleryPath = null
                                            startedFromGallery = false
                                            isPhotoCaptured = false
                                            if (oldDraft != null) {
                                                scope.launch(Dispatchers.IO) { oldDraft.delete() }
                                            }
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isGalleryPhoto) {
                                            Icons.Rounded.PhotoLibrary
                                        } else {
                                            Icons.Outlined.PhotoCamera
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isGalleryPhoto) "Change" else stringResource(R.string.camera_retake),
                                        fontFamily = GoogleSans,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // 2. Details (Borderless tonal Title + Description fields)
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Details",
                                    fontFamily = GoogleSans,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val titleTrimLen = issueTitle.trim().length
                                Text(
                                    text = when {
                                        titleTrimLen in 1..2 -> "Min 3 chars"
                                        titleTrimLen in 3..4 && issueText.trim().isEmpty() -> "Add description"
                                        else -> "${issueTitle.length}/100"
                                    },
                                    fontFamily = GoogleSans,
                                    style = ExpressiveTextStyles.dataSmall,
                                    color = if (titleTrimLen in 1..2) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            OutlinedTextField(
                                value = issueTitle,
                                onValueChange = { if (it.length <= 100) issueTitle = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.camera_title_label),
                                        fontFamily = GoogleSans,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = GoogleSans),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            )

                            OutlinedTextField(
                                value = issueText,
                                onValueChange = { if (it.length <= 500) issueText = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.camera_description_label),
                                        fontFamily = GoogleSans,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                minLines = 3,
                                maxLines = 7,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = GoogleSans),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "${issueText.length}/500",
                                    fontFamily = GoogleSans,
                                    style = ExpressiveTextStyles.dataSmall,
                                    color = if (issueText.length >= 450) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        // 3. Category (Borderless M3 pill chips)
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                            Text(
                                text = "Category",
                                fontFamily = GoogleSans,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.space2)
                            ) {
                                categories.forEach { cat ->
                                    val isSelected = cat.equals(selectedCategory, ignoreCase = true)
                                    val chipBg by animateColorAsState(
                                        targetValue = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        label = "categoryChipBg"
                                    )
                                    val chipContent by animateColorAsState(
                                        targetValue = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        label = "categoryChipContent"
                                    )
                                    Surface(
                                        onClick = { selectedCategory = cat },
                                        shape = CircleShape,
                                        color = chipBg,
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = null,
                                                    tint = chipContent,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = cat,
                                                fontFamily = GoogleSans,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = chipContent
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Unified Borderless Location Card (Map Preview + Docked Editable Address)
                        val pinLatLng = remember(detectedLat, detectedLon) {
                            LatLng(detectedLat ?: 12.9716, detectedLon ?: 77.5946)
                        }
                        val minimapCameraState = rememberCameraPositionState {
                            position = CameraPosition.fromLatLngZoom(pinLatLng, 15f)
                        }
                        LaunchedEffect(pinLatLng) {
                            minimapCameraState.position = CameraPosition.fromLatLngZoom(pinLatLng, 15f)
                        }

                        val minimapUiSettings = remember {
                            MapUiSettings(
                                zoomControlsEnabled = false,
                                scrollGesturesEnabled = false,
                                zoomGesturesEnabled = false,
                                tiltGesturesEnabled = false,
                                rotationGesturesEnabled = false,
                                mapToolbarEnabled = false,
                                myLocationButtonEnabled = false
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                            Text(
                                text = "Location",
                                fontFamily = GoogleSans,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(172.dp)
                                            .clickable { onRequestPickLocationOnMap() }
                                    ) {
                                        val reportLocationLabel = stringResource(R.string.camera_location_label)
                                        GoogleMap(
                                            modifier = Modifier.fillMaxSize(),
                                            cameraPositionState = minimapCameraState,
                                            uiSettings = minimapUiSettings,
                                            onMapClick = { onRequestPickLocationOnMap() }
                                        ) {
                                            Marker(
                                                state = rememberUpdatedMarkerState(position = pinLatLng),
                                                title = reportLocationLabel
                                            )
                                        }

                                        // Borderless tonal Pick on map pill
                                        Surface(
                                            onClick = { onRequestPickLocationOnMap() },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Map,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.camera_pick_on_map),
                                                    fontFamily = GoogleSans,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }

                                    // Docked borderless editable address field
                                    OutlinedTextField(
                                        value = currentLocationText,
                                        onValueChange = { currentLocationText = it },
                                        placeholder = {
                                            Text(
                                                text = stringResource(R.string.camera_address_label),
                                                fontFamily = GoogleSans,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        singleLine = false,
                                        maxLines = 3,
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Place,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        },
                                        trailingIcon = if (isLocationLoading) {
                                            {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.Transparent,
                                            unfocusedBorderColor = Color.Transparent,
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent
                                        ),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = GoogleSans)
                                    )

                                    if (locationError != null) {
                                        Text(
                                            text = locationError!!,
                                            fontFamily = GoogleSans,
                                            style = ExpressiveTextStyles.dataSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, bottom = 12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(Spacing.space4))
                    }
                }
            }
        }
    }
}
