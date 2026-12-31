package com.akshay.lazyvault.service

import android.app.NotificationManager
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import android.os.Build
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

class DataTransferJobService : JobService() {
    companion object {
        private const val TAG = "DataTransferJobService"
        private const val PROGRESS_THROTTLE_MS = 350L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Int, Job>()
    private val lastNotifyTimeMs = AtomicLong(0L)

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false

        val jobId = params.jobId
        val extras = params.extras
        val requestId = extras.getString("request_id")?.takeIf { it.isNotBlank() } ?: return false
        val path = extras.getString("path")?.takeIf { it.isNotBlank() } ?: "unknown_file"
        val sha256 = extras.getString("sha256") ?: ""
        val transportsStr = extras.getString("transports") ?: "webrtc,relay"
        val transports = transportsStr.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("webrtc", "relay") }
        val filename = path.substringAfterLast('/')

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Android 14+ (API 34+) User-Initiated Data Transfer (UIDT) requires providing initial notification
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val initialNotification = VaultNotificationManager.buildProgressNotification(
                    this,
                    filename,
                    progressPercent = 0,
                    statusText = "Initializing secure transfer pipeline..."
                )
                setNotification(
                    params,
                    VaultNotificationManager.NOTIFICATION_ID_PROGRESS,
                    initialNotification,
                    JOB_END_NOTIFICATION_POLICY_REMOVE
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed setting UIDT initial notification for job $jobId: ${e.message}")
            }
        }

        Log.d(TAG, "Executing Android 14+ UIDT Job $jobId for $requestId (path: $path)")
        val transferEngine = TransferEngine(applicationContext)

        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            var lastPercent = -1
            var lastStatus = ""
            try {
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
                        Log.d(TAG, "UIDT Progress ($requestId): $percent% - $status")
                        val progressNotif = VaultNotificationManager.buildProgressNotification(
                            this@DataTransferJobService,
                            filename,
                            progressPercent = percent.coerceIn(0, 100),
                            statusText = status
                        )
                        try {
                            notificationManager.notify(VaultNotificationManager.NOTIFICATION_ID_PROGRESS, progressNotif)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed updating UIDT notification: ${e.message}")
                        }
                    }
                }
                Log.d(TAG, "UIDT Job $jobId completed for $requestId. Success: $success")
            } catch (e: CancellationException) {
                Log.d(TAG, "UIDT Job $jobId cancelled for $requestId")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "UIDT Job $jobId failed unexpectedly for $requestId", e)
            } finally {
                val stillOwned = activeJobs.remove(jobId) != null
                if (activeJobs.isEmpty()) {
                    try {
                        notificationManager.cancel(VaultNotificationManager.NOTIFICATION_ID_PROGRESS)
                    } catch (_: Exception) {}
                }
                // Only call jobFinished if onStopJob has not already claimed/stopped this jobId
                if (stillOwned) {
                    try {
                        jobFinished(params, false)
                    } catch (e: Exception) {
                        Log.w(TAG, "jobFinished failed for job $jobId: ${e.message}")
                    }
                }
            }
        }

        // Cancel any stale job sharing the same jobId before registering the new one
        activeJobs.put(jobId, job)?.cancel()
        job.start()
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        val jobId = params?.jobId
        Log.w(TAG, "UIDT Job $jobId stopped prematurely by OS")
        if (jobId != null) {
            activeJobs.remove(jobId)?.cancel()
        } else {
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
        }
        if (activeJobs.isEmpty()) {
            try {
                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(VaultNotificationManager.NOTIFICATION_ID_PROGRESS)
            } catch (_: Exception) {}
        }
        return false // Do NOT reschedule zombie transfers!
    }

    override fun onDestroy() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        serviceScope.cancel()
        super.onDestroy()
    }
}
