package com.akshay.lazyvault.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import com.akshay.lazyvault.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class UpdateChannel(val prefValue: String, val label: String) {
    PRE_BUILDS("pre_builds", "Pre-Builds"),
    STABLE("stable", "Stable");

    companion object {
        fun fromPrefValue(value: String?): UpdateChannel =
            entries.firstOrNull { it.prefValue == value } ?: PRE_BUILDS
    }
}

data class UpdateReleaseInfo(
    val releaseKey: String,
    val channel: UpdateChannel,
    val tagName: String,
    val displayTitle: String,
    val commitSha: String?,
    val releaseNotes: String?,
    val htmlUrl: String,
    val publishedAt: String?,
    val apkName: String?,
    val apkUrl: String?,
    val targetAbi: String?,
    val apkSizeBytes: Long,
    val isNewer: Boolean
)

data class AppUpdateState(
    val channel: UpdateChannel = UpdateChannel.PRE_BUILDS,
    val autoCheckOnLaunch: Boolean = true,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentCommitSha: String = BuildConfig.BUILD_COMMIT_SHA,
    val isDevBuild: Boolean = UpdateManager.isLocalBuild(BuildConfig.BUILD_COMMIT_SHA),
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val updateInfo: UpdateReleaseInfo? = null,
    val isUpdateAvailable: Boolean = false,
    val isDownloaded: Boolean = false,
    val needsUnknownSourcesPermission: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val lastCheckedAtMillis: Long? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class UpdateManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val updatesDir: File = File(appContext.cacheDir, UPDATES_DIR_NAME)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addNetworkInterceptor { chain ->
            val request = chain.request()
            if (!request.url.isHttps) {
                throw IOException("Blocked non-HTTPS update URL (${request.url.scheme})")
            }
            chain.proceed(request)
        }
        .build()

    private val _state = MutableStateFlow(
        AppUpdateState(
            channel = UpdateChannel.fromPrefValue(prefs.getString(KEY_CHANNEL, null)),
            autoCheckOnLaunch = prefs.getBoolean(KEY_AUTO_CHECK, true),
            currentVersionName = BuildConfig.VERSION_NAME,
            currentCommitSha = BuildConfig.BUILD_COMMIT_SHA,
            isDevBuild = isLocalBuild(BuildConfig.BUILD_COMMIT_SHA)
        )
    )
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    @Volatile
    private var activeCall: Call? = null
    private var downloadJob: Job? = null
    private var checkJob: Job? = null
    @Volatile
    private var pendingInstallFile: File? = null

    fun checkForUpdates(manual: Boolean = false) {
        if (checkJob?.isActive == true) return
        val selectedChannel = _state.value.channel

        checkJob = scope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    isChecking = true,
                    errorMessage = null,
                    statusMessage = "Checking ${selectedChannel.label} updates..."
                )
            }

            if (!isNetworkAvailable()) {
                val msg = "No internet connection."
                _state.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = msg,
                        errorMessage = if (manual) msg else null
                    )
                }
                if (manual) emitMessage(msg)
                return@launch
            }

            try {
                val apiUrl = when (selectedChannel) {
                    UpdateChannel.PRE_BUILDS -> PRE_BUILDS_API_URL
                    UpdateChannel.STABLE -> LATEST_RELEASE_API_URL
                }
                val request = Request.Builder()
                    .url(apiUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val responseBody = httpClient.newCall(request).execute().use { response ->
                    when {
                        response.code == 404 && selectedChannel == UpdateChannel.STABLE -> {
                            throw ReleaseNotFoundException(
                                "No stable release published yet. Switch to Pre-Builds for the latest build."
                            )
                        }
                        response.code == 404 && selectedChannel == UpdateChannel.PRE_BUILDS -> {
                            throw ReleaseNotFoundException("Pre_Builds release not found on GitHub yet.")
                        }
                        response.code == 403 && response.header("X-RateLimit-Remaining") == "0" -> {
                            throw IOException("GitHub API rate limit reached. Try again later.")
                        }
                        !response.isSuccessful -> {
                            throw IOException("Update check failed (HTTP ${response.code}).")
                        }
                        else -> response.body?.string()
                            ?: throw IOException("Empty response from GitHub API.")
                    }
                }

                // Ignore stale result if user switched channels mid-flight.
                if (_state.value.channel != selectedChannel) return@launch

                val release = parseRelease(JSONObject(responseBody), selectedChannel)
                val cachedApk = findCachedApk(release)
                cleanupStaleApks(keepFileName = cachedApk?.name)

                val dismissedKey = prefs.getString(KEY_DISMISSED_KEY, null)
                val isDevBuild = _state.value.isDevBuild
                val shouldShowDialog = release.isNewer &&
                    !isDevBuild &&
                    (manual || release.releaseKey != dismissedKey)

                val statusText = when {
                    cachedApk != null && release.isNewer ->
                        "${release.displayTitle} is downloaded and ready to install."
                    release.isNewer ->
                        "Update available: ${release.displayTitle}"
                    selectedChannel == UpdateChannel.PRE_BUILDS && isDevBuild -> {
                        val remoteLabel = release.commitSha ?: "available"
                        "Dev build (${_state.value.currentCommitSha}) • Latest pre-build: $remoteLabel"
                    }
                    release.apkUrl == null ->
                        "No compatible APK asset found in ${release.displayTitle}."
                    selectedChannel == UpdateChannel.PRE_BUILDS ->
                        "Up to date (${_state.value.currentCommitSha})"
                    else ->
                        "Up to date (v${_state.value.currentVersionName.removePrefix("v").removePrefix("V")})"
                }

                _state.update {
                    it.copy(
                        isChecking = false,
                        updateInfo = release,
                        isUpdateAvailable = release.isNewer,
                        isDownloaded = cachedApk != null,
                        showUpdateDialog = shouldShowDialog,
                        lastCheckedAtMillis = System.currentTimeMillis(),
                        statusMessage = statusText,
                        errorMessage = null
                    )
                }

                if (manual) {
                    emitMessage(statusText)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (rnfe: ReleaseNotFoundException) {
                val msg = rnfe.message ?: "Release not found."
                _state.update {
                    it.copy(
                        isChecking = false,
                        updateInfo = null,
                        isUpdateAvailable = false,
                        isDownloaded = false,
                        showUpdateDialog = false,
                        lastCheckedAtMillis = System.currentTimeMillis(),
                        statusMessage = msg,
                        errorMessage = if (manual) msg else null
                    )
                }
                if (manual) emitMessage(msg)
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed", e)
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Could not check for updates."
                _state.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = if (manual) msg else it.statusMessage,
                        errorMessage = if (manual) msg else null
                    )
                }
                if (manual) emitMessage(msg)
            }
        }
    }

    fun downloadAndInstall() {
        val currentState = _state.value
        if (currentState.isDownloading) return

        val info = currentState.updateInfo ?: run {
            emitMessage("Check for updates first.")
            return
        }
        val apkUrl = info.apkUrl
        if (apkUrl.isNullOrBlank() || !isHttpsUrl(apkUrl)) {
            val msg = "No valid HTTPS APK download URL found for ${info.displayTitle}."
            _state.update { it.copy(errorMessage = msg, statusMessage = msg) }
            emitMessage(msg)
            return
        }

        val existingApk = findCachedApk(info)
        if (existingApk != null) {
            _state.update {
                it.copy(
                    isDownloaded = true,
                    errorMessage = null,
                    statusMessage = "${info.displayTitle} is ready to install."
                )
            }
            launchInstaller(existingApk, appContext)
            return
        }

        downloadJob = scope.launch(Dispatchers.IO) {
            var tempFile: File? = null
            try {
                if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                    throw IOException("Unable to create update cache directory.")
                }

                val targetFile = targetApkFile(info)
                tempFile = File(updatesDir, "${targetFile.name}.tmp")
                if (tempFile.exists()) tempFile.delete()

                _state.update {
                    it.copy(
                        isDownloading = true,
                        downloadProgress = if (info.apkSizeBytes > 0L) 0f else null,
                        downloadedBytes = 0L,
                        totalBytes = info.apkSizeBytes,
                        isDownloaded = false,
                        errorMessage = null,
                        statusMessage = "Downloading ${info.displayTitle}..."
                    )
                }

                val request = Request.Builder()
                    .url(apkUrl)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val call = httpClient.newCall(request)
                activeCall = call

                call.execute().use { response ->
                    if (!response.request.url.isHttps) {
                        throw IOException("Refused non-HTTPS redirect for update download.")
                    }
                    val body = response.body
                    if (!response.isSuccessful || body == null) {
                        throw IOException("Download failed (HTTP ${response.code}).")
                    }

                    val contentLength = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                    var totalRead = 0L
                    var lastEmittedBytes = 0L
                    var lastEmittedPercent = -1

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                totalRead += read

                                val progress = if (contentLength > 0L) {
                                    (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    null
                                }
                                val percent = progress?.times(100f)?.toInt() ?: -1
                                val shouldEmit = (percent >= 0 && percent != lastEmittedPercent) ||
                                    (totalRead - lastEmittedBytes >= PROGRESS_EMIT_BYTE_STEP)
                                if (shouldEmit) {
                                    lastEmittedPercent = percent
                                    lastEmittedBytes = totalRead
                                    _state.update {
                                        it.copy(
                                            downloadProgress = progress,
                                            downloadedBytes = totalRead,
                                            totalBytes = contentLength
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (info.apkSizeBytes > 0L && totalRead != info.apkSizeBytes) {
                        throw IOException(
                            "Downloaded size mismatch ($totalRead / ${info.apkSizeBytes} bytes)."
                        )
                    }
                    if (!hasApkZipMagic(tempFile)) {
                        throw IOException("Downloaded file is not a valid APK archive.")
                    }

                    if (targetFile.exists() && !targetFile.delete()) {
                        throw IOException("Unable to replace previous update file.")
                    }
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    cleanupStaleApks(keepFileName = targetFile.name)

                    _state.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedBytes = totalRead,
                            totalBytes = contentLength.coerceAtLeast(totalRead),
                            isDownloaded = true,
                            errorMessage = null,
                            statusMessage = "Download complete. Ready to install."
                        )
                    }

                    withContext(Dispatchers.Main) {
                        launchInstaller(targetFile, appContext)
                    }
                }
            } catch (_: CancellationException) {
                tempFile?.delete()
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        statusMessage = "Download cancelled."
                    )
                }
                emitMessage("Download cancelled.")
            } catch (e: Exception) {
                tempFile?.delete()
                Log.w(TAG, "APK download failed", e)
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Failed to download update."
                _state.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = null,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        isDownloaded = false,
                        statusMessage = msg,
                        errorMessage = msg
                    )
                }
                emitMessage(msg)
            } finally {
                activeCall = null
            }
        }
    }

    fun cancelDownload() {
        activeCall?.cancel()
        downloadJob?.cancel()
        downloadJob = null
    }

    fun installDownloadedApk(context: Context = appContext) {
        val info = _state.value.updateInfo
        val file = info?.let { findCachedApk(it) } ?: pendingInstallFile?.takeIf { it.exists() }
        if (file != null) {
            launchInstaller(file, context)
        } else {
            _state.update { it.copy(isDownloaded = false) }
            emitMessage("Downloaded APK not found. Downloading again...")
            downloadAndInstall()
        }
    }

    fun resumePendingInstallIfAllowed(context: Context = appContext) {
        val pending = pendingInstallFile
        if (pending == null) {
            if (_state.value.needsUnknownSourcesPermission && canRequestPackageInstalls(context)) {
                _state.update { it.copy(needsUnknownSourcesPermission = false) }
            }
            return
        }
        if (!pending.exists()) {
            pendingInstallFile = null
            _state.update {
                it.copy(
                    isDownloaded = false,
                    needsUnknownSourcesPermission = false,
                    statusMessage = "Downloaded update is no longer available. Please download again."
                )
            }
            return
        }
        if (canRequestPackageInstalls(context)) {
            pendingInstallFile = null
            _state.update { it.copy(needsUnknownSourcesPermission = false) }
            launchInstaller(pending, context)
        }
    }

    fun setChannel(channel: UpdateChannel) {
        if (_state.value.channel == channel) return
        prefs.edit { putString(KEY_CHANNEL, channel.prefValue) }
        cancelDownload()
        checkJob?.cancel()
        pendingInstallFile = null
        _state.update {
            it.copy(
                channel = channel,
                isChecking = false,
                isDownloading = false,
                downloadProgress = null,
                downloadedBytes = 0L,
                totalBytes = 0L,
                updateInfo = null,
                isUpdateAvailable = false,
                isDownloaded = false,
                needsUnknownSourcesPermission = false,
                showUpdateDialog = false,
                statusMessage = null,
                errorMessage = null
            )
        }
        checkForUpdates(manual = false)
    }

    fun setAutoCheck(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AUTO_CHECK, enabled) }
        _state.update { it.copy(autoCheckOnLaunch = enabled) }
    }

    fun dismissDialog() {
        val releaseKey = _state.value.updateInfo?.releaseKey
        if (!releaseKey.isNullOrBlank()) {
            prefs.edit { putString(KEY_DISMISSED_KEY, releaseKey) }
        }
        _state.update { it.copy(showUpdateDialog = false) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun openUnknownSourcesSettings(context: Context = appContext) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = "package:${context.packageName}".toUri()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open unknown app sources settings", e)
            val msg = "Open Settings > Apps > Special access > Install unknown apps to allow updates."
            _state.update { it.copy(errorMessage = msg) }
            emitMessage(msg)
        }
    }

    private fun launchInstaller(apkFile: File, context: Context) {
        if (!canRequestPackageInstalls(context)) {
            pendingInstallFile = apkFile
            _state.update {
                it.copy(
                    needsUnknownSourcesPermission = true,
                    statusMessage = "Allow unknown app installs to continue updating."
                )
            }
            emitMessage("Allow LazyVault to install unknown apps. Installation will resume when you return.")
            openUnknownSourcesSettings(context)
            return
        }

        try {
            pendingInstallFile = null
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            _state.update {
                it.copy(
                    needsUnknownSourcesPermission = false,
                    errorMessage = null,
                    statusMessage = "Opening installer..."
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch APK installer", e)
            val msg = "Failed to launch installer: ${e.message ?: "unknown error"}"
            _state.update { it.copy(errorMessage = msg, statusMessage = msg) }
            emitMessage(msg)
        }
    }

    private fun parseRelease(json: JSONObject, channel: UpdateChannel): UpdateReleaseInfo {
        val tagName = json.optString("tag_name", "").trim()
        val rawName = json.optString("name", "").trim()
        val rawBody = json.optString("body", "").trim().takeIf { it.isNotEmpty() }
        val targetCommitish = json.optString("target_commitish", "").trim()
        val publishedAt = json.optString("published_at", "").trim().takeIf { it.isNotEmpty() }
        val htmlUrl = json.optString("html_url", "").trim()
            .takeIf { isHttpsUrl(it) }
            ?: RELEASES_PAGE_URL

        val matchedApk = selectBestApk(json.optJSONArray("assets"))

        return when (channel) {
            UpdateChannel.PRE_BUILDS -> {
                val releaseSha = extractCommitSha(rawName, rawBody, targetCommitish)
                val displayTitle = rawName.ifBlank {
                    if (releaseSha != null) "Pre_Builds ($releaseSha)" else "Pre_Builds"
                }
                val releaseKey = "prebuild:${releaseSha ?: publishedAt ?: displayTitle}"
                val isNewer = isPreBuildNewer(
                    releaseSha = releaseSha,
                    installedSha = _state.value.currentCommitSha
                ) && matchedApk != null

                UpdateReleaseInfo(
                    releaseKey = releaseKey,
                    channel = channel,
                    tagName = tagName.ifBlank { PRE_BUILDS_TAG },
                    displayTitle = displayTitle,
                    commitSha = releaseSha,
                    releaseNotes = rawBody,
                    htmlUrl = htmlUrl,
                    publishedAt = publishedAt,
                    apkName = matchedApk?.name,
                    apkUrl = matchedApk?.url,
                    targetAbi = matchedApk?.abi,
                    apkSizeBytes = matchedApk?.sizeBytes ?: 0L,
                    isNewer = isNewer
                )
            }

            UpdateChannel.STABLE -> {
                val effectiveTag = tagName.ifBlank { rawName }
                val displayTitle = rawName.ifBlank { effectiveTag.ifBlank { "Latest Release" } }
                val releaseKey = "stable:${effectiveTag.ifBlank { publishedAt ?: displayTitle }}"
                val isNewer = isSemverNewer(
                    latestTag = effectiveTag,
                    currentVersion = _state.value.currentVersionName
                ) && matchedApk != null

                UpdateReleaseInfo(
                    releaseKey = releaseKey,
                    channel = channel,
                    tagName = effectiveTag,
                    displayTitle = displayTitle,
                    commitSha = null,
                    releaseNotes = rawBody,
                    htmlUrl = htmlUrl,
                    publishedAt = publishedAt,
                    apkName = matchedApk?.name,
                    apkUrl = matchedApk?.url,
                    targetAbi = matchedApk?.abi,
                    apkSizeBytes = matchedApk?.sizeBytes ?: 0L,
                    isNewer = isNewer
                )
            }
        }
    }

    private fun selectBestApk(assets: JSONArray?): MatchedApkAsset? {
        if (assets == null || assets.length() == 0) return null

        val candidates = mutableListOf<MatchedApkAsset>()
        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            val url = obj.optString("browser_download_url", "").trim()
            val name = obj.optString("name", "").trim().ifBlank { url.substringAfterLast('/') }
            val size = obj.optLong("size", 0L).coerceAtLeast(0L)
            if (name.endsWith(".apk", ignoreCase = true) && isHttpsUrl(url)) {
                candidates += MatchedApkAsset(
                    name = name,
                    url = url,
                    abi = detectApkAbi(name),
                    sizeBytes = size
                )
            }
        }
        if (candidates.isEmpty()) return null

        val supportedAbis = Build.SUPPORTED_ABIS.map { it.lowercase(Locale.US) }
        for (abi in supportedAbis) {
            val expectedName = "app-$abi-release.apk"
            candidates.firstOrNull { it.name.equals(expectedName, ignoreCase = true) }?.let {
                return it.copy(abi = abi)
            }
            candidates.firstOrNull { it.abi == abi }?.let {
                return it
            }
        }

        return candidates.firstOrNull {
            it.name.equals(UNIVERSAL_APK_NAME, ignoreCase = true)
        } ?: candidates.firstOrNull {
            it.name.contains("universal", ignoreCase = true)
        }
    }

    private fun targetApkFile(info: UpdateReleaseInfo): File {
        val safeKey = sanitizeFilenamePart(info.releaseKey)
        val safeApkName = sanitizeFilenamePart(info.apkName ?: UNIVERSAL_APK_NAME)
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        return File(updatesDir, "lazyvault_${safeKey}_$safeApkName")
    }

    private fun findCachedApk(info: UpdateReleaseInfo): File? {
        val file = targetApkFile(info)
        if (!file.exists() || !file.isFile) return null
        if (info.apkSizeBytes > 0L && file.length() != info.apkSizeBytes) return null
        if (!hasApkZipMagic(file)) return null
        return file
    }

    private fun cleanupStaleApks(keepFileName: String?) {
        val files = updatesDir.listFiles() ?: return
        for (file in files) {
            if (!file.isFile) continue
            if (keepFileName != null && file.name == keepFileName) continue
            if (file.name.endsWith(".apk", ignoreCase = true) ||
                file.name.endsWith(".apk.tmp", ignoreCase = true)
            ) {
                file.delete()
            }
        }
    }

    private fun hasApkZipMagic(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return try {
            val header = ByteArray(4)
            FileInputStream(file).use { input ->
                input.read(header) == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        } catch (_: IOException) {
            false
        }
    }

    private fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private data class MatchedApkAsset(
        val name: String,
        val url: String,
        val abi: String?,
        val sizeBytes: Long
    )

    private class ReleaseNotFoundException(message: String) : IOException(message)

    companion object {
        private const val TAG = "LazyVaultUpdate"
        private const val REPO_OWNER = "Akshay-86"
        private const val REPO_NAME = "LazyVault"
        private const val PRE_BUILDS_TAG = "Pre_Builds"
        private const val PRE_BUILDS_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/tags/$PRE_BUILDS_TAG"
        private const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val RELEASES_PAGE_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        private const val USER_AGENT = "LazyVault-Android/${BuildConfig.VERSION_NAME}"
        private const val UNIVERSAL_APK_NAME = "app-universal-release.apk"

        private const val PREFS_NAME = "lazyvault_updates"
        private const val KEY_CHANNEL = "channel"
        private const val KEY_AUTO_CHECK = "auto_check_on_launch"
        private const val KEY_DISMISSED_KEY = "dismissed_release_key"

        private const val UPDATES_DIR_NAME = "updates"
        private const val DOWNLOAD_BUFFER_BYTES = 32 * 1024
        private const val PROGRESS_EMIT_BYTE_STEP = 128L * 1024L

        private val TITLE_SHA_REGEX = Regex("\\(([0-9a-fA-F]{7,40})\\)")
        private val BODY_SHA_REGEX = Regex("commit\\s+`?([0-9a-fA-F]{7,40})`?", RegexOption.IGNORE_CASE)
        private val FULL_SHA_REGEX = Regex("^[0-9a-fA-F]{7,40}$")
        private val SANITIZE_REGEX = Regex("[^a-zA-Z0-9._-]")

        fun isLocalBuild(commitSha: String): Boolean {
            val normalized = commitSha.trim().lowercase(Locale.US)
            return normalized.isEmpty() || normalized == "local" || normalized == "unknown"
        }

        internal fun extractCommitSha(
            title: String,
            body: String?,
            targetCommitish: String?
        ): String? {
            TITLE_SHA_REGEX.find(title)?.let { return it.groupValues[1].take(7).lowercase(Locale.US) }
            if (!body.isNullOrBlank()) {
                BODY_SHA_REGEX.find(body)?.let { return it.groupValues[1].take(7).lowercase(Locale.US) }
            }
            if (!targetCommitish.isNullOrBlank() && FULL_SHA_REGEX.matches(targetCommitish)) {
                return targetCommitish.take(7).lowercase(Locale.US)
            }
            return null
        }

        internal fun isPreBuildNewer(releaseSha: String?, installedSha: String): Boolean {
            if (isLocalBuild(installedSha)) return false
            if (releaseSha.isNullOrBlank()) return false
            val remote = releaseSha.trim().lowercase(Locale.US)
            val local = installedSha.trim().lowercase(Locale.US)
            val matches = remote == local || remote.startsWith(local) || local.startsWith(remote)
            return !matches
        }

        internal fun isSemverNewer(latestTag: String, currentVersion: String): Boolean {
            val latestParts = parseVersionParts(latestTag)
            val currentParts = parseVersionParts(currentVersion)
            if (latestParts.isEmpty()) return false
            val maxLen = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }

        private fun parseVersionParts(version: String): List<Int> {
            val cleaned = version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (cleaned.isBlank()) return emptyList()
            return cleaned.split('.').mapNotNull { it.toIntOrNull() }
        }

        private fun detectApkAbi(apkName: String): String? {
            val lower = apkName.lowercase(Locale.US)
            return when {
                lower.contains("arm64-v8a") -> "arm64-v8a"
                lower.contains("armeabi-v7a") -> "armeabi-v7a"
                lower.contains("x86_64") -> "x86_64"
                lower.contains("universal") -> "universal"
                else -> null
            }
        }

        private fun sanitizeFilenamePart(value: String): String =
            value.replace(SANITIZE_REGEX, "_").take(80)

        private fun isHttpsUrl(url: String): Boolean =
            url.startsWith("https://", ignoreCase = true)
    }
}
