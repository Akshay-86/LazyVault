package com.akshay.lazyvault

import android.Manifest
import android.app.job.JobScheduler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.akshay.lazyvault.data.CatalogItem
import com.akshay.lazyvault.data.ConnectedClient
import com.akshay.lazyvault.data.TransferRequest
import com.akshay.lazyvault.net.FirebaseVaultManager
import com.akshay.lazyvault.net.VaultApiClient
import com.akshay.lazyvault.service.VaultDaemonService
import com.akshay.lazyvault.service.VaultNotificationManager
import com.akshay.lazyvault.storage.VaultPreferences
import com.akshay.lazyvault.storage.VaultStorageManager
import com.akshay.lazyvault.ui.components.LazyVaultLogo
import com.akshay.lazyvault.ui.components.M3BadgeTone
import com.akshay.lazyvault.ui.components.M3PillBadge
import com.akshay.lazyvault.ui.components.M3ShapeAnimation
import com.akshay.lazyvault.ui.components.M3ShapeBadge
import com.akshay.lazyvault.ui.dialogs.VaultDialogHost
import com.akshay.lazyvault.ui.screens.ActivityScreen
import com.akshay.lazyvault.ui.screens.SecuritySettingsScreen
import com.akshay.lazyvault.ui.screens.VaultFilesScreen
import com.akshay.lazyvault.ui.screens.VaultHomeScreen
import com.akshay.lazyvault.ui.state.ActivityFilter
import com.akshay.lazyvault.ui.state.FileCategory
import com.akshay.lazyvault.ui.state.VaultDestination
import com.akshay.lazyvault.ui.state.VaultDialog
import com.akshay.lazyvault.ui.state.VaultUiActions
import com.akshay.lazyvault.ui.state.VaultUiState
import com.akshay.lazyvault.ui.state.displayFileName
import com.akshay.lazyvault.ui.state.formatExpiryLabel
import com.akshay.lazyvault.ui.state.formatFileSize
import com.akshay.lazyvault.ui.theme.LazyVaultTheme
import com.akshay.lazyvault.ui.theme.LazyVaultThemePrefs
import com.akshay.lazyvault.ui.theme.LazyVaultThemeState
import com.akshay.lazyvault.ui.theme.M3Motion
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.ThemeMode
import com.akshay.lazyvault.ui.theme.ThemePreset
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.update.UpdateChannel
import com.akshay.lazyvault.update.UpdateManager
import com.akshay.lazyvault.worker.CatalogIndexWorker
import com.google.firebase.messaging.FirebaseMessaging
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val tag = "MainActivity"

    private lateinit var prefs: VaultPreferences
    private lateinit var storageManager: VaultStorageManager
    private lateinit var firebaseVaultManager: FirebaseVaultManager
    private lateinit var updateManager: UpdateManager
    private val apiClient = VaultApiClient()

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var livePollJob: Job? = null
    private var indexingJob: Job? = null
    private var qrJob: Job? = null
    private val promptedRequestIds = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(VaultUiState())
    private val _currentDestination = MutableStateFlow(VaultDestination.HOME)
    private val _snackbars = MutableSharedFlow<String>(extraBufferCapacity = 8)

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            _uiState.update { it.copy(hasNotificationPermission = isGranted) }
            if (isGranted) {
                showMessage("Notification permission granted")
            } else {
                showMessage("Approval prompts require notification permission")
            }
        }

    private val pickFolderLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            if (uri != null) {
                storageManager.setSelectedFolder(uri)
                val displayName = storageManager.getSelectedFolderDisplayName()
                _uiState.update {
                    it.copy(
                        folderDisplayName = displayName,
                        isCustomFolderSelected = storageManager.isCustomFolderSelected(),
                    )
                }
                showMessage("Scanning folder: $displayName…")
                performCatalogIndexing()
            }
        }

    private val uiActions = object : VaultUiActions {
        override fun onNavigate(destination: VaultDestination) {
            _currentDestination.value = destination
            if (destination == VaultDestination.ACTIVITY) {
                refreshAuditLog()
            } else if (destination == VaultDestination.SECURITY) {
                _uiState.update {
                    it.copy(
                        localIp = getDeviceLocalIp(),
                        hasNotificationPermission = hasNotificationPermission(),
                    )
                }
            }
        }

        override fun onShareLink() {
            val state = _uiState.value
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_SUBJECT, "LazyVault Access: ${state.vaultId}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    buildString {
                        appendLine("LazyVault On-Demand Storage Node")
                        appendLine("Link: ${state.displayShareUrl}")
                        if (state.isPasswordProtected) {
                            appendLine("Passcode: ${state.vaultPassword}")
                        }
                        append("Valid For: ${formatExpiryLabel(state.expirationSeconds)}")
                    },
                )
                type = "text/plain"
            }
            startActivity(Intent.createChooser(sendIntent, "Share Vault Access Link"))
        }

        override fun onCopyLink() {
            copyToClipboard("LazyVault Link", _uiState.value.displayShareUrl)
            showMessage("Share link copied to clipboard")
        }

        override fun onCopyVaultId() {
            copyToClipboard("LazyVault ID", _uiState.value.vaultId)
            showMessage("Vault ID copied to clipboard")
        }

        override fun onShowQrCode() {
            val url = _uiState.value.displayShareUrl
            _uiState.update { it.copy(activeDialog = VaultDialog.QrCode(url = url, bitmap = null)) }
            qrJob?.cancel()
            qrJob = scope.launch {
                val bitmap = withContext(Dispatchers.Default) {
                    runCatching { generateQrBitmap(url, 640, 640) }.getOrNull()
                }
                if (!isDestroyed && !isFinishing) {
                    _uiState.update { current ->
                        val active = current.activeDialog
                        if (active is VaultDialog.QrCode && active.url == url) {
                            current.copy(activeDialog = active.copy(bitmap = bitmap?.asImageBitmap()))
                        } else {
                            current
                        }
                    }
                    if (bitmap == null) {
                        showMessage("Could not generate QR code")
                    }
                }
            }
        }

        override fun onOpenRegenerateDialog() {
            _uiState.update { it.copy(activeDialog = VaultDialog.RegenerateLink) }
        }

        override fun onPickFolder() {
            showMessage("Select a folder or subfolder (Android restricts root Downloads)")
            pickFolderLauncher.launch(null)
        }

        override fun onResetFolder() {
            storageManager.resetToDefaultVault()
            _uiState.update {
                it.copy(
                    folderDisplayName = "Default App Vault",
                    isCustomFolderSelected = false,
                )
            }
            showMessage("Reset to default internal vault")
            performCatalogIndexing()
        }

        override fun onReindex() {
            performCatalogIndexing()
        }

        override fun onSearchQueryChange(query: String) {
            _uiState.update { it.copy(searchQuery = query) }
        }

        override fun onCategorySelect(category: FileCategory) {
            _uiState.update { it.copy(selectedCategory = category) }
        }

        override fun onToggleGridView(isGrid: Boolean) {
            _uiState.update { it.copy(isGridView = isGrid) }
        }

        override fun onToggleShowHashes(show: Boolean) {
            _uiState.update { it.copy(showHashes = show) }
        }

        override fun onFileClick(item: CatalogItem) {
            _uiState.update { it.copy(activeDialog = VaultDialog.FileActions(item)) }
        }

        override fun onCopyFileName(item: CatalogItem) {
            copyToClipboard("File Name", item.displayFileName)
            showMessage("File name copied")
        }

        override fun onCopyFileSha256(item: CatalogItem) {
            copyToClipboard("SHA-256", item.sha256)
            showMessage("SHA-256 checksum copied")
        }

        override fun onCopyDirectUrl(item: CatalogItem) {
            copyToClipboard("Download URL", buildDirectDownloadUrl(item))
            showMessage("Direct download URL copied")
        }

        override fun onCopyCurlCommand(item: CatalogItem) {
            copyToClipboard("cURL Command", buildCurlCommand(item))
            showMessage("CI/CD cURL command copied")
        }

        override fun onShareCurlCommand(item: CatalogItem) {
            val filename = item.displayFileName
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_SUBJECT, "LazyVault CI/CD Command: $filename")
                putExtra(Intent.EXTRA_TEXT, buildCurlCommand(item))
                type = "text/plain"
            }
            startActivity(Intent.createChooser(shareIntent, "Share CI/CD cURL Command"))
        }

        override fun onShareFileMetadata(item: CatalogItem) {
            val filename = item.displayFileName
            val summary = buildString {
                appendLine("LazyVault File: $filename")
                appendLine("Size: ${formatFileSize(item.size)}")
                appendLine("SHA-256: ${item.sha256}")
                appendLine("Vault Link: ${_uiState.value.displayShareUrl}")
                append("cURL: ${buildCurlCommand(item)}")
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_SUBJECT, "LazyVault File: $filename")
                putExtra(Intent.EXTRA_TEXT, summary)
                type = "text/plain"
            }
            startActivity(Intent.createChooser(shareIntent, "Share File Details"))
        }

        override fun onActivityFilterSelect(filter: ActivityFilter) {
            _uiState.update { it.copy(activityFilter = filter) }
        }

        override fun onRefreshActivity() {
            refreshAuditLog()
            showMessage("Activity log refreshed")
        }

        override fun onOpenPasswordDialog() {
            _uiState.update { it.copy(activeDialog = VaultDialog.ChangePassword) }
        }

        override fun onSavePassword(newPassword: String) {
            val trimmed = newPassword.trim()
            if (trimmed.isEmpty()) {
                onClearPassword()
                return
            }
            prefs.vaultPassword = trimmed
            _uiState.update {
                it.copy(
                    vaultPassword = trimmed,
                    isPasswordProtected = true,
                    activeDialog = VaultDialog.None,
                )
            }
            syncSecurityPolicy(password = trimmed, expiresInSeconds = prefs.vaultExpirationSeconds)
            showMessage("Passcode updated & synced to cloud")
        }

        override fun onClearPassword() {
            prefs.vaultPassword = ""
            _uiState.update {
                it.copy(
                    vaultPassword = "",
                    isPasswordProtected = false,
                    activeDialog = VaultDialog.None,
                )
            }
            syncSecurityPolicy(password = "", expiresInSeconds = prefs.vaultExpirationSeconds)
            showMessage("Password protection removed & synced")
        }

        override fun onOpenExpirationDialog() {
            _uiState.update { it.copy(activeDialog = VaultDialog.Expiration) }
        }

        override fun onSelectExpiration(seconds: Long) {
            prefs.vaultExpirationSeconds = seconds
            _uiState.update {
                it.copy(
                    expirationSeconds = seconds,
                    activeDialog = VaultDialog.None,
                )
            }
            syncSecurityPolicy(password = prefs.vaultPassword, expiresInSeconds = seconds)
            showMessage("Expiration updated to ${formatExpiryLabel(seconds)}")
        }

        override fun onConfirmRegenerateLink() {
            _uiState.update { it.copy(activeDialog = VaultDialog.None) }
            val oldId = prefs.vaultId
            val oldBackend = prefs.backendUrl
            scope.launch {
                withContext(Dispatchers.IO) {
                    firebaseVaultManager.deleteVaultFromFirestore(oldId)
                    if (oldBackend.isNotEmpty() && !oldBackend.contains("192.168.10.15")) {
                        runCatching { apiClient.revokeVault(oldBackend, oldId) }
                    }
                }
                val newId = prefs.regenerateVaultId()
                val newCloudUrl = "https://lazyvault.web.app/v/$newId"
                prefs.shareableUrl = newCloudUrl
                _uiState.update {
                    it.copy(
                        vaultId = newId,
                        shareUrl = newCloudUrl,
                        connectedClients = emptyList(),
                    )
                }
                startRealtimeListeners()
                performCatalogIndexing()
                startDaemonService()
                showMessage("Old link revoked. New vault link generated!")
            }
        }

        override fun onSaveBackendUrl(url: String) {
            val trimmed = url.trim().trimEnd('/')
            if (trimmed.isEmpty()) return
            prefs.backendUrl = trimmed
            _uiState.update { it.copy(backendUrl = trimmed) }
            showMessage("Broker updated. Syncing catalog…")
            fetchAndRegisterFcmToken()
            startLivePolling()
            performCatalogIndexing()
        }

        override fun onRequestNotificationPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        override fun onSimulateWakePush() {
            simulateFcmWakeRequest()
        }

        override fun onThemeModeChange(mode: ThemeMode) {
            updateThemeSettings { it.copy(mode = mode) }
        }

        override fun onDynamicColorChange(enabled: Boolean) {
            updateThemeSettings { it.copy(dynamicColor = enabled) }
        }

        override fun onThemePresetChange(preset: ThemePreset) {
            updateThemeSettings { it.copy(seedPreset = preset, dynamicColor = false, customSeedHex = null) }
        }

        override fun onCheckForUpdates() {
            updateManager.checkForUpdates(manual = true)
        }

        override fun onDownloadOrInstallUpdate() {
            if (updateManager.state.value.isDownloaded) {
                updateManager.installDownloadedApk(this@MainActivity)
            } else {
                updateManager.downloadAndInstall()
            }
        }

        override fun onCancelUpdateDownload() {
            updateManager.cancelDownload()
        }

        override fun onUpdateChannelChange(channel: UpdateChannel) {
            updateManager.setChannel(channel)
        }

        override fun onAutoCheckUpdatesChange(enabled: Boolean) {
            updateManager.setAutoCheck(enabled)
        }

        override fun onDismissUpdateDialog() {
            updateManager.dismissDialog()
        }

        override fun onOpenReleasePage(url: String) {
            val safeUrl = url.trim().takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: UpdateManager.RELEASES_PAGE_URL
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, safeUrl.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }.onFailure {
                showMessage("Could not open releases page in browser")
            }
        }

        override fun onDismissDialog() {
            qrJob?.cancel()
            _uiState.update { it.copy(activeDialog = VaultDialog.None) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        prefs = VaultPreferences(this)
        storageManager = VaultStorageManager(this)
        firebaseVaultManager = FirebaseVaultManager(this)
        updateManager = UpdateManager(applicationContext, scope)
        VaultNotificationManager.createNotificationChannels(this)
        runCatching {
            (getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler)?.cancelAll()
        }

        val initialTheme = LazyVaultThemePrefs.load(this)
        val cachedFiles = storageManager.getCachedCatalog().orEmpty()
        val vaultId = prefs.vaultId
        val cloudLink = prefs.shareableUrl ?: "https://lazyvault.web.app/v/$vaultId"

        _uiState.value = VaultUiState(
            vaultId = vaultId,
            shareUrl = cloudLink,
            deviceName = prefs.deviceName,
            localIp = getDeviceLocalIp(),
            folderDisplayName = storageManager.getSelectedFolderDisplayName(),
            isCustomFolderSelected = storageManager.isCustomFolderSelected(),
            fileCount = cachedFiles.size,
            totalSizeBytes = cachedFiles.sumOf { it.size.coerceAtLeast(0L) },
            rootMerkleHash = prefs.rootMerkleHash,
            allFiles = cachedFiles,
            auditLogs = prefs.getAuditEntries(),
            vaultPassword = prefs.vaultPassword,
            isPasswordProtected = prefs.vaultPassword.isNotEmpty(),
            expirationSeconds = prefs.vaultExpirationSeconds,
            hasNotificationPermission = hasNotificationPermission(),
            isDaemonRunning = false,
            backendUrl = prefs.backendUrl,
            fcmStatus = if (!prefs.fcmToken.isNullOrEmpty()) "Ready" else "Pending",
            themeSettings = initialTheme,
            appUpdate = updateManager.state.value,
        )

        scope.launch {
            updateManager.state.collect { updateState ->
                _uiState.update { it.copy(appUpdate = updateState) }
            }
        }
        scope.launch {
            updateManager.messages.collect { message ->
                showMessage(message)
            }
        }

        setContent {
            val state by _uiState.collectAsState()
            val destination by _currentDestination.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                _snackbars.asSharedFlow().collect { message ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
            }

            LazyVaultTheme(
                mode = state.themeSettings.mode,
                seedPreset = state.themeSettings.seedPreset,
                dynamicColor = state.themeSettings.dynamicColor,
                customSeedHex = state.themeSettings.customSeedHex,
                chroma = state.themeSettings.chroma,
            ) {
                LazyVaultAppShell(
                    state = state,
                    currentDestination = destination,
                    actions = uiActions,
                    snackbarHostState = snackbarHostState,
                )
            }
        }

        // Request POST_NOTIFICATIONS on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        schedulePeriodicBackgroundIndexing()
        fetchAndRegisterFcmToken()
        startDaemonService()

        if (cachedFiles.isEmpty()) {
            performCatalogIndexing()
        }

        if (updateManager.state.value.autoCheckOnLaunch) {
            updateManager.checkForUpdates(manual = false)
        }
    }

    override fun onResume() {
        super.onResume()
        updateManager.resumePendingInstallIfAllowed(this)
        _uiState.update {
            it.copy(
                hasNotificationPermission = hasNotificationPermission(),
                localIp = getDeviceLocalIp(),
                auditLogs = prefs.getAuditEntries(),
            )
        }
        startLivePolling()
        startRealtimeListeners()
    }

    override fun onPause() {
        super.onPause()
        livePollJob?.cancel()
        firebaseVaultManager.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        livePollJob?.cancel()
        indexingJob?.cancel()
        qrJob?.cancel()
        firebaseVaultManager.stopListening()
        scope.cancel()
    }

    private fun startRealtimeListeners() {
        firebaseVaultManager.startListeningForRequests { request ->
            runOnUiThread {
                if (!isDestroyed && !isFinishing) {
                    promptedRequestIds.add(request.requestId)
                    refreshAuditLog()
                }
            }
        }
        firebaseVaultManager.startListeningForClients { clients ->
            runOnUiThread {
                if (!isDestroyed && !isFinishing) {
                    _uiState.update { it.copy(connectedClients = clients) }
                }
            }
        }
    }

    private fun performCatalogIndexing() {
        indexingJob?.cancel()
        _uiState.update {
            it.copy(
                isIndexing = true,
                indexingStatus = "Indexing vault files & Merkle root…",
            )
        }

        indexingJob = scope.launch {
            val (snapshot, files) = withContext(Dispatchers.IO) {
                storageManager.indexCatalog { status ->
                    _uiState.update { it.copy(indexingStatus = status) }
                }
            }

            val totalSize = files.sumOf { it.size.coerceAtLeast(0L) }
            val cloudLink = "https://lazyvault.web.app/v/${prefs.vaultId}"
            prefs.shareableUrl = cloudLink

            _uiState.update {
                it.copy(
                    allFiles = files,
                    fileCount = files.size,
                    totalSizeBytes = totalSize,
                    rootMerkleHash = snapshot.rootMerkle,
                    folderDisplayName = storageManager.getSelectedFolderDisplayName(),
                    isCustomFolderSelected = storageManager.isCustomFolderSelected(),
                    shareUrl = cloudLink,
                    indexingStatus = "Syncing catalog to Cloud Firestore…",
                )
            }

            val isSynced = withContext(Dispatchers.IO) {
                val firestoreSynced = firebaseVaultManager.syncVaultToFirestore(snapshot, files)
                val broker = prefs.backendUrl
                val restSynced = if (broker.isNotEmpty() && !broker.contains("192.168.10.15")) {
                    runCatching {
                        apiClient.syncVaultLink(
                            backendUrl = broker,
                            vaultId = prefs.vaultId,
                            deviceId = prefs.deviceId,
                            password = prefs.vaultPassword,
                            expiresInSeconds = prefs.vaultExpirationSeconds,
                            snapshot = snapshot,
                        ) != null
                    }.getOrDefault(false)
                } else {
                    false
                }
                firestoreSynced || restSynced
            }

            _uiState.update {
                it.copy(
                    isIndexing = false,
                    indexingStatus = "",
                )
            }

            if (isSynced) {
                showMessage("Indexed ${files.size} file(s) & synced to cloud")
            } else {
                showMessage("Indexed ${files.size} file(s). Cloud sync failed — check connection.")
            }
        }
    }

    private fun syncSecurityPolicy(password: String, expiresInSeconds: Long) {
        val broker = prefs.backendUrl
        val vaultId = prefs.vaultId
        val deviceId = prefs.deviceId
        scope.launch(Dispatchers.IO) {
            firebaseVaultManager.syncVaultSecurity(
                password = password,
                expiresInSeconds = expiresInSeconds,
            )
            if (broker.isNotEmpty() && !broker.contains("192.168.10.15")) {
                runCatching {
                    apiClient.syncVaultLink(
                        backendUrl = broker,
                        vaultId = vaultId,
                        deviceId = deviceId,
                        password = password,
                        expiresInSeconds = expiresInSeconds,
                    )
                }
            }
        }
    }

    private fun startDaemonService() {
        val started = runCatching {
            val daemonIntent = Intent(this, VaultDaemonService::class.java)
            ContextCompat.startForegroundService(this, daemonIntent)
            Log.d(tag, "Started VaultDaemonService")
            true
        }.getOrElse { e ->
            Log.w(tag, "Failed starting VaultDaemonService", e)
            false
        }
        _uiState.update { it.copy(isDaemonRunning = started) }
    }

    private fun simulateFcmWakeRequest() {
        val sampleFile = _uiState.value.allFiles.firstOrNull() ?: CatalogItem(
            path = "/storage/vault/financial_report_2026.pdf",
            size = 1024,
            sha256 = "sample-sha256",
            mtime = System.currentTimeMillis(),
        )

        val simRequest = TransferRequest(
            requestId = "sim_" + System.currentTimeMillis().toString().takeLast(6),
            path = sampleFile.path,
            sha256 = sampleFile.sha256,
            requesterContext = "Web Client (192.168.1.105)",
            requesterIp = "192.168.1.105",
            supportedTransports = listOf("webrtc", "relay"),
            expiresAt = System.currentTimeMillis() + 60_000L,
        )

        VaultNotificationManager.showTransferRequestNotification(this, simRequest)
        showMessage("Simulated push sent — pull down notifications")
    }

    private fun refreshAuditLog() {
        _uiState.update { it.copy(auditLogs = prefs.getAuditEntries()) }
    }

    private fun startLivePolling() {
        livePollJob?.cancel()
        val broker = prefs.backendUrl
        if (broker.isEmpty() || broker.contains("192.168.10.15")) {
            // Serverless mode: Firestore real-time listeners handle requests & clients
            return
        }
        livePollJob = scope.launch {
            while (isActive) {
                runCatching {
                    val pending = apiClient.fetchPendingRequests(broker, prefs.vaultId)
                    handlePendingRequests(pending)

                    val clients = apiClient.fetchConnectedClients(broker, prefs.vaultId)
                    _uiState.update { it.copy(connectedClients = clients) }
                }
                delay(2_000L)
            }
        }
    }

    private fun handlePendingRequests(requests: List<TransferRequest>) {
        if (requests.isEmpty()) return
        val now = System.currentTimeMillis()
        requests.forEach { request ->
            if (now < request.expiresAt && promptedRequestIds.add(request.requestId)) {
                VaultNotificationManager.showTransferRequestNotification(this, request)
            }
        }
    }

    private fun fetchAndRegisterFcmToken() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    _uiState.update { it.copy(fcmStatus = "Unavailable") }
                    return@addOnCompleteListener
                }
                val token = task.result
                prefs.fcmToken = token
                val backend = prefs.backendUrl
                if (backend.isNotEmpty() && !backend.contains("192.168.10.15")) {
                    _uiState.update { it.copy(fcmStatus = "Registering…") }
                    scope.launch(Dispatchers.IO) {
                        val registered = runCatching {
                            apiClient.registerDevice(
                                backendUrl = backend,
                                deviceId = prefs.deviceId,
                                deviceName = prefs.deviceName,
                                fcmToken = token,
                            )
                        }.getOrElse { e ->
                            Log.w(tag, "Failed to register FCM token with broker", e)
                            false
                        }
                        _uiState.update {
                            it.copy(fcmStatus = if (registered) "Registered" else "Token Ready")
                        }
                    }
                } else {
                    _uiState.update { it.copy(fcmStatus = "Active") }
                }
            }
        }.onFailure {
            _uiState.update { it.copy(fcmStatus = "Unavailable") }
        }
    }

    private fun schedulePeriodicBackgroundIndexing() {
        val constraints = Constraints.Builder()
            .setRequiresCharging(false)
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicWork = PeriodicWorkRequestBuilder<CatalogIndexWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "LazyVaultCatalogSync",
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWork,
        )
    }

    private fun updateThemeSettings(transform: (LazyVaultThemeState) -> LazyVaultThemeState) {
        val updated = transform(_uiState.value.themeSettings)
        LazyVaultThemePrefs.save(this, updated)
        _uiState.update { it.copy(themeSettings = updated) }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun buildDirectDownloadUrl(item: CatalogItem): String {
        val state = _uiState.value
        val tokenQuery = if (state.vaultPassword.isNotEmpty()) "?token=${state.vaultPassword}" else ""
        return "${state.backendUrl}/api/v1/vault/${state.vaultId}/ci-download/${item.sha256}$tokenQuery"
    }

    private fun buildCurlCommand(item: CatalogItem): String {
        val url = buildDirectDownloadUrl(item)
        return """curl -s -f "$url" -o "${item.displayFileName}""""
    }

    private fun generateQrBitmap(content: String, width: Int, height: Int): Bitmap {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, width, height)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun getDeviceLocalIp(): String? {
        runCatching {
            val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val linkProps = cm?.getLinkProperties(cm.activeNetwork)
            val linkIp = linkProps?.linkAddresses
                ?.asSequence()
                ?.map { it.address }
                ?.firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
            if (!linkIp.isNullOrBlank()) return linkIp
        }
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank()) return@runCatching host
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun showMessage(message: String) {
        _snackbars.tryEmit(message)
    }
}

