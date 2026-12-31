package com.akshay.lazyvault.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.data.CatalogItem
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3ConnectedButtonGroup
import com.akshay.lazyvault.ui.components.M3ConnectedOption
import com.akshay.lazyvault.ui.components.M3EmptyState
import com.akshay.lazyvault.ui.components.M3ExpressiveSwitch
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3SectionCard
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.state.FileCategory
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.classifyFileCategory
import com.akshay.lazyvault.ui.state.displayFileName
import com.akshay.lazyvault.ui.state.formatFileSize
import com.akshay.lazyvault.ui.state.formatShortDate
import com.akshay.lazyvault.ui.state.formatShortHash
import com.akshay.lazyvault.ui.state.isLargeFile
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MonoCodeStyle
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.tabularNums

/**
 * Pure Material 3 Expressive (M3E) Vault Files explorer screen.
 * Supports pill search bar, scrollable category FilterChips, List/Grid connected toggle,
 * inline SHA-256 toggle, organic file-type badges, large-file warning pills (>=100MB),
 * and clean empty states.
 */
@Composable
fun VaultFilesScreen(
    state: VaultUiState,
    actions: VaultUiActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val filteredFiles = state.filteredFiles
    val horizontalPadding = 16.dp
    val topPadding = contentPadding.calculateTopPadding() + 12.dp
    val bottomPadding = contentPadding.calculateBottomPadding() + 24.dp

    val headerControls: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row with title + indexed count pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Vault Files",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                )
                val countLabel = if (state.searchQuery.isNotBlank() || state.selectedCategory != FileCategory.ALL) {
                    "${filteredFiles.size} / ${state.allFiles.size}"
                } else {
                    "${state.allFiles.size} files"
                }
                M3PillBadge(
                    text = countLabel,
                    tone = M3BadgeTone.Primary,
                )
            }

            // Pill OutlinedTextField search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = actions::onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search files or SHA-256…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { actions.onSearchQueryChange("") },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Clear search query" },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cs.surfaceContainerLow,
                    unfocusedContainerColor = cs.surfaceContainerLow,
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = cs.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            )

            // Scrollable M3 FilterChip row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FileCategory.entries.forEach { category ->
                    val selected = state.selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { actions.onCategorySelect(category) },
                        label = {
                            Text(
                                text = category.label,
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

            // Compact control bar: List/Grid Connected Toggle + Show SHA-256 Switch
            M3SectionCard(
                containerColor = cs.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    M3ConnectedButtonGroup(
                        options = listOf(
                            M3ConnectedOption(
                                value = false,
                                label = "List",
                                icon = Icons.AutoMirrored.Rounded.ViewList,
                                contentDescription = "List view",
                            ),
                            M3ConnectedOption(
                                value = true,
                                label = "Grid",
                                icon = Icons.Rounded.GridView,
                                contentDescription = "Grid view",
                            ),
                        ),
                        selected = state.isGridView,
                        onSelect = actions::onToggleGridView,
                        compact = true,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "SHA-256",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        M3ExpressiveSwitch(
                            checked = state.showHashes,
                            onCheckedChange = actions::onToggleShowHashes,
                            modifier = Modifier.semantics {
                                contentDescription = "Toggle SHA-256 checksum visibility"
                            },
                        )
                    }
                }
            }
        }
    }

    val emptyContent: @Composable () -> Unit = {
        val hasFiles = state.allFiles.isNotEmpty()
        M3SectionCard(contentPadding = PaddingValues(8.dp)) {
            if (!hasFiles) {
                M3EmptyState(
                    title = "No files indexed yet",
                    subtitle = "Choose a folder on your device to hash and publish its catalog to your vault.",
                    icon = Icons.Rounded.FolderOpen,
                    shape = M3OrganicShape.Cookie9,
                    tone = M3BadgeTone.Primary,
                    actionLabel = "Choose Folder",
                    onAction = actions::onPickFolder,
                )
            } else {
                M3EmptyState(
                    title = "No matching files",
                    subtitle = "Try clearing your search text or selecting a different category filter.",
                    icon = Icons.Rounded.Search,
                    shape = M3OrganicShape.Flower,
                    tone = M3BadgeTone.Secondary,
                    actionLabel = "Clear Filters",
                    onAction = {
                        actions.onSearchQueryChange("")
                        actions.onCategorySelect(FileCategory.ALL)
                    },
                )
            }
        }
    }

    if (state.isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topPadding,
                bottom = bottomPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "files_header", span = { GridItemSpan(2) }) {
                headerControls()
            }
            if (filteredFiles.isEmpty()) {
                item(key = "files_empty", span = { GridItemSpan(2) }) {
                    emptyContent()
                }
            } else {
                gridItems(
                    items = filteredFiles,
                    key = { "${it.sha256}_${it.path}" },
                ) { item ->
                    VaultFileGridCard(
                        item = item,
                        showHash = state.showHashes,
                        onClick = { actions.onFileClick(item) },
                        onCopyHash = { actions.onCopyFileSha256(item) },
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topPadding,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "files_header") {
                headerControls()
            }
            if (filteredFiles.isEmpty()) {
                item(key = "files_empty") {
                    emptyContent()
                }
            } else {
                items(
                    items = filteredFiles,
                    key = { "${it.sha256}_${it.path}" },
                ) { item ->
                    VaultFileListCard(
                        item = item,
                        showHash = state.showHashes,
                        onClick = { actions.onFileClick(item) },
                        onCopyHash = { actions.onCopyFileSha256(item) },
                    )
                }
            }
        }
    }
}

