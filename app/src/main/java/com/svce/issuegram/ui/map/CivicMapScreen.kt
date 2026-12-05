package com.svce.issuegram.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.svce.issuegram.R
import com.svce.issuegram.data.location.currentDeviceLocation
import com.svce.issuegram.data.location.getLastKnownLocation
import com.svce.issuegram.data.model.CivicIssueDto
import com.svce.issuegram.domain.displayTime
import com.svce.issuegram.ui.components.IssuegramMediaImage
import com.svce.issuegram.ui.components.StatusBarIconContrast
import com.svce.issuegram.ui.components.StatusBarProtection
import com.svce.issuegram.ui.theme.Expressive
import kotlinx.coroutines.launch

@Immutable
data class CivicIssuePin(
    val id: String,
    val ticketCode: String,
    val status: String,
    val title: String,
    val locationName: String,
    val position: LatLng,
    val isResolved: Boolean,
    val category: String,
    val timestamp: String,
    val photoUrl: String? = null
)

private fun CivicIssueDto.stablePinKey(): String = ticketCode.ifBlank { id.toString() }

@Composable
fun CivicMapScreen(
    modifier: Modifier = Modifier,
    issues: List<CivicIssueDto> = emptyList(),
    onOpenIssue: (CivicIssueDto) -> Unit = {},
    isPickingLocation: Boolean = false,
    initialPickLocation: LatLng? = null,
    initialCenter: LatLng? = null,
    focusRequestId: Int = 0,
    onFocusConsumed: () -> Unit = {},
    onLocationPicked: (Double, Double) -> Unit = { _, _ -> },
    onCancelPickLocation: () -> Unit = {},
    bottomBarPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var pickedLatLng by remember(initialPickLocation, isPickingLocation) {
        mutableStateOf(initialPickLocation)
    }

    val displayIssues = issues
    val initialLastKnown = remember(hasLocationPermission) {
        if (hasLocationPermission) getLastKnownLocation(context) else null
    }

    val defaultCenter = remember(displayIssues, initialCenter, initialLastKnown) {
        when {
            initialCenter != null -> initialCenter
            displayIssues.isNotEmpty() -> LatLng(displayIssues.first().latitude, displayIssues.first().longitude)
            initialLastKnown != null -> LatLng(initialLastKnown.latitude, initialLastKnown.longitude)
            else -> LatLng(13.0827, 80.2707)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        val startCenter =
            initialPickLocation ?: initialCenter ?: initialLastKnown?.let { LatLng(it.latitude, it.longitude) } ?: defaultCenter
        val startZoom = if (initialPickLocation != null || initialCenter != null || initialLastKnown != null) 15f else 12.5f
        position = CameraPosition.fromLatLngZoom(startCenter, startZoom)
    }

    fun updateUserLocation(targetZoom: Float = 15.5f, animate: Boolean = true, updatePickedIfEmpty: Boolean = false) {
        if (!hasLocationPermission) return
        coroutineScope.launch {
            val lastKnown = getLastKnownLocation(context)
            if (lastKnown != null) {
                val lastLatLng = LatLng(lastKnown.latitude, lastKnown.longitude)
                userLocation = lastLatLng
                if (updatePickedIfEmpty && isPickingLocation && pickedLatLng == null) {
                    pickedLatLng = lastLatLng
                }
                if (animate) {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(lastLatLng, targetZoom), 500)
                }
            }
            val fresh = runCatching { currentDeviceLocation(context) }.getOrNull()
            if (fresh != null) {
                val freshLatLng = LatLng(fresh.latitude, fresh.longitude)
                userLocation = freshLatLng
                if (updatePickedIfEmpty && isPickingLocation && pickedLatLng == null) {
                    pickedLatLng = freshLatLng
                }
                if (animate &&
                    (lastKnown == null || freshLatLng.latitude != lastKnown.latitude || freshLatLng.longitude != lastKnown.longitude)
                ) {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(freshLatLng, targetZoom), 500)
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            updateUserLocation(targetZoom = 15.5f, animate = true, updatePickedIfEmpty = isPickingLocation)
        }
    }

    LaunchedEffect(Unit) {
        if (hasLocationPermission) {
            if (initialCenter == null && initialPickLocation == null) {
                updateUserLocation(targetZoom = 15f, animate = true, updatePickedIfEmpty = isPickingLocation)
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(initialCenter, focusRequestId) {
        if (initialCenter != null) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(initialCenter, 16f)
            )
            onFocusConsumed()
        }
    }

    var isSatelliteView by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("All") }

    val civicPins = remember(displayIssues) {
        displayIssues.map { issue ->
            CivicIssuePin(
                id = issue.stablePinKey(),
                ticketCode = issue.ticketCode,
                status = issue.status,
                title = issue.title,
                locationName = issue.locationName,
                position = LatLng(issue.latitude, issue.longitude),
                isResolved = issue.isResolved,
                category = issue.category,
                timestamp = issue.createdAt ?: "",
                photoUrl = issue.mediaUrls.firstOrNull()
            )
        }
    }
    var initiallyCentered by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(displayIssues.firstOrNull()?.stablePinKey()) {
        if (!initiallyCentered &&
            displayIssues.isNotEmpty() &&
            initialCenter == null &&
            initialPickLocation == null &&
            !hasLocationPermission &&
            userLocation == null
        ) {
            val first = displayIssues.first()
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(first.latitude, first.longitude), 13f))
            initiallyCentered = true
        }
    }

    val selectedPinId = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var clusterPins by remember { mutableStateOf<List<CivicIssuePin>>(emptyList()) }

    LaunchedEffect(isPickingLocation) {
        if (isPickingLocation) {
            selectedPinId.value = null
            clusterPins = emptyList()
        }
    }

    val inProgressCount = remember(civicPins) { civicPins.count { !it.isResolved } }
    val resolvedCount = remember(civicPins) { civicPins.count { it.isResolved } }

    val filteredIssues = remember(selectedFilter, civicPins) {
        when (selectedFilter) {
            "Active" -> civicPins.filter { !it.isResolved }
            "Resolved" -> civicPins.filter { it.isResolved }
            else -> civicPins
        }
    }

    LaunchedEffect(filteredIssues) {
        if (selectedPinId.value != null && filteredIssues.none { it.id == selectedPinId.value }) {
            selectedPinId.value = null
        }
        if (clusterPins.isNotEmpty()) {
            val latestById = filteredIssues.associateBy { it.id }
            clusterPins = clusterPins.mapNotNull { latestById[it.id] }
        }
    }

    val isCardVisible = remember(isPickingLocation, filteredIssues, selectedPinId.value) {
        !isPickingLocation && filteredIssues.any { it.id == selectedPinId.value }
    }
    val isClusterSheetVisible = !isPickingLocation && clusterPins.isNotEmpty()

    val mapBackNavState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = mapBackNavState,
        isBackEnabled = !isPickingLocation && (isCardVisible || isClusterSheetVisible),
        onBackCompleted = {
            selectedPinId.value = null
            clusterPins = emptyList()
        }
    )

    val mapProperties = remember(isSatelliteView, hasLocationPermission) {
        MapProperties(
            isMyLocationEnabled = hasLocationPermission,
            mapType = if (isSatelliteView) MapType.HYBRID else MapType.NORMAL,
            isBuildingEnabled = false,
            isIndoorEnabled = false
        )
    }

    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            compassEnabled = true,
            myLocationButtonEnabled = false,
            mapToolbarEnabled = false
        )
    }

    StatusBarIconContrast(darkTopSurface = isSatelliteView)

    Box(modifier = modifier.fillMaxSize()) {
        // Real Live Google Map
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            onMapClick = { latLng ->
                if (isPickingLocation) {
                    pickedLatLng = latLng
                } else {
                    selectedPinId.value = null
                    clusterPins = emptyList()
                }
            }
        ) {
            if (isPickingLocation && pickedLatLng != null) {
                val azureMarker = remember { BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE) }
                val currentPick = pickedLatLng!!
                val selectedLocationTitle = stringResource(R.string.map_selected_location)
                Marker(
                    state = rememberUpdatedMarkerState(position = currentPick),
                    title = selectedLocationTitle,
                    snippet = String.format(java.util.Locale.US, "%.6f, %.6f", currentPick.latitude, currentPick.longitude),
                    icon = azureMarker
                )
            }
            if (!isPickingLocation) {
                val greenMarker = remember { BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN) }
                val redMarker = remember { BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED) }
                val orangeMarker = remember { BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE) }

                val density = LocalDensity.current.density
                val activeClusterColor = MaterialTheme.colorScheme.primary.toArgb()
                val activeClusterContentColor = MaterialTheme.colorScheme.onPrimary.toArgb()
                val resolvedClusterColor = Expressive.extendedColors.positive.toArgb()
                val resolvedClusterContentColor = Expressive.extendedColors.onPositive.toArgb()
                val clusterStrokeColor = MaterialTheme.colorScheme.surface.toArgb()
                val clusterIconCache = remember(
                    activeClusterColor,
                    activeClusterContentColor,
                    resolvedClusterColor,
                    resolvedClusterContentColor,
                    clusterStrokeColor,
                    density
                ) {
                    mutableMapOf<String, BitmapDescriptor>()
                }

                val zoomBucket by remember(cameraPositionState) {
                    derivedStateOf { kotlin.math.round(cameraPositionState.position.zoom * 2f) / 2f }
                }
                val clusteredItems = remember(filteredIssues, zoomBucket) {
                    clusterCivicPins(filteredIssues, zoomBucket)
                }

                clusteredItems.forEach { item ->
                    androidx.compose.runtime.key(item.stableKey) {
                        when (item) {
                            is MapClusterItem.AreaCluster -> {
                                val badgeColor = if (item.allResolved) resolvedClusterColor else activeClusterColor
                                val badgeTextColor = if (item.allResolved) resolvedClusterContentColor else activeClusterContentColor
                                val cacheKey = "${formatClusterCount(item.count)}_${item.allResolved}"
                                val clusterIcon = remember(cacheKey, badgeColor, badgeTextColor, clusterStrokeColor, density) {
                                    clusterIconCache.getOrPut(cacheKey) {
                                        createClusterMarkerIcon(
                                            count = item.count,
                                            fillColorArgb = badgeColor,
                                            contentColorArgb = badgeTextColor,
                                            strokeColorArgb = clusterStrokeColor,
                                            density = density
                                        )
                                    }
                                }
                                Marker(
                                    state = rememberUpdatedMarkerState(position = item.center),
                                    title = "${item.count} ${if (item.count == 1) "issue" else "issues"} in this area",
                                    icon = clusterIcon,
                                    anchor = Offset(0.5f, 1.0f),
                                    zIndex = 10f,
                                    onClick = {
                                        coroutineScope.launch {
                                            if (item.pins.size == 1) {
                                                val only = item.pins.first()
                                                clusterPins = emptyList()
                                                selectedPinId.value = only.id
                                                cameraPositionState.animate(
                                                    CameraUpdateFactory.newLatLngZoom(only.position, 15.5f),
                                                    450
                                                )
                                            } else {
                                                selectedPinId.value = null
                                                val boundsBuilder = LatLngBounds.builder()
                                                item.pins.forEach { boundsBuilder.include(it.position) }
                                                val bounds = boundsBuilder.build()
                                                val isSameSpot = kotlin.math.abs(bounds.northeast.latitude - bounds.southwest.latitude) < 0.0001 &&
                                                    kotlin.math.abs(bounds.northeast.longitude - bounds.southwest.longitude) < 0.0001
                                                if (isSameSpot || cameraPositionState.position.zoom >= 17.5f) {
                                                    clusterPins = item.pins
                                                    cameraPositionState.animate(
                                                        CameraUpdateFactory.newLatLng(item.center),
                                                        350
                                                    )
                                                } else {
                                                    clusterPins = emptyList()
                                                    val padPx = (72f * density).toInt()
                                                    cameraPositionState.animate(
                                                        CameraUpdateFactory.newLatLngBounds(bounds, padPx),
                                                        450
                                                    )
                                                }
                                            }
                                        }
                                        true
                                    }
                                )
                            }

                            is MapClusterItem.SinglePin -> {
                                val issue = item.pin
                                val isHighOrCritical = issue.status.equals("CRITICAL", ignoreCase = true) ||
                                    issue.category.contains("Emergency", ignoreCase = true) ||
                                    issue.category.contains("Power", ignoreCase = true)
                                Marker(
                                    state = rememberUpdatedMarkerState(position = issue.position),
                                    title = "${issue.ticketCode.ifBlank { "#" + issue.id }} - ${issue.title}",
                                    snippet = issue.locationName,
                                    icon = when {
                                        issue.isResolved -> greenMarker
                                        isHighOrCritical -> redMarker
                                        else -> orangeMarker
                                    },
                                    onClick = {
                                        clusterPins = emptyList()
                                        selectedPinId.value = issue.id
                                        coroutineScope.launch {
                                            cameraPositionState.animate(
                                                CameraUpdateFactory.newLatLng(issue.position),
                                                500
                                            )
                                        }
                                        true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Controls: Safe under status bar
        if (isPickingLocation) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onCancelPickLocation) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_map_pin),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.map_tap_to_pick),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            // Top Filter Bar & Map Layers Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Scrollable category chips
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // All Chip
                    FilterChip(
                        selected = selectedFilter == "All",
                        onClick = { selectedFilter = "All" },
                        label = {
                            Text(
                                text = stringResource(R.string.map_filter_all, civicPins.size),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selectedFilter == "All") FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = BorderStroke(
                            0.5.dp,
                            if (selectedFilter == "All") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }
                        )
                    )

                    // Active Chip
                    FilterChip(
                        selected = selectedFilter == "Active",
                        onClick = { selectedFilter = if (selectedFilter == "Active") "All" else "Active" },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (selectedFilter == "Active") {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        CircleShape
                                    )
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.map_filter_active, inProgressCount),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selectedFilter == "Active") FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = BorderStroke(
                            0.5.dp,
                            if (selectedFilter == "Active") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }
                        )
                    )

                    // Resolved Chip
                    FilterChip(
                        selected = selectedFilter == "Resolved",
                        onClick = { selectedFilter = if (selectedFilter == "Resolved") "All" else "Resolved" },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (selectedFilter == "Resolved") {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            Expressive.extendedColors.positive
                                        },
                                        CircleShape
                                    )
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.map_filter_resolved, resolvedCount),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selectedFilter == "Resolved") FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = BorderStroke(
                            0.5.dp,
                            if (selectedFilter == "Resolved") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }
                        )
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Satellite / Map Layer Toggle Button
                Surface(
                    onClick = { isSatelliteView = !isSatelliteView },
                    shape = CircleShape,
                    color = if (isSatelliteView) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface.copy(
                            alpha = 0.95f
                        )
                    },
                    shadowElevation = 3.dp,
                    border = BorderStroke(
                        0.5.dp,
                        if (isSatelliteView) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(
                                alpha = 0.4f
                            )
                        }
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_map),
                            contentDescription = stringResource(R.string.map_toggle_satellite_desc),
                            modifier = Modifier.size(19.dp),
                            tint = if (isSatelliteView) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        // My Location floating button (Bottom-Right, above bottom navigation bar and card/picker)
        val recenterBottomPadding by animateDpAsState(
            targetValue = when {
                isPickingLocation -> bottomBarPadding + 148.dp
                isClusterSheetVisible -> bottomBarPadding + 256.dp
                isCardVisible -> bottomBarPadding + 124.dp
                else -> bottomBarPadding + 16.dp
            },
            label = "recenterBottomPadding"
        )

        Surface(
            onClick = {
                if (hasLocationPermission) {
                    updateUserLocation(targetZoom = 16f, animate = true, updatePickedIfEmpty = isPickingLocation)
                } else {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            shadowElevation = 5.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = recenterBottomPadding)
                .size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = stringResource(R.string.map_my_location_desc),
                    modifier = Modifier.size(22.dp),
                    tint = if (hasLocationPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Multi-issue cluster picker card (overlapping or co-located issues)
        if (!isPickingLocation) {
            MapClusterIssueListCard(
                pins = clusterPins,
                issues = displayIssues,
                onOpenIssue = onOpenIssue,
                onDismiss = { clusterPins = emptyList() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = bottomBarPadding + 12.dp)
            )
        }

        // Selected Issue Floating Bottom Card (hidden while picking location or showing cluster list)
        if (!isPickingLocation && clusterPins.isEmpty()) {
            MapSelectedIssueCard(
                pins = filteredIssues,
                selectedPinId = selectedPinId,
                issues = displayIssues,
                onOpenIssue = onOpenIssue,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = bottomBarPadding + 12.dp)
            )
        }

        if (isPickingLocation) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = bottomBarPadding + 14.dp)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (pickedLatLng != null) {
                            stringResource(R.string.map_selected_coords, pickedLatLng!!.latitude, pickedLatLng!!.longitude)
                        } else {
                            stringResource(R.string.map_tap_anywhere)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (pickedLatLng !=
                            null
                        ) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onCancelPickLocation,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.btn_cancel))
                        }
                        androidx.compose.material3.Button(
                            onClick = {
                                pickedLatLng?.let { onLocationPicked(it.latitude, it.longitude) }
                            },
                            enabled = pickedLatLng != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.map_use_this_location))
                        }
                    }
                }
            }
        }

        StatusBarProtection(
            color = if (isSatelliteView) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

private fun mapPinStatusLabelRes(rawStatus: String, isResolved: Boolean): Int {
    if (isResolved) return R.string.status_resolved
    return when (rawStatus.trim().uppercase(java.util.Locale.US)) {
        "RESOLVED" -> R.string.status_resolved
        "ACKNOWLEDGED" -> R.string.status_acknowledged
        "ASSIGNED" -> R.string.status_assigned
        "IN_PROGRESS", "INPROGRESS" -> R.string.status_in_progress
        "REOPENED" -> R.string.status_reopened
        else -> R.string.status_open
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MapSelectedIssueCard(
    pins: List<CivicIssuePin>,
    selectedPinId: androidx.compose.runtime.State<String?>,
    issues: List<CivicIssueDto>,
    onOpenIssue: (CivicIssueDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedPin = remember(pins, selectedPinId.value) {
        pins.firstOrNull { it.id == selectedPinId.value }
    }
    AnimatedVisibility(
        visible = selectedPin != null,
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            initialOffsetY = { it }
        ) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            targetOffsetY = { it }
        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        modifier = modifier
    ) {
        selectedPin?.let { pin ->
            val statusColor = if (pin.isResolved) {
                Expressive.extendedColors.positive
            } else {
                MaterialTheme.colorScheme.primary
            }
            val statusLabel = stringResource(mapPinStatusLabelRes(pin.status, pin.isResolved))
            val ticketLabel = pin.ticketCode.ifBlank { "#${pin.id}" }
            val timeLabel = remember(pin.timestamp) { displayTime(pin.timestamp) }

            Card(
                onClick = { issues.firstOrNull { it.stablePinKey() == pin.id }?.let(onOpenIssue) },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        IssuegramMediaImage(
                            mediaRef = pin.photoUrl,
                            contentDescription = pin.title,
                            contentScale = ContentScale.Crop,
                            fallbackDrawableRes = R.drawable.image_placeholder,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(statusColor, CircleShape)
                            )
                            Text(
                                text = stringResource(R.string.map_reported_meta, statusLabel, pin.category),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = pin.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_map_pin),
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                            Text(
                                text = pin.locationName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = stringResource(R.string.map_reported_meta, ticketLabel, timeLabel),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MapClusterIssueListCard(
    pins: List<CivicIssuePin>,
    issues: List<CivicIssueDto>,
    onOpenIssue: (CivicIssueDto) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = pins.isNotEmpty(),
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            initialOffsetY = { it }
        ) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            targetOffsetY = { it }
        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        modifier = modifier
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${pins.size} reports at this location",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.btn_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pins.forEach { pin ->
                        val statusColor = if (pin.isResolved) {
                            Expressive.extendedColors.positive
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        val statusLabel = stringResource(mapPinStatusLabelRes(pin.status, pin.isResolved))
                        val ticketLabel = pin.ticketCode.ifBlank { "#${pin.id}" }

                        Surface(
                            onClick = { issues.firstOrNull { it.stablePinKey() == pin.id }?.let(onOpenIssue) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    IssuegramMediaImage(
                                        mediaRef = pin.photoUrl,
                                        contentDescription = pin.title,
                                        contentScale = ContentScale.Crop,
                                        fallbackDrawableRes = R.drawable.image_placeholder,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = pin.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .background(statusColor, CircleShape)
                                        )
                                        Text(
                                            text = "$statusLabel · $ticketLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun createClusterMarkerIcon(
    count: Int,
    fillColorArgb: Int,
    contentColorArgb: Int,
    strokeColorArgb: Int,
    density: Float
): BitmapDescriptor {
    val label = formatClusterCount(count)
    val headRadiusDp = when {
        count >= 100 -> 22f
        count >= 10 -> 19.5f
        else -> 17.5f
    }
    val pointerExtendDp = 10f
    val padDp = 3f

    val r = headRadiusDp * density
    val d = (headRadiusDp + pointerExtendDp) * density
    val pad = padDp * density
    val widthPx = ((headRadiusDp * 2f + padDp * 2f) * density).toInt().coerceAtLeast(1)
    val heightPx = ((headRadiusDp + headRadiusDp + pointerExtendDp + padDp * 2f) * density).toInt().coerceAtLeast(1)
    val cx = widthPx / 2f
    val cy = pad + r
    val tipY = cy + d

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Smooth tangent teardrop pin path so the count badge floats cleanly above the GPS blue dot
    val betaDeg = Math.toDegrees(kotlin.math.acos((r / d).toDouble().coerceIn(-1.0, 1.0))).toFloat()
    val startAngle = 90f + betaDeg
    val sweepAngle = 360f - 2f * betaDeg
    val headRect = android.graphics.RectF(cx - r, cy - r, cx + r, cy + r)
    val pinPath = android.graphics.Path().apply {
        arcTo(headRect, startAngle, sweepAngle, true)
        lineTo(cx, tipY)
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColorArgb
    }
    canvas.drawPath(pinPath, fillPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = strokeColorArgb
        strokeWidth = 2.5f * density
        strokeJoin = Paint.Join.ROUND
    }
    canvas.drawPath(pinPath, strokePaint)

    // Bold centered onPrimary / onPositive issue count (WCAG AAA in both Light and Dark)
    val textSizeDp = when {
        count >= 100 -> 12f
        count >= 10 -> 13.5f
        else -> 14.5f
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = contentColorArgb
        textSize = textSizeDp * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textBaseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, cx, textBaseline, textPaint)

    return BitmapDescriptorFactory.fromBitmap(bitmap)
}