@Composable
private fun LazyVaultAppShell(
    state: VaultUiState,
    currentDestination: VaultDestination,
    actions: VaultUiActions,
    snackbarHostState: SnackbarHostState,
) {
    val colorScheme = MaterialTheme.colorScheme

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LazyVaultTopBar(
                state = state,
                currentDestination = currentDestination,
            )
        },
        bottomBar = {
            FloatingPillNavBar(
                currentDestination = currentDestination,
                activeClientCount = state.connectedClients.size,
                fileCount = state.fileCount,
                onNavigate = actions::onNavigate,
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = PillShape,
                    containerColor = colorScheme.inverseSurface,
                    contentColor = colorScheme.inverseOnSurface,
                    actionColor = colorScheme.inversePrimary,
                )
            }
        },
    ) { innerPadding ->
        val screenPadding = PaddingValues(
            start = 0.dp,
            top = innerPadding.calculateTopPadding(),
            end = 0.dp,
            bottom = innerPadding.calculateBottomPadding() + 8.dp,
        )

        AnimatedContent(
            targetState = currentDestination,
            transitionSpec = {
                (fadeIn(M3Motion.EffectsDefault) + scaleIn(
                    initialScale = 0.97f,
                    animationSpec = M3Motion.SpatialDefault,
                )) togetherWith fadeOut(M3Motion.EffectsFast)
            },
            label = "destination_transition",
        ) { destination ->
            when (destination) {
                VaultDestination.HOME -> VaultHomeScreen(
                    state = state,
                    actions = actions,
                    contentPadding = screenPadding,
                )

                VaultDestination.FILES -> VaultFilesScreen(
                    state = state,
                    actions = actions,
                    contentPadding = screenPadding,
                )

                VaultDestination.ACTIVITY -> ActivityScreen(
                    state = state,
                    actions = actions,
                    contentPadding = screenPadding,
                )

                VaultDestination.SECURITY -> SecuritySettingsScreen(
                    state = state,
                    actions = actions,
                    contentPadding = screenPadding,
                )
            }
        }
    }

    VaultDialogHost(
        state = state,
        actions = actions,
    )
}

