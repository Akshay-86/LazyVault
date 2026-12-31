<div align="center">

<img src="../docs/brand/lazyvault-appicon.svg" width="72" alt="LazyVault Logo" />

# LazyVault Web Client

Zero-trust browser portal redesigned from the ground up with **Material 3 Expressive (M3E)**, React 18, TypeScript, Tailwind CSS, and Vite. Hosted 100% serverless on Firebase Hosting.

</div>

## Live Production URLs
- **Primary**: **[https://lazyvault.web.app](https://lazyvault.web.app)** (`lazyvault` hosting site)
- **Redirect Alias**: **[https://lazyvault-node.web.app](https://lazyvault-node.web.app)** (`lazyvault-node` → automatic 301 redirect to primary)

---

## Directory Layout

```text
web/
├── public/
│   └── favicon.svg                # Canonical Split-Vault Bridge favicon
├── index.html                     # Variable fonts & anti-FOUC theme bootstrap
├── package.json                   # React 18, Firebase 12, Lucide, Tailwind 3, Vite 6
└── src/
    ├── App.tsx                    # Connect hero, workflow carousel, connected Vault workspace
    ├── firebase.ts                # Cloud Firestore initialization
    ├── webrtc.ts                  # Hardened WebRTC DataChannel receiver
    ├── index.css                  # M3E workspace ambient wash, motion keyframes, reduced-motion
    ├── styles/
    │   └── tokens.css             # Semantic M3E color, shape, type scale & motion tokens
    ├── theme/
    │   └── theme.ts               # Dynamic WCAG AA tonal generator & ThemeProvider
    ├── utils/
    │   ├── clipboard.ts           # Cross-browser clipboard copy with LAN fallback
    │   └── crypto.ts              # RFC 6234 StreamingSha256 & Web Crypto helpers
    └── components/
        ├── m3/
        │   ├── LazyVaultLogo.tsx  # Exact Split-Vault Bridge inline SVG mark
        │   ├── Shapes.tsx         # 10 organic M3E shapes, M3ShapeBadge & M3AmbientShape
        │   └── Primitives.tsx     # M3Button, M3SplitButton, M3ConnectedButtonGroup,
        │                          # M3FilterChip, M3Switch, M3Slider, M3TextField,
        │                          # M3Carousel, M3ThemePicker
        ├── Header.tsx             # Floating pill header, vault beacon, theme studio trigger
        ├── CatalogTable.tsx       # Search, filters, SHA-256 switch, min-size slider, Table/Bento
        ├── ManualRequestForm.tsx  # Direct path request form with SHA-256 validation
        ├── PasswordGate.tsx       # Client-side SHA-256 passcode gate
        ├── TransferModal.tsx      # Approval countdown, P2P progress & hardened relay fallback
        └── ErrorBoundary.tsx      # Top-level crash recovery boundary
```

---

## Material 3 Expressive Design System

- **Variable Typography (`index.html`, `src/styles/tokens.css`)**: Loads **Google Sans Flex** (with live `ROND` roundness axis), **Roboto Flex**, and **JetBrains Mono** for hashes/IDs.
- **Dynamic Theme Studio (`src/theme/theme.ts`, `M3ThemePicker`)**:
  - **Light / Dark / System** appearance modes persisted in `localStorage` with an inline anti-FOUC bootstrap script before first paint.
  - **5 curated seed presets**: `Iris Indigo` (`#5B4CE6`), `Ocean Teal` (`#0E7C86`), `Terracotta` (`#C45138`), `Forest Sage` (`#2D7A4D`), and `Electric Berry` (`#B8297A`), plus a custom hex color picker.
  - **Font Roundness (ROND)** and **Surface Vibrancy** sliders that regenerate WCAG AA tonal roles in real time.
- **Organic Shapes (`src/components/m3/Shapes.tsx`)**: 10 geometric clip-path silhouettes (`clover`, `cookie-7`, `cookie-9`, `cookie-12`, `flower`, `arch`, `gem`, `squircle`, `pill`, `circle`) used for morphing category badges (`M3ShapeBadge`) and living background accents (`M3AmbientShape`).
- **Cohesive Connected Workspace Backdrop & Motion (`src/App.tsx`, `src/components/CatalogTable.tsx`, `src/index.css`)**:
  - The connected Vault Files screen shares the same living atmosphere as the Connect screen via `.m3-surface-ambient-workspace`, 3 calmer `M3AmbientShape` accents, and subtle breathing aura behind translucent tonal cards (`bg-surface-low/85 backdrop-blur-md`).
  - GPU-composited entrance and swap animations (`animate-m3-workspace-enter`, `animate-m3-view-swap`, `animate-m3-item-enter`) with `animation-fill-mode: backwards`, capped row/card stagger (first 10 items) for large catalogs, `focus-within:z-20` stacking so `M3SplitButton` menus are never clipped, and full `@media (prefers-reduced-motion: reduce)` support.

---

## Key UI Flows & Components

- **Connection Screen (`/`)**: Vault ID / deep-link input with real-time Firestore pre-check, **5-step multi-browse `M3Carousel`** (`Index a Local Folder` → `Share a Time-Limited Link` → `On-Demand User Approval` → `Direct Encrypted WebRTC` → `Streaming SHA-256 Proof`), and `popstate` history integration.
- **Password Gate (`PasswordGate.tsx`)**: SHA-256 client-side verification (with pure TS fallback for non-secure HTTP LAN), `sessionStorage` unlock persistence (`vault_auth_<id>`), visibility toggle, and **"Back to Connect"** action.
- **Error & Lifecycle States**: Dedicated **Vault Not Found**, **Vault Link Expired**, and React `ErrorBoundary` screens.
- **Catalog Browser (`CatalogTable.tsx`)**:
  - Live search across filename, path, and SHA-256 hash; category filter chips (`All`, `Media`, `Docs`, `Archives`, `Code`, `Large`).
  - `M3ConnectedButtonGroup` toggle between **Table** and **Bento Grid** views.
  - **`M3Switch`**: **`Show SHA-256`** inline hash visibility toggle.
  - **`M3Slider`**: **`Min size`** file-size filter slider.
  - **`M3SplitButton`**: Primary **Download** action with dropdown menu for direct file link and hash copy.
  - `Large P2P` pill badges for files ≥ 100 MB.
- **Manual Request (`ManualRequestForm.tsx`)**: Request specific unindexed paths with 64-hex SHA-256 validation.

---

## Hardened Transfer Pipeline

### WebRTC Receiver (`src/webrtc.ts`)
- **Signaling Race & Leak Guards**: Shared `applyRemoteAnswer()` with `isSettingRemoteDescription` guard, ICE candidate deduplication (`seenCandidates`), `signalingState !== 'closed'` checks, `isDestroyed` / `hasErrored` single-shot terminal guards, `onSnapshot` error callbacks, and 10s ICE gathering timeout.
- **Resilient Disconnect Handling**: 5s grace timer for transient `disconnected` ICE/connection states and 250ms `channel.onclose` grace check (awaits pending `Blob` decoding) so abrupt mid-transfer drops fail cleanly instead of hanging.
- **FIFO Ordering, 0-Byte Files & Dual SHA-256 Verification**: Serializes async `Blob.arrayBuffer()` chunks via `messageChain`, accepts **0-byte empty files**, rejects truncated streams (`bytesReceived !== totalSize`), and verifies computed SHA-256 case-insensitively against **both** catalog and device-reported hashes before download.
- **Smooth EMA Speed / ETA & Cleanup**: Windowed EMA throughput (`alpha = 0.3`, finite/non-negative guards), compact ETA status text, `AbortController` on REST signaling fetches, 60s `ObjectURL` revocation delay, and centralized listener/timer/buffer cleanup in `close()`.

### Transfer Modal & Relay Fallback (`src/components/TransferModal.tsx`)
- **Stale-Closure & State Integrity Safety**: Synced refs (`statusRef`, `requestIdRef`, `transportModeRef`) prevent stale callbacks, SSE reconnect storms, and terminal-state resurrection; honors host-authoritative `APPROVED` status against minor clock skew.
- **Hardened Relay Decryption & Purge**: Bounded Firestore chunk fetches (`RELAY_CHUNK_FETCH_CONCURRENCY = 6`), strict base64 / 32-byte key / ≥12-byte IV / ≥16-byte ciphertext / optional `authTagB64` validation with key & IV zeroization, HTTP 404/410 single-use expiry messaging, and **deferred single-use chunk deletion** running only after verified decryption and download trigger.
- **Unified Teardown**: `teardownActiveSession()` cleans up active `WebRTCReceiver`, `EventSource`, `AbortController`, intervals, and listeners across Close, Retry, and unmount, while cancelling only `WAITING_FOR_APPROVAL` requests (never overwriting `APPROVED`/`COMPLETED`).

---

## Local Development & Automated Deployment

```bash
# Install dependencies
npm install

# Run local dev server (Vite on port 3000)
npm run dev

# Type-check & build production bundle (web/dist/)
npm run build

# Preview production build
npm run preview
```

### Automated Firebase Hosting CI/CD
Every push to `main` or `master` (or manual `workflow_dispatch`) triggers [`.github/workflows/deploy_web.yml`](../.github/workflows/deploy_web.yml), which runs `npm ci` + `npm run build` in `web/` and deploys both `lazyvault` (`https://lazyvault.web.app`) and `lazyvault-node` (`https://lazyvault-node.web.app`) under Firebase project `lazyvault-node`.

- **Required GitHub Secret**: `FIREBASE_SERVICE_ACCOUNT_LAZYVAULT_NODE` (service account JSON for project `lazyvault-node`).

Manual deploy fallback:
```bash
npm run build && firebase deploy --only hosting
```
