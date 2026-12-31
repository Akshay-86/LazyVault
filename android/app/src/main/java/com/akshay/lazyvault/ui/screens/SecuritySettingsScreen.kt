package com.akshay.lazyvault.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MonoCodeStyle
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.ThemeMode
import com.akshay.lazyvault.ui.theme.ThemePreset
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.ui.theme.shapeFor
import com.akshay.lazyvault.ui.theme.tabularNums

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
