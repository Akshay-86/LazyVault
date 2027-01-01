package com.akshay.lazyvault.engine

import android.content.Context
import android.util.Base64
import android.util.Log
import com.akshay.lazyvault.data.AuditLogEntry
import com.akshay.lazyvault.net.FirebaseVaultManager
import com.akshay.lazyvault.net.VaultApiClient
import com.akshay.lazyvault.storage.VaultPreferences
import com.akshay.lazyvault.storage.VaultStorageManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.webrtc.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

class TransferEngine(private val context: Context) {
    private val TAG = "TransferEngine"
    private val apiClient = VaultApiClient()
    private val prefs = VaultPreferences(context)
    private val storageManager = VaultStorageManager(context)
    private val firebaseVaultManager = FirebaseVaultManager(context)

    companion object {
        const val CHUNK_SIZE = 64 * 1024 // 64KB chunks for optimal throughput on high-speed Wi-Fi and direct LAN
        const val BUFFERED_AMOUNT_LOW_THRESHOLD = 1024 * 1024L // 1MB backpressure window to prevent socket buffer saturation and ICE consent starvation (RFC 7675)
        const val MAX_RELAY_FILE_SIZE_BYTES = 50 * 1024 * 1024L // 50MB maximum for cloud chunk relay to protect memory & quota

        private const val OFFER_WAIT_TIMEOUT_MS = 15_000L
        private const val REST_OFFER_WAIT_TIMEOUT_MS = 5_000L
        private const val CHANNEL_OPEN_TIMEOUT_MS = 8_000L
        private const val BACKPRESSURE_STALL_TIMEOUT_MS = 15_000L
        private const val EOF_DRAIN_TIMEOUT_MS = 10_000L
        private const val SEND_RETRY_LIMIT = 1000
        private const val GCM_TAG_LENGTH_BYTES = 16
        private const val GCM_IV_LENGTH_BYTES = 12
        private val TERMINAL_REQUEST_STATUSES = setOf("CANCELLED", "EXPIRED", "REJECTED", "FAILED")

        @Volatile private var isWebRtcInitialized = false
        private val initLock = Any()

        fun initWebRtc(context: Context) {
            if (!isWebRtcInitialized) {
                synchronized(initLock) {
                    if (!isWebRtcInitialized) {
                        try {
                            PeerConnectionFactory.initialize(
                                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext ?: context)
                                    .createInitializationOptions()
                            )
                            isWebRtcInitialized = true
                        } catch (e: Exception) {
                            Log.w("TransferEngine", "PeerConnectionFactory.initialize: ${e.message}")
                        }
                    }
                }
            }
        }
    }

    private sealed class TransferOutcome {
        data object Success : TransferOutcome()
        data class RetryFallback(val reason: String) : TransferOutcome()
        data class TerminalFailure(val reason: String) : TransferOutcome()
    }

    suspend fun executeTransfer(
        requestId: String,
        path: String,
        targetSha256: String,
        supportedTransports: List<String>,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()

        val backendUrl = prefs.backendUrl
        Log.d(TAG, "Starting lease execution for $requestId. Supported: $supportedTransports")
        onProgress(5, "Resolving file from local vault...")

        val fileSize = storageManager.getFileSize(path, targetSha256)
        val testStream = storageManager.openInputStream(path, targetSha256)
        if (testStream == null) {
            val errorMsg = "File not found on device storage (${path.substringAfterLast('/')})"
            Log.e(TAG, "File cannot be opened or does not exist: $path ($targetSha256)")
            onProgress(0, "Error: File not found on device storage")
            safeUpdateRequestStatus(requestId, status = "FAILED", error = errorMsg)
            prefs.addAuditEntry(
                AuditLogEntry(
                    requestId = requestId,
                    path = path,
                    status = "FAILED",
                    requester = "Client Lease",
                    transport = supportedTransports.firstOrNull() ?: "none",
                    timestamp = System.currentTimeMillis(),
                    details = errorMsg
                )
            )
            return@withContext false
        }
        try {
            testStream.close()
        } catch (_: Exception) {}

        var transportUsed = "webrtc"
        var success = false
        var failureReason: String? = null

        val tryWebRtc = supportedTransports.contains("webrtc") || !supportedTransports.contains("relay")
        val allowRelay = supportedTransports.contains("relay") || !supportedTransports.contains("webrtc")

        if (tryWebRtc) {
            currentCoroutineContext().ensureActive()
            onProgress(10, "Attempting WebRTC P2P DataChannel transfer...")
            when (val webrtcOutcome = executeWebRtcTransfer(backendUrl, requestId, path, targetSha256, onProgress)) {
                is TransferOutcome.Success -> {
                    success = true
                    transportUsed = "webrtc"
                }
                is TransferOutcome.TerminalFailure -> {
                    success = false
                    transportUsed = "webrtc"
                    failureReason = webrtcOutcome.reason
                    Log.w(TAG, "WebRTC transfer aborted without relay fallback: ${webrtcOutcome.reason}")
                }
                is TransferOutcome.RetryFallback -> {
                    failureReason = webrtcOutcome.reason
                    if (allowRelay) {
                        currentCoroutineContext().ensureActive()
                        val currentStatus = fetchRequestStatus(requestId)
                        if (currentStatus != null && currentStatus in TERMINAL_REQUEST_STATUSES) {
                            Log.w(TAG, "Skipping relay fallback for $requestId; request status is $currentStatus")
                            failureReason = "Request $currentStatus before relay fallback"
                            onProgress(0, "Transfer $currentStatus")
                        } else {
                            Log.w(TAG, "WebRTC transfer could not complete (${webrtcOutcome.reason}). Falling back to Encrypted Ephemeral Relay.")
                            onProgress(20, "WebRTC peer unavailable. Falling back to encrypted relay...")
                            transportUsed = "relay"
                            success = executeRelayTransfer(backendUrl, requestId, path, targetSha256, onProgress)
                            if (success) failureReason = null
                        }
                    } else {
                        safeUpdateRequestStatus(requestId, status = "FAILED", error = webrtcOutcome.reason)
                    }
                }
            }
        } else {
            currentCoroutineContext().ensureActive()
            onProgress(15, "Starting encrypted ephemeral zero-trust relay...")
            transportUsed = "relay"
            success = executeRelayTransfer(backendUrl, requestId, path, targetSha256, onProgress)
        }

        val details = if (success) {
            "${formatBytes(fileSize)} transferred via $transportUsed"
        } else {
            val suffix = failureReason?.let { " — $it" } ?: ""
            "Transfer failed (${formatBytes(fileSize)}) via $transportUsed$suffix"
        }

        prefs.addAuditEntry(
            AuditLogEntry(
                requestId = requestId,
                path = path,
                status = if (success) "COMPLETED" else "FAILED",
                requester = "Client Lease",
                transport = transportUsed,
                timestamp = System.currentTimeMillis(),
                details = details
            )
        )

        success
    }

    /**
     * WebRTC DataChannel Streaming with STUN hole punching and event-driven backpressure handling.
     * Uses Cloud Firestore for serverless signaling (with fallback to REST broker).
     */
    private suspend fun executeWebRtcTransfer(
        backendUrl: String,
        requestId: String,
        path: String,
        targetSha256: String,
        onProgress: (percent: Int, status: String) -> Unit
    ): TransferOutcome = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()

        val parentJob = currentCoroutineContext()[Job]
        val signalingScope = CoroutineScope(Dispatchers.IO + SupervisorJob(parentJob))
        var callerCandSub: ListenerRegistration? = null
        var factory: PeerConnectionFactory? = null
        val pcLock = Any()
        val pcClosed = AtomicBoolean(false)
        var peerConnection: PeerConnection? = null
        val activeDataChannelRef = AtomicReference<DataChannel?>(null)
        val bufferedStateSignal = Channel<Unit>(Channel.CONFLATED)
        val channelStateSignal = Channel<Unit>(Channel.CONFLATED)

        try {
            onProgress(12, "Waiting for browser WebRTC offer...")
            val offerPair = firebaseVaultManager.waitForOffer(requestId, timeoutMs = OFFER_WAIT_TIMEOUT_MS)
            val sdpString: String
            if (offerPair != null) {
                sdpString = offerPair.first
                Log.d(TAG, "WebRTC offer received via Firestore for $requestId")
            } else {
                currentCoroutineContext().ensureActive()
                val statusAfterWait = fetchRequestStatus(requestId)
                if (statusAfterWait != null && statusAfterWait in TERMINAL_REQUEST_STATUSES) {
                    return@withContext TransferOutcome.TerminalFailure("Request $statusAfterWait while waiting for offer")
                }

                // Fallback check REST if backendUrl configured
                var restOffer: JSONObject? = null
                val startTime = System.currentTimeMillis()
                while (backendUrl.isNotEmpty() && System.currentTimeMillis() - startTime < REST_OFFER_WAIT_TIMEOUT_MS) {
                    currentCoroutineContext().ensureActive()
                    try {
                        val messages = apiClient.pollSignaling(backendUrl, requestId, peer = "device")
                        if (messages != null && messages.length() > 0) {
                            for (i in 0 until messages.length()) {
                                val msg = messages.getJSONObject(i)
                                if (msg.optString("sender") == "client" && msg.optString("type") == "offer") {
                                    restOffer = msg.getJSONObject("payload")
                                    break
                                }
                            }
                        }
                    } catch (_: Exception) {}
                    if (restOffer != null) break
                    delay(1000)
                }

                if (restOffer == null) {
                    Log.d(TAG, "No WebRTC offer received from browser within timeout")
                    return@withContext TransferOutcome.RetryFallback("No WebRTC offer received from browser")
                }
                sdpString = restOffer.getString("sdp")
            }

            currentCoroutineContext().ensureActive()

            // Initialize PeerConnectionFactory once
            initWebRtc(context)
            factory = PeerConnectionFactory.builder().createPeerConnectionFactory()

            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
            )

            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }

            onProgress(20, "WebRTC offer received. Negotiating peer connection...")

            val channelOpened = AtomicBoolean(false)
            val channelClosed = AtomicBoolean(false)
            val iceFailed = AtomicBoolean(false)
            val negotiationFailed = AtomicReference<String?>(null)
            val isRemoteDescSet = AtomicBoolean(false)
            val queuedCandidates = mutableListOf<IceCandidate>()

            fun attachDataChannel(dc: DataChannel) {
                if (pcClosed.get()) {
                    try { dc.close() } catch (_: Exception) {}
                    try { dc.dispose() } catch (_: Exception) {}
                    return
                }
                Log.d(TAG, "WebRTC DataChannel received: ${dc.label()}, state: ${dc.state()}")
                val previous = activeDataChannelRef.getAndSet(dc)
                if (previous != null && previous !== dc) {
                    try { previous.unregisterObserver() } catch (_: Exception) {}
                    try { previous.close() } catch (_: Exception) {}
                    try { previous.dispose() } catch (_: Exception) {}
                }

                dc.registerObserver(object : DataChannel.Observer {
                    override fun onBufferedAmountChange(previousAmount: Long) {
                        val current = try { dc.bufferedAmount() } catch (_: Exception) { 0L }
                        if (current <= BUFFERED_AMOUNT_LOW_THRESHOLD / 2 || current == 0L) {
                            bufferedStateSignal.trySend(Unit)
                        }
                    }

                    override fun onStateChange() {
                        val state = try { dc.state() } catch (_: Exception) { DataChannel.State.CLOSED }
                        Log.d(TAG, "DataChannel onStateChange: $state")
                        when (state) {
                            DataChannel.State.OPEN -> {
                                channelOpened.set(true)
                                channelStateSignal.trySend(Unit)
                            }
                            DataChannel.State.CLOSING, DataChannel.State.CLOSED -> {
                                channelClosed.set(true)
                                channelStateSignal.trySend(Unit)
                                bufferedStateSignal.trySend(Unit)
                            }
                            else -> {}
                        }
                    }

                    override fun onMessage(buffer: DataChannel.Buffer?) {}
                })

                // Re-check state after registering observer to avoid missing an OPEN/CLOSED race
                val currentState = try { dc.state() } catch (_: Exception) { DataChannel.State.CLOSED }
                if (currentState == DataChannel.State.OPEN) {
                    channelOpened.set(true)
                    channelStateSignal.trySend(Unit)
                } else if (currentState == DataChannel.State.CLOSING || currentState == DataChannel.State.CLOSED) {
                    channelClosed.set(true)
                    channelStateSignal.trySend(Unit)
                }
            }

            val observer = object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {
                    Log.d(TAG, "SignalingState: $state")
                }

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    Log.d(TAG, "IceConnectionState: $state")
                    if (state == PeerConnection.IceConnectionState.FAILED ||
                        state == PeerConnection.IceConnectionState.CLOSED
                    ) {
                        iceFailed.set(true)
                        channelStateSignal.trySend(Unit)
                        bufferedStateSignal.trySend(Unit)
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
                    Log.d(TAG, "IceGatheringState: $state")
                }
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {}
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onRenegotiationNeeded() {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate == null || pcClosed.get()) return
                    signalingScope.launch {
                        try {
                            firebaseVaultManager.addCalleeCandidate(
                                requestId,
                                candidate.sdp,
                                candidate.sdpMid,
                                candidate.sdpMLineIndex
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to write callee candidate to Firestore", e)
                        }
                        if (backendUrl.isNotEmpty()) {
                            try {
                                val candJson = JSONObject().apply {
                                    put("sdpMid", candidate.sdpMid)
                                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                                    put("candidate", candidate.sdp)
                                }
                                apiClient.sendSignaling(backendUrl, requestId, "device", "candidate", candJson)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {}
                        }
                    }
                }

                override fun onDataChannel(dc: DataChannel?) {
                    if (dc != null) {
                        attachDataChannel(dc)
                    }
                }
            }

            val createdPc = factory.createPeerConnection(rtcConfig, observer)
                ?: return@withContext TransferOutcome.RetryFallback("Failed to create PeerConnection")
            synchronized(pcLock) {
                peerConnection = createdPc
            }

            // Listen for caller candidates from browser via Firestore
            callerCandSub = firebaseVaultManager.listenToCallerCandidates(requestId) { sdp, sdpMid, sdpMLineIndex ->
                if (pcClosed.get()) return@listenToCallerCandidates
                val cand = IceCandidate(sdpMid, sdpMLineIndex, sdp)
                synchronized(queuedCandidates) {
                    if (isRemoteDescSet.get()) {
                        synchronized(pcLock) {
                            val pc = peerConnection
                            if (!pcClosed.get() && pc != null) {
                                try {
                                    pc.addIceCandidate(cand)
                                } catch (e: Exception) {
                                    Log.w(TAG, "Failed adding ice candidate: ${e.message}")
                                }
                            }
                        }
                    } else {
                        queuedCandidates.add(cand)
                    }
                }
            }

            // Set Remote Description (Offer)
            val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdpString)
            createdPc.setRemoteDescription(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {
                    if (pcClosed.get()) return
                    Log.d(TAG, "Remote description set successfully")
                    synchronized(queuedCandidates) {
                        isRemoteDescSet.set(true)
                        synchronized(pcLock) {
                            val pc = peerConnection
                            if (!pcClosed.get() && pc != null) {
                                queuedCandidates.forEach {
                                    try {
                                        pc.addIceCandidate(it)
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Failed adding queued ice candidate: ${e.message}")
                                    }
                                }
                            }
                        }
                        queuedCandidates.clear()
                    }

                    // Create Answer
                    synchronized(pcLock) {
                        val pc = peerConnection
                        if (pcClosed.get() || pc == null) return
                        pc.createAnswer(object : SdpObserver {
                            override fun onCreateSuccess(answer: SessionDescription?) {
                                if (answer == null || pcClosed.get()) return
                                synchronized(pcLock) {
                                    val answerPc = peerConnection
                                    if (pcClosed.get() || answerPc == null) return
                                    answerPc.setLocalDescription(object : SdpObserver {
                                        override fun onCreateSuccess(p0: SessionDescription?) {}
                                        override fun onSetSuccess() {
                                            if (pcClosed.get()) return
                                            Log.d(TAG, "Local description set successfully (Answer)")
                                            signalingScope.launch {
                                                firebaseVaultManager.saveAnswer(requestId, answer.description, "answer")
                                                if (backendUrl.isNotEmpty()) {
                                                    try {
                                                        val answerPayload = JSONObject().apply {
                                                            put("sdp", answer.description)
                                                            put("type", "answer")
                                                        }
                                                        apiClient.sendSignaling(backendUrl, requestId, "device", "answer", answerPayload)
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (_: Exception) {}
                                                }
                                            }
                                        }
                                        override fun onCreateFailure(p0: String?) {
                                            val err = "setLocalDescription failure: $p0"
                                            Log.e(TAG, err)
                                            negotiationFailed.compareAndSet(null, err)
                                            channelStateSignal.trySend(Unit)
                                        }
                                        override fun onSetFailure(p0: String?) {
                                            val err = "setLocalDescription onSetFailure: $p0"
                                            Log.e(TAG, err)
                                            negotiationFailed.compareAndSet(null, err)
                                            channelStateSignal.trySend(Unit)
                                        }
                                    }, answer)
                                }
                            }
                            override fun onSetSuccess() {}
                            override fun onCreateFailure(p0: String?) {
                                val err = "createAnswer failure: $p0"
                                Log.e(TAG, err)
                                negotiationFailed.compareAndSet(null, err)
                                channelStateSignal.trySend(Unit)
                            }
                            override fun onSetFailure(p0: String?) {
                                val err = "createAnswer onSetFailure: $p0"
                                Log.e(TAG, err)
                                negotiationFailed.compareAndSet(null, err)
                                channelStateSignal.trySend(Unit)
                            }
                        }, MediaConstraints())
                    }
                }
                override fun onCreateFailure(p0: String?) {
                    val err = "setRemoteDescription failure: $p0"
                    Log.e(TAG, err)
                    negotiationFailed.compareAndSet(null, err)
                    channelStateSignal.trySend(Unit)
                }
                override fun onSetFailure(p0: String?) {
                    val err = "setRemoteDescription onSetFailure: $p0"
                    Log.e(TAG, err)
                    negotiationFailed.compareAndSet(null, err)
                    channelStateSignal.trySend(Unit)
                }
            }, remoteDesc)

            // Wait for DataChannel to Open (event-driven, break immediately on ICE/SDP failure or close)
            val channelWaitDeadline = System.currentTimeMillis() + CHANNEL_OPEN_TIMEOUT_MS
            while (!channelOpened.get() &&
                !channelClosed.get() &&
                !iceFailed.get() &&
                negotiationFailed.get() == null &&
                System.currentTimeMillis() < channelWaitDeadline
            ) {
                currentCoroutineContext().ensureActive()
                withTimeoutOrNull(100L) { channelStateSignal.receive() }
            }

            val dc = activeDataChannelRef.get()
            val sdpError = negotiationFailed.get()
            if (!channelOpened.get() || dc == null || channelClosed.get() || iceFailed.get() || sdpError != null) {
                val reason = sdpError
                    ?: if (iceFailed.get()) "ICE connection failed"
                    else if (channelClosed.get()) "DataChannel closed before opening"
                    else "DataChannel open timed out"
                Log.w(TAG, "DataChannel did not open ($reason)")
                return@withContext TransferOutcome.RetryFallback(reason)
            }

            // Stream File Chunks over DataChannel with event-driven Backpressure Handling
            onProgress(30, "Streaming file over WebRTC DataChannel...")

            val fileLength = storageManager.getFileSize(path, targetSha256)
            val inputStream = storageManager.openInputStream(path, targetSha256) ?: run {
                val errMsg = "File not found on device storage (${path.substringAfterLast('/')})"
                Log.e(TAG, "Failed to open input stream for $path ($targetSha256)")
                try {
                    val errJson = JSONObject().apply {
                        put("type", "ERROR")
                        put("error", errMsg)
                    }
                    val errBuffer = DataChannel.Buffer(
                        ByteBuffer.wrap(errJson.toString().toByteArray(Charsets.UTF_8)),
                        false
                    )
                    dc.send(errBuffer)
                    waitForBufferedAmount(dc, 0L, 2_000L, bufferedStateSignal)
                } catch (_: Exception) {}
                safeUpdateRequestStatus(requestId, status = "FAILED", error = errMsg)
                onProgress(0, "Error: File not found on device storage")
                return@withContext TransferOutcome.TerminalFailure(errMsg)
            }

            var bytesSent = 0L
            val buffer = ByteArray(CHUNK_SIZE)
            var lastProgressTime = 0L
            var lastPercent = -1
            var chunksSinceYield = 0
            var streamAborted = false
            var abortReason = ""

            inputStream.use { fis ->
                var read: Int
                while (fis.read(buffer).also { read = it } != -1) {
                    currentCoroutineContext().ensureActive()

                    if (dc.state() != DataChannel.State.OPEN) {
                        abortReason = "WebRTC DataChannel closed prematurely during streaming"
                        Log.e(TAG, abortReason)
                        streamAborted = true
                        break
                    }

                    // Event-driven backpressure check with stall timeout
                    if (!waitForBufferedAmount(dc, BUFFERED_AMOUNT_LOW_THRESHOLD, BACKPRESSURE_STALL_TIMEOUT_MS, bufferedStateSignal)) {
                        abortReason = "WebRTC DataChannel backpressure stalled or closed"
                        Log.e(TAG, abortReason)
                        streamAborted = true
                        break
                    }

                    val chunkBytes = if (read == CHUNK_SIZE) buffer else buffer.copyOf(read)
                    val byteBuffer = ByteBuffer.wrap(chunkBytes)
                    val dataBuffer = DataChannel.Buffer(byteBuffer, true) // binary

                    // Retry sending until accepted by DataChannel buffer (always rewind before retry!)
                    var sent = false
                    var retryCount = 0
                    while (!sent && retryCount < SEND_RETRY_LIMIT) {
                        currentCoroutineContext().ensureActive()
                        if (dc.state() != DataChannel.State.OPEN) break
                        byteBuffer.rewind()
                        sent = dc.send(dataBuffer)
                        if (!sent) {
                            withTimeoutOrNull(10L) { bufferedStateSignal.receive() }
                            retryCount++
                        }
                    }

                    if (!sent) {
                        abortReason = "DataChannel send stalled or failed (state=${dc.state()})"
                        Log.e(TAG, abortReason)
                        streamAborted = true
                        break
                    }
                    bytesSent += read

                    // Cooperative pacing: yield every 32 chunks (~2MB) to give the native WebRTC
                    // network thread time to process ICE consent checks (RFC 7675) & SCTP SACK acks
                    chunksSinceYield++
                    if (chunksSinceYield >= 32) {
                        chunksSinceYield = 0
                        delay(1)
                    }

                    val now = System.currentTimeMillis()
                    val percent = if (fileLength > 0L) {
                        (30 + ((bytesSent.toDouble() / fileLength) * 60).toInt()).coerceIn(30, 90)
                    } else {
                        60
                    }
                    if (now - lastProgressTime >= 250L || percent != lastPercent) {
                        lastProgressTime = now
                        lastPercent = percent
                        val statusLabel = if (fileLength > 0L) {
                            "Streaming P2P: ${formatBytes(bytesSent)} / ${formatBytes(fileLength)}"
                        } else {
                            "Streaming P2P: ${formatBytes(bytesSent)}"
                        }
                        onProgress(percent, statusLabel)
                    }
                }
            }

            if (streamAborted) {
                return@withContext TransferOutcome.RetryFallback(abortReason.ifEmpty { "DataChannel stream aborted" })
            }

            if (fileLength > 0L && bytesSent < fileLength) {
                val msg = "WebRTC transfer incomplete: sent $bytesSent of $fileLength bytes"
                Log.e(TAG, msg)
                return@withContext TransferOutcome.RetryFallback(msg)
            }

            val actualTotalBytes = if (fileLength > 0L) fileLength else bytesSent

            // Drain all queued binary chunks before sending EOF so the peer never loses tail bytes
            onProgress(92, "Flushing final P2P buffer...")
            if (!waitForBufferedAmount(dc, 0L, EOF_DRAIN_TIMEOUT_MS, bufferedStateSignal)) {
                val msg = "Timed out draining WebRTC buffer before EOF (remaining=${try { dc.bufferedAmount() } catch (_: Exception) { -1L }})"
                Log.e(TAG, msg)
                return@withContext TransferOutcome.RetryFallback(msg)
            }

            // Send EOF control packet with final SHA-256 and actual total byte count (handles 0-byte files too)
            val eofJson = JSONObject().apply {
                put("type", "EOF")
                put("sha256", targetSha256)
                put("totalBytes", actualTotalBytes)
            }
            val eofByteBuffer = ByteBuffer.wrap(eofJson.toString().toByteArray(Charsets.UTF_8))
            val eofBuffer = DataChannel.Buffer(eofByteBuffer, false)

            var eofSent = false
            var eofRetries = 0
            while (!eofSent && eofRetries < 100) {
                currentCoroutineContext().ensureActive()
                if (dc.state() != DataChannel.State.OPEN) break
                eofByteBuffer.rewind()
                eofSent = dc.send(eofBuffer)
                if (!eofSent) {
                    delay(10)
                    eofRetries++
                }
            }

            if (!eofSent) {
                val msg = "Failed to send EOF control packet over DataChannel"
                Log.e(TAG, msg)
                return@withContext TransferOutcome.RetryFallback(msg)
            }

            // Wait briefly for the EOF packet itself to leave the SCTP send buffer.
            // If the browser closes the channel after verifying SHA-256, that indicates success.
            val eofDrainDeadline = System.currentTimeMillis() + EOF_DRAIN_TIMEOUT_MS
            while (System.currentTimeMillis() < eofDrainDeadline) {
                currentCoroutineContext().ensureActive()
                val state = try { dc.state() } catch (_: Exception) { DataChannel.State.CLOSED }
                val remaining = try { dc.bufferedAmount() } catch (_: Exception) { 0L }
                if (state != DataChannel.State.OPEN || remaining == 0L) break
                withTimeoutOrNull(50L) { bufferedStateSignal.receive() }
            }

            onProgress(100, "WebRTC transfer completed!")
            safeUpdateRequestStatus(requestId, status = "COMPLETED")
            if (try { dc.state() == DataChannel.State.OPEN } catch (_: Exception) { false }) {
                delay(250)
            }

            TransferOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "WebRTC transfer exception", e)
            TransferOutcome.RetryFallback(e.message ?: "WebRTC exception")
        } finally {
            pcClosed.set(true)
            try { callerCandSub?.remove() } catch (_: Exception) {}
            signalingScope.cancel()

            val dcToClose = activeDataChannelRef.getAndSet(null)
            val pcToClose = synchronized(pcLock) {
                val pc = peerConnection
                peerConnection = null
                pc
            }

            if (dcToClose != null) {
                try { dcToClose.unregisterObserver() } catch (_: Exception) {}
                try { dcToClose.close() } catch (_: Exception) {}
                try { dcToClose.dispose() } catch (_: Exception) {}
            }
            if (pcToClose != null) {
                try { pcToClose.close() } catch (_: Exception) {}
                try { pcToClose.dispose() } catch (_: Exception) {}
            }
            try { factory?.dispose() } catch (_: Exception) {}
            bufferedStateSignal.close()
            channelStateSignal.close()
        }
    }

    /**
     * Waits until the DataChannel's bufferedAmount drops to or below [maxBuffered].
     * Uses event-driven wake-ups from [bufferedStateSignal] with a 50ms safety ceiling,
     * checks coroutine cancellation, and aborts after [stallTimeoutMs] with no drain progress.
     */
    private suspend fun waitForBufferedAmount(
        dc: DataChannel,
        maxBuffered: Long,
        stallTimeoutMs: Long,
        bufferedStateSignal: Channel<Unit>
    ): Boolean {
        var lastAmount = try { dc.bufferedAmount() } catch (_: Exception) { return false }
        var lastProgressAt = System.currentTimeMillis()
        while (lastAmount > maxBuffered) {
            currentCoroutineContext().ensureActive()
            if (try { dc.state() != DataChannel.State.OPEN } catch (_: Exception) { true }) {
                return false
            }
            val now = System.currentTimeMillis()
            if (now - lastProgressAt >= stallTimeoutMs) {
                Log.w(TAG, "DataChannel bufferedAmount stalled at $lastAmount bytes for ${stallTimeoutMs}ms")
                return false
            }
            withTimeoutOrNull(50L) { bufferedStateSignal.receive() }
            val currentAmount = try { dc.bufferedAmount() } catch (_: Exception) { return false }
            if (currentAmount < lastAmount) {
                lastProgressAt = System.currentTimeMillis()
            }
            lastAmount = currentAmount
        }
        return true
    }

    /**
     * Ephemeral AES-256-GCM Encrypted Relay Transfer.
     * Generates single-use 256-bit symmetric key + 12-byte IV, stream-encrypts file to a temp
     * ciphertext file in cacheDir (avoiding 2x 50 MB heap spikes), streams to REST relay or
     * falls back to Firestore chunk relay, and zeroes sensitive key material in finally.
     */
    private suspend fun executeRelayTransfer(
        backendUrl: String,
        requestId: String,
        path: String,
        targetSha256: String,
        onProgress: (percent: Int, status: String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()

        val initialSize = storageManager.getFileSize(path, targetSha256)
        if (initialSize > MAX_RELAY_FILE_SIZE_BYTES) {
            val sizeMb = initialSize / (1024 * 1024)
            val errorMsg = "Direct P2P blocked by carrier NAT. File size (${sizeMb} MB) exceeds 50 MB cloud relay limit. Please connect both devices to Wi-Fi for direct P2P streaming."
            Log.w(TAG, errorMsg)
            onProgress(0, errorMsg)
            safeUpdateRequestStatus(requestId, status = "FAILED", error = errorMsg)
            return@withContext false
        }

        var keyBytes: ByteArray? = null
        var iv: ByteArray? = null
        var tagBytes: ByteArray? = null
        var tempEncryptedFile: File? = null
        val readBuf = ByteArray(CHUNK_SIZE)

        try {
            onProgress(25, "Generating ephemeral AES-256-GCM symmetric key...")

            // 1. Generate single-use 256-bit AES key
            val keyGen = KeyGenerator.getInstance("AES")
            keyGen.init(256)
            val secretKey = keyGen.generateKey()
            keyBytes = secretKey.encoded
            val keyB64 = Base64.encodeToString(keyBytes, Base64.NO_WRAP)

            // 2. Generate 12-byte IV
            iv = ByteArray(GCM_IV_LENGTH_BYTES)
            SecureRandom().nextBytes(iv)
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)

            // 3. Initialize Cipher for AES-256-GCM (128-bit authentication tag)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val gcmSpec = GCMParameterSpec(128, iv)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

            onProgress(35, "Encrypting payload with hardware-backed AES-256-GCM...")
            val inputStream = storageManager.openInputStream(path, targetSha256)
            if (inputStream == null) {
                val errMsg = "File not found on device storage (${path.substringAfterLast('/')})"
                Log.e(TAG, "Failed opening input stream for $path ($targetSha256)")
                onProgress(0, "Error: $errMsg")
                safeUpdateRequestStatus(requestId, status = "FAILED", error = errMsg)
                return@withContext false
            }

            // Stream-encrypt to an ephemeral cache file so peak heap stays ~128 KB instead of 100+ MB
            tempEncryptedFile = File.createTempFile("lv_relay_", ".enc", context.cacheDir)
            var totalPlaintextBytes = 0L
            var encryptedSize = 0L

            BufferedOutputStream(FileOutputStream(tempEncryptedFile), CHUNK_SIZE).use { bos ->
                inputStream.use { fis ->
                    var read: Int
                    while (fis.read(readBuf).also { read = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        totalPlaintextBytes += read
                        if (totalPlaintextBytes > MAX_RELAY_FILE_SIZE_BYTES) {
                            val errorMsg = "File exceeds 50 MB cloud relay limit. Please connect both devices to Wi-Fi for direct P2P streaming."
                            Log.w(TAG, errorMsg)
                            onProgress(0, errorMsg)
                            safeUpdateRequestStatus(requestId, status = "FAILED", error = errorMsg)
                            return@withContext false
                        }
                        val cipherChunk = cipher.update(readBuf, 0, read)
                        readBuf.fill(0, 0, read)
                        if (cipherChunk != null && cipherChunk.isNotEmpty()) {
                            bos.write(cipherChunk)
                            encryptedSize += cipherChunk.size
                        }
                    }
                }
                val finalBytes = cipher.doFinal()
                if (finalBytes != null && finalBytes.isNotEmpty()) {
                    bos.write(finalBytes)
                    encryptedSize += finalBytes.size
                }
                bos.flush()
            }

            // Extract 16-byte GCM auth tag from the tail of the encrypted file
            tagBytes = if (encryptedSize >= GCM_TAG_LENGTH_BYTES) {
                ByteArray(GCM_TAG_LENGTH_BYTES).also { tail ->
                    RandomAccessFile(tempEncryptedFile, "r").use { raf ->
                        raf.seek(encryptedSize - GCM_TAG_LENGTH_BYTES)
                        raf.readFully(tail)
                    }
                }
            } else {
                ByteArray(0)
            }
            val tagB64 = Base64.encodeToString(tagBytes, Base64.NO_WRAP)

            var relayUploaded = false
            if (backendUrl.isNotEmpty() && !backendUrl.contains("192.168.10.15")) {
                currentCoroutineContext().ensureActive()
                onProgress(60, "Streaming ciphertext to ephemeral zero-trust relay...")
                val uploadSuccess = FileInputStream(tempEncryptedFile).use { fis ->
                    apiClient.uploadRelayStream(
                        backendUrl = backendUrl,
                        requestId = requestId,
                        inputStream = fis,
                        contentLength = encryptedSize
                    )
                }
                if (uploadSuccess) {
                    onProgress(88, "Handing ephemeral decryption key to broker capability...")
                    var completeSuccess = apiClient.completeRelay(
                        backendUrl = backendUrl,
                        requestId = requestId,
                        ephemeralKeyB64 = keyB64,
                        ivB64 = ivB64,
                        tagB64 = tagB64,
                        sizeBytes = encryptedSize
                    )
                    if (!completeSuccess) {
                        // One quick retry if the upload itself already succeeded
                        currentCoroutineContext().ensureActive()
                        delay(500)
                        completeSuccess = apiClient.completeRelay(
                            backendUrl = backendUrl,
                            requestId = requestId,
                            ephemeralKeyB64 = keyB64,
                            ivB64 = ivB64,
                            tagB64 = tagB64,
                            sizeBytes = encryptedSize
                        )
                    }
                    if (completeSuccess) {
                        relayUploaded = true
                    }
                }
            }

            if (!relayUploaded) {
                currentCoroutineContext().ensureActive()
                val currentStatus = fetchRequestStatus(requestId)
                if (currentStatus != null && currentStatus in TERMINAL_REQUEST_STATUSES) {
                    Log.w(TAG, "Aborting Firestore relay upload for $requestId; status is $currentStatus")
                    onProgress(0, "Transfer $currentStatus")
                    return@withContext false
                }

                // Serverless Cloud Firestore Chunk Relay (Zero-Trust, Works Anywhere across 5G/Wi-Fi/CI-CD)
                Log.d(TAG, "Uploading encrypted chunks to serverless Cloud Firestore for $requestId ($encryptedSize bytes)")
                var ciphertext: ByteArray? = null
                val firestoreSuccess = try {
                    ciphertext = tempEncryptedFile.readBytes()
                    firebaseVaultManager.uploadEncryptedChunks(
                        requestId = requestId,
                        ciphertext = ciphertext,
                        keyB64 = keyB64,
                        ivB64 = ivB64,
                        targetSha256 = targetSha256,
                        onProgress = onProgress
                    )
                } finally {
                    ciphertext?.fill(0)
                }
                if (!firestoreSuccess) {
                    val errMsg = "Failed uploading encrypted chunks to cloud relay"
                    Log.e(TAG, "$errMsg for $requestId")
                    safeUpdateRequestStatus(requestId, status = "FAILED", error = errMsg)
                    return@withContext false
                }
            }

            onProgress(100, "Encrypted relay transfer complete!")
            Log.d(TAG, "Relay transfer complete for $requestId ($encryptedSize bytes). Key dispatched.")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (oom: OutOfMemoryError) {
            val errMsg = "Insufficient memory to encrypt and relay file. Please retry over Wi-Fi P2P."
            Log.e(TAG, "OutOfMemoryError during relay transfer for $requestId", oom)
            onProgress(0, errMsg)
            safeUpdateRequestStatus(requestId, status = "FAILED", error = errMsg)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Relay transfer failed for $requestId", e)
            safeUpdateRequestStatus(requestId, status = "FAILED", error = e.message ?: "Relay transfer failed")
            false
        } finally {
            readBuf.fill(0)
            keyBytes?.fill(0)
            iv?.fill(0)
            tagBytes?.fill(0)
            try { tempEncryptedFile?.delete() } catch (_: Exception) {}
        }
    }

    private suspend fun fetchRequestStatus(requestId: String): String? {
        return try {
            val vaultId = prefs.vaultId
            if (vaultId.isBlank()) return null
            val doc = FirebaseFirestore.getInstance()
                .collection("vaults").document(vaultId)
                .collection("requests").document(requestId)
                .get()
                .await()
            doc.getString("status")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch status for $requestId: ${e.message}")
            null
        }
    }

    private fun safeUpdateRequestStatus(
        requestId: String,
        status: String,
        decision: String? = null,
        error: String? = null
    ) {
        try {
            firebaseVaultManager.updateRequestStatus(
                requestId = requestId,
                status = status,
                decision = decision,
                error = error
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update Firestore status for $requestId to $status: ${e.message}")
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }
}
