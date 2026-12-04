package com.svce.issuegram.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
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
import com.svce.issuegram.ui.motion.rememberReducedMotion
import com.svce.issuegram.ui.motion.statePulse
import com.svce.issuegram.ui.profile.ProfileScreen
import com.svce.issuegram.ui.profile.ProfileViewModel
import com.svce.issuegram.ui.screens.AlertsScreen
import com.svce.issuegram.ui.screens.AlertsViewModel
import com.svce.issuegram.ui.screens.FeedScreenV6
import com.svce.issuegram.ui.screens.IssueDetailScreen
import com.svce.issuegram.ui.screens.IssueDetailViewModel

private enum class TopLevelDestination(
    val key: NavKey,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    Feed(FeedKey, R.string.tab_feed, Icons.Outlined.Home, Icons.Rounded.Home),
    Map(MapKey, R.string.tab_map, Icons.Outlined.Map, Icons.Rounded.Map),
    Camera(CameraKey, R.string.tab_create, Icons.Outlined.PhotoCamera, Icons.Rounded.PhotoCamera)
}

private val TopLevelRoutes: Set<NavKey> = setOf(FeedKey, MapKey, CameraKey)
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

    var showAdminBottomSheet by remember { mutableStateOf(false) }
    var mapFocusLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var mapFocusLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var mapFocusRequestId by rememberSaveable { mutableIntStateOf(0) }
    var isPickingLocationOnMap by rememberSaveable { mutableStateOf(false) }
    var pickedCameraLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedCameraLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var pickedCameraRequestId by rememberSaveable { mutableIntStateOf(0) }
    var isCameraReviewingDraft by rememberSaveable { mutableStateOf(false) }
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
        if (key != MapKey) {
            isPickingLocationOnMap = false
        }
        isTabSwitchTransition = navigationState.topLevelRoute != key
        val alreadyAtRoot = navigator.selectTab(key)
        if (alreadyAtRoot && key == FeedKey) {
            feedScrollToTopTrigger++
        }
    }

    fun navigateToIssue(ticketId: String) {
        val cleanId = ticketId.removePrefix("#").trim()
        if (cleanId.isNotBlank()) {
            isTabSwitchTransition = false
            val scope = navigationState.topLevelRoute::class.simpleName.orEmpty()
            navigator.navigate(IssueDetailKey(ticketId = cleanId, tabScope = scope))
        }
    }

    fun openMapAt(location: LatLng) {
        isPickingLocationOnMap = false
        mapFocusLat = location.latitude
        mapFocusLon = location.longitude
        mapFocusRequestId++
        isTabSwitchTransition = true
        navigator.navigateToRoot(MapKey)
    }

    fun handleBack() {
        if (isPickingLocationOnMap) {
            isPickingLocationOnMap = false
            isCameraReviewingDraft = true
            isTabSwitchTransition = true
            navigator.navigateToRoot(CameraKey)
        } else {
            isTabSwitchTransition = navigationState.isOnTopLevelRoot
            navigator.goBack()
        }
    }

    LaunchedEffect(initialTicketId) {
        val cleanId = initialTicketId?.removePrefix("#")?.takeIf { it.isNotBlank() }
        if (cleanId != null) {
            isPickingLocationOnMap = false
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
        feedStack?.none { it is NotificationsKey || it is ProfileKey } == true
    val shouldShowNavBar = !isPickingLocationOnMap &&
        !(currentKey == CameraKey && isCameraReviewingDraft) &&
        (!isSecondaryRoute || isFeedDetailSideBySide)
    val navSuiteState = rememberNavigationSuiteScaffoldState()
    LaunchedEffect(shouldShowNavBar) {
        if (shouldShowNavBar) {
            navSuiteState.show()
        } else {
            navSuiteState.hide()
        }
    }

    val navBarInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentBottomPadding = if (!isMultiPane && shouldShowNavBar) 0.dp else navBarInsetPadding
    val adminUnlockedMsg = stringResource(R.string.admin_panel_unlocked)

    NavigationSuiteScaffold(
        modifier = Modifier.fillMaxSize(),
        state = navSuiteState,
        containerColor = MaterialTheme.colorScheme.surface,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            navigationRailContainerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val selected = navigationState.topLevelRoute == destination.key
                val isFeedTab = destination == TopLevelDestination.Feed
                val itemModifier = if (isFeedTab && canOpenAdminPanel) {
                    Modifier.pointerInput(canOpenAdminPanel, adminUnlockedMsg) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var endedBeforeTimeout = false
                            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                                endedBeforeTimeout = true
                            }
                            if (!endedBeforeTimeout) {
                                showAdminBottomSheet = true
                                Toast.makeText(context, adminUnlockedMsg, Toast.LENGTH_SHORT).show()
                                waitForUpOrCancellation(pass = PointerEventPass.Initial)?.consume()
                            }
                        }
                    }
                } else {
                    Modifier
                }
                item(
                    selected = selected,
                    onClick = { navigateToTab(destination.key) },
                    modifier = itemModifier,
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.icon,
                            contentDescription = null,
                            modifier = Modifier.statePulse(selected, squash = 0.86f)
                        )
                    },
                    label = { Text(text = stringResource(destination.labelRes)) }
                )
            }
        }
    ) {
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
                        isTabSwitchTransition = false
                        navigator.navigate(NotificationsKey)
                    },
                    onProfileClick = {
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
                    isPickingLocation = isPickingLocationOnMap,
                    initialPickLocation = pickedCameraLocation,
                    onLocationPicked = { lat, lon ->
                        pickedCameraLat = lat
                        pickedCameraLon = lon
                        pickedCameraRequestId++
                        isPickingLocationOnMap = false
                        isCameraReviewingDraft = true
                        isTabSwitchTransition = true
                        navigator.navigateToRoot(CameraKey)
                    },
                    onCancelPickLocation = {
                        isPickingLocationOnMap = false
                        isCameraReviewingDraft = true
                        isTabSwitchTransition = true
                        navigator.navigateToRoot(CameraKey)
                    },
                    bottomBarPadding = contentBottomPadding,
                    onOpenIssue = { issue -> navigateToIssue(issue.ticketCode) }
                )
            }
            entry<CameraKey> {
                val cameraViewModel: CameraReportViewModel = viewModel(factory = viewModelFactory)
                val isPosting by cameraViewModel.isPosting.collectAsState()
                PixelCameraScreen(
                    bottomBarPadding = contentBottomPadding,
                    isPosting = isPosting,
                    pickedLatitude = pickedCameraLocation?.latitude,
                    pickedLongitude = pickedCameraLocation?.longitude,
                    pickedLocationRequestId = pickedCameraRequestId,
                    onCaptureStageChanged = { reviewing ->
                        isCameraReviewingDraft = reviewing
                    },
                    onClearPickedLocation = {
                        pickedCameraLat = null
                        pickedCameraLon = null
                    },
                    onRequestPickLocationOnMap = {
                        isPickingLocationOnMap = true
                        isTabSwitchTransition = true
                        navigator.navigateToRoot(MapKey)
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
                                isCameraReviewingDraft = false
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
                    bottomBarPadding = contentBottomPadding,
                    onBack = { handleBack() },
                    onIssueClick = { ticketId -> navigateToIssue(ticketId) }
                )
            }
            entry<ProfileKey> {
                val profileViewModel: ProfileViewModel = viewModel(factory = viewModelFactory)
                ProfileScreen(
                    viewModel = profileViewModel,
                    bottomBarPadding = contentBottomPadding,
                    onBack = { handleBack() },
                    onOpenIssue = { issue -> navigateToIssue(issue.ticketCode) },
                    onCreate = {
                        isTabSwitchTransition = true
                        navigator.navigateToRoot(CameraKey)
                    },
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

        Box(modifier = Modifier.fillMaxSize()) {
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
