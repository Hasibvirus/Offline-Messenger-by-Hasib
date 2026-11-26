# Offline Messenger

A zero-internet, peer-to-peer offline communication Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, and the **Google Nearby Connections API**.

Designed for teams, field organizations, and local groups that need reliable messaging, Push-to-Talk voice radio, file sharing, polls, and SOS alerts over **Wi-Fi**, **Mobile Hotspot (without internet)**, and **Bluetooth / BLE** — with no cloud servers, SIM data, or monthly subscriptions.

---

## Core Features

1. **Private Chat with Random Secret Code & QR** — Generates a 10-character unambiguous `SecureRandom` secret code and scannable QR code, authenticated via HMAC-SHA256 challenge-response and encrypted with AES-256-GCM.
2. **Offline Group Chat (Star Host Relay)** — Group host relays verified group messages, announcements, polls, and member updates to connected peers with duplicate detection and delivery receipts.
3. **Nearby Device Discovery** — Automatic advertising and discovery (`P2P_CLUSTER` and `P2P_STAR`) with duplicate prevention, connection acceptance, error handling, and safe reconnection.
4. **Wi-Fi & Mobile Hotspot Support** — Works over local Wi-Fi routers or a phone's Mobile Hotspot without internet access; detects local IP/hotspot interfaces and upgrades large transfers when high-bandwidth links are available.
5. **Bluetooth / BLE Communication** — Supports nearby Bluetooth discovery, text messaging, and small file transfers with API-scoped Bluetooth permissions and enable guidance.
6. **Push-to-Talk Walkie-Talkie** — Low-latency `AudioRecord` / `AudioTrack` PCM streaming over Nearby Connections `Payload.Type.STREAM` with press-and-hold PTT, speaking-lock arbitration, mic mute, and audio focus interruption handling.
7. **Photo & File Sharing** — Zero-permission Android Photo Picker & SAF document picker; streams files via `Payload.Type.FILE` without loading large files into memory, with accept/reject prompts, progress bars, preview, and SAF export.
8. **Voice Messages** — Record, play/pause with progress bar, send to private/group rooms, and delete locally stored `.m4a` voice notes.
9. **Offline Group Polls** — Single-choice polls with duplicate vote prevention, host sync, pending-sync queue for disconnected members, and creator poll closing.
10. **Emergency SOS** — Broadcasts urgent peer alerts to connected rooms with high-priority notification & vibration. Explicitly clarifies that it **does not** dial emergency services (911/999) or silently share GPS.
11. **Local Message History** — Persistent Room SQLite database with full-text search, single message delete, room clear, and explicit schema migration support.
12. **Member & Group Management** — Local profile with avatar & generated Member ID, group creation/renaming, admin promotion/demotion, member removal, online/offline member status, and leave/delete controls.

---

## Architecture & Project Structure

Clean Architecture + MVVM (`com.example`):

- `model/`: Immutable domain models & `@Serializable` wire protocol (`WireEnvelope`, `ChatRoom`, `ChatMessage`, `PollWithOptions`, `SosAlertItem`).
- `security/`: `CryptoManager` (`SecureRandom` invite codes, `PBKDF2WithHmacSHA256` room key derivation, `AES/GCM/NoPadding` with AAD, `HmacSHA256` join proof, `SHA256withECDSA` identity signing in `AndroidKeyStore`, path-traversal-safe file confinement).
- `data/local/`: `AppDatabase` (Room v1 + `MIGRATION_1_2`), DAOs, Entities, and `PreferencesRepository` (DataStore).
- `network/`: `NearbyCommunicationManager`, `ConnectionManager`, `MessageRouter`, and `LocalConnectivityMonitor`.
- `audio/`: `WalkieTalkieAudioEngine` (`AudioRecord`/`AudioTrack` PCM stream) and `VoiceRecorderPlayer`.
- `service/`: `OfflineMeshForegroundService` (`connectedDevice` FGS) and `LocalCleanupWorker` (`WorkManager`).
- `ui/`: Jetpack Compose Material 3 theme (Dark/Light, bundled Space Grotesk, Plus Jakarta Sans, JetBrains Mono), English & Bengali (`bn`) bilingual strings, type-safe Navigation Compose (`AppNavHost`), and 20 modular screens.

