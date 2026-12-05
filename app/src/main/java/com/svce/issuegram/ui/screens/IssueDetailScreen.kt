@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalTextApi::class
)

package com.svce.issuegram.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.svce.issuegram.R
import com.svce.issuegram.data.TimelineEvent
import com.svce.issuegram.data.model.IssueReply
import com.svce.issuegram.data.timeline
import com.svce.issuegram.domain.formatLocationAddress
import com.svce.issuegram.domain.resolveReporterDisplayName
import com.svce.issuegram.ui.components.StatusBadge
import com.svce.issuegram.ui.components.StatusBarIconContrast
import com.svce.issuegram.ui.components.badgeTone
import com.svce.issuegram.ui.components.shareIssue
import com.svce.issuegram.ui.motion.ExpressiveHaptic
import com.svce.issuegram.ui.motion.PulsingDot
import com.svce.issuegram.ui.motion.expressiveEntrance
import com.svce.issuegram.ui.motion.rememberHaptics
import com.svce.issuegram.ui.motion.rememberReducedMotion
import com.svce.issuegram.ui.motion.statePulse
import com.svce.issuegram.ui.theme.ExpressiveTextStyles
import com.svce.issuegram.ui.theme.Spacing
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val EventDateFormatter = DateTimeFormatter
    .ofPattern("MMM d, yyyy", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

private fun formatEventDate(instant: Instant): String = EventDateFormatter.format(instant)

private val EventTimeFormatter = DateTimeFormatter
    .ofPattern("MMM d, h:mm a", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

private fun formatEventTime(instant: Instant?): String = if (instant != null) EventTimeFormatter.format(instant) else ""

private val GoogleSansLightFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(300),
            FontVariation.width(100f),
            FontVariation.slant(0f)
        )
    )
)

