package com.akshay.lazyvault.ui.state

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.akshay.lazyvault.data.AuditLogEntry
import com.akshay.lazyvault.data.CatalogItem
import com.akshay.lazyvault.data.ConnectedClient
import com.akshay.lazyvault.ui.theme.LazyVaultThemeState
import com.akshay.lazyvault.ui.theme.ThemeMode
import com.akshay.lazyvault.ui.theme.ThemePreset
import com.akshay.lazyvault.update.AppUpdateState
import com.akshay.lazyvault.update.UpdateChannel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val LARGE_FILE_THRESHOLD_BYTES: Long = 100L * 1024L * 1024L // 100 MB

/**
 * Top-level destinations for the LazyVault floating M3E navigation dock.
 */
enum class VaultDestination(val label: String, val contentDescription: String) {
    HOME("Home", "Vault home dashboard"),
    FILES("Files", "Indexed vault files"),
    ACTIVITY("Activity", "Transfer audit activity"),
    SECURITY("Security", "Security, node, and theme settings"),
}

/**
 * Filter categories for [com.akshay.lazyvault.ui.screens.VaultFilesScreen].
 */
enum class FileCategory(val label: String) {
    ALL("All"),
    MEDIA("Media"),
    DOCS("Docs"),
    ARCHIVES("Archives"),
    CODE("Code"),
    LARGE("Large ≥100MB"),
}

/**
 * Filter categories for [com.akshay.lazyvault.ui.screens.ActivityScreen].
 */
enum class ActivityFilter(val label: String) {
    ALL("All"),
    APPROVED("Approved"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    EXPIRED("Expired"),
    FAILED("Failed"),
}

/**
 * Preset link expiration choices matching existing LazyVault security policy.
 */
@Immutable
data class ExpirationPreset(
    val seconds: Long,
    val title: String,
    val subtitle: String,
)

val VaultExpirationPresets: List<ExpirationPreset> = listOf(
    ExpirationPreset(3600L, "1 Hour", "Best for quick one-off sharing"),
    ExpirationPreset(86400L, "24 Hours (Default)", "Balanced daily access window"),
    ExpirationPreset(604800L, "7 Days", "Extended project or team window"),
    ExpirationPreset(0L, "Permanent (No Expiration)", "Stays active until manually revoked"),
)

/**
 * Currently presented M3E modal dialog or bottom sheet.
 */
sealed interface VaultDialog {
    data object None : VaultDialog
    data class FileActions(val item: CatalogItem) : VaultDialog
    data class QrCode(val url: String, val bitmap: ImageBitmap? = null) : VaultDialog
    data object ChangePassword : VaultDialog
    data object Expiration : VaultDialog
    data object RegenerateLink : VaultDialog
}

/**
 * Immutable UI snapshot consumed by every LazyVault Compose screen and dialog.
 * Incoming transfer request approvals are handled strictly via the Android system
 * heads-up notification — never stored or displayed as an in-app banner.
 */
@Immutable
data class VaultUiState(
    val vaultId: String = "",
    val shareUrl: String = "",
    val deviceName: String = "",
    val localIp: String? = null,
    val folderDisplayName: String = "Default App Vault",
    val isCustomFolderSelected: Boolean = false,
    val fileCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val rootMerkleHash: String = "",
    val isIndexing: Boolean = false,
    val indexingStatus: String = "",
    val allFiles: List<CatalogItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: FileCategory = FileCategory.ALL,
    val isGridView: Boolean = false,
    val showHashes: Boolean = false,
    val connectedClients: List<ConnectedClient> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val activityFilter: ActivityFilter = ActivityFilter.ALL,
    val vaultPassword: String = "",
    val isPasswordProtected: Boolean = false,
    val expirationSeconds: Long = 86400L,
    val hasNotificationPermission: Boolean = true,
    val isDaemonRunning: Boolean = false,
    val backendUrl: String = "",
    val fcmStatus: String = "Pending",
    val themeSettings: LazyVaultThemeState = LazyVaultThemeState(),
    val appUpdate: AppUpdateState = AppUpdateState(),
    val activeDialog: VaultDialog = VaultDialog.None,
) {
    val displayShareUrl: String
        get() = shareUrl.ifBlank {
            if (vaultId.isNotBlank()) "https://lazyvault.web.app/v/$vaultId" else "Generating link..."
        }

    val formattedTotalSize: String
        get() = formatFileSize(totalSizeBytes)

    val expiryBadgeText: String
        get() = formatExpiryBadge(expirationSeconds)

    val expiryButtonText: String
        get() = formatExpiryLabel(expirationSeconds)

    val filteredFiles: List<CatalogItem>
        get() {
            val query = searchQuery.trim()
            return allFiles.filter { item ->
                val matchesCategory = when (selectedCategory) {
                    FileCategory.ALL -> true
                    FileCategory.LARGE -> item.size >= LARGE_FILE_THRESHOLD_BYTES
                    else -> classifyFileCategory(item.displayFileName) == selectedCategory
                }
                if (!matchesCategory) return@filter false
                if (query.isEmpty()) return@filter true
                item.displayFileName.contains(query, ignoreCase = true) ||
                    item.path.contains(query, ignoreCase = true) ||
                    item.sha256.startsWith(query, ignoreCase = true)
            }
        }

    val filteredAuditLogs: List<AuditLogEntry>
        get() {
            if (activityFilter == ActivityFilter.ALL) return auditLogs
            return auditLogs.filter { entry ->
                val status = entry.status.uppercase(Locale.US)
                when (activityFilter) {
                    ActivityFilter.ALL -> true
                    ActivityFilter.APPROVED -> status.contains("APPROV") || status.contains("GRANT")
                    ActivityFilter.COMPLETED -> status.contains("COMPLET") || status.contains("SUCCESS") || status.contains("DONE")
                    ActivityFilter.REJECTED -> status.contains("REJECT") || status.contains("DEN")
                    ActivityFilter.EXPIRED -> status.contains("EXPIR") || status.contains("TIMEOUT")
                    ActivityFilter.FAILED -> status.contains("FAIL") || status.contains("ERROR")
                }
            }
        }
}

/**
 * Clean action callbacks connecting pure Compose M3E screens & dialogs to MainActivity.
 */
interface VaultUiActions {
    fun onNavigate(destination: VaultDestination)

