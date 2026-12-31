<div align="center">

<img src="docs/brand/lazyvault-appicon.svg" width="96" alt="LazyVault Logo" />

# LazyVault

**Zero-Trust, On-Demand Mobile Storage Node — Pure Material 3 Expressive**

Your Android phone is **not** an always-on, battery-draining server. It is a dormant, human-authorized edge node that wakes only to stream end-to-end encrypted files directly over WebRTC DataChannels or a single-use encrypted relay.

[![Material 3 Expressive](https://img.shields.io/badge/Design-Material%203%20Expressive-5B4CE6)](web/)
[![Pure Jetpack Compose](https://img.shields.io/badge/Android-Pure%20Jetpack%20Compose%20(M3%201.5.0)-3DDC84?logo=jetpackcompose&logoColor=white)](android/)
[![Zero-Trust WebRTC](https://img.shields.io/badge/Transport-Zero--Trust%20WebRTC%20%7C%20AES--256--GCM-4A3CD1?logo=webrtc&logoColor=white)](#7-security-architecture--threat-model)
[![Live Portal](https://img.shields.io/badge/Portal-lazyvault.web.app-695BF0?logo=firebase&logoColor=white)](https://lazyvault.web.app)
[![License: MIT](https://img.shields.io/badge/License-MIT-informational)](LICENSE)

[Live Web Portal](https://lazyvault.web.app) · [Pre-Build APKs](.github/workflows/pre_build.yml) · [Android Docs](android/README.md) · [Web Docs](web/README.md) · [CLI Docs](cli/README.md)

</div>

---

## 1. Executive Summary & Core Philosophy

Traditional remote storage solutions require running an always-on server, forwarding ports, paying for cloud storage buckets, or draining an Android phone's battery with continuous background servers.

**LazyVault flips this paradigm:**
1. **100% Serverless on Firebase (Free Tier / Spark Plan)**: Uses Cloud Firestore for real-time signaling and request state machines, and Firebase Hosting for the web client. **Zero dedicated cloud compute or VMs required.**
2. **Cloud Holds Metadata Only**: Cloud Firestore stores only directory structures, file sizes, and cryptographic SHA-256 hashes. **Zero persistent file bytes ever touch the cloud.**
3. **Dormant Edge Node**: The Android device remains asleep until a transfer request is created.
4. **Explicit Human Authorization**: Every transfer request triggers an Android heads-up notification prompt. Files are **never** served without an explicit human tap on `[ALLOW]`.
5. **Direct P2P Data Streaming**: Browser clients connect directly to the phone over **WebRTC DataChannels**. Binary data streams at full peer speed directly into browser memory and downloads to disk without consuming intermediate server bandwidth.
6. **Integrity Guaranteed**: Every downloaded payload is streamed through SHA-256 verification (Web Crypto API with pure TypeScript fallback for non-secure HTTP LAN) and matched against the vault catalog before saving to disk.

---

## 2. System Architecture

```text
+---------------------------------------------------------------------------------------------------------+
|                                        LAZYVAULT ARCHITECTURE                                           |
+---------------------------------------------------------------------------------------------------------+

  [Web Dashboard / CI Client]                  [Cloud Firestore]                     [Android Phone Node]
              |                                        |                                        |
              |  1. Request File (status: WAITING)     |                                        |
              |--------------------------------------->|  2. Real-time Snapshot Event           |
              |  (Sets strict 60s TTL)                 |--------------------------------------->| (Phone Wakes)
              |                                        |                                        |
              |                                        |                                 [System Notification]
              |                                        |                                 "Vault Request: <file>"
              |                                        |                                 Actions: [ALLOW] [DENY]
              |                                        |                                        |
              |                                        |  3. User Taps [ALLOW]                  | (Human Approves)
              |                                        |<---------------------------------------|
              |  4. Status update (APPROVED)           |                                        |
              |<---------------------------------------|                                        |
              |                                        |                                        |
   ===========|========================= TRANSPORT NEGOTIATION ================================|==========
   [PATH A: Direct P2P WebRTC DataChannel (Web UI)]                                             |
              |                                        |                                        |
              |  5. WebRTC Offer (SDP)                 |                                        |
              |--------------------------------------->|  5b. Forward Offer                     |
              |                                        |--------------------------------------->|
              |                                        |  6. WebRTC Answer (SDP) + ICE          |
              |  6b. Forward Answer + ICE              |<---------------------------------------|
              |<---------------------------------------|                                        |
              |                                                                                 |
              |<<<<<<<<<<<<<<<<<< 7. Direct P2P Binary Stream (64KB chunks) <<<<<<<<<<<<<<<<<<<<|
              |  (Streaming SHA-256 Verification -> Auto Browser Download)                      |
              |                                                                                 |
   [PATH B: Ephemeral Encrypted Relay (Headless CI/CD / Symmetric NAT)]                         |
              |                                        |  8. PUT Ciphertext (AES-256-GCM)       |
              |                                        |<---------------------------------------|
              |                                        |  9. Submit Ephemeral Key + IV + Tag    |
              |                                        |<---------------------------------------|
              | 10. GET Ciphertext + Ephemeral Key     |  (Single-Use Purge After Verification) |
              |<---------------------------------------|                                        |
              | 11. Local Decrypt + SHA-256 Match      X (Zero persistent cloud storage)        |
              |     Exit 0 on success                  |                                        |
```

---

## 3. Brand Assets

Canonical **Split-Vault Bridge** vector marks live in [`docs/brand/`](docs/brand/) and share exact path geometry across Web and Android:

| Asset | File | Purpose |
|---|---|---|
| **App Icon** | [`docs/brand/lazyvault-appicon.svg`](docs/brand/lazyvault-appicon.svg) | Full-bleed Iris Indigo gradient square mark (launcher icon, hero headers) |
| **Color Mark** | [`docs/brand/lazyvault-logo.svg`](docs/brand/lazyvault-logo.svg) | Transparent `#5B4CE6` vector mark (web favicon, headers, light/dark surfaces) |
| **Monochrome Mark** | [`docs/brand/lazyvault-logo-mono.svg`](docs/brand/lazyvault-logo-mono.svg) | Single-color `currentColor` silhouette (Android 13+ themed icon, notification icon, tintable UI) |

---

## 4. Key Capabilities

### 🌐 Web Portal — Material 3 Expressive Redesign (`web/`)
* **Material 3 Expressive (M3E) System**: Rebuilt around Google Sans Flex (with `ROND` axis), Roboto Flex, and JetBrains Mono variable fonts, powered by semantic CSS custom properties (`src/styles/tokens.css`) and dynamic tonal palette math (`src/theme/theme.ts`).
* **Full Theme Studio**: Light / Dark / System appearance modes, **5 expressive seed presets** (`Iris Indigo`, `Ocean Teal`, `Terracotta`, `Forest Sage`, `Electric Berry`), custom hex seed input, **Font Roundness (ROND)** slider, and **Surface Vibrancy** slider — persisted locally with anti-FOUC bootstrap before first paint.
* **Organic Shapes & Living Backdrop**: 10 morphing M3E shapes (`clover`, `cookie-7`, `cookie-9`, `cookie-12`, `flower`, `arch`, `gem`, `squircle`, `pill`, `circle`) and ambient radial backdrop drift across **both** the Connect screen and the connected Vault Files workspace (translucent tonal stepping cards, staggered spring entrances, keyed view swaps, and full `@media (prefers-reduced-motion: reduce)` compliance).
* **Expressive Controls**: Multi-browse 5-step workflow `M3Carousel`, `M3SplitButton` download/share actions, `M3ConnectedButtonGroup` view toggles (`Table` / `Bento Grid` and workspace filters), `M3Switch` (**Show SHA-256**), and `M3Slider` (**Min size** filter).
* **Hardened WebRTC + Relay Pipeline**:
  * FIFO chunk ordering via `messageChain` for async `Blob` frames, SDP/ICE deduplication & race guards, and 5s transient disconnect / 250ms `onclose` grace timers.
  * Windowed EMA throughput & ETA display, **0-byte empty-file support**, truncated-transfer detection, and strict case-insensitive SHA-256 verification against both catalog and device-reported hashes.
  * Strict AES-256-GCM relay validation (32-byte key, ≥12-byte IV, ≥16-byte ciphertext/auth tag) with key/IV zeroization, bounded Firestore chunk fetches (`concurrency = 6`), deferred single-use purge until verified download, and 60s `ObjectURL` revocation.

### 📱 Android App — Pure Jetpack Compose + Material 3 Expressive (`android/`)
* **Zero Legacy UI Stack**: Rebuilt from the ground up with **pure Jetpack Compose + Material 3 Expressive** (`androidx.compose.material3:1.5.0`, Compose BOM `2026.09.00`, AGP `9.4.1`, Kotlin `2.2.10`, `minSdk 26`, `targetSdk 34`, `compileSdk 37`) on `ComponentActivity` + `enableEdgeToEdge()`. **Zero Compose Material 2, zero AppCompat, zero ViewBinding, zero XML layouts.**
* **4-Tab Floating Pill Navigation**: Sleek floating bottom dock switching smoothly between **`Home`**, **`Files`**, **`Activity`**, and **`Security`**.
* **Dynamic Color & Adaptive Branding**: Supports **Android 12+ Dynamic Color**, the same **5 curated seed presets** (`Iris Indigo`, `Ocean Teal`, `Terracotta`, `Forest Sage`, `Electric Berry`), custom hex/chroma overrides, **adaptive launcher icons with Android 13+ themed monochrome layer**, and a crisp 24dp notification silhouette (`ic_lazyvault_logo_24`).
* **Hardened Transfer Engine & Services**:
  * Event-driven `Channel(CONFLATED)` DataChannel backpressure (zero busy-spin), `buffer` drain before/after `EOF`, 0-byte support, and cancelled-request guard before uploading any relay fallback.
  * **64 KB streaming AES-256-GCM relay encryption** to `cacheDir` temporary files (avoiding 2× 50 MB RAM spikes) with key/IV/buffer zeroing and cleanup in `finally`.
  * `WIFI_MODE_FULL_LOW_LATENCY` lock on Android 10+ (API 29+), `VaultDaemonService` foreground listener, Android 14+ UIDT `DataTransferJobService`, `TransferActionReceiver` with bounded idempotency (300 entries) and `goAsync()` timeout guard (`7s`), and 350ms progress notification throttling.
* **Storage Access Framework (SAF) & Instant Launch**: Folder selection via `ACTION_OPEN_DOCUMENT_TREE` with local catalog caching (`catalog_cache.json`) and periodic `CatalogIndexWorker` sync.

### 🛡️ Zero-Trust Security Controls & Large File Safeguards
* **Passcode Protection**: Vaults can be locked with a custom passcode (SHA-256 hashed and verified client-side before exposing file listings).
* **Vault Expiration (TTL)**: Configurable lease lifetimes (1 Hour, 24 Hours, 7 Days, or Permanent). Expired vaults lock automatically.
* **1-Tap Revocation**: **"Revoke & Regenerate"** rotates the Vault ID and invalidates previous authorization tokens.
* **Live Audit Log**: Every transfer request (approved, completed, rejected, expired, failed) is logged locally with timestamp, requester context, transport type, and decision.
* **1 GB+ P2P & 50 MB Relay Circuit Breaker**: Direct WebRTC P2P streams continuous 64 KB frames with no arbitrary size cap. The cloud relay enforces a strict 50 MB ceiling (`MAX_RELAY_FILE_SIZE_BYTES`) to prevent mobile OOM errors and quota exhaustion. Files ≥ 100 MB display `Large P2P` badges on the web portal and `⚠️ Large File — Wi-Fi Recommended` alerts in Android heads-up notifications.

---

## 5. Repository Monorepo Structure

Android Gradle files live strictly inside [`android/`](android/) (duplicate root Gradle files have been removed).

```text
LazyVault/
├── .github/
│   └── workflows/
│       ├── pre_build.yml              # Automated Android Pre_Builds APK release
│       └── deploy_web.yml             # Automated Firebase Hosting web deployment
├── docs/
│   └── brand/                         # Canonical Split-Vault Bridge vector marks
│       ├── lazyvault-appicon.svg
│       ├── lazyvault-logo.svg
│       └── lazyvault-logo-mono.svg
├── android/                           # Pure Jetpack Compose + M3E Android node
│   ├── app/
│   │   ├── build.gradle.kts           # Multi-ABI splits, signing, Compose M3E deps
│   │   └── src/main/
│   │       ├── AndroidManifest.xml
│   │       ├── java/com/akshay/lazyvault/
│   │       │   ├── MainActivity.kt    # ComponentActivity + enableEdgeToEdge + 4-tab pill nav
│   │       │   ├── data/              # Catalog, client, request, audit models
│   │       │   ├── engine/            # Hardened WebRTC & streaming relay TransferEngine
│   │       │   ├── net/               # FirebaseVaultManager & VaultApiClient
│   │       │   ├── service/           # Daemon, UIDT Job, FGS, ActionReceiver, Notifications
│   │       │   ├── storage/           # SAF manager, catalog cache, preferences
│   │       │   ├── ui/
│   │       │   │   ├── theme/         # Color, Motion, Shape, Theme, Type (M3E)
│   │       │   │   ├── components/    # LazyVaultLogo, M3Components
│   │       │   │   ├── state/         # VaultUiState & VaultUiActions
│   │       │   │   ├── screens/       # Home, Files, Activity, SecuritySettings
│   │       │   │   └── dialogs/       # FileActions, QR, Password, Expiry, Regenerate
│   │       │   └── worker/            # Periodic CatalogIndexWorker
│   │       └── res/                   # Adaptive/monochrome launcher icons & 24dp silhouette
│   ├── gradle/libs.versions.toml      # Version catalog (AGP 9.4.1, Kotlin 2.2.10, M3 1.5.0)
│   └── README.md                      # Android documentation
├── web/                               # Material 3 Expressive React + Vite portal
│   ├── public/
│   │   └── favicon.svg                # Split-Vault Bridge favicon
│   ├── src/
│   │   ├── App.tsx                    # Connect hero, workflow carousel, Vault workspace
│   │   ├── firebase.ts                # Cloud Firestore web initialization
│   │   ├── webrtc.ts                  # Hardened WebRTC DataChannel receiver
│   │   ├── styles/tokens.css          # M3E semantic design tokens & type scale
│   │   ├── theme/theme.ts             # Dynamic seed palette generator & ThemeProvider
│   │   ├── utils/                     # Streaming SHA-256 crypto & clipboard helpers
│   │   └── components/
│   │       ├── m3/                    # Shapes.tsx, Primitives.tsx, LazyVaultLogo.tsx
│   │       └── ...                    # Header, CatalogTable, TransferModal, PasswordGate, etc.
│   └── README.md                      # Web portal documentation
├── backend/                           # Self-hosted Request Broker & Ephemeral Relay (Node/TS/WS)
│   ├── src/
│   │   ├── index.ts                   # Express & WebSocket server, rate limiting, shutdown
│   │   ├── store.ts                   # Catalog store, request state machine, device persistence
│   │   ├── relay.ts                   # Zero-trust single-use ephemeral relay service
│   │   ├── routes/                    # Catalog, request, signaling, relay, device, vault routes
│   │   └── middleware/                # Sliding-window rate limiters
│   ├── package.json
│   └── tsconfig.json
├── cli/                               # Headless CI/CD Client (Python 3 Firestore & REST relay)
│   ├── lazyvault-get.py               # Zero-trust dual-engine CLI client
│   ├── test_e2e.py                    # Automated CLI integration test suite
│   └── README.md                      # CLI documentation
├── scripts/                           # Simulation & end-to-end test runners
│   ├── e2e_test.py
│   └── simulate_phone.py
├── cicd_pipeline_test.py              # CI/CD zero-trust pipeline simulator
├── firebase.json                      # Multi-site Firebase Hosting & Firestore config
├── firestore.rules                    # Cloud Firestore security rules
├── LICENSE                            # MIT License
└── README.md                          # Project documentation
```

---

## 6. Quick Start & Local Development

### Option A: 100% Serverless Cloud Mode (Recommended)
1. **Install Android App**: Download `app-arm64-v8a-release.apk` (recommended for 95%+ of modern phones) or `app-universal-release.apk` from the **Pre_Builds** GitHub Release.
2. **Configure Vault**: Open **LazyVault**, choose a folder via SAF, set an optional passcode & expiration TTL, sync, and share your link or QR code.
3. **Access in Any Browser**: Visit **[https://lazyvault.web.app](https://lazyvault.web.app)** (or directly `/v/<YOUR_VAULT_ID>`), click **Download**, and tap **`[ALLOW]`** on your phone's heads-up notification.

### Option B: Local Build & Development

**Prerequisites:** Node.js `>= 18` (CI uses Node 20), Android SDK (API 34+ / compileSdk 37), JDK 17 (Temurin or OpenJDK).

```bash
# 1. Android App (from android/)
cd android
./gradlew assembleDebug
# Or multi-ABI release APKs:
./gradlew assembleRelease
# Outputs: android/app/build/outputs/apk/release/

# 2. Web Portal
cd ../web
npm install
npm run dev      # http://localhost:3000
npm run build    # TypeScript check + production bundle in web/dist/

# 3. Backend Broker & Ephemeral Relay (Self-Hosted / Hybrid Mode)
cd ../backend
npm install
npm run build
npm test         # 7-step zero-trust integration suite
npm run dev      # http://localhost:4000
```

---

## 7. Security Architecture & Threat Model

| Threat Scenario | Mitigation Strategy |
| :--- | :--- |
| **Cloud Compromise / Firestore Breach** | Cloud Firestore holds metadata (names, sizes, hashes) only. **Zero persistent file blobs exist on the cloud.** An attacker who breaches the cloud database cannot retrieve any file content. |
| **Replay Attacks** | Every file transfer capability is single-use, identified by a cryptographically random UUID and protected by a strict **60-second TTL**. Expired tokens are rejected. |
| **Silent Data Leeching / Exfiltration** | The Android node strictly ignores transfer requests unless an explicit human `[ALLOW]` action is registered via the system heads-up notification prompt. |
| **Man-in-the-Middle (MITM)** | WebRTC P2P DataChannels enforce mandatory DTLS-SRTP end-to-end encryption. In relay mode, files are encrypted on-device with AES-256-GCM using ephemeral keys. |
| **Tampered / Corrupted Payloads** | Incoming bytes are hashed progressively via SHA-256 (Web Crypto API / pure TS fallback) and checked against both catalog and device-reported hashes before saving to disk. |
| **Memory Exhaustion (OOM) & Relay Abuse** | WebRTC P2P streams continuous 64 KB frames with event-driven backpressure. Relay mode streams encrypted ciphertext through `cacheDir` and enforces a strict **50 MB circuit breaker** (`MAX_RELAY_FILE_SIZE_BYTES`). |
| **Cellular Data Allowance Drain** | Requests ≥ 100 MB trigger prominent `⚠️ Large File (X GB) — Wi-Fi Recommended` alerts in Android heads-up notifications before `[ALLOW]` can be tapped. |

---

## 8. CI/CD & Automated Deployment

LazyVault ships with two GitHub Actions workflows that run on every push to `main` or `master` (and support manual `workflow_dispatch`):

### 1. Android Release Pipeline — [`.github/workflows/pre_build.yml`](.github/workflows/pre_build.yml)
* Builds inside `working-directory: android` with JDK 17 (Temurin) and Gradle caching.
* Deletes the previous `Pre_Builds` release/tag and creates a **fresh `Pre_Builds` prerelease** targeting the commit SHA with exact formatted APK sizes:

| Artifact | Architecture | Target Devices |
|---|---|---|
| **`app-arm64-v8a-release.apk`** | 64-bit ARM | **Recommended**: 95%+ of modern Android phones |
| **`app-armeabi-v7a-release.apk`** | 32-bit ARM | Legacy/budget 32-bit Android devices |
| **`app-x86_64-release.apk`** | 64-bit x86 | Android emulators, ChromeOS, Intel PCs |
| **`app-universal-release.apk`** | All-in-one | Fallback containing all CPU architectures |

* **Optional Signing Secrets** (falls back to the Android debug keystore if unset):
  * `KEYSTORE_BASE64` — Base64-encoded `.jks` / `.keystore` (`base64 -w 0 release-key.jks`)
  * `KEYSTORE_PASSWORD` — Keystore password
  * `KEY_ALIAS` — Key alias name
  * `KEY_PASSWORD` — Key alias password

### 2. Web Hosting Deployment — [`.github/workflows/deploy_web.yml`](.github/workflows/deploy_web.yml)
* Installs dependencies via `npm ci` (`web/package-lock.json`) on Node.js 20 and builds `web/dist/` (`npm run build`).
* Deploys both Firebase Hosting sites configured in [`firebase.json`](firebase.json) under project **`lazyvault-node`**:
  * Primary portal: **[`https://lazyvault.web.app`](https://lazyvault.web.app)** (`lazyvault` site)
  * Redirect alias: **[`https://lazyvault-node.web.app`](https://lazyvault-node.web.app)** (`lazyvault-node` site → 301 redirect)
* Validates JSON credentials securely, removes temporary credential files in `if: always()`, and writes a deployment summary.
* **Required GitHub Secret**:
  * `FIREBASE_SERVICE_ACCOUNT_LAZYVAULT_NODE` — Full Firebase service account JSON key for project `lazyvault-node`.

---

## 9. Headless CI/CD Client (`cli/`)

For automated CI/CD runners (GitHub Actions, GitLab CI, Buildkite, Jenkins) to pull files dynamically from your Android phone via serverless encrypted relay or self-hosted REST broker:

```bash
# Direct by Vault ID
python3 cli/lazyvault-get.py \
  --vault-id "vlt_51f0ba6084" \
  --path "model_weights.bin" \
  --output ./model_weights.bin \
  --timeout 60

# Password-Protected Vault
python3 cli/lazyvault-get.py \
  --vault-id "vlt_51f0ba6084" \
  --path "production_secrets.env" \
  --password "SecretPasscode123" \
  --output ./.env

# Or using the shareable web URL
python3 cli/lazyvault-get.py \
  --backend-url "https://lazyvault.web.app/v/vlt_51f0ba6084" \
  --path "img.jpg" \
  --output ./downloaded_image.jpg

# Or targeting a local / self-hosted REST broker
python3 cli/lazyvault-get.py \
  --backend-url "http://localhost:4000" \
  --path "dataset.tar.gz" \
  --output ./dataset.tar.gz
```

### GitHub Actions Workflow Example
```yaml
      - name: Fetch Asset from LazyVault Node
        env:
          LAZYVAULT_ID: ${{ secrets.LAZYVAULT_ID }}
          LAZYVAULT_PASSWORD: ${{ secrets.LAZYVAULT_PASSWORD }}
        run: |
          python3 -m pip install cryptography --quiet
          curl -fsSL https://raw.githubusercontent.com/Akshay-86/LazyVault/main/cli/lazyvault-get.py -o /tmp/lazyvault-get.py

          python3 /tmp/lazyvault-get.py \
            --path "img.jpg" \
            --output /tmp/vault_asset.raw
```

1. The script dispatches a single-use lease request directly to Cloud Firestore (or REST broker).
2. Your phone displays a heads-up approval notification: `[ALLOW]` / `[DENY]`.
3. You tap **[ALLOW]**.
4. The phone encrypts the file on-device with AES-256-GCM and streams chunks through the zero-trust cloud relay.
5. The CLI reassembles, decrypts, validates the SHA-256 checksum against the catalog, purges the relay chunks, and exits `0`.

---

## 10. License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