@Composable
fun IssueDetailScreen(
    ticketId: String,
    onBack: () -> Unit,
    viewModel: IssueDetailViewModel? = null,
    showBackButton: Boolean = true,
    onOpenFullMap: ((LatLng) -> Unit)? = null
) {
    LaunchedEffect(ticketId) {
        viewModel?.loadIssue(ticketId)
    }

    val uiState by viewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(null) }
    val currentUser by viewModel?.currentUser?.collectAsState() ?: remember { mutableStateOf(null) }
    val isAdmin = currentUser?.isAdmin == true
    val context = LocalContext.current
    val issue = uiState?.issue

    if (issue == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (showBackButton) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = Spacing.space4, vertical = Spacing.space2)
                        .size(48.dp)
                        .align(Alignment.TopStart)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (uiState?.isLoading == true) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                } else {
                    Text(
                        text = stringResource(R.string.detail_issue_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val detailScrollState = rememberScrollState()
    val heroCollapsePx = with(LocalDensity.current) { 300.dp.toPx() }
    val isOverHero by remember(heroCollapsePx) {
        derivedStateOf { detailScrollState.value < heroCollapsePx }
    }
    StatusBarIconContrast(darkTopSurface = isOverHero)
    val topBarBg by animateColorAsState(
        targetValue = if (isOverHero) Color.Transparent else MaterialTheme.colorScheme.surface,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "detailTopBarBg"
    )
    val timelineEvents = remember(issue) { issue.timeline() }
    val topScrimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.48f),
                Color.Transparent
            )
        )
    }
    val bottomScrimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.Transparent,
                Color.Black.copy(alpha = 0.4f),
                Color.Black.copy(alpha = 0.88f)
            )
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            scrollGesturesEnabled = false,
            zoomGesturesEnabled = false,
            rotationGesturesEnabled = false,
            tiltGesturesEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false
        )
    }
    val isLiked = uiState?.isLiked ?: false
    val haptic = rememberHaptics()
    val resolvedAuthorId = issue.authorId ?: issue.reporterId.takeIf { it.isNotBlank() }
    val remoteResolvedName = uiState?.resolvedReporterName
    val reporterName = remember(
        remoteResolvedName,
        issue.authorName,
        issue.authorUsername,
        resolvedAuthorId,
        currentUser?.id,
        currentUser?.displayName
    ) {
        remoteResolvedName?.takeIf { it.isNotBlank() }
            ?: resolveReporterDisplayName(
                authorName = issue.authorName,
                authorUsername = issue.authorUsername,
                authorId = resolvedAuthorId,
                currentFirebaseUser = Firebase.auth.currentUser
            )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Scrollable content: Full-bleed Hero Photo + Upward-Curving Rounded Sheet Body
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(detailScrollState)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // HERO PHOTO: Edge-to-edge behind status bar; body sheet curves up over its bottom 28dp
                val reducedMotion = rememberReducedMotion()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp)
                        .clip(RoundedCornerShape(0.dp))
                ) {
                    val parallaxModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (!reducedMotion) {
                                translationY = detailScrollState.value * 0.25f
                            }
                        }
                    if (!issue.photoUri.isNullOrBlank()) {
                        val photoRequest = remember(context, issue.photoUri) {
                            ImageRequest.Builder(context)
                                .data(issue.photoUri)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = photoRequest,
                            contentDescription = issue.title,
                            modifier = parallaxModifier,
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(R.drawable.image_placeholder),
                            error = painterResource(R.drawable.image_placeholder)
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.image_placeholder),
                            contentDescription = issue.title,
                            modifier = parallaxModifier,
                            contentScale = ContentScale.Crop
                        )
                    }

                    // Subtle top scrim so status bar & hero buttons stay legible over bright photos
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .align(Alignment.TopCenter)
                            .background(topScrimBrush)
                    )

                    // Bottom gradient scrim for status pill + title landing on photo
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .align(Alignment.BottomCenter)
                            .background(bottomScrimBrush)
                    )

                    // Status badge + Ticket ID + Hero title (positioned cleanly above the 28dp curved sheet)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(start = Spacing.space4, end = Spacing.space4, bottom = 46.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(status = issue.status)
                            val cleanTicket = issue.ticketId.removePrefix("#").trim()
                            if (cleanTicket.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = "#$cleanTicket",
                                        style = ExpressiveTextStyles.dataSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = issue.title,
                            fontFamily = GoogleSansLightFamily,
                            fontWeight = FontWeight.Light,
                            fontSize = 23.sp,
                            lineHeight = 29.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White
                        )
                    }
                }

                // Detailed page sheet curving upward over the bottom 28dp of the hero photo
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 412.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = Spacing.space4,
                                end = Spacing.space4,
                                top = Spacing.space5,
                                bottom = Spacing.space4
                            )
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.space4)
                    ) {
                        // 1. Story Description + Quiet Reporter/Date Byline
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = issue.description?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.detail_no_additional_details),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 25.sp
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_user),
                                        contentDescription = stringResource(R.string.detail_reported_by_desc),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = reporterName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_calendar_check),
                                        contentDescription = stringResource(R.string.detail_date_desc),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = formatEventDate(issue.createdAt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // 2. Borderless Tonal Status Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(Spacing.space4),
                                verticalArrangement = Arrangement.spacedBy(Spacing.space3)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.detail_status_eyebrow),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StatusBadge(status = issue.status)
                                }
                                Timeline(events = timelineEvents, currentStatus = issue.status)
                                if (isAdmin) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    AdminStatusAdvanceSection(
                                        currentStatus = issue.status,
                                        isUpdating = uiState?.isUpdatingStatus == true,
                                        errorMessage = uiState?.statusError,
                                        onAdvance = { newStatus ->
                                            viewModel?.updateStatus(issue.ticketId, newStatus)
                                        }
                                    )
                                }
                            }
                        }

                        // 3. Unified Borderless Location Card (Map Preview + Docked Address)
                        val issueLocation = remember(issue.latitude, issue.longitude) {
                            LatLng(issue.latitude, issue.longitude)
                        }
                        val cameraPositionState = rememberCameraPositionState {
                            position = CameraPosition.fromLatLngZoom(issueLocation, 15f)
                        }
                        LaunchedEffect(issueLocation) {
                            cameraPositionState.position = CameraPosition.fromLatLngZoom(issueLocation, 15f)
                        }
                        val formattedAddress = remember(issue.locationName, issue.area, issue.latitude, issue.longitude) {
                            formatLocationAddress(
                                locationName = issue.locationName,
                                area = issue.area,
                                latitude = issue.latitude,
                                longitude = issue.longitude
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp)),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                ) {
                                    GoogleMap(
                                        modifier = Modifier.fillMaxSize(),
                                        cameraPositionState = cameraPositionState,
                                        uiSettings = mapUiSettings
                                    ) {
                                        Marker(
                                            state = rememberUpdatedMarkerState(position = issueLocation),
                                            title = issue.title,
                                            snippet = issue.locationName
                                        )
                                    }
                                    if (onOpenFullMap != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clickable { onOpenFullMap.invoke(issueLocation) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (onOpenFullMap != null) {
                                                Modifier.clickable { onOpenFullMap.invoke(issueLocation) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = Spacing.space4, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = stringResource(R.string.detail_location_desc),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    Spacer(Modifier.width(Spacing.space3))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formattedAddress.primary,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!formattedAddress.secondary.isNullOrBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formattedAddress.secondary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (onOpenFullMap != null) {
                                        Spacer(Modifier.width(Spacing.space2))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Real-time Public Conversation Card (at bottom for natural keyboard ergonomics)
                        val isReporter = issue.isMine ||
                            (currentUser != null && currentUser!!.id.isNotBlank() && issue.reporterId == currentUser!!.id)
                        IssueRepliesSection(
                            replies = uiState?.replies.orEmpty(),
                            currentUserId = currentUser?.id,
                            isAdmin = isAdmin,
                            isReporter = isReporter,
                            isSending = uiState?.isSendingReply == true,
                            errorMessage = uiState?.replyError,
                            onClearError = { viewModel?.clearReplyError() },
                            onSendReply = { text, onSent ->
                                viewModel?.sendReply(issue.ticketId, text, onSent)
                            }
                        )

                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }

        // Pinned Collapsing Top Bar: transparent over hero, solid surface once scrolled past hero (prevents clock collision)
        val actionBg by animateColorAsState(
            targetValue = if (isOverHero) {
                Color.Black.copy(alpha = 0.58f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "detailActionBg"
        )
        val actionContent by animateColorAsState(
            targetValue = if (isOverHero) Color.White else MaterialTheme.colorScheme.onSurface,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "detailActionContent"
        )
        val likeContainerColor by animateColorAsState(
            targetValue = if (isLiked) MaterialTheme.colorScheme.primary else actionBg,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "detailLikeBg"
        )
        val likeIconTint by animateColorAsState(
            targetValue = if (isLiked) MaterialTheme.colorScheme.onPrimary else actionContent,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "detailLikeTint"
        )

        Surface(
            color = topBarBg,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = Spacing.space4, vertical = Spacing.space2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = actionBg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.btn_back),
                                tint = actionContent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isOverHero,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = issue.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            haptic(if (isLiked) ExpressiveHaptic.Tick else ExpressiveHaptic.Confirm)
                            viewModel?.toggleLike(issue.ticketId)
                        },
                        shape = CircleShape,
                        color = likeContainerColor,
                        modifier = Modifier
                            .height(40.dp)
                            .statePulse(isLiked, squash = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (issue.likes > 0) 13.dp else 11.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = stringResource(
                                    if (isLiked) R.string.detail_btn_unlike else R.string.detail_btn_like
                                ),
                                tint = likeIconTint,
                                modifier = Modifier.size(18.dp)
                            )
                            if (issue.likes > 0) {
                                Text(
                                    text = "${issue.likes}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = likeIconTint
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { shareIssue(context, issue.ticketId, issue.title) },
                        shape = CircleShape,
                        color = actionBg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.detail_share),
                                tint = actionContent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Timeline(events: List<TimelineEvent>, currentStatus: com.svce.issuegram.data.model.IssueStatus) {
    val activeIndex = remember(events, currentStatus) {
        when (currentStatus) {
            com.svce.issuegram.data.model.IssueStatus.Reopened -> 1.coerceAtMost(events.lastIndex.coerceAtLeast(0))
            else -> events.indexOfFirst { it.status == currentStatus }.takeIf { it >= 0 } ?: (events.size - 1)
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        events.forEachIndexed { index, event ->
            val isCurrent = index == activeIndex
            val isFuture = index > activeIndex
            val tone = if (isCurrent && currentStatus == com.svce.issuegram.data.model.IssueStatus.Reopened) {
                com.svce.issuegram.data.model.IssueStatus.Reopened.badgeTone()
            } else {
                event.status.badgeTone()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Left status icon & connecting timeline vertical line
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(24.dp)
                ) {
                    val dotBg by animateColorAsState(
                        targetValue = if (isFuture) MaterialTheme.colorScheme.surfaceContainerHighest else tone.container,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "timelineDotBg"
                    )
                    val dotTint by animateColorAsState(
                        targetValue = if (isFuture) MaterialTheme.colorScheme.onSurfaceVariant else tone.content,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "timelineDotTint"
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .statePulse(isCurrent, squash = 0.85f)
                            .clip(CircleShape)
                            .background(dotBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tone.icon,
                            contentDescription = null,
                            tint = dotTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (index != events.lastIndex) {
                        val lineColor by animateColorAsState(
                            targetValue = if (index < activeIndex) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "timelineLineColor"
                        )
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(16.dp)
                                .background(lineColor)
                        )
                    }
                }

                Spacer(Modifier.width(Spacing.space2))

                // Milestone chip on the left + timestamp on the right
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Quiet status label; the current step gets a pulsing dot
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isCurrent) {
                            PulsingDot(
                                color = MaterialTheme.colorScheme.primary,
                                size = 6.dp
                            )
                        }
                        val stepLabel = if (isCurrent && currentStatus == com.svce.issuegram.data.model.IssueStatus.Reopened) {
                            stringResource(com.svce.issuegram.data.model.IssueStatus.Reopened.labelRes)
                        } else {
                            stringResource(event.status.labelRes)
                        }
                        Text(
                            text = stepLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = when {
                                isCurrent -> FontWeight.SemiBold
                                isFuture -> FontWeight.Normal
                                else -> FontWeight.Medium
                            },
                            color = if (isFuture) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    // Timestamp
                    Text(
                        text = formatEventTime(event.at),
                        style = ExpressiveTextStyles.dataSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private const val TOTAL_STATUS_STEPS = 5
private const val CHAT_GROUP_WINDOW_SECONDS = 300L
private const val CHAT_INITIAL_VISIBLE = 30

@Composable
private fun AdminStatusAdvanceSection(
    currentStatus: com.svce.issuegram.data.model.IssueStatus,
    isUpdating: Boolean,
    errorMessage: String?,
    onAdvance: (com.svce.issuegram.data.model.IssueStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val nextStatus = remember(currentStatus) { currentStatus.nextLinearStatus() }
    val currentStep = currentStatus.timelineIndex.coerceIn(0, TOTAL_STATUS_STEPS - 1) + 1
    var confirmingResolve by remember { mutableStateOf(false) }

    if (confirmingResolve && nextStatus == com.svce.issuegram.data.model.IssueStatus.Resolved) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!isUpdating) confirmingResolve = false },
            title = { Text("Mark report as Resolved?") },
            text = {
                Text(
                    text = "Resolving permanently locks this report's timeline and notifies the reporter. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingResolve = false
                        onAdvance(nextStatus)
                    },
                    enabled = !isUpdating
                ) {
                    Text("Mark Resolved", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmingResolve = false },
                    enabled = !isUpdating
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.detail_status_update_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.detail_status_step_format, currentStep, TOTAL_STATUS_STEPS),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(TOTAL_STATUS_STEPS) { index ->
                val barColor by animateColorAsState(
                    targetValue = if (index < currentStep) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    },
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "statusStepBar$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }

        if (nextStatus != null) {
            Button(
                onClick = {
                    if (nextStatus == com.svce.issuegram.data.model.IssueStatus.Resolved) {
                        confirmingResolve = true
                    } else {
                        onAdvance(nextStatus)
                    }
                },
                enabled = !isUpdating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.detail_status_updating),
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = stringResource(R.string.detail_status_advance_action, stringResource(nextStatus.labelRes)),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.detail_status_locked_resolved),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

private data class ChatMessageItem(
    val reply: IssueReply,
    val isMine: Boolean,
    val showSender: Boolean,
    val isGroupEnd: Boolean,
    val dayStart: LocalDate?
)

private fun buildChatItems(
    replies: List<IssueReply>,
    isMine: (IssueReply) -> Boolean
): List<ChatMessageItem> {
    val zone = ZoneId.systemDefault()
    val sorted = replies.sortedBy { it.createdAt }

    fun sameGroup(a: IssueReply, b: IssueReply): Boolean = isMine(a) == isMine(b) &&
        a.senderId == b.senderId &&
        a.isAdmin == b.isAdmin &&
        abs(Duration.between(a.createdAt, b.createdAt).seconds) <= CHAT_GROUP_WINDOW_SECONDS

    return sorted.mapIndexed { index, reply ->
        val prev = sorted.getOrNull(index - 1)
        val next = sorted.getOrNull(index + 1)
        val day = reply.createdAt.atZone(zone).toLocalDate()
        val startsNewDay = prev == null || prev.createdAt.atZone(zone).toLocalDate() != day
        val joinsPrev = prev != null && !startsNewDay && sameGroup(prev, reply)
        val joinsNext = next != null &&
            next.createdAt.atZone(zone).toLocalDate() == day &&
            sameGroup(reply, next)
        ChatMessageItem(
            reply = reply,
            isMine = isMine(reply),
            showSender = !joinsPrev,
            isGroupEnd = !joinsNext,
            dayStart = if (startsNewDay) day else null
        )
    }
}

private val ChatTimeFormatter = DateTimeFormatter
    .ofPattern("h:mm a", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

private val ChatDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

@Composable
private fun IssueRepliesSection(
    replies: List<IssueReply>,
    currentUserId: String?,
    isAdmin: Boolean,
    isReporter: Boolean,
    isSending: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSendReply: (String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canReply = isAdmin || isReporter
    var draftMessage by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    // Align messages by actual senderId when signed in so multi-admin threads and role changes
    // always keep the viewer's own messages on the right and everyone else's on the left.
    val items = remember(replies, currentUserId, isAdmin) {
        buildChatItems(replies) { reply ->
            if (!currentUserId.isNullOrBlank()) {
                reply.senderId == currentUserId
            } else if (isAdmin) {
                reply.isAdmin
            } else {
                !reply.isAdmin
            }
        }
    }
    val hiddenCount = (items.size - CHAT_INITIAL_VISIBLE).coerceAtLeast(0)
    val visibleItems = if (showAll || hiddenCount == 0) items else items.takeLast(CHAT_INITIAL_VISIBLE)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
                .padding(Spacing.space4),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.detail_replies_eyebrow),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (replies.isNotEmpty()) {
                        stringResource(R.string.detail_replies_public_count, replies.size)
                    } else {
                        stringResource(R.string.detail_replies_public_badge)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (items.isEmpty()) {
                val emptyPrompt = when {
                    isAdmin -> stringResource(R.string.detail_replies_empty_admin)
                    isReporter -> stringResource(R.string.detail_replies_empty_reporter)
                    else -> stringResource(R.string.detail_replies_empty_public)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = emptyPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Chat thread canvas (only shown once messages exist)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        if (hiddenCount > 0 && !showAll) {
                            TextButton(
                                onClick = { showAll = true },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_chat_show_earlier, hiddenCount),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        visibleItems.forEach { item ->
                            key(item.reply.id) {
                                item.dayStart?.let { ChatDaySeparator(it) }
                                ChatMessageRow(
                                    item = item,
                                    currentUserId = currentUserId,
                                    modifier = Modifier.padding(top = if (item.showSender) 10.dp else 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (canReply) {
                ChatComposer(
                    placeholder = stringResource(
                        if (isAdmin) {
                            R.string.detail_replies_input_admin_placeholder
                        } else {
                            R.string.detail_replies_input_reporter_placeholder
                        }
                    ),
                    draft = draftMessage,
                    isSending = isSending,
                    onDraftChange = {
                        if (it.length <= IssueDetailViewModel.MAX_REPLY_LENGTH) {
                            draftMessage = it
                            if (!errorMessage.isNullOrBlank()) onClearError()
                        }
                    },
                    onSend = {
                        val toSend = draftMessage.trim()
                        if (toSend.isNotEmpty()) {
                            onSendReply(toSend) { draftMessage = "" }
                        }
                    }
                )
            } else if (replies.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.detail_replies_readonly_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChatDaySeparator(day: LocalDate) {
    val today = remember { LocalDate.now() }
    val label = when (day) {
        today -> stringResource(R.string.detail_chat_today)
        today.minusDays(1) -> stringResource(R.string.detail_chat_yesterday)
        else -> ChatDayFormatter.format(day)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChatAvatar(reply: IssueReply) {
    val container = if (reply.isAdmin) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (reply.isAdmin) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val initial = remember(reply.senderName) {
        reply.senderName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content
        )
    }
}

@Composable
private fun ChatMessageRow(
    item: ChatMessageItem,
    currentUserId: String?,
    modifier: Modifier = Modifier
) {
    val reply = item.reply
    val mine = item.isMine
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (!mine && item.isGroupEnd) 4.dp else 18.dp,
        bottomEnd = if (mine && item.isGroupEnd) 4.dp else 18.dp
    )
    val containerColor = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val isOwnMessage = currentUserId != null && reply.senderId == currentUserId

    Row(
        modifier = modifier
            .fillMaxWidth()
            .expressiveEntrance(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!mine) {
            if (item.isGroupEnd) {
                ChatAvatar(reply)
            } else {
                Spacer(Modifier.size(28.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
        ) {
            if (item.showSender) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isOwnMessage) stringResource(R.string.detail_chat_you) else reply.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                    if (reply.isAdmin) {
                        Text(
                            text = "· ${stringResource(R.string.detail_replies_role_admin_inline)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Surface(
                shape = bubbleShape,
                color = containerColor,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Text(
                    text = reply.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
            if (item.isGroupEnd) {
                Text(
                    text = ChatTimeFormatter.format(reply.createdAt).lowercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatComposer(
    placeholder: String,
    draft: String,
    isSending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val canSend = draft.isNotBlank() && !isSending
    val sendBg by animateColorAsState(
        targetValue = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "replySendBg"
    )
    val sendIconTint by animateColorAsState(
        targetValue = if (canSend) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "replySendTint"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    enabled = !isSending,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(sendBg)
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            if (isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.detail_replies_send_desc),
                    tint = sendIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
