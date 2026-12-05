package com.svce.issuegram.ui.profile

import android.content.ClipData
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svce.issuegram.R
import com.svce.issuegram.data.model.CivicIssueDto
import com.svce.issuegram.data.model.IssueFlagDto
import com.svce.issuegram.data.model.IssueStatus
import com.svce.issuegram.data.model.UserProfileDto
import com.svce.issuegram.ui.components.IssuegramMediaImage
import com.svce.issuegram.ui.components.badgeTone
import com.svce.issuegram.ui.motion.DigitRoll
import com.svce.issuegram.ui.motion.expressiveEntrance
import com.svce.issuegram.ui.theme.Expressive
import com.svce.issuegram.ui.theme.IssuegramShapeDefaults
import kotlinx.coroutines.launch

private const val UID_PREVIEW_PREFIX_LEN = 8
private const val UID_PREVIEW_SUFFIX_LEN = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel? = null,
    currentUser: UserProfileDto? = null,
    allIssues: List<CivicIssueDto> = emptyList(),
    onUpdateAvatar: (Uri) -> Unit = {},
    onUpdateName: (String, () -> Unit) -> Unit = { _, _ -> },
    onRemoveAvatar: () -> Unit = {},
    profileBusy: Boolean = false,
    onBack: (() -> Unit)? = null,
    onOpenIssue: (CivicIssueDto) -> Unit = {},
    onCreate: () -> Unit = {},
    errorMessage: String? = null,
    isModerator: Boolean = false,
    moderationFlags: List<IssueFlagDto> = emptyList(),
    onReviewFlag: (Long, String) -> Unit = { _, _ -> },
    bottomBarPadding: Dp = 0.dp,
    canOpenAdminPanel: Boolean = false,
    onOpenAdminPanel: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    val vmUser by viewModel?.currentUser?.collectAsState() ?: remember { mutableStateOf(null) }
    val vmIssues by viewModel?.userPostedIssues?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val vmAllIssues by viewModel?.allIssues?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val vmBusy by viewModel?.isBusy?.collectAsState() ?: remember { mutableStateOf(false) }
    val vmError by viewModel?.errorMessage?.collectAsState() ?: remember { mutableStateOf(null) }

    val effectiveBusy = profileBusy || vmBusy
    val effectiveErrorMessage = errorMessage ?: vmError

    val defaultReporterName = stringResource(R.string.profile_default_name)
    val defaultReporterBio = stringResource(R.string.profile_default_bio)
    val activeUser = currentUser ?: vmUser?.let { domainUser ->
        UserProfileDto(
            id = domainUser.id,
            username = domainUser.username,
            displayName = domainUser.displayName,
            avatarUrl = domainUser.avatarUrl,
            email = domainUser.email,
            bio = domainUser.bio,
            isAdmin = domainUser.isAdmin
        )
    } ?: UserProfileDto(
        id = "",
        username = "citizen",
        displayName = defaultReporterName,
        avatarUrl = null,
        email = "",
        bio = defaultReporterBio,
        isAdmin = false
    )
    val isAdminEffective = activeUser.isAdmin
    val username = activeUser.username
    val avatarRef = activeUser.avatarUrl
    val userEmail = activeUser.email.orEmpty()

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel?.updateAvatar(uri)
            onUpdateAvatar(uri)
        }
    }

    val userPostedIssues = remember(allIssues, activeUser.id, vmIssues) {
        if (allIssues.isNotEmpty()) {
            allIssues.filter { it.authorId == activeUser.id }
        } else {
            vmIssues.mapIndexed { idx, it ->
                com.svce.issuegram.data.mapper.IssueMapper.toCivicDto(
                    issue = it,
                    id = idx.toLong() + 1,
                    authorId = activeUser.id,
                    authorUsername = activeUser.username
                )
            }
        }
    }
    val adminAllIssues = remember(allIssues, vmAllIssues) {
        if (allIssues.isNotEmpty()) {
            allIssues
        } else {
            vmAllIssues.mapIndexed { idx, it ->
                com.svce.issuegram.data.mapper.IssueMapper.toCivicDto(
                    issue = it,
                    id = idx.toLong() + 1,
                    authorId = it.reporterId.ifBlank { it.authorId.orEmpty() },
                    authorUsername = it.authorUsername ?: it.authorName
                )
            }
        }
    }
    val displayedIssues = if (isAdminEffective) adminAllIssues else userPostedIssues
    var issueToEdit by remember { mutableStateOf<CivicIssueDto?>(null) }
    var issueToDelete by remember { mutableStateOf<CivicIssueDto?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    val deleteSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (showPrivacyPolicy) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicy = false },
            title = { Text(stringResource(R.string.profile_privacy_policy)) },
            text = {
                Text(
                    text = stringResource(R.string.profile_privacy_policy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicy = false }) {
                    Text(stringResource(R.string.btn_close))
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!effectiveBusy) {
                    viewModel?.clearError()
                    showDeleteAccountDialog = false
                }
            },
            title = { Text(stringResource(R.string.profile_delete_account_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (canOpenAdminPanel) {
                            "Warning: deleting the Owner account permanently forfeits Admin Management Panel access and signs you out."
                        } else {
                            stringResource(R.string.profile_delete_account_body)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!effectiveErrorMessage.isNullOrBlank()) {
                        Text(
                            text = effectiveErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (viewModel != null) {
                            viewModel.deleteAccount {
                                showDeleteAccountDialog = false
                            }
                        } else {
                            showDeleteAccountDialog = false
                            onSignOut()
                        }
                    },
                    enabled = !effectiveBusy,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.profile_delete_account), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel?.clearError()
                        showDeleteAccountDialog = false
                    },
                    enabled = !effectiveBusy
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    if (issueToDelete != null) {
        val target = issueToDelete!!
        ModalBottomSheet(
            onDismissRequest = { if (!effectiveBusy) issueToDelete = null },
            sheetState = deleteSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.profile_delete_post_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.profile_ticket_prefix, target.ticketCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.profile_delete_post_body, target.title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { issueToDelete = null },
                        enabled = !effectiveBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_cancel), fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            val code = target.ticketCode
                            issueToDelete = null
                            viewModel?.deleteIssue(code)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !effectiveBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    val editSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (issueToEdit != null) {
        val target = issueToEdit!!
        var editTitle by remember(target) { mutableStateOf(target.title) }
        var editCaption by remember(target) { mutableStateOf(target.caption) }
        var editLocation by remember(target) { mutableStateOf(target.locationName) }

        val canSave = editTitle.trim().length in 3..100 && editCaption.trim().length in 5..500

        ModalBottomSheet(
            onDismissRequest = { if (!effectiveBusy) issueToEdit = null },
            sheetState = editSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.profile_edit_post_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.profile_ticket_prefix, target.ticketCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it.take(100) },
                    label = { Text(stringResource(R.string.profile_field_title)) },
                    isError = editTitle.trim().length !in 3..100,
                    supportingText = if (editTitle.trim().length !in 3..100) {
                        { Text("Title must be 3–100 characters.") }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editCaption,
                    onValueChange = { editCaption = it.take(500) },
                    label = { Text(stringResource(R.string.profile_field_description)) },
                    isError = editCaption.trim().length !in 5..500,
                    supportingText = if (editCaption.trim().length !in 5..500) {
                        { Text("Description must be at least 5 characters.") }
                    } else {
                        null
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editLocation,
                    onValueChange = { editLocation = it.take(160) },
                    label = { Text(stringResource(R.string.profile_field_location)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { issueToEdit = null },
                        enabled = !effectiveBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_cancel), fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            val ticketCode = target.ticketCode
                            val newT = editTitle.trim()
                            val newC = editCaption.trim()
                            val newL = editLocation.trim()
                            issueToEdit = null
                            viewModel?.editIssue(ticketCode, newT, newC, newL)
                        },
                        enabled = canSave && !effectiveBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.btn_save), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    var editingName by remember { mutableStateOf(false) }
    var editedName by remember(activeUser.displayName) { mutableStateOf(activeUser.displayName) }
    if (editingName) {
        AlertDialog(
            onDismissRequest = { if (!effectiveBusy) editingName = false },
            title = { Text(stringResource(R.string.profile_edit_name_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it.take(36) },
                        enabled = !effectiveBusy,
                        label = { Text(stringResource(R.string.profile_field_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val nameLength = editedName.trim().length
                    if (nameLength !in 2..36) {
                        Text(
                            text = stringResource(R.string.profile_name_length_error),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    effectiveErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sanitizedName = editedName.trim()
                        if (viewModel != null) {
                            viewModel.updateDisplayName(sanitizedName) { editingName = false }
                        } else {
                            onUpdateName(sanitizedName) { editingName = false }
                        }
                    },
                    enabled = !effectiveBusy && editedName.trim().length in 2..36
                ) { Text(stringResource(R.string.btn_save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingName = false },
                    enabled = !effectiveBusy
                ) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }

    val reportedCount = userPostedIssues.size
    val solvedCount = remember(userPostedIssues) { userPostedIssues.count { it.isResolved } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.CenterStart)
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
                Text(
                    text = stringResource(R.string.tab_profile),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // 1. Profile Picture in the Centre (Tap to change profile picture)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .clickable(enabled = !effectiveBusy) {
                    avatarPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
        ) {
            IssuegramMediaImage(
                mediaRef = avatarRef,
                contentDescription = stringResource(R.string.profile_picture_desc),
                contentScale = ContentScale.Crop,
                fallbackDrawableRes = R.drawable.avatar_placeholder,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Real Name and Email below Profile Picture
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.clickable(enabled = !effectiveBusy) {
                editedName = activeUser.displayName
                editingName = true
            }
        ) {
            Text(
                text = activeUser.displayName.takeIf { it.isNotBlank() } ?: username,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 0.3.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isAdminEffective) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.admin_verified_desc),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = stringResource(R.string.admin_badge),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (userEmail.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = userEmail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "@$username",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val userId = activeUser.id.takeIf { it.isNotBlank() && it != "user_me" }
        if (!userId.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            val clipboard = LocalClipboard.current
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val uidClipLabel = stringResource(R.string.profile_uid_clip_label)
            val uidCopiedMsg = stringResource(R.string.profile_uid_copied)
            val previewUid = if (userId.length > UID_PREVIEW_PREFIX_LEN + UID_PREVIEW_SUFFIX_LEN) {
                "${userId.take(UID_PREVIEW_PREFIX_LEN)}...${userId.takeLast(UID_PREVIEW_SUFFIX_LEN)}"
            } else {
                userId
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(uidClipLabel, userId)))
                        }
                        Toast
                            .makeText(context, uidCopiedMsg, Toast.LENGTH_SHORT)
                            .show()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.profile_uid_format, previewUid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.profile_copy_uid_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (effectiveBusy) androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        if (!effectiveErrorMessage.isNullOrBlank() && !editingName && !showDeleteAccountDialog) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = effectiveErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (viewModel != null) {
                        TextButton(onClick = { viewModel.clearError() }) {
                            Text(stringResource(R.string.btn_dismiss), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (isAdminEffective) {
            // ADMIN VIEW: Accurate 5-stage status counts (Open, Acknowledged, Assigned, In Progress, Resolved)
            val adminCounts = remember(allIssues, vmAllIssues) {
                var open = 0
                var acknowledged = 0
                var assigned = 0
                var inProgress = 0
                var resolved = 0
                if (allIssues.isNotEmpty()) {
                    for (issue in allIssues) {
                        when (issue.status.trim().uppercase(java.util.Locale.US)) {
                            "OPEN" -> open++
                            "ACKNOWLEDGED", "REOPENED" -> acknowledged++
                            "ASSIGNED" -> assigned++
                            "IN_PROGRESS", "INPROGRESS" -> inProgress++
                            "RESOLVED" -> resolved++
                            else -> if (issue.isResolved) resolved++ else open++
                        }
                    }
                } else {
                    for (issue in vmAllIssues) {
                        when (issue.status) {
                            com.svce.issuegram.data.model.IssueStatus.Open -> open++
                            com.svce.issuegram.data.model.IssueStatus.Acknowledged,
                            com.svce.issuegram.data.model.IssueStatus.Reopened -> acknowledged++
                            com.svce.issuegram.data.model.IssueStatus.Assigned -> assigned++
                            com.svce.issuegram.data.model.IssueStatus.InProgress -> inProgress++
                            com.svce.issuegram.data.model.IssueStatus.Resolved -> resolved++
                        }
                    }
                }
                intArrayOf(open, acknowledged, assigned, inProgress, resolved)
            }
            val openCount = adminCounts[0]
            val acknowledgedCount = adminCounts[1]
            val assignedCount = adminCounts[2]
            val inProgressCount = adminCounts[3]
            val resolvedCount = adminCounts[4]

            val openTone = IssueStatus.Open.badgeTone()
            val acknowledgedTone = IssueStatus.Acknowledged.badgeTone()
            val assignedTone = IssueStatus.Assigned.badgeTone()
            val inProgressTone = IssueStatus.InProgress.badgeTone()
            val resolvedTone = IssueStatus.Resolved.badgeTone()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Open & Acknowledged
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatusMetricCard(
                        modifier = Modifier.weight(1f),
                        count = openCount,
                        label = stringResource(R.string.status_open),
                        icon = openTone.icon,
                        iconTint = openTone.content,
                        iconBg = openTone.container
                    )
                    AdminStatusMetricCard(
                        modifier = Modifier.weight(1f),
                        count = acknowledgedCount,
                        label = stringResource(R.string.status_acknowledged),
                        icon = acknowledgedTone.icon,
                        iconTint = acknowledgedTone.content,
                        iconBg = acknowledgedTone.container
                    )
                }

                // Row 2: Assigned & In Progress
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatusMetricCard(
                        modifier = Modifier.weight(1f),
                        count = assignedCount,
                        label = stringResource(R.string.status_assigned),
                        icon = assignedTone.icon,
                        iconTint = assignedTone.content,
                        iconBg = assignedTone.container
                    )
                    AdminStatusMetricCard(
                        modifier = Modifier.weight(1f),
                        count = inProgressCount,
                        label = stringResource(R.string.status_in_progress),
                        icon = inProgressTone.icon,
                        iconTint = inProgressTone.content,
                        iconBg = inProgressTone.container
                    )
                }

                // Row 3: Resolved
                AdminStatusMetricCard(
                    modifier = Modifier.fillMaxWidth(),
                    count = resolvedCount,
                    label = stringResource(R.string.status_resolved),
                    icon = resolvedTone.icon,
                    iconTint = resolvedTone.content,
                    iconBg = resolvedTone.container
                )
            }
        } else {
            // NORMAL USER VIEW: Reported & Solved metrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Item 1 (Left): Reported Issues
                Card(
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        bottomStart = 16.dp,
                        topEnd = 4.dp,
                        bottomEnd = 4.dp
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_report_alert),
                                contentDescription = stringResource(R.string.profile_reported_desc),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.Center
                        ) {
                            DigitRoll(
                                text = "$reportedCount",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = stringResource(R.string.profile_reported_count),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Item 2 (Right): Solved Issues
                Card(
                    shape = RoundedCornerShape(
                        topStart = 4.dp,
                        bottomStart = 4.dp,
                        topEnd = 16.dp,
                        bottomEnd = 16.dp
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Expressive.extendedColors.positiveContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = stringResource(R.string.profile_solved_desc),
                                tint = Expressive.extendedColors.onPositiveContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.Center
                        ) {
                            DigitRoll(
                                text = "$solvedCount",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = stringResource(R.string.profile_solved_count),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 4. List Items Section: All Civic Reports (Admin) or Posted Issues (Citizen)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isAdminEffective) {
                    "All Civic Reports"
                } else {
                    stringResource(R.string.profile_posted_issues_title)
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${displayedIssues.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Segmented List Item Stack
        if (displayedIssues.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isAdminEffective) {
                            "No civic reports yet."
                        } else {
                            stringResource(R.string.profile_empty_posted)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isAdminEffective) {
                        TextButton(onClick = onCreate) {
                            Text(
                                text = stringResource(R.string.profile_report_issue),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                displayedIssues.forEachIndexed { index, issue ->
                    key(issue.ticketCode) {
                        val itemShape = when {
                            displayedIssues.size == 1 -> RoundedCornerShape(16.dp)
                            index == 0 -> IssuegramShapeDefaults.topListItemShape
                            index == displayedIssues.size - 1 -> IssuegramShapeDefaults.bottomListItemShape
                            else -> IssuegramShapeDefaults.middleListItemShape
                        }

                        val canManageIssue = issue.authorId.isNotBlank() &&
                            activeUser.id.isNotBlank() &&
                            issue.authorId == activeUser.id

                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (!canManageIssue) return@rememberSwipeToDismissBoxState false
                                when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        issueToEdit = issue
                                        false
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        issueToDelete = issue
                                        false
                                    }
                                    SwipeToDismissBoxValue.Settled -> false
                                }
                            }
                        )

                        val timestampLabel = remember(issue.createdAt) {
                            com.svce.issuegram.domain.displayTime(issue.createdAt)
                        }
                        val thumbRef = issue.mediaUrls.firstOrNull()

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = canManageIssue,
                            enableDismissFromEndToStart = canManageIssue,
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                val color = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                }
                                val alignment = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                    SwipeToDismissBoxValue.Settled -> Alignment.Center
                                }
                                val tint = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.onPrimaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.onErrorContainer
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(itemShape)
                                        .background(color)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = alignment
                                ) {
                                    when (direction) {
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = stringResource(R.string.btn_edit),
                                                    tint = tint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.btn_edit),
                                                    color = tint,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.btn_delete),
                                                    color = tint,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = stringResource(R.string.btn_delete),
                                                    tint = tint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            },
                            modifier = Modifier
                                .expressiveEntrance(index)
                                .clip(itemShape)
                        ) {
                            Card(
                                onClick = { onOpenIssue(issue) },
                                shape = itemShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Issue Image Thumbnail
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        IssuegramMediaImage(
                                            mediaRef = thumbRef,
                                            contentDescription = issue.title,
                                            contentScale = ContentScale.Crop,
                                            fallbackDrawableRes = R.drawable.image_placeholder,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    // Spacious 3-line info stack: Title, Location, Quiet Status + ID + Time
                                    val statusColor = if (issue.isResolved) {
                                        Expressive.extendedColors.positive
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                    val statusLabel = stringResource(profileIssueStatusLabelRes(issue.status, issue.isResolved))
                                    val metaLine = remember(statusLabel, issue.ticketCode, timestampLabel) {
                                        listOf(statusLabel, issue.ticketCode, timestampLabel)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = issue.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (issue.locationName.isNotBlank()) {
                                            Text(
                                                text = issue.locationName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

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
                                                text = metaLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Trailing Edit / Delete menu only for the post's own author (admins cannot edit/delete others' posts)
                                    if (canManageIssue) {
                                        var menuExpanded by remember(issue.ticketCode) { mutableStateOf(false) }
                                        Box {
                                            IconButton(
                                                onClick = { menuExpanded = true },
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.MoreVert,
                                                    contentDescription = stringResource(R.string.profile_post_actions),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.btn_edit)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Edit, contentDescription = null)
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        issueToEdit = issue
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            stringResource(R.string.btn_delete),
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Outlined.Delete,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        issueToDelete = issue
                                                    }
                                                )
                                            }
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isModerator) {
            val pendingFlags = remember(moderationFlags) {
                moderationFlags.filter { it.moderationStatus == "PENDING" }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.profile_moderation_queue),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(R.string.profile_moderation_pending_count, pendingFlags.size),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (pendingFlags.isEmpty()) {
                Text(
                    text = stringResource(R.string.profile_moderation_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pendingFlags.forEach { flag ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_moderation_item_title, flag.issueId, flag.reason),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = com.svce.issuegram.domain.displayTime(flag.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { onReviewFlag(flag.id, "REVIEWED_KEPT") }
                                    ) { Text(stringResource(R.string.profile_moderation_keep)) }
                                    TextButton(
                                        onClick = { onReviewFlag(flag.id, "REVIEWED_ACTIONED") }
                                    ) { Text(stringResource(R.string.profile_moderation_actioned)) }
                                    TextButton(
                                        onClick = { onReviewFlag(flag.id, "DISMISSED") }
                                    ) { Text(stringResource(R.string.btn_dismiss)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        // Clean grouped account actions container
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (canOpenAdminPanel) {
                    ProfileActionRow(
                        icon = Icons.Outlined.AdminPanelSettings,
                        label = stringResource(R.string.admin_panel_title),
                        tint = MaterialTheme.colorScheme.primary,
                        showChevron = true,
                        enabled = !effectiveBusy,
                        onClick = onOpenAdminPanel
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
                ProfileActionRow(
                    icon = Icons.Outlined.Policy,
                    label = stringResource(R.string.profile_privacy_policy),
                    tint = MaterialTheme.colorScheme.onSurface,
                    showChevron = true,
                    enabled = !effectiveBusy,
                    onClick = { showPrivacyPolicy = true }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                ProfileActionRow(
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    label = stringResource(R.string.profile_sign_out),
                    tint = MaterialTheme.colorScheme.onSurface,
                    showChevron = false,
                    enabled = !effectiveBusy,
                    onClick = {
                        if (viewModel != null) {
                            viewModel.signOut()
                        } else {
                            onSignOut()
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                ProfileActionRow(
                    icon = Icons.Outlined.Delete,
                    label = stringResource(R.string.profile_delete_account),
                    tint = MaterialTheme.colorScheme.error,
                    showChevron = false,
                    enabled = !effectiveBusy,
                    onClick = { showDeleteAccountDialog = true }
                )
            }
        }
        Spacer(modifier = Modifier.height(bottomBarPadding + 24.dp))
    }
}

private fun profileIssueStatusLabelRes(rawStatus: String, isResolved: Boolean): Int {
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

@Composable
private fun ProfileActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    showChevron: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = if (enabled) 0.85f else 0.4f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AdminStatusMetricCard(
    modifier: Modifier = Modifier,
    count: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                verticalArrangement = Arrangement.Center
            ) {
                DigitRoll(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