private data class FileVisualMeta(
    val shape: M3OrganicShape,
    val tone: M3BadgeTone,
    val icon: ImageVector,
)

private fun fileVisualMeta(fileName: String): FileVisualMeta {
    return when (classifyFileCategory(fileName)) {
        FileCategory.MEDIA -> FileVisualMeta(
            shape = M3OrganicShape.Flower,
            tone = M3BadgeTone.Tertiary,
            icon = Icons.Rounded.Image,
        )
        FileCategory.DOCS -> FileVisualMeta(
            shape = M3OrganicShape.Arch,
            tone = M3BadgeTone.Primary,
            icon = Icons.Rounded.Description,
        )
        FileCategory.ARCHIVES -> FileVisualMeta(
            shape = M3OrganicShape.Cookie9,
            tone = M3BadgeTone.Warning,
            icon = Icons.Rounded.Archive,
        )
        FileCategory.CODE -> FileVisualMeta(
            shape = M3OrganicShape.Gem,
            tone = M3BadgeTone.Info,
            icon = Icons.Rounded.Code,
        )
        else -> FileVisualMeta(
            shape = M3OrganicShape.Clover,
            tone = M3BadgeTone.Secondary,
            icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
        )
    }
}

@Composable
private fun VaultFileListCard(
    item: CatalogItem,
    showHash: Boolean,
    onClick: () -> Unit,
    onCopyHash: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val fileName = item.displayFileName
    val visual = fileVisualMeta(fileName)

    M3SectionCard(
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            M3ShapeBadge(
                shape = visual.shape,
                morphTo = M3OrganicShape.Circle,
                size = 46.dp,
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
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatFileSize(item.size),
                        style = MaterialTheme.typography.bodySmall.tabularNums(),
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.outline,
                    )
                    Text(
                        text = formatShortDate(item.mtime),
                        style = MaterialTheme.typography.bodySmall.tabularNums(),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.isLargeFile()) {
                    M3PillBadge(
                        text = "Large ≥100MB",
                        tone = M3BadgeTone.Warning,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Actions for $fileName" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = showHash && item.sha256.isNotBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCopyHash)
                    .heightIn(min = 48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "SHA-256",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.primary,
                    )
                    Text(
                        text = formatShortHash(item.sha256),
                        style = MonoCodeStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        ).tabularNums(),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy SHA-256",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultFileGridCard(
    item: CatalogItem,
    showHash: Boolean,
    onClick: () -> Unit,
    onCopyHash: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val fileName = item.displayFileName
    val visual = fileVisualMeta(fileName)

    M3SectionCard(
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                M3ShapeBadge(
                    shape = visual.shape,
                    morphTo = M3OrganicShape.Circle,
                    size = 44.dp,
                    tone = visual.tone,
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (item.isLargeFile()) {
                    M3PillBadge(
                        text = "≥100M",
                        tone = M3BadgeTone.Warning,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            Text(
                text = fileName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = "${formatFileSize(item.size)} • ${formatShortDate(item.mtime)}",
                style = MaterialTheme.typography.bodySmall.tabularNums(),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (showHash && item.sha256.isNotBlank()) {
                Surface(
                    shape = PillShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PillShape)
                        .clickable(onClick = onCopyHash)
                        .heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.sha256.take(10),
                            style = MonoCodeStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            ).tabularNums(),
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy SHA-256",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else {
                Spacer(Modifier.heightIn(min = 0.dp))
            }
        }
    }
}
