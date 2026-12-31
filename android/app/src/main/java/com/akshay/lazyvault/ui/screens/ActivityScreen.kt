package com.akshay.lazyvault.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.data.AuditLogEntry
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3EmptyState
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3SectionCard
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.state.ActivityFilter
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.formatActivityTime
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.tabularNums
import java.util.Locale

/**
 * Pure Material 3 Expressive (M3E) Transfer Activity & Audit Log screen.
 */
@Composable
fun ActivityScreen(
    state: VaultUiState,
    actions: VaultUiActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val filtered = state.filteredAuditLogs

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "activity_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface,
                        )
                        Text(
                            text = "${filtered.size} recorded lease${if (filtered.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall.tabularNums(),
                            color = cs.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = actions::onRefreshActivity,
                        shape = PillShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActivityFilter.entries.forEach { filter ->
                        val selected = state.activityFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { actions.onActivityFilterSelect(filter) },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else null,
                            shape = PillShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = cs.surfaceContainer,
                                labelColor = cs.onSurfaceVariant,
                                selectedContainerColor = cs.secondaryContainer,
                                selectedLabelColor = cs.onSecondaryContainer,
                                selectedLeadingIconColor = cs.onSecondaryContainer,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "activity_empty") {
                M3SectionCard(contentPadding = PaddingValues(8.dp)) {
                    if (state.auditLogs.isEmpty()) {
                        M3EmptyState(
                            title = "No transfer activity yet",
                            subtitle = "Approved, completed, rejected, and expired transfer leases will appear here.",
                            icon = Icons.Rounded.History,
                            shape = M3OrganicShape.Cookie12,
                            tone = M3BadgeTone.Info,
                        )
                    } else {
                        M3EmptyState(
                            title = "No entries match filter",
                            subtitle = "Try switching back to All to inspect every recorded audit event.",
                            icon = Icons.Rounded.History,
                            shape = M3OrganicShape.Cookie12,
                            tone = M3BadgeTone.Secondary,
                            actionLabel = "Show All",
                            onAction = { actions.onActivityFilterSelect(ActivityFilter.ALL) },
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = filtered,
                key = { idx, entry -> "${entry.requestId}_${entry.timestamp}_$idx" },
            ) { _, entry ->
                AuditTimelineCard(entry = entry)
            }
        }
    }
}

private data class AuditVisualMeta(
    val shape: M3OrganicShape,
    val tone: M3BadgeTone,
    val icon: ImageVector,
)

private fun auditVisualMeta(statusRaw: String): AuditVisualMeta {
    val s = statusRaw.uppercase(Locale.US)
    return when {
        s.contains("COMPLET") || s.contains("APPROV") || s.contains("SUCCESS") || s.contains("GRANT") -> AuditVisualMeta(
            shape = M3OrganicShape.Clover,
            tone = M3BadgeTone.Success,
            icon = Icons.Rounded.CheckCircle,
        )
        s.contains("REJECT") || s.contains("DEN") || s.contains("FAIL") || s.contains("ERROR") -> AuditVisualMeta(
            shape = M3OrganicShape.Gem,
            tone = M3BadgeTone.Error,
            icon = Icons.Rounded.Block,
        )
        s.contains("EXPIR") || s.contains("TIMEOUT") -> AuditVisualMeta(
            shape = M3OrganicShape.Arch,
            tone = M3BadgeTone.Warning,
            icon = Icons.Rounded.Schedule,
        )
        else -> AuditVisualMeta(
            shape = M3OrganicShape.Cookie12,
            tone = M3BadgeTone.Info,
            icon = Icons.Rounded.Info,
        )
    }
}

@Composable
private fun AuditTimelineCard(entry: AuditLogEntry) {
    val cs = MaterialTheme.colorScheme
    val visual = auditVisualMeta(entry.status)
    val fileName = entry.path.substringAfterLast('/').ifBlank { entry.path.ifBlank { "Unknown file" } }

    M3SectionCard(
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            M3ShapeBadge(
                shape = visual.shape,
                size = 44.dp,
                tone = visual.tone,
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    M3PillBadge(
                        text = entry.status.uppercase(Locale.US).ifBlank { "EVENT" },
                        tone = visual.tone,
                    )
                    Text(
                        text = formatActivityTime(entry.timestamp),
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = cs.onSurfaceVariant,
                    )
                }

                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (entry.transport.isNotBlank()) {
                        M3PillBadge(
                            text = entry.transport.uppercase(Locale.US),
                            tone = M3BadgeTone.SurfaceHigh,
                        )
                    }
                    Text(
                        text = entry.requester.ifBlank { "Unknown requester" },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (entry.details.isNotBlank()) {
                    Text(
                        text = entry.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
