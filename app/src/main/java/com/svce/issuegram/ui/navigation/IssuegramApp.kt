package com.svce.issuegram.ui.navigation

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.svce.issuegram.IssuegramApplication
import com.svce.issuegram.R
import com.svce.issuegram.di.ViewModelFactory
import com.svce.issuegram.ui.admin.AdminManagementBottomSheet
import com.svce.issuegram.ui.admin.AdminViewModel
import com.svce.issuegram.ui.camera.CameraReportViewModel
import com.svce.issuegram.ui.camera.PixelCameraScreen
import com.svce.issuegram.ui.components.EmptyState
import com.svce.issuegram.ui.feed.FeedViewModel
import com.svce.issuegram.ui.map.CivicMapScreen
import com.svce.issuegram.ui.map.CivicMapViewModel
import com.svce.issuegram.ui.motion.ExpressiveHaptic
import com.svce.issuegram.ui.motion.rememberHaptics
import com.svce.issuegram.ui.motion.rememberReducedMotion
import com.svce.issuegram.ui.motion.statePulse
import com.svce.issuegram.ui.profile.ProfileScreen
import com.svce.issuegram.ui.profile.ProfileViewModel
import com.svce.issuegram.ui.screens.AlertsScreen
import com.svce.issuegram.ui.screens.AlertsViewModel
import com.svce.issuegram.ui.screens.FeedScreenV6
import com.svce.issuegram.ui.screens.IssueDetailScreen
import com.svce.issuegram.ui.screens.IssueDetailViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private enum class TopLevelDestination(
    val key: NavKey,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    Feed(FeedKey, R.string.tab_feed, Icons.Outlined.Home, Icons.Rounded.Home),
    Map(MapKey, R.string.tab_map, Icons.Outlined.Map, Icons.Rounded.Map)
}