    // Share & Link
    fun onShareLink()
    fun onCopyLink()
    fun onCopyVaultId()
    fun onShowQrCode()
    fun onOpenRegenerateDialog()

    // Folder & Catalog
    fun onPickFolder()
    fun onResetFolder()
    fun onReindex()
    fun onSearchQueryChange(query: String)
    fun onCategorySelect(category: FileCategory)
    fun onToggleGridView(isGrid: Boolean)
    fun onToggleShowHashes(show: Boolean)
    fun onFileClick(item: CatalogItem)

    // File Actions Sheet
    fun onCopyFileName(item: CatalogItem)
    fun onCopyFileSha256(item: CatalogItem)
    fun onCopyDirectUrl(item: CatalogItem)
    fun onCopyCurlCommand(item: CatalogItem)
    fun onShareCurlCommand(item: CatalogItem)
    fun onShareFileMetadata(item: CatalogItem)

    // Activity
    fun onActivityFilterSelect(filter: ActivityFilter)
    fun onRefreshActivity()

    // Security & Node
    fun onOpenPasswordDialog()
    fun onSavePassword(newPassword: String)
    fun onClearPassword()
    fun onOpenExpirationDialog()
    fun onSelectExpiration(seconds: Long)
    fun onConfirmRegenerateLink()
    fun onSaveBackendUrl(url: String)
    fun onRequestNotificationPermission()
    fun onSimulateWakePush()

