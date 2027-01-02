package com.akshay.lazyvault.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3ConnectedButtonGroup
import com.akshay.lazyvault.ui.components.M3ConnectedOption
import com.akshay.lazyvault.ui.components.M3ExpressiveSwitch
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3SectionCard
import com.akshay.lazyvault.ui.components.M3ShapeAnimation
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.cleanReleaseNotes
import com.akshay.lazyvault.ui.state.formatFileSize
import com.akshay.lazyvault.ui.state.formatPublishedDate
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MonoCodeStyle
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.ThemeMode
import com.akshay.lazyvault.ui.theme.ThemePreset
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.ui.theme.shapeFor
import com.akshay.lazyvault.ui.theme.tabularNums
import com.akshay.lazyvault.update.AppUpdateState
import com.akshay.lazyvault.update.UpdateChannel
import com.akshay.lazyvault.update.UpdateManager

/**
 * Pure Material 3 Expressive (M3E) Security, Background Node & Theme Appearance screen.
 */
@Composable
fun SecuritySettingsScreen(
    state: VaultUiState,
    actions: VaultUiActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors
    var revealPasscode by remember { mutableStateOf(false) }
    var brokerDraft by remember(state.backendUrl) { mutableStateOf(state.backendUrl) }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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
        item(key = "sec_header") {
            Text(
                text = "Security & Node",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        // Section 1: Zero-Trust Security
        item(key = "section_security_label") {
            SectionEyebrow("ZERO-TRUST SECURITY")
        }

        // Password Protection Card
        item(key = "card_password") {
            M3SectionCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3ShapeBadge(
                        shape = M3OrganicShape.Clover,
                        size = 44.dp,
                        tone = if (state.isPasswordProtected) M3BadgeTone.Success else M3BadgeTone.Warning,
                    ) {
                        Icon(
                            imageVector = if (state.isPasswordProtected) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Passcode Protection",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = if (state.isPasswordProtected) {
                                "Clients must enter this passcode to access files."
                            } else {
                                "No passcode set — anyone with your link can request files."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    M3PillBadge(
                        text = if (state.isPasswordProtected) "Active" else "Off",
                        tone = if (state.isPasswordProtected) M3BadgeTone.Success else M3BadgeTone.Warning,
                    )
                }

                if (state.isPasswordProtected) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (revealPasscode) state.vaultPassword else "•".repeat(state.vaultPassword.length.coerceAtLeast(6)),
                                style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { revealPasscode = !revealPasscode },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics {
                                        contentDescription = if (revealPasscode) "Hide passcode" else "Reveal passcode"
                                    },
                            ) {
                                Icon(
                                    imageVector = if (revealPasscode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = actions::onOpenPasswordDialog,
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = if (state.isPasswordProtected) "Change Passcode" else "Set Passcode",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    if (state.isPasswordProtected) {
                        FilledTonalButton(
                            onClick = actions::onClearPassword,
                            shape = PillShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.surfaceContainerHighest,
                                contentColor = cs.onSurface,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Remove", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Link Expiration Card
        item(key = "card_expiration") {
            M3SectionCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3ShapeBadge(
                        shape = M3OrganicShape.Arch,
                        size = 44.dp,
                        tone = if (state.expirationSeconds == 0L) M3BadgeTone.Warning else M3BadgeTone.Tertiary,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Link Expiration",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Control how long your share URL remains valid.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    M3PillBadge(
                        text = state.expiryBadgeText,
                        tone = if (state.expirationSeconds == 0L) M3BadgeTone.Warning else M3BadgeTone.Tertiary,
                    )
                }

                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = actions::onOpenExpirationDialog,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Change Expiration Window", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Regenerate Vault ID Card (Warning Tonal Container)
        item(key = "card_regenerate") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = ext.warningContainer,
                contentColor = ext.onWarningContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        M3ShapeBadge(
                            shape = M3OrganicShape.Gem,
                            size = 44.dp,
                            tone = M3BadgeTone.Warning,
                            solid = true,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Regenerate Vault ID",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.onWarningContainer,
                            )
                            Text(
                                text = "Immediately revokes your current link in Firestore and generates a fresh share URL.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.onWarningContainer.copy(alpha = 0.88f),
                            )
                        }
                    }

                    Button(
                        onClick = actions::onOpenRegenerateDialog,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.warning,
                            contentColor = ext.onWarning,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Revoke & Regenerate Link", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Section 2: Background Node
        item(key = "section_node_label") {
            SectionEyebrow("BACKGROUND NODE")
        }

        item(key = "card_daemon") {
            M3SectionCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3ShapeBadge(
                        shape = M3OrganicShape.Cookie9,
                        size = 44.dp,
                        tone = if (state.isDaemonRunning) M3BadgeTone.Success else M3BadgeTone.Info,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = state.deviceName.ifBlank { "LazyVault Node" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Foreground node listener",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    M3PillBadge(
                        text = if (state.isDaemonRunning) "Running" else "Standby",
                        tone = if (state.isDaemonRunning) M3BadgeTone.Success else M3BadgeTone.SurfaceHigh,
                        showPulseDot = state.isDaemonRunning,
                    )
                }

                Spacer(Modifier.height(14.dp))

                NodeMetaRow(
                    icon = Icons.Rounded.Wifi,
                    label = "Local IP",
                    value = state.localIp ?: "Unavailable",
                    monospace = true,
                )
                Spacer(Modifier.height(8.dp))
                NodeMetaRow(
                    icon = Icons.Rounded.CloudQueue,
                    label = "FCM Push Status",
                    value = state.fcmStatus,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (state.hasNotificationPermission) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (state.hasNotificationPermission) ext.success else ext.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.hasNotificationPermission) {
                        M3PillBadge(text = "Granted", tone = M3BadgeTone.Success)
                    } else {
                        TextButton(
                            onClick = actions::onRequestNotificationPermission,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Grant Permission", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = brokerDraft,
                    onValueChange = { brokerDraft = it },
                    label = { Text("Custom Broker URL (Optional)") },
                    placeholder = { Text("http://192.168.1.10:4000") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = cs.surfaceContainerHigh,
                        unfocusedContainerColor = cs.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { actions.onSaveBackendUrl(brokerDraft.trim()) },
                        enabled = brokerDraft.trim().isNotEmpty(),
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Save Broker", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = actions::onSimulateWakePush,
                        shape = PillShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.tertiaryContainer,
                            contentColor = cs.onTertiaryContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Test Wake Push", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }

        // Section 3: Appearance (M3E Theme)
        item(key = "section_appearance_label") {
            SectionEyebrow("APPEARANCE")
        }

        item(key = "card_theme") {
            M3SectionCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    M3ShapeBadge(
                        shape = state.themeSettings.seedPreset.shape,
                        morphTo = M3OrganicShape.Circle,
                        size = 44.dp,
                        tone = M3BadgeTone.Primary,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Material 3 Expressive",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Surface mode, dynamic color & expressive seed palette",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                M3ConnectedButtonGroup(
                    options = listOf(
                        M3ConnectedOption(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                        M3ConnectedOption(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                        M3ConnectedOption(ThemeMode.SYSTEM, "System", Icons.Rounded.BrightnessAuto),
                    ),
                    selected = state.themeSettings.mode,
                    onSelect = actions::onThemeModeChange,
                    fillMaxWidth = true,
                    compact = true,
                )

                Spacer(Modifier.height(14.dp))

                M3ExpressiveSwitch(
                    checked = state.themeSettings.dynamicColor && supportsDynamicColor,
                    onCheckedChange = actions::onDynamicColorChange,
                    enabled = supportsDynamicColor,
                    label = "Dynamic Color (Material You)",
                    description = if (supportsDynamicColor) {
                        "Derive colors from your device wallpaper (Android 12+)."
                    } else {
                        "Requires Android 12 (API 31) or higher — using seed palette below."
                    },
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Expressive Seed Swatches",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThemePreset.entries.forEach { preset ->
                        val selected = !state.themeSettings.dynamicColor && state.themeSettings.seedPreset == preset
                        val swatchColor = Color(android.graphics.Color.parseColor(preset.hex))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.RadioButton) {
                                    actions.onThemePresetChange(preset)
                                }
                                .padding(4.dp)
                                .semantics {
                                    contentDescription = "${preset.displayName} theme color"
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(shapeFor(if (selected) M3OrganicShape.Circle else preset.shape))
                                    .background(swatchColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Text(
                                text = preset.displayName.substringBefore(' '),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) cs.primary else cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        // Section 4: App Updates
        item(key = "section_updates_label") {
            SectionEyebrow("APP UPDATES")
        }

        item(key = "card_app_updates") {
            AppUpdatesCard(
                appUpdate = state.appUpdate,
                actions = actions,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppUpdatesCard(
    appUpdate: AppUpdateState,
    actions: VaultUiActions,
) {
    val cs = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors
    val info = appUpdate.updateInfo
    val versionLabel = "v${appUpdate.currentVersionName.removePrefix("v").removePrefix("V")}"
    val hasActionableUpdate = appUpdate.isUpdateAvailable || appUpdate.isDownloaded
    val hasDownloadableBuild = info?.apkUrl != null && (hasActionableUpdate || appUpdate.isDevBuild)

    val statusBadge: Pair<String, M3BadgeTone> = when {
        appUpdate.isDownloading -> "Downloading" to M3BadgeTone.Info
        appUpdate.isDownloaded -> "Ready to install" to M3BadgeTone.Success
        appUpdate.isUpdateAvailable -> "Update available" to M3BadgeTone.Success
        appUpdate.isChecking -> "Checking" to M3BadgeTone.Info
        appUpdate.errorMessage != null -> "Error" to M3BadgeTone.Error
        appUpdate.isDevBuild && appUpdate.channel == UpdateChannel.PRE_BUILDS -> "Dev build" to M3BadgeTone.Warning
        appUpdate.lastCheckedAtMillis != null -> "Up to date" to M3BadgeTone.SurfaceHigh
        else -> appUpdate.channel.label to M3BadgeTone.SurfaceHigh
    }
    val showStatusDot = appUpdate.isDownloading || appUpdate.isChecking

    val badgeTone = when {
        hasActionableUpdate -> M3BadgeTone.Success
        appUpdate.isDownloading || appUpdate.isChecking -> M3BadgeTone.Info
        appUpdate.errorMessage != null -> M3BadgeTone.Error
        appUpdate.isDevBuild && appUpdate.channel == UpdateChannel.PRE_BUILDS -> M3BadgeTone.Warning
        else -> M3BadgeTone.Primary
    }

    val badgeIcon = when {
        appUpdate.isDownloaded -> Icons.Rounded.DownloadDone
        appUpdate.isUpdateAvailable -> Icons.Rounded.NewReleases
        else -> Icons.Rounded.SystemUpdate
    }

    val releasePageUrl = info?.htmlUrl ?: UpdateManager.RELEASES_PAGE_URL

    M3SectionCard(contentPadding = PaddingValues(20.dp)) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            M3ShapeBadge(
                shape = M3OrganicShape.Cookie9,
                morphTo = M3OrganicShape.Flower,
                size = 44.dp,
                tone = badgeTone,
                active = hasActionableUpdate,
                animate = if (appUpdate.isChecking) M3ShapeAnimation.SpinSlow else M3ShapeAnimation.None,
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "App Updates",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                Text(
                    text = appUpdate.statusMessage ?: "Version $versionLabel",
                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            M3PillBadge(
                text = statusBadge.first,
                tone = statusBadge.second,
                showPulseDot = showStatusDot,
            )
        }

        Spacer(Modifier.height(12.dp))

        // Installed version + Commit SHA pills
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            M3PillBadge(
                text = versionLabel,
                tone = M3BadgeTone.SurfaceHigh,
                tabularNums = true,
            )
            if (appUpdate.currentCommitSha.isNotBlank()) {
                Surface(
                    shape = PillShape,
                    color = cs.surfaceContainerHigh,
                    contentColor = cs.onSurfaceVariant,
                ) {
                    Text(
                        text = appUpdate.currentCommitSha,
                        style = MonoCodeStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = FontWeight.SemiBold,
                        ).tabularNums(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Channel selector
        M3ConnectedButtonGroup(
            options = listOf(
                M3ConnectedOption(UpdateChannel.PRE_BUILDS, UpdateChannel.PRE_BUILDS.label, Icons.Rounded.Science),
                M3ConnectedOption(UpdateChannel.STABLE, UpdateChannel.STABLE.label, Icons.Rounded.Verified),
            ),
            selected = appUpdate.channel,
            onSelect = actions::onUpdateChannelChange,
            fillMaxWidth = true,
            compact = true,
        )

        Spacer(Modifier.height(12.dp))

        // Auto-check toggle
        M3ExpressiveSwitch(
            checked = appUpdate.autoCheckOnLaunch,
            onCheckedChange = actions::onAutoCheckUpdatesChange,
            label = "Auto-check on launch",
            description = "Silently check ${appUpdate.channel.label} when LazyVault opens.",
        )

        // Unknown-apps permission hint
        AnimatedVisibility(
            visible = appUpdate.needsUnknownSourcesPermission,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.warningContainer,
                contentColor = ext.onWarningContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Text(
                    text = "Allow LazyVault to install unknown apps in system settings. Installation will resume automatically when you return.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.onWarningContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        // Inline error banner with Retry
        AnimatedVisibility(
            visible = !appUpdate.errorMessage.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            val errorText = appUpdate.errorMessage.orEmpty()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.errorContainer,
                contentColor = cs.onErrorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = if (hasActionableUpdate) {
                            actions::onDownloadOrInstallUpdate
                        } else {
                            actions::onCheckForUpdates
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onErrorContainer,
                        )
                    }
                }
            }
        }

        // Expandable inline What's New panel
        AnimatedVisibility(
            visible = info != null && hasDownloadableBuild,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            if (info != null) {
                val notes = remember(info.releaseNotes) { cleanReleaseNotes(info.releaseNotes) }
                val publishedLabel = remember(info.publishedAt) { formatPublishedDate(info.publishedAt) }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = if (hasActionableUpdate) ext.success else cs.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = info.displayTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).tabularNums(),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!info.targetAbi.isNullOrBlank()) {
                                M3PillBadge(
                                    text = info.targetAbi,
                                    tone = M3BadgeTone.Primary,
                                    tabularNums = true,
                                )
                            }
                            if (info.apkSizeBytes > 0L) {
                                M3PillBadge(
                                    text = formatFileSize(info.apkSizeBytes),
                                    tone = M3BadgeTone.SurfaceHigh,
                                    tabularNums = true,
                                )
                            }
                            if (!publishedLabel.isNullOrBlank()) {
                                M3PillBadge(
                                    text = publishedLabel,
                                    tone = M3BadgeTone.SurfaceHigh,
                                    tabularNums = true,
                                )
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

                        if (notes.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                }
            }
        }

        // Download progress bar
        AnimatedVisibility(
            visible = appUpdate.isDownloading,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val progress = appUpdate.downloadProgress
                val bytesLabel = when {
                    appUpdate.totalBytes > 0L ->
                        "${formatFileSize(appUpdate.downloadedBytes)} / ${formatFileSize(appUpdate.totalBytes)}"
                    appUpdate.downloadedBytes > 0L ->
                        formatFileSize(appUpdate.downloadedBytes)
                    else -> "Preparing download…"
                }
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

        Spacer(Modifier.height(14.dp))

        // Primary action row
        when {
            appUpdate.isDownloading -> {
                FilledTonalButton(
                    onClick = actions::onCancelUpdateDownload,
                    shape = PillShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.surfaceContainerHighest,
                        contentColor = cs.onSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Cancel Download", style = MaterialTheme.typography.labelLarge)
                }
            }

            appUpdate.isDownloaded -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = actions::onDownloadOrInstallUpdate,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = ext.onSuccess,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Install Update", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = actions::onCheckForUpdates,
                        enabled = !appUpdate.isChecking,
                        shape = PillShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Check for updates",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            appUpdate.isUpdateAvailable -> {
                val sizeSuffix = info?.apkSizeBytes?.takeIf { it > 0L }?.let {
                    " (${formatFileSize(it)})"
                }.orEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = actions::onDownloadOrInstallUpdate,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = ext.onSuccess,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Download$sizeSuffix",
                            style = MaterialTheme.typography.labelLarge.tabularNums(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = actions::onCheckForUpdates,
                        enabled = !appUpdate.isChecking,
                        shape = PillShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Check for updates",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            appUpdate.isDevBuild && info?.apkUrl != null -> {
                val sizeSuffix = info.apkSizeBytes.takeIf { it > 0L }?.let {
                    " (${formatFileSize(it)})"
                }.orEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = actions::onCheckForUpdates,
                        enabled = !appUpdate.isChecking,
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        if (appUpdate.isChecking) {
                            CircularProgressIndicator(
                                color = cs.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Checking…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Check", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    FilledTonalButton(
                        onClick = actions::onDownloadOrInstallUpdate,
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Download$sizeSuffix",
                            style = MaterialTheme.typography.labelLarge.tabularNums(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            else -> {
                Button(
                    onClick = actions::onCheckForUpdates,
                    enabled = !appUpdate.isChecking,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    if (appUpdate.isChecking) {
                        CircularProgressIndicator(
                            color = cs.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Checking for Updates…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Check for Updates", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Subtle GitHub Releases link pill
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(
                onClick = { actions.onOpenReleasePage(releasePageUrl) },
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
                    text = "GitHub Releases",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun SectionEyebrow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun NodeMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (monospace) {
                MonoCodeStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize).tabularNums()
            } else {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tabularNums()
            },
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