private val TopLevelRoutes: Set<NavKey> = setOf(FeedKey, MapKey)
private const val OWNER_ADMIN_PANEL_UID = "2Ww4B6wIbcW3642LjCwJ9S27Z7I3"

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3AdaptiveApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun IssuegramApp(
    initialTicketId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val navigationState = rememberNavigationState(
        startRoute = FeedKey,
        topLevelRoutes = TopLevelRoutes
    )
    val navigator = remember(navigationState) { Navigator(navigationState) }
    val currentKey = navigationState.currentKey
    val haptic = rememberHaptics()

    var showAdminBottomSheet by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var mapFocusLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var mapFocusLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var mapFocusRequestId by rememberSaveable { mutableIntStateOf(0) }
    var pickedCameraLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedCameraLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedCameraRequestId by rememberSaveable { mutableIntStateOf(0) }
    var pendingGalleryUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingGalleryRequestId by rememberSaveable { mutableIntStateOf(0) }
    var feedScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var isTabSwitchTransition by remember { mutableStateOf(false) }

    val mapInitialCenter = remember(mapFocusLat, mapFocusLon) {
        val lat = mapFocusLat
        val lon = mapFocusLon
        if (lat != null && lon != null) LatLng(lat, lon) else null
    }
    val pickedCameraLocation = remember(pickedCameraLat, pickedCameraLon) {
        val lat = pickedCameraLat
        val lon = pickedCameraLon
        if (lat != null && lon != null) LatLng(lat, lon) else null
    }

    val context = LocalContext.current
    val appContainer = remember(context) {
        (context.applicationContext as IssuegramApplication).appContainer
    }
    val viewModelFactory = remember(appContainer) {
        ViewModelFactory(appContainer)
    }
    val currentUserDomain by appContainer.observeCurrentUserUseCase().collectAsState(initial = null)
    val activeUid = currentUserDomain?.id?.takeIf { it.isNotBlank() } ?: Firebase.auth.currentUser?.uid
    val canOpenAdminPanel = activeUid == OWNER_ADMIN_PANEL_UID

    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val paneDirective = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo)
            .copy(horizontalPartitionSpacerSize = 0.dp)
    }
    val isMultiPane = paneDirective.maxHorizontalPartitions > 1
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(directive = paneDirective)

    fun navigateToTab(key: NavKey) {
        fabMenuExpanded = false
        isTabSwitchTransition = navigationState.topLevelRoute != key
        val alreadyAtRoot = navigator.selectTab(key)
        if (alreadyAtRoot && key == FeedKey) {
            feedScrollToTopTrigger++
        }
    }

    fun openCameraReport(pickedUri: String? = null) {
        fabMenuExpanded = false
        if (!pickedUri.isNullOrBlank()) {
            pendingGalleryUri = pickedUri
            pendingGalleryRequestId++
        } else {
            pendingGalleryUri = null
        }
        isTabSwitchTransition = false
        navigator.navigate(CameraKey)
    }

    val fabGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            openCameraReport(pickedUri = uri.toString())
        }
    }

    fun navigateToIssue(ticketId: String) {
        val cleanId = ticketId.removePrefix("#").trim()
        if (cleanId.isNotBlank()) {
            fabMenuExpanded = false
            isTabSwitchTransition = false
            val scope = navigationState.topLevelRoute::class.simpleName.orEmpty()
            navigator.navigate(IssueDetailKey(ticketId = cleanId, tabScope = scope))
        }
    }

    fun openMapAt(location: LatLng) {
        fabMenuExpanded = false
        mapFocusLat = location.latitude
        mapFocusLon = location.longitude
        mapFocusRequestId++
        isTabSwitchTransition = true
        navigator.navigateToRoot(MapKey)
    }

    fun handleBack() {
        if (fabMenuExpanded) {
            fabMenuExpanded = false
            return
        }
        isTabSwitchTransition = navigationState.isOnTopLevelRoot
        navigator.goBack()
    }

    LaunchedEffect(initialTicketId) {
        val cleanId = initialTicketId?.removePrefix("#")?.takeIf { it.isNotBlank() }
        if (cleanId != null) {
            fabMenuExpanded = false
            showAdminBottomSheet = false
            isTabSwitchTransition = false
            navigator.navigateToRoot(FeedKey)
            navigateToIssue(cleanId)
            onDeepLinkConsumed()
        }
    }

    val isSecondaryRoute = currentKey != null && currentKey !in TopLevelRoutes
    val feedStack = navigationState.backStacks[FeedKey]
    val isFeedDetailSideBySide = isMultiPane &&
        navigationState.topLevelRoute == FeedKey &&
        feedStack != null &&
        feedStack.size == 2 &&
        feedStack.first() == FeedKey &&
        feedStack.last() is IssueDetailKey
    val canUseListDetail = navigationState.topLevelRoute == FeedKey &&
        feedStack?.none { it is NotificationsKey || it is ProfileKey || it is CameraKey || it is MapPickerKey } == true
    val shouldShowFloatingDock = !isSecondaryRoute || isFeedDetailSideBySide

    LaunchedEffect(currentKey, shouldShowFloatingDock) {
        if (!shouldShowFloatingDock) {
            fabMenuExpanded = false
        }
    }

    val fabMenuBackState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = fabMenuBackState,
        isBackEnabled = fabMenuExpanded,
        onBackCompleted = { fabMenuExpanded = false }
    )

    val navBarInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = if (shouldShowFloatingDock) {
        navBarInsetPadding + 88.dp
    } else {
        navBarInsetPadding
    }
    val adminUnlockedMsg = stringResource(R.string.admin_panel_unlocked)

    val entryProvider = entryProvider<NavKey> {
        entry<FeedKey>(
            metadata = ListDetailSceneStrategy.listPane(
                detailPlaceholder = {
                    EmptyState(
                        icon = Icons.Outlined.Description,
                        title = stringResource(R.string.detail_placeholder_title),
                        body = stringResource(R.string.detail_placeholder_body)
                    )
                }
            )
        ) {
            val feedViewModel: FeedViewModel = viewModel(factory = viewModelFactory)
            FeedScreenV6(
                viewModel = feedViewModel,
                scrollToTopTrigger = feedScrollToTopTrigger,
                onIssueClick = { ticketId -> navigateToIssue(ticketId) },
                onAlertsClick = {
                    fabMenuExpanded = false
                    isTabSwitchTransition = false
                    navigator.navigate(NotificationsKey)
                },
                onProfileClick = {
                    fabMenuExpanded = false
                    isTabSwitchTransition = false
                    navigator.navigate(ProfileKey)
                },
                bottomBarPadding = contentBottomPadding
            )
        }
        entry<MapKey> {
            val mapViewModel: CivicMapViewModel = viewModel(factory = viewModelFactory)
            val civicIssues by mapViewModel.issues.collectAsState()
            CivicMapScreen(
                issues = civicIssues,
                initialCenter = mapInitialCenter,
                focusRequestId = mapFocusRequestId,
                onFocusConsumed = {
                    mapFocusLat = null
                    mapFocusLon = null
                },
                isPickingLocation = false,
                bottomBarPadding = contentBottomPadding,
                onOpenIssue = { issue -> navigateToIssue(issue.ticketCode) }
            )
        }
        entry<MapPickerKey> {
            val mapViewModel: CivicMapViewModel = viewModel(factory = viewModelFactory)
            val civicIssues by mapViewModel.issues.collectAsState()
            CivicMapScreen(
                issues = civicIssues,
                isPickingLocation = true,
                initialPickLocation = pickedCameraLocation,
                onLocationPicked = { lat, lon ->
                    pickedCameraLat = lat
                    pickedCameraLon = lon
                    pickedCameraRequestId++
                    isTabSwitchTransition = false
                    navigator.goBack()
                },
                onCancelPickLocation = {
                    isTabSwitchTransition = false
                    navigator.goBack()
                },
                bottomBarPadding = navBarInsetPadding,
                onOpenIssue = {}
            )
        }
        entry<CameraKey> {
            val cameraViewModel: CameraReportViewModel = viewModel(factory = viewModelFactory)
            val isPosting by cameraViewModel.isPosting.collectAsState()
            PixelCameraScreen(
                bottomBarPadding = navBarInsetPadding,
                isPosting = isPosting,
                initialPickedUri = pendingGalleryUri,
                initialPickedRequestId = pendingGalleryRequestId,
                onConsumeInitialPickedUri = { pendingGalleryUri = null },
                onBack = { handleBack() },
                pickedLatitude = pickedCameraLocation?.latitude,
                pickedLongitude = pickedCameraLocation?.longitude,
                pickedLocationRequestId = pickedCameraRequestId,
                onClearPickedLocation = {
                    pickedCameraLat = null
                    pickedCameraLon = null
                },
                onRequestPickLocationOnMap = {
                    isTabSwitchTransition = false
                    navigator.navigate(MapPickerKey)
                },
                onPostIssue = { title, description, category, locationName, _, lat, lon, capturedFile, pickedUri, onPosted ->
                    val photoUri = pickedUri?.toString() ?: capturedFile?.let { Uri.fromFile(it).toString() }
                    cameraViewModel.submitIssue(
                        title = title,
                        description = description,
                        categoryName = category,
                        locationName = locationName,
                        photoUri = photoUri,
                        latitude = lat,
                        longitude = lon,
                        onSuccess = {
                            pickedCameraLat = null
                            pickedCameraLon = null
                            pendingGalleryUri = null
                            onPosted()
                            isTabSwitchTransition = true
                            navigator.navigateToRoot(FeedKey)
                        },
                        onError = { message ->
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            )
        }
        entry<NotificationsKey> {
            val alertsViewModel: AlertsViewModel = viewModel(factory = viewModelFactory)
            AlertsScreen(
                viewModel = alertsViewModel,
                bottomBarPadding = navBarInsetPadding,
                onBack = { handleBack() },
                onIssueClick = { ticketId -> navigateToIssue(ticketId) }
            )
        }
        entry<ProfileKey> {
            val profileViewModel: ProfileViewModel = viewModel(factory = viewModelFactory)
            ProfileScreen(
                viewModel = profileViewModel,
                bottomBarPadding = navBarInsetPadding,
                onBack = { handleBack() },
                onOpenIssue = { issue -> navigateToIssue(issue.ticketCode) },
                onCreate = { openCameraReport() },
                canOpenAdminPanel = canOpenAdminPanel,
                onOpenAdminPanel = { showAdminBottomSheet = true },
                onSignOut = { profileViewModel.signOut() }
            )
        }
        entry<IssueDetailKey>(
            metadata = ListDetailSceneStrategy.detailPane()
        ) { key ->
            val detailFactory = remember(appContainer, key.ticketId) {
                ViewModelFactory(appContainer, initialTicketId = key.ticketId)
            }
            val detailViewModel: IssueDetailViewModel = viewModel(
                key = "${key.tabScope}_${key.ticketId}",
                factory = detailFactory
            )
            IssueDetailScreen(
                ticketId = key.ticketId,
                viewModel = detailViewModel,
                showBackButton = !isFeedDetailSideBySide,
                onBack = { handleBack() },
                onOpenFullMap = { location -> openMapAt(location) }
            )
        }
    }

    val reducedMotion = rememberReducedMotion()
    val spatialIntOffset = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effectsFloat = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        NavDisplay(
            entries = navigationState.toDecoratedEntries(entryProvider),
            onBack = { handleBack() },
            sceneStrategies = if (canUseListDetail) listOf(listDetailStrategy) else emptyList(),
            transitionSpec = {
                if (reducedMotion || isTabSwitchTransition) {
                    fadeIn(effectsFloat) togetherWith fadeOut(effectsFloat)
                } else {
                    (slideInHorizontally(spatialIntOffset) { it / 8 } + fadeIn(effectsFloat)) togetherWith
                        (scaleOut(targetScale = 0.96f, animationSpec = tween(220)) + fadeOut(effectsFloat))
                }
            },
            popTransitionSpec = {
                if (reducedMotion || isTabSwitchTransition) {
                    fadeIn(effectsFloat) togetherWith fadeOut(effectsFloat)
                } else {
                    (scaleIn(initialScale = 0.96f, animationSpec = tween(220)) + fadeIn(effectsFloat)) togetherWith
                        (slideOutHorizontally(spatialIntOffset) { it / 6 } + fadeOut(effectsFloat))
                }
            },
            predictivePopTransitionSpec = {
                if (reducedMotion || navigationState.isOnTopLevelRoot) {
                    fadeIn(effectsFloat) togetherWith fadeOut(effectsFloat)
                } else {
                    (scaleIn(initialScale = 0.95f, animationSpec = tween(220)) + fadeIn(effectsFloat)) togetherWith
                        (slideOutHorizontally(spatialIntOffset) { it / 5 } + fadeOut(effectsFloat))
                }
            }
        )

        // Subtle tap-to-dismiss scrim when FAB menu is expanded
        AnimatedVisibility(
            visible = shouldShowFloatingDock && fabMenuExpanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { fabMenuExpanded = false }
                    )
            )
        }

        // Material 3 Expressive Floating Pill Bar + Companion FAB Menu
        AnimatedVisibility(
            visible = shouldShowFloatingDock,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            FloatingNavigationDock(
                activeRoute = navigationState.topLevelRoute,
                canOpenAdminPanel = canOpenAdminPanel,
                adminUnlockedMsg = adminUnlockedMsg,
                fabExpanded = fabMenuExpanded,
                onSelectTab = { navigateToTab(it) },
                onOpenAdminPanel = {
                    fabMenuExpanded = false
                    showAdminBottomSheet = true
                    Toast.makeText(context, adminUnlockedMsg, Toast.LENGTH_SHORT).show()
                },
                onToggleFabMenu = {
                    haptic(if (fabMenuExpanded) ExpressiveHaptic.Tick else ExpressiveHaptic.Confirm)
                    fabMenuExpanded = !fabMenuExpanded
                },
                onTakePhoto = {
                    haptic(ExpressiveHaptic.Confirm)
                    openCameraReport()
                },
                onPickFromGallery = {
                    haptic(ExpressiveHaptic.Confirm)
                    fabMenuExpanded = false
                    fabGalleryPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        }
    }

    if (showAdminBottomSheet && canOpenAdminPanel) {
        val adminSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val adminViewModel: AdminViewModel = viewModel(factory = viewModelFactory)
        AdminManagementBottomSheet(
            viewModel = adminViewModel,
            onDismissRequest = { showAdminBottomSheet = false },
            sheetState = adminSheetState,
            currentUid = activeUid
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingNavigationDock(
    activeRoute: NavKey,
    canOpenAdminPanel: Boolean,
    adminUnlockedMsg: String,
    fabExpanded: Boolean,
    onSelectTab: (NavKey) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onToggleFabMenu: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Expandable FAB Menu pills (Camera / Gallery)
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(tween(180)) +
                scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(1f, 1f),
                    animationSpec = tween(200)
                ) +
                expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(140)) +
                scaleOut(
                    targetScale = 0.9f,
                    transformOrigin = TransformOrigin(1f, 1f),
                    animationSpec = tween(140)
                ) +
                shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FabMenuOptionPill(
                    icon = Icons.Outlined.PhotoLibrary,
                    label = "From gallery",
                    onClick = onPickFromGallery
                )
                FabMenuOptionPill(
                    icon = Icons.Outlined.PhotoCamera,
                    label = "Take photo",
                    onClick = onTakePhoto
                )
            }
        }

        // Bottom Floating Pill (Feed | Map) + Companion Toggle FAB
        val density = LocalDensity.current
        val reducedMotion = rememberReducedMotion()
        val haptic = rememberHaptics()
        val pillSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val dpSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()

        val tabBounds = remember { mutableStateMapOf<NavKey, Pair<Float, Float>>() }
        val activeBounds = tabBounds[activeRoute]
        val indicatorOffsetPx = remember { Animatable(0f) }
        val indicatorWidthPx = remember { Animatable(0f) }
        var hasSnappedIndicator by remember { mutableStateOf(false) }

        LaunchedEffect(activeRoute, activeBounds, reducedMotion) {
            val (targetX, targetWidth) = activeBounds ?: return@LaunchedEffect
            if (!hasSnappedIndicator || reducedMotion) {
                indicatorOffsetPx.snapTo(targetX)
                indicatorWidthPx.snapTo(targetWidth)
                hasSnappedIndicator = true
            } else {
                launch { indicatorOffsetPx.animateTo(targetX, animationSpec = pillSpatialSpec) }
                launch { indicatorWidthPx.animateTo(targetWidth, animationSpec = pillSpatialSpec) }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.height(58.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Sliding spring active pill indicator behind tab labels (50-tone separation in Light & Dark)
                    if (indicatorWidthPx.value > 0f) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(indicatorOffsetPx.value.roundToInt(), 0) }
                                .width(with(density) { indicatorWidthPx.value.toDp() })
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = activeRoute == destination.key
                            val pillContent by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "dockTabContent"
                            )
                            val longPressModifier = if (destination == TopLevelDestination.Feed && canOpenAdminPanel) {
                                Modifier.pointerInput(canOpenAdminPanel, adminUnlockedMsg) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        var endedBeforeTimeout = false
                                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                            waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                            endedBeforeTimeout = true
                                        }
                                        if (!endedBeforeTimeout) {
                                            onOpenAdminPanel()
                                            waitForUpOrCancellation(pass = PointerEventPass.Initial)?.consume()
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }

                            Row(
                                modifier = longPressModifier
                                    .onGloballyPositioned { coords ->
                                        val x = coords.positionInParent().x
                                        val w = coords.size.width.toFloat()
                                        if (w > 0f && tabBounds[destination.key] != (x to w)) {
                                            tabBounds[destination.key] = x to w
                                        }
                                    }
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.Tab,
                                        onClick = {
                                            haptic(ExpressiveHaptic.Tick)
                                            onSelectTab(destination.key)
                                        }
                                    )
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                                    contentDescription = null,
                                    tint = pillContent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .statePulse(selected, squash = 0.84f)
                                )
                                Text(
                                    text = stringResource(destination.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = pillContent
                                )
                            }
                        }
                    }
                }
            }

            // Expressive Toggle FAB (+ morphs smoothly to × and CircleShape with spring physics)
            val fabCorner by animateDpAsState(
                targetValue = if (fabExpanded) 29.dp else 20.dp,
                animationSpec = dpSpatialSpec,
                label = "fabCorner"
            )
            val fabBg by animateColorAsState(
                targetValue = if (fabExpanded) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "fabBg"
            )
            val fabTint by animateColorAsState(
                targetValue = if (fabExpanded) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "fabTint"
            )
            val fabRotation by animateFloatAsState(
                targetValue = if (fabExpanded) 45f else 0f,
                animationSpec = pillSpatialSpec,
                label = "fabRotation"
            )

            Surface(
                onClick = onToggleFabMenu,
                shape = RoundedCornerShape(fabCorner),
                color = fabBg,
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(
                            if (fabExpanded) R.string.btn_close else R.string.tab_create
                        ),
                        tint = fabTint,
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer { rotationZ = fabRotation }
                    )
                }
            }
        }
    }
}

@Composable
private fun FabMenuOptionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