@Composable
private fun LazyVaultTopBar(
    state: VaultUiState,
    currentDestination: VaultDestination,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.extendedColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PillShape,
            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.42f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                M3ShapeBadge(
                    shape = M3OrganicShape.Clover,
                    morphTo = M3OrganicShape.Cookie9,
                    size = 40.dp,
                    tone = M3BadgeTone.Primary,
                    solid = true,
                    active = state.isIndexing,
                    animate = if (state.isIndexing) M3ShapeAnimation.SpinSlow else M3ShapeAnimation.None,
                ) {
                    LazyVaultLogo(size = 20.dp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LazyVault",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            state.isIndexing -> "Indexing vault…"
                            else -> currentDestination.contentDescription
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isIndexing) extended.info else colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                M3PillBadge(
                    text = if (state.isDaemonRunning) "Live" else "Standby",
                    tone = if (state.isDaemonRunning) M3BadgeTone.Success else M3BadgeTone.Surface,
                    showPulseDot = state.isDaemonRunning,
                )
            }
        }
    }
}

@Composable
private fun FloatingPillNavBar(
    currentDestination: VaultDestination,
    activeClientCount: Int,
    fileCount: Int,
    onNavigate: (VaultDestination) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PillShape,
            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultDestination.entries.forEach { destination ->
                    val isSelected = destination == currentDestination
                    FloatingNavItem(
                        destination = destination,
                        isSelected = isSelected,
                        showDot = destination == VaultDestination.HOME && activeClientCount > 0,
                        showCount = destination == VaultDestination.FILES && fileCount > 0,
                        onClick = { onNavigate(destination) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    destination: VaultDestination,
    isSelected: Boolean,
    showDot: Boolean,
    showCount: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.extendedColors

    val indicatorColor by animateColorAsState(
        targetValue = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh.copy(alpha = 0f),
        animationSpec = M3Motion.EffectsColor,
        label = "nav_indicator_color",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
        animationSpec = M3Motion.EffectsColor,
        label = "nav_content_color",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = M3Motion.SpatialFast,
        label = "nav_icon_scale",
    )

    val icon: ImageVector = when (destination) {
        VaultDestination.HOME -> if (isSelected) Icons.Rounded.Home else Icons.Outlined.Home
        VaultDestination.FILES -> if (isSelected) Icons.Rounded.Folder else Icons.Outlined.Folder
        VaultDestination.ACTIVITY -> if (isSelected) Icons.Rounded.History else Icons.Outlined.History
        VaultDestination.SECURITY -> if (isSelected) Icons.Rounded.Shield else Icons.Outlined.Shield
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(PillShape)
            .background(indicatorColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                selected = isSelected
                contentDescription = destination.contentDescription
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(22.dp)
                        .scale(iconScale),
                )
                if (showDot) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(extended.success),
                    )
                } else if (showCount && !isSelected) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary.copy(alpha = 0.7f)),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
