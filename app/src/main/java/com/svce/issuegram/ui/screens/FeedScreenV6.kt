@file:OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalTextApi::class
)

package com.svce.issuegram.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.svce.issuegram.R
import com.svce.issuegram.data.model.Issue
import com.svce.issuegram.ui.components.EmptyState
import com.svce.issuegram.ui.components.StatusBarProtection
import com.svce.issuegram.ui.feed.FeedViewModel
import com.svce.issuegram.ui.motion.ExpressiveHaptic
import com.svce.issuegram.ui.motion.IconMotion
import com.svce.issuegram.ui.motion.PulsingDot
import com.svce.issuegram.ui.motion.iconMotion
import com.svce.issuegram.ui.motion.rememberHaptics
import com.svce.issuegram.ui.motion.statePulse
import com.svce.issuegram.ui.theme.Spacing
import com.svce.issuegram.util.DataUriCodec

private val GoogleSansLightFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(300)
        )
    )
)

@Composable
fun FeedScreenV6(
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel? = null,
    scrollToTopTrigger: Int = 0,
    onIssueClick: (String) -> Unit = {},
    onAlertsClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    bottomBarPadding: Dp = 0.dp
) {
    val uiState by viewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(null) }
    val hasUnread = uiState?.hasUnreadNotifications ?: false
    val haptic = rememberHaptics()

    val userPhotoUrl = uiState?.currentUser?.avatarUrl
    val userInitials = remember(uiState?.currentUser) {
        uiState?.currentUser?.displayName?.split(" ")?.mapNotNull {
            it.firstOrNull()?.uppercaseChar()
        }?.joinToString("")?.takeIf { it.isNotBlank() }
            ?: uiState?.currentUser?.email?.firstOrNull()?.uppercaseChar()?.toString()
            ?: "CR"
    }

    val feedGridState = rememberLazyGridState()
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            feedGridState.animateScrollToItem(0)
        }
    }
    val context = LocalContext.current
    val issues = uiState?.issues.orEmpty()
    val isRefreshing = uiState?.isRefreshing == true
    val pullToRefreshState = rememberPullToRefreshState()

    val cookieLikeShape = MaterialShapes.Cookie9Sided.toShape()
    val cardShape = MaterialTheme.shapes.extraLarge
    val placeholderPainter = painterResource(R.drawable.image_placeholder)
    val reportIconPainter = painterResource(R.drawable.ic_book_text)
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val imageTargetWidthPx = remember(density, screenWidthDp) {
        val cols = (screenWidthDp / 360).coerceAtLeast(1)
        val cardWidthDp = ((screenWidthDp / cols) - 32).coerceAtLeast(240)
        with(density) { cardWidthDp.dp.roundToPx() }
    }
    val imageTargetHeightPx = remember(density) {
        with(density) { 340.dp.roundToPx() }
    }
    val onToggleLike: (String, Boolean) -> Unit = remember(viewModel, haptic) {
        { ticketId: String, currentlyLiked: Boolean ->
            haptic(if (currentlyLiked) ExpressiveHaptic.Tick else ExpressiveHaptic.Confirm)
            if (viewModel != null) {
                viewModel.toggleLike(ticketId)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val topStatusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // Keep empty/loading total content strictly <= viewport height so an empty feed never scrolls.
        val centeredBodyHeight = (maxHeight - topStatusInset - 61.dp - bottomBarPadding).coerceAtLeast(0.dp)

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                haptic(ExpressiveHaptic.Start)
                viewModel?.refresh()
            },
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
            indicator = {}
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 360.dp),
                state = feedGridState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
                contentPadding = PaddingValues(
                    bottom = if (issues.isEmpty()) bottomBarPadding else bottomBarPadding + Spacing.space6
                )
            ) {
                // --- TOP APP BAR ---
                item(key = "feed_top_bar", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = Spacing.space4, vertical = Spacing.space2)
                    ) {
                        // Top Left: Compact accent cookie Alerts button (44dp tap target, 38dp cookie)
                        val unreadWiggleTrigger = if (hasUnread) 1 else 0
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.CenterStart)
                                .clip(cookieLikeShape)
                                .clickable(role = Role.Button, onClick = onAlertsClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(cookieLikeShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = stringResource(R.string.tab_notifications),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .iconMotion(unreadWiggleTrigger, IconMotion.Wiggle)
                                )
                            }
                            if (hasUnread) {
                                PulsingDot(
                                    color = MaterialTheme.colorScheme.error,
                                    size = 8.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-4).dp, y = 4.dp)
                                )
                            }
                        }

                        // Top Middle: Issuegram Wordmark
                        Image(
                            painter = painterResource(R.drawable.issuegram),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .height(26.dp)
                                .align(Alignment.Center),
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                        )

                        // Top Right: Compact accent cookie Profile avatar (44dp tap target, 38dp cookie)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.CenterEnd)
                                .clip(cookieLikeShape)
                                .clickable(role = Role.Button, onClick = onProfileClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(cookieLikeShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(2.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!userPhotoUrl.isNullOrBlank()) {
                                    val avatarRequest = remember(context, userPhotoUrl) {
                                        ImageRequest.Builder(context)
                                            .data(userPhotoUrl)
                                            .crossfade(true)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = avatarRequest,
                                        contentDescription = stringResource(R.string.tab_profile),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(cookieLikeShape)
                                    )
                                } else {
                                    Text(
                                        text = userInitials,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Contained Refresh Status Banner / Pill (visible while refreshing)
                item(key = "feed_refresh_indicator", span = { GridItemSpan(maxLineSpan) }, contentType = "status") {
                    AnimatedVisibility(
                        visible = isRefreshing,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.space2),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                shadowElevation = 3.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = Spacing.space3, vertical = Spacing.space2),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.space2)
                                ) {
                                    ContainedLoadingIndicator(
                                        modifier = Modifier.size(20.dp),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = stringResource(R.string.feed_refreshing),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (issues.isNotEmpty()) {
                    item(key = "feed_top_spacer", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(Spacing.space3))
                    }
                }

                if (uiState?.isLoading == true && issues.isEmpty()) {
                    item(key = "feed_loading", span = { GridItemSpan(maxLineSpan) }, contentType = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(centeredBodyHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp
                            )
                        }
                    }
                } else if (issues.isEmpty()) {
                    item(key = "feed_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(centeredBodyHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyState(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = stringResource(R.string.my_issues_empty_title),
                                body = stringResource(R.string.feed_empty_body),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    items(
                        items = issues,
                        key = { it.ticketId },
                        contentType = { "issue_card" }
                    ) { issue ->
                        FeedIssueCard(
                            issue = issue,
                            cardShape = cardShape,
                            cookieLikeShape = cookieLikeShape,
                            placeholderPainter = placeholderPainter,
                            reportIconPainter = reportIconPainter,
                            imageTargetWidthPx = imageTargetWidthPx,
                            imageTargetHeightPx = imageTargetHeightPx,
                            onIssueClick = onIssueClick,
                            onToggleLike = onToggleLike,
                            modifier = Modifier
                                .animateItem(fadeInSpec = null, fadeOutSpec = null)
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.space4, vertical = Spacing.space2)
                        )
                    }
                }

                if (issues.isNotEmpty()) {
                    item(key = "feed_bottom_spacer", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(Spacing.space8))
                    }
                }
            }
        }

        StatusBarProtection(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun FeedIssueCard(
    issue: Issue,
    cardShape: Shape,
    cookieLikeShape: Shape,
    placeholderPainter: Painter,
    reportIconPainter: Painter,
    imageTargetWidthPx: Int,
    imageTargetHeightPx: Int,
    onIssueClick: (String) -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val issuePhoto = issue.photoUri
    val hasPhoto = !issuePhoto.isNullOrBlank()
    val photoCacheKey = remember(issue.ticketId, issuePhoto?.length) {
        when {
            issuePhoto.isNullOrBlank() -> null
            DataUriCodec.isDataUri(issuePhoto) -> DataUriCodec.cacheKey(issuePhoto)
            else -> "feed_${issue.ticketId}_${issuePhoto.hashCode()}"
        }
    }

    Card(
        modifier = modifier,
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        onClick = { onIssueClick(issue.ticketId) }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                if (hasPhoto) {
                    val imageRequest = remember(context, photoCacheKey, imageTargetWidthPx, imageTargetHeightPx) {
                        ImageRequest.Builder(context)
                            .data(issuePhoto)
                            .size(imageTargetWidthPx, imageTargetHeightPx)
                            .precision(Precision.INEXACT)
                            .memoryCacheKey(photoCacheKey)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = issue.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        placeholder = placeholderPainter,
                        error = placeholderPainter
                    )
                } else {
                    Image(
                        painter = placeholderPainter,
                        contentDescription = issue.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.space4)
            ) {
                Text(
                    text = issue.title,
                    fontFamily = GoogleSansLightFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val captionText = issue.description?.takeIf { it.isNotBlank() } ?: issue.locationName
                if (captionText.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.space2))
                    Text(
                        text = captionText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(Spacing.space4))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onIssueClick(issue.ticketId) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        contentPadding = PaddingValues(
                            horizontal = Spacing.space4,
                            vertical = Spacing.space2
                        )
                    ) {
                        Icon(
                            painter = reportIconPainter,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Spacing.space2))
                        Text(
                            text = stringResource(R.string.feed_view_report),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    val isPostLiked = issue.isLikedByMe
                    val likeBg by animateColorAsState(
                        targetValue = if (isPostLiked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "feedLikeBg"
                    )
                    val likeFg by animateColorAsState(
                        targetValue = if (isPostLiked) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "feedLikeFg"
                    )

                    Surface(
                        onClick = { onToggleLike(issue.ticketId, isPostLiked) },
                        shape = cookieLikeShape,
                        color = likeBg,
                        contentColor = likeFg,
                        modifier = Modifier
                            .size(48.dp)
                            .statePulse(isPostLiked, squash = 0.84f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPostLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = stringResource(
                                    if (isPostLiked) R.string.detail_btn_unlike else R.string.detail_btn_like
                                ),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
