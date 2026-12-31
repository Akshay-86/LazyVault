<div align="center">

<img src="../docs/brand/lazyvault-appicon.svg" width="72" alt="LazyVault Logo" />

# LazyVault Android Application

Native Android edge node built with **pure Jetpack Compose + Material 3 Expressive** (`material3:1.5.0`) and hardware-accelerated WebRTC.

</div>

---

## Architecture & Pure Compose Stack

LazyVault Android has **zero** legacy UI dependencies — no Compose Material 2, no AppCompat, no ViewBinding, and no XML layouts. `MainActivity.kt` extends `ComponentActivity` with `enableEdgeToEdge()` and renders the entire app through a 4-tab floating pill dock (**`Home`**, **`Files`**, **`Activity`**, **`Security`**).

### Verified Toolchain & Versions (`gradle/libs.versions.toml`, `app/build.gradle.kts`)
- **AGP**: `9.4.1` · **Kotlin**: `2.2.10` · **JDK**: `17`
- **SDK**: `minSdk 26` · `targetSdk 34` · `compileSdk 37`
- **Compose BOM**: `2026.09.00` · **Material 3 Expressive**: `androidx.compose.material3:1.5.0`
- **WebRTC**: `io.dyte:webrtc:0.120.2` · **QR**: `com.google.zxing:core:3.5.3`
- **Cloud**: `firebase-messaging:24.0.0`, `firebase-firestore-ktx:25.0.0`, `work-runtime-ktx:2.9.0`, `okhttp:4.12.0`

### Source Structure (`app/src/main/java/com/akshay/lazyvault/`)
```text
├── MainActivity.kt              # ComponentActivity, enableEdgeToEdge, 4-tab floating pill nav
├── data/
│   └── Models.kt                # CatalogItem, ConnectedClient, TransferRequest, AuditLogEntry
├── engine/
│   └── TransferEngine.kt        # Hardened WebRTC P2P + 64 KB streaming AES-256-GCM relay
├── net/
│   ├── FirebaseVaultManager.kt  # Cloud Firestore catalog sync, signaling & request listeners
│   └── VaultApiClient.kt        # Optional REST broker HTTP client
├── service/
│   ├── VaultDaemonService.kt            # 24/7 foreground dataSync listener
│   ├── ForegroundDataTransferService.kt # Reference-counted WakeLock/WifiLock FGS fallback
│   ├── DataTransferJobService.kt        # Android 14+ UIDT JobService
│   ├── TransferActionReceiver.kt        # [ALLOW]/[DENY] broadcast receiver with goAsync()
│   ├── VaultNotificationManager.kt      # Heads-up request & throttled progress notifications
│   └── LazyVaultFirebaseMessagingService.kt # FCM wake push handler
├── storage/
│   ├── VaultPreferences.kt      # Vault settings, URI/size caches, audit log persistence
│   └── VaultStorageManager.kt   # SAF directory traversal, SHA-256 hashing, catalog_cache.json
├── ui/
│   ├── theme/                   # Color.kt, Motion.kt, Shape.kt, Theme.kt, Type.kt
│   ├── components/              # LazyVaultLogo.kt, M3Components.kt
│   ├── state/                   # VaultUiState.kt & VaultUiActions
│   ├── screens/                 # VaultHomeScreen, VaultFilesScreen, ActivityScreen, SecuritySettingsScreen
│   └── dialogs/                 # VaultDialogs.kt (FileActions, QR, Password, Expiry, Regenerate)
└── worker/
    └── CatalogIndexWorker.kt    # Periodic WorkManager indexer
```

---

## Brand Assets, Adaptive Icons & Theming

- **Adaptive Launcher Icon** (`res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`): Uses `ic_launcher_background.xml` (Iris Indigo gradient) and `ic_launcher_foreground.xml` (Split-Vault Bridge mark strictly inside the 66×66 safe zone).
- **Android 13+ Themed Monochrome Icon**: Both launcher XMLs wire `<monochrome>` to `res/drawable/ic_launcher_monochrome.xml` for wallpaper-tinted system icons.
- **24dp Notification Silhouette**: `VaultNotificationManager.kt` uses `R.drawable.ic_lazyvault_logo_24` across notification surfaces.
- **Material 3 Expressive Theming (`ui/theme/`)**:
  - Light / Dark / System modes with automatic edge-to-edge status & navigation bar luminance.
  - **Android 12+ Dynamic Color** toggle (`dynamicLightColorScheme` / `dynamicDarkColorScheme`).
  - **5 curated seed presets** matching the web portal (`Iris Indigo`, `Ocean Teal`, `Terracotta`, `Forest Sage`, `Electric Berry`) plus custom hex seed & chroma scaling via pure Kotlin WCAG AA tonal palette generation.

---

## Core Philosophy & Background Execution