    // Theme
    fun onThemeModeChange(mode: ThemeMode)
    fun onDynamicColorChange(enabled: Boolean)
    fun onThemePresetChange(preset: ThemePreset)

    // App Updates
    fun onCheckForUpdates()
    fun onDownloadOrInstallUpdate()
    fun onCancelUpdateDownload()
    fun onUpdateChannelChange(channel: UpdateChannel)
    fun onAutoCheckUpdatesChange(enabled: Boolean)
    fun onDismissUpdateDialog()
    fun onOpenReleasePage(url: String)

    // Dialog dismissal
    fun onDismissDialog()
}

val CatalogItem.displayFileName: String
    get() = name.ifBlank { path.substringAfterLast('/').ifBlank { path } }

fun CatalogItem.isLargeFile(): Boolean = size >= LARGE_FILE_THRESHOLD_BYTES

fun classifyFileCategory(fileName: String): FileCategory {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    return when (ext) {
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "svg", "avif",
        "mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp",
        "mp3", "wav", "flac", "aac", "ogg", "opus", "m4a",
        -> FileCategory.MEDIA

        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
        "txt", "md", "rtf", "csv", "epub", "kdbx",
        -> FileCategory.DOCS

        "zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar", "iso", "apk", "aab", "dmg",
        -> FileCategory.ARCHIVES

        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "go", "rs", "c", "cpp", "h",
        "hpp", "cs", "rb", "php", "swift", "sh", "bash", "zsh", "json", "yaml", "yml",
        "toml", "xml", "html", "css", "scss", "sql", "gradle", "proto", "dockerfile",
        -> FileCategory.CODE

        else -> FileCategory.ALL
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 0L) return "0 B"
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

fun formatShortHash(hash: String): String {
    return if (hash.length > 14) {
        "${hash.take(8)}…${hash.takeLast(6)}"
    } else {
        hash
    }
}

fun formatExpiryBadge(seconds: Long): String = when (seconds) {
    3600L -> "Expires: 1h"
    86400L -> "Expires: 24h"
    604800L -> "Expires: 7d"
    0L -> "No expiry"
    else -> "Expires: ${seconds / 3600L}h"
}

fun formatExpiryLabel(seconds: Long): String = when (seconds) {
    3600L -> "1 Hour"
    86400L -> "24 Hours"
    604800L -> "7 Days"
    0L -> "Permanent"
    else -> "${seconds / 3600L} Hours"
}

fun formatShortDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))
}

fun formatActivityTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return "—"
    return SimpleDateFormat("MMM d • HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
}

fun formatRelativeSeconds(secondsAgo: Long): String = when {
    secondsAgo < 5L -> "Active now"
    secondsAgo < 60L -> "${secondsAgo}s ago"
    secondsAgo < 3600L -> "${secondsAgo / 60L}m ago"
    else -> "${secondsAgo / 3600L}h ago"
}

fun formatPublishedDate(isoString: String?): String? {
    if (isoString.isNullOrBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    )
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(isoString)
        }.getOrNull()
        if (parsed != null) {
            return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(parsed)
        }
    }
    return isoString.take(10).takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
}

fun cleanReleaseNotes(raw: String?, maxLines: Int = 14): String {
    if (raw.isNullOrBlank()) return ""
    val cleanedLines = raw
        .replace("\r\n", "\n")
        .replace(Regex("```[\\s\\S]*?```"), "")
        .lines()
        .map { line ->
            line.trim()
                .replace(Regex("^#{1,6}\\s+"), "")
                .replace(Regex("^[-*]\\s+"), "• ")
                .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                .replace(Regex("\\*([^*]+)\\*"), "$1")
                .replace("`", "")
                .trim()
        }
        .filter { it.isNotEmpty() && !it.startsWith("---") }
    if (cleanedLines.isEmpty()) return ""
    val truncated = cleanedLines.take(maxLines)
    val suffix = if (cleanedLines.size > maxLines) "\n…" else ""
    return truncated.joinToString("\n") + suffix
}