---

## Google Play Services & Platform Requirements

- **Minimum Android Version:** Android 8.0 (API 26)
- **Target / Compile SDK:** Android 16 (API 36)
- **Google Nearby Connections API (`com.google.android.gms:play-services-nearby:19.3.0`):** Required on participating Android devices to negotiate offline Bluetooth, BLE, Wi-Fi Direct, and Local Hotspot P2P links. Does **not** require an active internet connection at runtime.
- **No Internet Permission:** `android.permission.INTERNET` is intentionally omitted from `AndroidManifest.xml`.

### Permissions Used (Least-Privilege)

- **Android 13+ (API 33+):** `NEARBY_WIFI_DEVICES` (`neverForLocation`), `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `POST_NOTIFICATIONS`.
- **Android 12 (API 31–32):** `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `ACCESS_FINE_LOCATION` (`maxSdkVersion="32"`).
- **Android 8.0–11 (API 26–30):** `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` (`maxSdkVersion="32"`).
- **Optional Feature Permissions:** `RECORD_AUDIO` (Walkie-Talkie & Voice Notes), `CAMERA` (QR code scanner only). Photo/file selection uses zero-permission Android Photo Picker and Storage Access Framework.

---

## Build & Testing Instructions

### Local Build (Android Studio / CLI)

```bash
# Run unit & Robolectric tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug
```

Debug APK output path:
`app/build/outputs/apk/debug/app-debug.apk`

### Offline Multi-Device Testing Checklist

1. Disable Mobile Data and disconnect Wi-Fi from internet routers on 2+ Android phones.
2. Optionally turn on Mobile Hotspot on Phone A (with mobile data OFF) and connect Phone B to Phone A's hotspot, or keep Wi-Fi & Bluetooth enabled on both phones.
3. Open **Offline Messenger**, create local profiles, grant Nearby & Microphone permissions, and tap **Scan & Advertise** in **Nearby Devices**.
4. Connect peers, create a Group or Private Room, scan the QR code or enter the secret code on Phone B, and test text chat, Push-to-Talk Walkie-Talkie, voice notes, photo/PDF sharing, group polls, and Emergency SOS.

---

## Downloading & Installing the APK from GitHub

1. Open the repository on GitHub and click the **Actions** tab (or **Releases** if a `v*` tag was published).
2. Select the latest successful **Android Debug APK** workflow run.
3. Scroll to **Artifacts** and download **`offline-messenger-debug-apk`**.
4. Unzip the downloaded archive on your Android phone to get `app-debug.apk`.
5. Tap `app-debug.apk` and allow **Install unknown apps** for your file manager/browser when prompted.

### Generating a Signed Release APK Securely

Never commit `.jks` keystores or passwords to Git. Export them via environment variables or CI secrets:

```bash
export KEYSTORE_PATH="/path/to/upload-keystore.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
gradle :app:assembleRelease
```

---

## Known Limitations

- **Physical Range:** Communication works strictly within local Wi-Fi/Hotspot (~30–100m unobstructed) and Bluetooth (~10–30m) radio range; there is no long-range internet relay.
- **Star Topology Host Dependency:** Multi-member groups relay through the Group Host; if the host goes out of range or closes the session, group members cannot exchange live messages with each other until the host reconnects.
- **Google Play Services Required:** Devices without Google Play Services (e.g., AOSP builds without GMS) cannot use Nearby Connections P2P transport.
- **Emergency SOS Scope:** SOS alerts notify only connected Offline Messenger peers and never contact official emergency dispatchers or share GPS coordinates.