- **Dormant Edge Node**: No always-on HTTP server. Sleeps until signaled via Cloud Firestore snapshot listeners (`VaultDaemonService`) or FCM wake pushes (`LazyVaultFirebaseMessagingService`).
- **Heads-Up Notifications Only**: Requests bypass intrusive in-app banners and appear strictly as high-priority system notifications with `[ALLOW]` / `[DENY]` actions and a strict 60s TTL.
- **Android 14+ UIDT (`DataTransferJobService`)**: Uses `setUserInitiated(true)` with `setEstimatedNetworkBytes`, `ConcurrentHashMap<Int, Job>`, clean `onStopJob` cancellation, 350ms progress throttling, and guaranteed `jobFinished(params, false)` on owned exit paths.
- **Foreground Transfer Service (`ForegroundDataTransferService`)**:
  - `FOREGROUND_SERVICE_TYPE_DATA_SYNC` fallback with `ConcurrentHashMap<String, Job>`.
  - Uses **`WifiManager.WIFI_MODE_FULL_LOW_LATENCY`** on Android 10+ (API 29+) and `WIFI_MODE_FULL_HIGH_PERF` below Q.
  - Independent `WakeLock` / `WifiLock` acquire/release, `latestStartId`-safe `stopSelf()`, duplicate active `requestId` cancellation guard, and atomic 350ms notification progress throttling.
- **Broadcast Action Receiver (`TransferActionReceiver`)**:
  - Handles `ACTION_ALLOW` and `ACTION_DENY` using a **bounded idempotency set** (`MAX_HANDLED_REQUESTS = 300`) so rapid double-taps cannot dispatch duplicate transfers.
  - Runs async broker/Firestore updates inside `goAsync()` with `withTimeoutOrNull(7_000L)` and guaranteed `pendingResult.finish()` in `finally` to prevent ANRs.
- **Storage Access Framework & Instant Launch**: Uses `ACTION_OPEN_DOCUMENT_TREE` with local `catalog_cache.json` caching and periodic `CatalogIndexWorker` indexing.

---

## Hardened Transfer Engine (`TransferEngine.kt`)

### Direct WebRTC P2P DataChannel
- **Event-Driven Backpressure**: Replaces busy-spin loops with `Channel<Unit>(Channel.CONFLATED)` signaling (`bufferedStateSignal` & `channelStateSignal`), `byteBuffer.rewind()` retries, and stall timeouts.
- **Buffer Drain & Integrity**: Drains `bufferedAmount()` before and after sending the `EOF` JSON frame (`{ type: "EOF", sha256, totalBytes }`), supports **0-byte empty files** and unknown-size SAF streams, and guards `PeerConnection` disposal with `pcLock` / `pcClosed` across all exit paths.
- **Cancellation Safety**: Propagates `CancellationException` and checks `fetchRequestStatus()` before starting any relay fallback so cancelled/expired/rejected requests never waste cellular data uploading a relay blob.

### Streaming Ephemeral Relay Fallback
- **64 KB Streaming AES-256-GCM to `cacheDir`**: Streams encrypted ciphertext directly into a temporary file under `context.cacheDir` (`lv_relay_*.enc`), avoiding 2× 50 MB RAM heap spikes, then uploads to REST or Firestore chunks and deletes/zeros temporary files, keys, IVs, and buffers in `finally`.
- **Auth Tag Propagation**: Extracts the 16-byte GCM tag (`authTagB64`) alongside the ephemeral 256-bit key and 12-byte IV.
- **50 MB Circuit Breaker & 100 MB Alert**: Enforces `MAX_RELAY_FILE_SIZE_BYTES = 50 MB` for cloud relays; files ≥ 100 MB (`LARGE_FILE_THRESHOLD_BYTES`) display `⚠️ Large File — Wi-Fi Recommended` alerts before `[ALLOW]`.

---

## Required Permissions (`AndroidManifest.xml`)

| Permission | Purpose |
|---|---|
| `INTERNET` | Cloud Firestore, WebRTC signaling, STUN, and relay streams |
| `ACCESS_NETWORK_STATE` | Network state detection for WorkManager and WebRTC |
| `ACCESS_WIFI_STATE` | Safe Wi-Fi manager queries and low-latency Wi-Fi locks |
| `POST_NOTIFICATIONS` | Android 13+ heads-up transfer request notifications |
| `WAKE_LOCK` | CPU wake locks during active file transfer streaming |
| `FOREGROUND_SERVICE` | Running foreground services on Android 9+ |
| `FOREGROUND_SERVICE_DATA_SYNC` | Android 14+ foreground service `dataSync` type |
| `RUN_USER_INITIATED_JOBS` | Android 14+ User-Initiated Data Transfer (UIDT) |

---

## Building Locally

All Gradle files live strictly inside `android/`. From the repository root:

```bash
cd android

# Debug APK
./gradlew assembleDebug

# Unit tests
./gradlew test

# Multi-ABI release APKs (also automated via ../.github/workflows/pre_build.yml)
./gradlew assembleRelease
```

Release outputs are written to `android/app/build/outputs/apk/release/`:
- `app-arm64-v8a-release.apk` — Modern 64-bit Android devices (Recommended)
- `app-armeabi-v7a-release.apk` — Legacy 32-bit devices
- `app-x86_64-release.apk` — Emulators & ChromeOS
- `app-universal-release.apk` — All-in-one fallback
