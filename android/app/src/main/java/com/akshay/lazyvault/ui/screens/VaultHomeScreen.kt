package com.akshay.lazyvault.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.data.ConnectedClient
import com.akshay.lazyvault.ui.components.LazyVaultLogo
import com.akshay.lazyvault.ui.components.M3AmbientBackground
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3EmptyState
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3SectionCard
import com.akshay.lazyvault.ui.components.M3ShapeAnimation
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.components.M3SplitButton
import com.akshay.lazyvault.ui.components.M3SplitMenuItem
import com.akshay.lazyvault.ui.components.M3StatTile
import com.akshay.lazyvault.ui.state.VaultDestination
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.formatRelativeSeconds
import com.akshay.lazyvault.ui.state.formatShortHash
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MonoCodeStyle
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.ui.theme.tabularNums

/**
 * Pure Material 3 Expressive (M3E) Home Dashboard screen.
 * Contains hero share link card, optional notification permission banner,
 * 2x2 bento stats grid, active folder card, and connected clients list.
 * Zero fake data; zero in-app incoming transfer request banner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultHomeScreen(
    state: VaultUiState,
    actions: VaultUiActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Subtle Notification Permission Warning Banner (API 33+ when missing)
        if (!state.hasNotificationPermission) {
            item(key = "notif_warning") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ext.warningContainer,
                    contentColor = ext.onWarningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        M3ShapeBadge(
                            shape = M3OrganicShape.Gem,
                            size = 40.dp,
                            tone = M3BadgeTone.Warning,
                            solid = true,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Approval alerts paused",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.onWarningContainer,
                            )
                            Text(
                                text = "Allow notifications so incoming transfer requests appear as heads-up alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.onWarningContainer.copy(alpha = 0.88f),
                            )
                        }
                        Button(
                            onClick = actions::onRequestNotificationPermission,
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.warning,
                                contentColor = ext.onWarning,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Grant", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Expressive Hero Vault Share Link Card over subtle ambient organic shapes
        item(key = "hero_share") {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = cs.surfaceContainerLow,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp)),
            ) {
                M3AmbientBackground(
                    primaryShape = M3OrganicShape.Clover,
                    secondaryShape = M3OrganicShape.Cookie9,
                    tertiaryShape = M3OrganicShape.Flower,
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Brand badge + live node beacon
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            M3ShapeBadge(
                                shape = M3OrganicShape.Clover,
                                morphTo = M3OrganicShape.Cookie9,
                                size = 50.dp,
                                tone = M3BadgeTone.Primary,
                                solid = true,
                                animate = M3ShapeAnimation.Drift,
                            ) {
                                LazyVaultLogo(size = 25.dp)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "LazyVault",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = state.deviceName.ifBlank { "Android Storage Node" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            M3PillBadge(
                                text = if (state.isDaemonRunning) "Live" else "Idle",
                                tone = if (state.isDaemonRunning) M3BadgeTone.Success else M3BadgeTone.SurfaceHigh,
                                showPulseDot = state.isDaemonRunning,
                            )
                        }

                        // Monospace selectable Vault ID + Share URL container
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cs.surfaceContainerHigh.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "SHARE LINK",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = cs.primary,
                                    )
                                    SelectionContainer {
                                        Text(
                                            text = state.vaultId.ifBlank { "—" },
                                            style = MonoCodeStyle.copy(
                                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                            ).tabularNums(),
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                SelectionContainer {
                                    Text(
                                        text = state.displayShareUrl,
                                        style = MonoCodeStyle.copy(
                                            fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Open in any browser to browse metadata and request encrypted on-demand transfers directly from this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )

                        // Split button primary actions + quick QR & copy icon buttons (wraps cleanly on narrow/large-font screens)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            M3SplitButton(
                                label = "Share",
                                onClick = actions::onShareLink,
                                leadingIcon = Icons.Rounded.Share,
                                primaryDisabled = state.vaultId.isBlank(),
                                menuContentDescription = "More share link actions",
                                items = listOf(
                                    M3SplitMenuItem(
                                        id = "copy_link",
                                        label = "Copy Link",
                                        description = "Copy full web portal URL",
                                        icon = Icons.Rounded.Link,
                                        enabled = state.vaultId.isNotBlank(),
                                        onClick = actions::onCopyLink,
                                    ),
                                    M3SplitMenuItem(
                                        id = "copy_id",
                                        label = "Copy Vault ID",
                                        description = state.vaultId.ifBlank { "Not ready" },
                                        icon = Icons.Rounded.ContentCopy,
                                        enabled = state.vaultId.isNotBlank(),
                                        onClick = actions::onCopyVaultId,
                                    ),
                                    M3SplitMenuItem(
                                        id = "show_qr",
                                        label = "Show QR Code",
                                        description = "Scan from another device",
                                        icon = Icons.Rounded.QrCode2,
                                        enabled = state.vaultId.isNotBlank(),
                                        onClick = actions::onShowQrCode,
                                    ),
                                    M3SplitMenuItem(
                                        id = "regen_link",
                                        label = "Regenerate Link",
                                        description = "Revoke old link immediately",
                                        icon = Icons.Rounded.RestartAlt,
                                        destructive = true,
                                        onClick = actions::onOpenRegenerateDialog,
                                    ),
                                ),
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalIconButton(
                                    onClick = actions::onCopyLink,
                                    enabled = state.vaultId.isNotBlank(),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = cs.secondaryContainer,
                                        contentColor = cs.onSecondaryContainer,
                                    ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = "Copy share link" },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                FilledTonalIconButton(
                                    onClick = actions::onShowQrCode,
                                    enabled = state.vaultId.isNotBlank(),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = cs.tertiaryContainer,
                                        contentColor = cs.onTertiaryContainer,
                                    ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = "Show QR code" },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Bento Stats Grid
        item(key = "bento_stats") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3StatTile(
                        label = "Indexed Files",
                        value = state.fileCount.toString(),
                        sublabel = "Tap to browse",
                        icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                        shape = M3OrganicShape.Clover,
                        tone = M3BadgeTone.Primary,
                        onClick = { actions.onNavigate(VaultDestination.FILES) },
                        modifier = Modifier.weight(1f),
                    )
                    M3StatTile(
                        label = "Total Size",
                        value = state.formattedTotalSize,
                        sublabel = if (state.rootMerkleHash.isNotBlank()) {
                            "Root ${formatShortHash(state.rootMerkleHash)}"
                        } else {
                            "Merkle pending"
                        },
                        icon = Icons.Rounded.Storage,
                        shape = M3OrganicShape.Cookie9,
                        tone = M3BadgeTone.Secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3StatTile(
                        label = "Active Clients",
                        value = state.connectedClients.size.toString(),
                        sublabel = if (state.connectedClients.isEmpty()) "Waiting for peers" else "Connected now",
                        icon = Icons.Rounded.Devices,
                        shape = M3OrganicShape.Flower,
                        tone = if (state.connectedClients.isNotEmpty()) M3BadgeTone.Success else M3BadgeTone.Info,
                        modifier = Modifier.weight(1f),
                    )
                    M3StatTile(
                        label = "Link Expiry",
                        value = state.expiryButtonText,
                        sublabel = "Tap to change",
                        icon = Icons.Rounded.Schedule,
                        shape = M3OrganicShape.Arch,
                        tone = if (state.expirationSeconds == 0L) M3BadgeTone.Warning else M3BadgeTone.Tertiary,
                        onClick = actions::onOpenExpirationDialog,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Active Folder Card
        item(key = "active_folder") {
            M3SectionCard(
                contentPadding = PaddingValues(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3ShapeBadge(
                        shape = M3OrganicShape.Arch,
                        morphTo = M3OrganicShape.Squircle,
                        size = 44.dp,
                        tone = M3BadgeTone.Secondary,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Active Vault Folder",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = state.folderDisplayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (state.isCustomFolderSelected) {
                        TextButton(
                            onClick = actions::onResetFolder,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.isIndexing,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(PillShape),
                            color = cs.primary,
                            trackColor = cs.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                        )
                        Text(
                            text = state.indexingStatus.ifBlank { "Indexing vault files & Merkle root…" },
                            style = MaterialTheme.typography.bodySmall.tabularNums(),
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = actions::onPickFolder,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Choose Folder",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = actions::onReindex,
                        enabled = !state.isIndexing,
                        shape = PillShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isIndexing) Icons.Rounded.Sync else Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Re-index", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Connected Clients Section Header
        item(key = "clients_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Connected Clients",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                val count = state.connectedClients.size
                M3PillBadge(
                    text = if (count == 1) "1 Online" else "$count Online",
                    tone = if (count > 0) M3BadgeTone.Success else M3BadgeTone.SurfaceHigh,
                    showPulseDot = count > 0,
                )
            }
        }

        if (state.connectedClients.isEmpty()) {
            item(key = "clients_empty") {
                M3SectionCard(contentPadding = PaddingValues(vertical = 8.dp, horizontal = 12.dp)) {
                    M3EmptyState(
                        title = "No clients online",
                        subtitle = "Open your vault share link in any browser to establish an encrypted peer session.",
                        icon = Icons.Rounded.Devices,
                        shape = M3OrganicShape.Cookie7,
                        tone = M3BadgeTone.Info,
                        actionLabel = "Share Link",
                        onAction = actions::onShareLink,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = state.connectedClients,
                key = { _, client -> client.clientId },
            ) { index, client ->
                ConnectedClientCard(
                    client = client,
                    index = index,
                )
            }
        }
    }
}

@Composable
private fun ConnectedClientCard(
    client: ConnectedClient,
    index: Int,
) {
    val cs = MaterialTheme.colorScheme
    val avatarShape = when (index % 3) {
        0 -> M3OrganicShape.Cookie7
        1 -> M3OrganicShape.Flower
        else -> M3OrganicShape.Gem
    }
    val avatarTone = when (index % 3) {
        0 -> M3BadgeTone.Success
        1 -> M3BadgeTone.Info
        else -> M3BadgeTone.Tertiary
    }
    val initial = client.deviceName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"

    M3SectionCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            M3ShapeBadge(
                shape = avatarShape,
                morphTo = M3OrganicShape.Circle,
                size = 44.dp,
                tone = avatarTone,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = client.deviceName.ifBlank { "Web Client" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = client.ip.ifBlank { "Peer address unavailable" },
                    style = MonoCodeStyle.copy(
                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                    ).tabularNums(),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            M3PillBadge(
                text = formatRelativeSeconds(client.activeSecondsAgo),
                tone = if (client.activeSecondsAgo < 15L) M3BadgeTone.Success else M3BadgeTone.SurfaceHigh,
                showPulseDot = client.activeSecondsAgo < 5L,
            )
        }
    }
}
