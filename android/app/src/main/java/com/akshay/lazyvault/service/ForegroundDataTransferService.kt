package com.akshay.lazyvault.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.akshay.lazyvault.engine.TransferEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class ForegroundDataTransferService : Service() {
    companion object {
        private const val TAG = "ForegroundDataService"
        private const val WAKELOCK_TIMEOUT_MS = 30 * 60 * 1000L // 30 mins max safety limit
        private const val PROGRESS_THROTTLE_MS = 350L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val lockSync = Any()
    private val lastNotifyTimeMs = AtomicLong(0L)

    @Volatile private var latestStartId = -1
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId

        val requestId = intent?.getStringExtra("request_id")?.takeIf { it.isNotBlank() }
        if (requestId == null) {
            synchronized(lockSync) {
                if (activeJobs.isEmpty()) {
                    // Promote briefly to satisfy Android 12+ startForegroundService contract before stopping
                    startForegroundSafe("transfer", "Finishing...")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
            return START_NOT_STICKY
        }

        val path = intent.getStringExtra("path") ?: "unknown_file"
        val sha256 = intent.getStringExtra("sha256") ?: ""
        val transports = intent.getStringArrayListExtra("supported_transports") ?: arrayListOf("webrtc", "relay")
        val filename = path.substringAfterLast('/')

        // Guard against duplicate re-delivery for an already-active requestId
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val transferEngine = TransferEngine(applicationContext)

        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            Log.d(TAG, "Starting Foreground Service transfer for $requestId")
            try {
                var lastPercent = -1
                var lastStatus = ""

                val success = transferEngine.executeTransfer(
                    requestId = requestId,
                    path = path,
                    targetSha256 = sha256,
                    supportedTransports = transports
                ) { percent, status ->
                    val now = System.currentTimeMillis()
                    val prevNotify = lastNotifyTimeMs.get()
                    val shouldNotify = percent >= 100 ||
                        (now - prevNotify >= PROGRESS_THROTTLE_MS && (percent != lastPercent || status != lastStatus))

                    if (shouldNotify && (percent >= 100 || lastNotifyTimeMs.compareAndSet(prevNotify, now))) {
                        if (percent >= 100) lastNotifyTimeMs.set(now)
                        lastPercent = percent
                        lastStatus = status
                        val activeCount = activeJobs.size
                        val titleName = if (activeCount > 1) "$filename (+${activeCount - 1} active)" else filename
                        val updatedNotif = VaultNotificationManager.buildProgressNotification(
                            this@ForegroundDataTransferService,
                            titleName,
                            progressPercent = percent.coerceIn(0, 100),
                            statusText = status
                        )
                        try {
                            notificationManager.notify(VaultNotificationManager.NOTIFICATION_ID_PROGRESS, updatedNotif)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed updating progress notification: ${e.message}")
                        }
                    }
                }

                Log.d(TAG, "Foreground transfer finished for $requestId. Success: $success")
            } catch (e: CancellationException) {
                Log.d(TAG, "Foreground transfer cancelled for $requestId")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error in foreground transfer for $requestId", e)
            } finally {
                val shouldStop = synchronized(lockSync) {
                    activeJobs.remove(requestId)
                    if (activeJobs.isEmpty()) {
                        releaseLocksLocked()
                        true
                    } else {
                        false
                    }
                }
                if (shouldStop) {
                    try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
                    stopSelf(latestStartId)
                }
            }
        }

        val startedForeground: Boolean
        synchronized(lockSync) {
            val existing = activeJobs[requestId]
            if (existing != null && existing.isActive) {
                Log.w(TAG, "Ignoring duplicate transfer start for active request $requestId")
                job.cancel()
                return START_NOT_STICKY
            }

            val titleName = if (activeJobs.isNotEmpty()) "$filename (+${activeJobs.size} active)" else filename
            startedForeground = startForegroundSafe(titleName, "Initializing transfer pipeline...")
            if (!startedForeground && activeJobs.isEmpty()) {
                job.cancel()
                stopSelf(startId)
                return START_NOT_STICKY
            }

            activeJobs[requestId] = job
            acquireLocksLocked()
        }

        job.start()
        return START_NOT_STICKY
    }

    private fun startForegroundSafe(filename: String, statusText: String): Boolean {
        return try {
            val initialNotification = VaultNotificationManager.buildProgressNotification(
                this,
                filename,
                progressPercent = 0,
                statusText = statusText
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    VaultNotificationManager.NOTIFICATION_ID_PROGRESS,
                    initialNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(VaultNotificationManager.NOTIFICATION_ID_PROGRESS, initialNotification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed: ${e.message}", e)
            false
        }
    }

    private fun acquireLocksLocked() {
        try {
            val wl = wakeLock ?: run {
                val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
                powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LazyVault:TransferWakeLock").apply {
                    setReferenceCounted(false)
                }.also { wakeLock = it }
            }
            // Refresh timeout for concurrent transfers starting later
            wl.acquire(WAKELOCK_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.w(TAG, "Failed acquiring WakeLock: ${e.message}")
        }

        try {
            val wfl = wifiLock ?: run {
                val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val wifiMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiManager?.createWifiLock(wifiMode, "LazyVault:TransferWifiLock")?.apply {
                    setReferenceCounted(false)
                }?.also { wifiLock = it }
            }
            if (wfl != null && !wfl.isHeld) {
                wfl.acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed acquiring WifiLock: ${e.message}")
        }
    }

    private fun releaseLocksLocked() {
        val wl = wakeLock
        wakeLock = null
        if (wl != null) {
            try {
                if (wl.isHeld) wl.release()
            } catch (e: Exception) {
                Log.w(TAG, "Failed releasing WakeLock: ${e.message}")
            }
        }

        val wfl = wifiLock
        wifiLock = null
        if (wfl != null) {
            try {
                if (wfl.isHeld) wfl.release()
            } catch (e: Exception) {
                Log.w(TAG, "Failed releasing WifiLock: ${e.message}")
            }
        }
    }

    override fun onDestroy() {
        val jobsToCancel = synchronized(lockSync) {
            val copy = activeJobs.values.toList()
            activeJobs.clear()
            releaseLocksLocked()
            copy
        }
        jobsToCancel.forEach { it.cancel() }
        serviceScope.cancel()
        super.onDestroy()
    }
}
