package com.svce.issuegram.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.svce.issuegram.R
import com.svce.issuegram.data.AlertKind
import com.svce.issuegram.data.AppNotification
import com.svce.issuegram.ui.components.EmptyState
import com.svce.issuegram.ui.components.Eyebrow
import com.svce.issuegram.ui.components.GroupedRow
import com.svce.issuegram.ui.components.StatusBarProtection
import com.svce.issuegram.ui.components.badgeTone
import com.svce.issuegram.ui.components.relativeTime
import com.svce.issuegram.ui.theme.ExpressiveTextStyles
import com.svce.issuegram.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val BUCKET_TODAY = 0
private const val BUCKET_YESTERDAY = 1
private const val BUCKET_EARLIER = 2

private fun bucketOf(at: Instant, zone: ZoneId, today: LocalDate): Int {
    val date = at.atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(date, today)
    return when {
        days <= 0 -> BUCKET_TODAY
        days == 1L -> BUCKET_YESTERDAY
        else -> BUCKET_EARLIER
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlertsScreen(
    modifier: Modifier = Modifier,
    bottomBarPadding: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    onIssueClick: (String) -> Unit,
    viewModel: AlertsViewModel? = null
) {
    val uiState by viewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(null) }
    val alerts = remember(uiState?.notifications) {
        uiState?.notifications?.map { com.svce.issuegram.data.mapper.NotificationMapper.toData(it) }.orEmpty()
    }
    val hasUnread = remember(alerts) { alerts.any { it.unread } }
    val groups = remember(alerts) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val byBucket = alerts.groupBy { bucketOf(it.at, zone, today) }
        listOf(
            BUCKET_TODAY to byBucket[BUCKET_TODAY].orEmpty(),
            BUCKET_YESTERDAY to byBucket[BUCKET_YESTERDAY].orEmpty(),
            BUCKET_EARLIER to byBucket[BUCKET_EARLIER].orEmpty()
        )
    }

    if (uiState?.isLoading == true && alerts.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        ) {
            AlertsTopBar(onBack = onBack)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator()
            }
        }
        return
    }

    if (alerts.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(bottom = bottomBarPadding)
        ) {
            AlertsTopBar(onBack = onBack)
            EmptyState(
                icon = Icons.Outlined.NotificationsNone,
                title = stringResource(R.string.alerts_empty_title),
                body = stringResource(R.string.alerts_empty_body),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
        return
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.alerts_clear_all_title)) },
            text = {
                Text(
                    text = stringResource(R.string.alerts_clear_all_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel?.clearAllNotifications()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.alerts_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.space4,
                end = Spacing.space4,
                top = topInset + Spacing.space2,
                bottom = bottomBarPadding + Spacing.space6
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.space0_5)
        ) {
            item(key = "header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing.space3)
                ) {
                    if (onBack != null) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(44.dp)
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
                        Spacer(Modifier.height(Spacing.space3))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Eyebrow(stringResource(R.string.alerts_eyebrow))
                            Spacer(Modifier.height(Spacing.space2))
                            Text(
                                text = stringResource(R.string.alerts_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AnimatedVisibility(
                                visible = hasUnread,
                                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                                exit = fadeOut() + scaleOut(targetScale = 0.9f)
                            ) {
                                TextButton(
                                    onClick = {
                                        viewModel?.markAllAsRead()
                                    }
                                ) {
                                    Text(stringResource(R.string.alerts_mark_all_read))
                                }
                            }
                            TextButton(
                                onClick = { showClearDialog = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text(stringResource(R.string.alerts_clear_all))
                            }
                        }
                    }
                }
            }

            groups.forEach { (bucket, items) ->
                if (items.isNotEmpty()) {
                    item(key = "group-$bucket", contentType = "group_header") {
                        Text(
                            text = stringResource(
                                when (bucket) {
                                    BUCKET_TODAY -> R.string.alerts_group_today
                                    BUCKET_YESTERDAY -> R.string.alerts_group_yesterday
                                    else -> R.string.alerts_group_earlier
                                }
                            ).toUpperCase(ComposeLocale.current),
                            style = ExpressiveTextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                start = Spacing.space1,
                                top = Spacing.space3,
                                bottom = Spacing.space2
                            )
                        )
                    }
                    itemsIndexed(
                        items = items,
                        key = { _, notification -> notification.id },
                        contentType = { _, _ -> "alert_row" }
                    ) { index, notification ->
                        GroupedRow(
                            index = index,
                            count = items.size,
                            modifier = Modifier.animateItem(),
                            onClick = {
                                if (notification.unread) {
                                    viewModel?.markAsRead(notification.id)
                                }
                                onIssueClick(notification.ticketId)
                            }
                        ) {
                            AlertRow(notification)
                        }
                    }
                }
            }
        }

        StatusBarProtection(modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun AlertsTopBar(onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.space4, vertical = Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3)
    ) {
        if (onBack != null) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(44.dp)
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
        Text(
            text = stringResource(R.string.alerts_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlertRow(notification: AppNotification) {
    val isReply = notification.kind == AlertKind.Reply
    val tone = if (isReply) null else notification.status?.badgeTone()
    val container = tone?.container ?: MaterialTheme.colorScheme.secondaryContainer
    val content = tone?.content ?: MaterialTheme.colorScheme.onSecondaryContainer
    val unreadLabel = stringResource(R.string.alerts_unread)
    val typeLabel = when (notification.kind) {
        AlertKind.Status -> stringResource(notification.status?.labelRes ?: R.string.alerts_reply_label)
        AlertKind.Reply -> stringResource(R.string.alerts_reply_label)
    }

    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tone?.icon ?: Icons.Outlined.Forum,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(Spacing.space3))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = notification.issueTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedVisibility(
                    visible = notification.unread,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(Spacing.space2))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .semantics { contentDescription = unreadLabel }
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.space1))
            Text(
                text = notification.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(Spacing.space1))
            Text(
                text = stringResource(
                    R.string.alert_meta,
                    typeLabel,
                    notification.ticketId,
                    relativeTime(notification.at)
                ),
                style = ExpressiveTextStyles.dataSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
