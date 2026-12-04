package com.svce.issuegram.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.svce.issuegram.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminManagementBottomSheet(
    viewModel: AdminViewModel,
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    currentUid: String? = null,
    modifier: Modifier = Modifier
) {
    var adminTargetUid by remember { mutableStateOf("") }
    val isBusy by viewModel.isBusy.collectAsState()
    val sheetContext = LocalContext.current
    val failedText = stringResource(R.string.action_failed)
    val demotedToastTemplate = stringResource(R.string.admin_demoted_toast, "%1\$s")
    val promotedToastTemplate = stringResource(R.string.admin_promoted_toast, "%1\$s")
    val trimmedUid = adminTargetUid.trim()
    val isSelf = !currentUid.isNullOrBlank() && trimmedUid == currentUid

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismissRequest() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.admin_panel_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.admin_panel_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = adminTargetUid,
                onValueChange = { adminTargetUid = it.trim() },
                enabled = !isBusy,
                label = { Text(stringResource(R.string.admin_target_uid_label)) },
                placeholder = { Text(stringResource(R.string.admin_target_uid_placeholder)) },
                supportingText = if (isSelf) {
                    { Text("Self-demotion is disabled to protect Owner access.") }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val uid = trimmedUid
                        viewModel.setAdminStatus(uid, isAdmin = false, currentUid = currentUid) { result ->
                            result.onSuccess {
                                Toast.makeText(sheetContext, String.format(demotedToastTemplate, uid), Toast.LENGTH_SHORT).show()
                                adminTargetUid = ""
                                onDismissRequest()
                            }.onFailure { err ->
                                Toast.makeText(sheetContext, err.localizedMessage ?: failedText, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = !isBusy && trimmedUid.isNotEmpty() && !isSelf,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.admin_demote), fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        val uid = trimmedUid
                        viewModel.setAdminStatus(uid, isAdmin = true, currentUid = currentUid) { result ->
                            result.onSuccess {
                                Toast.makeText(sheetContext, String.format(promotedToastTemplate, uid), Toast.LENGTH_SHORT).show()
                                adminTargetUid = ""
                                onDismissRequest()
                            }.onFailure { err ->
                                Toast.makeText(sheetContext, err.localizedMessage ?: failedText, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = !isBusy && trimmedUid.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.admin_promote), fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
