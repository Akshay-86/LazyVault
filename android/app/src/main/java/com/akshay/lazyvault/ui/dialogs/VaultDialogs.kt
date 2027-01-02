package com.akshay.lazyvault.ui.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.data.CatalogItem
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.state.VaultDialog
import com.akshay.lazyvault.ui.state.VaultExpirationPresets
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.cleanReleaseNotes
import com.akshay.lazyvault.ui.state.displayFileName
import com.akshay.lazyvault.ui.state.formatFileSize
import com.akshay.lazyvault.ui.state.formatPublishedDate
import com.akshay.lazyvault.ui.state.formatShortHash
import com.akshay.lazyvault.ui.theme.BottomSheetShape
import com.akshay.lazyvault.ui.theme.DialogShape
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MonoCodeStyle
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.ui.theme.tabularNums
import com.akshay.lazyvault.update.AppUpdateState

/**
 * Convenience dispatcher hosting whichever M3E dialog or bottom sheet is active.
 */
@Composable
fun VaultDialogHost(
    state: VaultUiState,
    actions: VaultUiActions,
) {
    when (val dialog = state.activeDialog) {
        VaultDialog.None -> Unit
        is VaultDialog.FileActions -> FileActionsBottomSheet(
            item = dialog.item,
            onDismiss = actions::onDismissDialog,
            onCopyFileName = {
                actions.onCopyFileName(dialog.item)
                actions.onDismissDialog()
            },
            onCopySha256 = {
                actions.onCopyFileSha256(dialog.item)
                actions.onDismissDialog()
            },
            onCopyDirectUrl = {
                actions.onCopyDirectUrl(dialog.item)
                actions.onDismissDialog()
            },
            onCopyCurlCommand = {
                actions.onCopyCurlCommand(dialog.item)
                actions.onDismissDialog()
            },
            onShareCurlCommand = {
                actions.onShareCurlCommand(dialog.item)
                actions.onDismissDialog()
            },
            onShareMetadata = {
                actions.onShareFileMetadata(dialog.item)
                actions.onDismissDialog()
            },
        )
        is VaultDialog.QrCode -> QrCodeDialog(
            url = dialog.url,
            bitmap = dialog.bitmap,
            onDismiss = actions::onDismissDialog,
            onCopyLink = actions::onCopyLink,
            onShareLink = actions::onShareLink,
        )
        VaultDialog.ChangePassword -> ChangePasswordDialog(
            currentPassword = state.vaultPassword,
            isPasswordProtected = state.isPasswordProtected,
            onDismiss = actions::onDismissDialog,
            onSavePassword = { newPass ->
                actions.onSavePassword(newPass)
                actions.onDismissDialog()
            },
            onClearPassword = {
                actions.onClearPassword()
                actions.onDismissDialog()
            },
        )
        VaultDialog.Expiration -> ExpirationDialog(
            currentSeconds = state.expirationSeconds,
            onDismiss = actions::onDismissDialog,
            onSelectExpiration = { seconds ->
                actions.onSelectExpiration(seconds)
                actions.onDismissDialog()
            },
        )
        VaultDialog.RegenerateLink -> RegenerateLinkDialog(
            onDismiss = actions::onDismissDialog,
            onConfirm = {
                actions.onConfirmRegenerateLink()
                actions.onDismissDialog()
            },
        )
    }

    if (state.activeDialog == VaultDialog.None &&
        state.appUpdate.showUpdateDialog &&
        state.appUpdate.updateInfo != null
    ) {
        UpdateAvailableDialog(
            appUpdate = state.appUpdate,
            onDismiss = actions::onDismissUpdateDialog,
            onPrimaryAction = actions::onDownloadOrInstallUpdate,
            onCancelDownload = actions::onCancelUpdateDownload,
            onOpenReleasePage = actions::onOpenReleasePage,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionsBottomSheet(
    item: CatalogItem,
    onDismiss: () -> Unit,
    onCopyFileName: () -> Unit,
    onCopySha256: () -> Unit,
    onCopyDirectUrl: () -> Unit,
    onCopyCurlCommand: () -> Unit,
    onShareCurlCommand: () -> Unit,
    onShareMetadata: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val fileName = item.displayFileName

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetShape,
        containerColor = cs.surfaceContainerHigh,
        contentColor = cs.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                M3PillBadge(text = formatFileSize(item.size), tone = M3BadgeTone.Primary)
                if (item.sha256.isNotBlank()) {
                    M3PillBadge(text = formatShortHash(item.sha256), tone = M3BadgeTone.SurfaceHigh)
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
            Spacer(Modifier.height(4.dp))

            BottomSheetActionRow(
                icon = Icons.Rounded.Terminal,
                title = "Copy CI/CD cURL Command",
                subtitle = "Ready-to-run download snippet",
                onClick = onCopyCurlCommand,
            )
            BottomSheetActionRow(
                icon = Icons.Rounded.Link,
                title = "Copy Direct Download URL",
                subtitle = "Authenticated endpoint link",
                onClick = onCopyDirectUrl,
            )
            BottomSheetActionRow(
                icon = Icons.Rounded.Fingerprint,
                title = "Copy SHA-256 Checksum",
                subtitle = item.sha256.ifBlank { "Unavailable" },
                enabled = item.sha256.isNotBlank(),
                onClick = onCopySha256,
            )
            BottomSheetActionRow(
                icon = Icons.Rounded.ContentCopy,
                title = "Copy File Name",
                subtitle = fileName,
                onClick = onCopyFileName,
            )
            BottomSheetActionRow(
                icon = Icons.Rounded.Share,
                title = "Share cURL Command",
                subtitle = "Send command via share sheet",
                onClick = onShareCurlCommand,
            )
            BottomSheetActionRow(
                icon = Icons.Rounded.Share,
                title = "Share File Metadata",
                subtitle = "Share name, size & SHA-256",
                onClick = onShareMetadata,
            )
        }
    }
}

@Composable
private fun BottomSheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.38f),
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun QrCodeDialog(
    url: String,
    bitmap: ImageBitmap?,
    onDismiss: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = cs.surfaceContainerHigh,
        tonalElevation = 0.dp,
        icon = {
            M3ShapeBadge(
                shape = M3OrganicShape.Cookie9,
                size = 48.dp,
                tone = M3BadgeTone.Primary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = "Scan to Access Vault",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // High-contrast padded white rounded frame for reliable camera scanning
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    modifier = Modifier.size(220.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Vault share link QR code",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            CircularProgressIndicator(
                                color = cs.primary,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SelectionContainer {
                        Text(
                            text = url,
                            style = MonoCodeStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            ),
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onCopyLink,
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Link", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onShareLink,
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Close", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@Composable
fun ChangePasswordDialog(
    currentPassword: String,
    isPasswordProtected: Boolean,
    onDismiss: () -> Unit,
    onSavePassword: (String) -> Unit,
    onClearPassword: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var draft by remember(currentPassword) { mutableStateOf(currentPassword) }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = cs.surfaceContainerHigh,
        tonalElevation = 0.dp,
        icon = {
            M3ShapeBadge(
                shape = M3OrganicShape.Clover,
                size = 48.dp,
                tone = M3BadgeTone.Primary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = "Vault Passcode",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Clients must provide this passcode to view your catalog or request encrypted transfers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("New passcode") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { visible = !visible },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (visible) "Hide passcode" else "Show passcode"
                                },
                        ) {
                            Icon(
                                imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = cs.surfaceContainer,
                        unfocusedContainerColor = cs.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isPasswordProtected) {
                    FilledTonalButton(
                        onClick = onClearPassword,
                        shape = PillShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.surfaceContainerHighest,
                            contentColor = cs.onSurface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Clear Password", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSavePassword(draft.trim()) },
                enabled = draft.trim().isNotEmpty(),
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@Composable
fun ExpirationDialog(
    currentSeconds: Long,
    onDismiss: () -> Unit,
    onSelectExpiration: (Long) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = cs.surfaceContainerHigh,
        tonalElevation = 0.dp,
        icon = {
            M3ShapeBadge(
                shape = M3OrganicShape.Arch,
                size = 48.dp,
                tone = M3BadgeTone.Tertiary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = "Link Expiration",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VaultExpirationPresets.forEach { preset ->
                    val selected = currentSeconds == preset.seconds
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) cs.secondaryContainer else cs.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(role = Role.RadioButton) { onSelectExpiration(preset.seconds) }
                            .heightIn(min = 56.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        cs.onSecondaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        cs.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@Composable
fun RegenerateLinkDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = cs.surfaceContainerHigh,
        tonalElevation = 0.dp,
        icon = {
            M3ShapeBadge(
                shape = M3OrganicShape.Gem,
                size = 52.dp,
                tone = M3BadgeTone.Error,
                solid = true,
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        title = {
            Text(
                text = "Revoke & Regenerate?",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Text(
                text = "The current Vault ID and share URL will be immediately deleted and denied by Firestore and any configured broker. A brand-new link will be generated.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onConfirm,
                shape = PillShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.errorContainer,
                    contentColor = cs.onErrorContainer,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Revoke & Regenerate", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateAvailableDialog(
    appUpdate: AppUpdateState,
    onDismiss: () -> Unit,
    onPrimaryAction: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
) {
    val info = appUpdate.updateInfo ?: return
    val cs = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors
    val notes = remember(info.releaseNotes) { cleanReleaseNotes(info.releaseNotes, maxLines = 18) }
    val publishedLabel = remember(info.publishedAt) { formatPublishedDate(info.publishedAt) }

    val badgeTone = when {
        appUpdate.isDownloading -> M3BadgeTone.Info
        appUpdate.isDownloaded -> M3BadgeTone.Success
        appUpdate.isUpdateAvailable -> M3BadgeTone.Success
        else -> M3BadgeTone.Primary
    }

    AlertDialog(
        onDismissRequest = { if (!appUpdate.isDownloading) onDismiss() },
        shape = DialogShape,
        containerColor = cs.surfaceContainerHigh,
        tonalElevation = 0.dp,
        icon = {
            M3ShapeBadge(
                shape = M3OrganicShape.Cookie12,
                morphTo = M3OrganicShape.Flower,
                size = 52.dp,
                tone = badgeTone,
                active = appUpdate.isDownloaded || appUpdate.isUpdateAvailable,
            ) {
                Icon(
                    imageVector = if (appUpdate.isDownloaded) {
                        Icons.Rounded.DownloadDone
                    } else {
                        Icons.Rounded.SystemUpdate
                    },
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        title = {
            Text(
                text = when {
                    appUpdate.isDownloading -> "Downloading Update"
                    appUpdate.isDownloaded -> "Ready to Install"
                    else -> "Update Available"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = info.displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNums(),
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!info.commitSha.isNullOrBlank()) {
                        Surface(
                            shape = PillShape,
                            color = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        ) {
                            Text(
                                text = info.commitSha,
                                style = MonoCodeStyle.copy(
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                    fontWeight = FontWeight.SemiBold,
                                ).tabularNums(),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    } else if (info.tagName.isNotBlank()) {
                        M3PillBadge(
                            text = info.tagName,
                            tone = M3BadgeTone.Primary,
                            tabularNums = true,
                        )
                    }
                    if (!info.targetAbi.isNullOrBlank()) {
                        M3PillBadge(
                            text = info.targetAbi,
                            tone = M3BadgeTone.Secondary,
                            tabularNums = true,
                        )
                    }
                    if (info.apkSizeBytes > 0L) {
                        M3PillBadge(
                            text = formatFileSize(info.apkSizeBytes),
                            tone = M3BadgeTone.Surface,
                            tabularNums = true,
                        )
                    }
                }

                if (!publishedLabel.isNullOrBlank()) {
                    Text(
                        text = "Published $publishedLabel",
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (notes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary,
                            )
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall.tabularNums(),
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (!info.apkName.isNullOrBlank()) {
                    Text(
                        text = info.apkName,
                        style = MonoCodeStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        ).tabularNums(),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (appUpdate.isDownloading) {
                    val progress = appUpdate.downloadProgress
                    val bytesLabel = when {
                        appUpdate.totalBytes > 0L ->
                            "${formatFileSize(appUpdate.downloadedBytes)} / ${formatFileSize(appUpdate.totalBytes)}"
                        appUpdate.downloadedBytes > 0L ->
                            formatFileSize(appUpdate.downloadedBytes)
                        else -> "Starting download…"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bytesLabel,
                                style = MaterialTheme.typography.labelSmall.tabularNums(),
                                color = cs.onSurfaceVariant,
                            )
                            if (progress != null) {
                                Text(
                                    text = "${(progress * 100f).toInt().coerceIn(0, 100)}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold).tabularNums(),
                                    color = cs.primary,
                                )
                            }
                        }
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(PillShape),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(PillShape),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                            )
                        }
                    }
                }

                if (!appUpdate.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = appUpdate.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onErrorContainer,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextButton(
                        onClick = { onOpenReleasePage(info.htmlUrl) },
                        shape = PillShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Release Notes on GitHub",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        },
        dismissButton = {
            FilledTonalButton(
                onClick = if (appUpdate.isDownloading) onCancelDownload else onDismiss,
                shape = PillShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.surfaceContainerHighest,
                    contentColor = cs.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = if (appUpdate.isDownloading) "Cancel" else "Later",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onPrimaryAction,
                enabled = !appUpdate.isDownloading,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (appUpdate.isDownloaded) ext.success else cs.primary,
                    contentColor = if (appUpdate.isDownloaded) ext.onSuccess else cs.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = when {
                        appUpdate.isDownloading -> "Downloading…"
                        appUpdate.isDownloaded -> "Install"
                        else -> "Update Now"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}
