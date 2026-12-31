package com.akshay.lazyvault.service

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.akshay.lazyvault.data.AuditLogEntry
import com.akshay.lazyvault.net.FirebaseVaultManager
import com.akshay.lazyvault.net.VaultApiClient
import com.akshay.lazyvault.storage.VaultPreferences
import com.akshay.lazyvault.storage.VaultStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class TransferActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_ALLOW = "com.akshay.lazyvault.ACTION_ALLOW"
        const val ACTION_DENY = "com.akshay.lazyvault.ACTION_DENY"
        private const val TAG = "TransferReceiver"
        private const val MAX_HANDLED_REQUESTS = 300
        private const val GO_ASYNC_TIMEOUT_MS = 7_000L // Safely below Android's ~10s broadcast ANR limit

        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val apiClient = VaultApiClient()
        private val handledLock = Any()
        private val handledRequestIds = LinkedHashSet<String>()

        private fun markHandledIfNew(requestId: String): Boolean {
            synchronized(handledLock) {
                if (handledRequestIds.contains(requestId)) return false
                if (handledRequestIds.size >= MAX_HANDLED_REQUESTS) {
                    val it = handledRequestIds.iterator()
                    if (it.hasNext()) {
                        it.next()
                        it.remove()
                    }
                }
                handledRequestIds.add(requestId)
                return true
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_ALLOW && action != ACTION_DENY) return

        val requestId = intent.getStringExtra("request_id")?.takeIf { it.isNotBlank() } ?: return
        val appContext = context.applicationContext ?: context

        // Always dismiss the notification on tap, even if duplicate
        VaultNotificationManager.dismissNotification(appContext, requestId)

        // Idempotency guard against rapid double-taps or conflicting ALLOW/DENY broadcasts
        if (!markHandledIfNew(requestId)) {
            Log.d(TAG, "Ignoring duplicate action ($action) for already-handled request $requestId")
            return
        }

        val path = intent.getStringExtra("path") ?: "unknown_file"
        val sha256 = intent.getStringExtra("sha256") ?: ""
        val requesterContext = intent.getStringExtra("requester_context") ?: "External Client"
        val transports = intent.getStringArrayListExtra("supported_transports") ?: arrayListOf("webrtc", "relay")

        val prefs = VaultPreferences(appContext)
        val backendUrl = prefs.backendUrl

        when (action) {
            ACTION_DENY -> {
                Log.d(TAG, "Transfer DENIED by user for $requestId")
                prefs.addAuditEntry(
                    AuditLogEntry(
                        requestId = requestId,
                        path = path,
                        status = "REJECTED",
                        requester = requesterContext,
                        transport = transports.firstOrNull() ?: "none",
                        timestamp = System.currentTimeMillis(),
                        details = "User tapped DENY on device notification"
                    )
                )

                try {
                    FirebaseVaultManager(appContext).updateRequestStatus(requestId, status = "REJECTED", decision = "DENY")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed updating REJECTED status for $requestId: ${e.message}")
                }

                if (backendUrl.isNotEmpty() && !backendUrl.contains("192.168.10.15")) {
                    val pendingResult = goAsync()
                    receiverScope.launch {
                        try {
                            withTimeoutOrNull(GO_ASYNC_TIMEOUT_MS) {
                                apiClient.sendDecision(
                                    backendUrl = backendUrl,
                                    requestId = requestId,
                                    decision = "DENY",
                                    reason = "User explicitly denied request on Android node"
                                )
                            } ?: Log.w(TAG, "REST DENY decision timed out for $requestId")
                        } catch (e: Exception) {
                            Log.w(TAG, "REST DENY decision failed for $requestId: ${e.message}")
                        } finally {
                            try { pendingResult.finish() } catch (_: Exception) {}
                        }
                    }
                }
            }

            ACTION_ALLOW -> {
                val expiresAt = intent.getLongExtra("expires_at", 0L)
                val now = System.currentTimeMillis()

                if (expiresAt > 0 && now >= expiresAt) {
                    Log.w(TAG, "Transfer request $requestId expired before user tapped ALLOW (now=$now, expiresAt=$expiresAt)")
                    try {
                        FirebaseVaultManager(appContext).updateRequestStatus(requestId, status = "EXPIRED", decision = "EXPIRED")
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed updating EXPIRED status for $requestId: ${e.message}")
                    }
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            appContext,
                            "Transfer request expired (limit reached)",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return
                }

                Log.d(TAG, "Transfer ALLOWED by user for $requestId. Determining transport...")
                val selectedTransport = if (transports.contains("webrtc")) "webrtc" else "relay"

                prefs.addAuditEntry(
                    AuditLogEntry(
                        requestId = requestId,
                        path = path,
                        status = "APPROVED",
                        requester = requesterContext,
                        transport = selectedTransport,
                        timestamp = System.currentTimeMillis(),
                        details = "User tapped ALLOW. Starting $selectedTransport transfer pipeline"
                    )
                )

                try {
                    FirebaseVaultManager(appContext).updateRequestStatus(requestId, status = "APPROVED", decision = "ALLOW")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed updating APPROVED status for $requestId: ${e.message}")
                }

                // Launch ForegroundDataTransferService synchronously while holding notification trampoline privilege
                var transferStarted = false
                try {
                    Log.d(TAG, "Starting ForegroundDataTransferService for $requestId")
                    startForegroundService(appContext, requestId, path, sha256, transports)
                    transferStarted = true
                } catch (e: Exception) {
                    Log.w(TAG, "ForegroundService start failed, falling back to UIDT JobScheduler: ${e.message}")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        try {
                            transferStarted = scheduleUserInitiatedJob(appContext, requestId, path, sha256, transports)
                        } catch (je: Exception) {
                            Log.e(TAG, "UIDT JobScheduler fallback failed for $requestId: ${je.message}", je)
                        }
                    }
                }

                if (!transferStarted) {
                    val errMsg = "Unable to start background transfer service on device"
                    Log.e(TAG, "$errMsg for $requestId")
                    try {
                        FirebaseVaultManager(appContext).updateRequestStatus(requestId, status = "FAILED", error = errMsg)
                    } catch (_: Exception) {}
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(appContext, errMsg, Toast.LENGTH_LONG).show()
                    }
                }

                if (backendUrl.isNotEmpty() && !backendUrl.contains("192.168.10.15")) {
                    val pendingResult = goAsync()
                    receiverScope.launch {
                        try {
                            withTimeoutOrNull(GO_ASYNC_TIMEOUT_MS) {
                                apiClient.sendDecision(
                                    backendUrl = backendUrl,
                                    requestId = requestId,
                                    decision = "ALLOW",
                                    selectedTransport = selectedTransport
                                )
                            } ?: Log.w(TAG, "REST ALLOW decision timed out for $requestId")
                        } catch (e: Exception) {
                            Log.w(TAG, "REST ALLOW decision failed for $requestId: ${e.message}")
                        } finally {
                            try { pendingResult.finish() } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    }

    private fun scheduleUserInitiatedJob(
        context: Context,
        requestId: String,
        path: String,
        sha256: String,
        transports: List<String>
    ): Boolean {
        val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        val componentName = ComponentName(context, DataTransferJobService::class.java)

        val extras = PersistableBundle().apply {
            putString("request_id", requestId)
            putString("path", path)
            putString("sha256", sha256)
            putString("transports", transports.joinToString(","))
        }

        val jobId = (requestId.hashCode() and 0x7FFFFFFF)
        val builder = JobInfo.Builder(jobId, componentName)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setExtras(extras)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            builder.setUserInitiated(true)
            val fileSize = try {
                VaultStorageManager(context).getFileSize(path, sha256)
            } catch (e: Exception) {
                Log.w(TAG, "Could not determine file size for UIDT job $requestId: ${e.message}")
                -1L
            }
            val estimatedBytes: Long = if (fileSize > 0L) fileSize else -1L
            builder.setEstimatedNetworkBytes(estimatedBytes, -1L)
        }

        val result = jobScheduler.schedule(builder.build())
        Log.d(TAG, "UIDT Job scheduled for $requestId. Result code: $result")
        return result == JobScheduler.RESULT_SUCCESS
    }

    private fun startForegroundService(
        context: Context,
        requestId: String,
        path: String,
        sha256: String,
        transports: List<String>
    ) {
        val serviceIntent = Intent(context, ForegroundDataTransferService::class.java).apply {
            putExtra("request_id", requestId)
            putExtra("path", path)
            putExtra("sha256", sha256)
            putStringArrayListExtra("supported_transports", ArrayList(transports))
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
