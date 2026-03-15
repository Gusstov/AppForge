# AppForge

Generate and install Android apps using AI. Describe what you want, press a button, and the app is built and installed on your device.

## Architecture

```
AppForge (Android)  ──POST source code──▶  Flask backend
                    ◀──   APK binary   ──
```

1. The Android app asks Claude to generate a `MainActivity.kt` from your description.
2. The generated code is sent to the local Flask server.
3. The server builds it into an APK using Gradle.
4. The APK is returned and installed on the device.

---

## Android App Setup

### Prerequisites
- Android Studio Ladybug (2024.2) or newer
- Android SDK with API 36 (targetSdk)
- An emulator or physical device running Android 8.0+ (API 26)

### Steps

1. Open the project root (`AppForge/`) in Android Studio.
2. Let Gradle sync finish.
3. Build and run the `:app` module.
4. On first launch you will be asked for your **Anthropic API key** (`sk-ant-…`).
   The key is stored encrypted via Android Keystore / EncryptedSharedPreferences.

> **Note**: The build server URL is hardcoded to `http://10.0.2.2:5000/` — the standard
> Android Emulator alias for `localhost`. If running on a physical device, change
> `NetworkModule.BUILD_SERVER_URL` to your machine's local IP (e.g. `http://192.168.1.x:5000/`).

---

## Backend Setup

### Prerequisites
- Python 3.9+
- **Gradle** installed and on PATH (`brew install gradle` on macOS)
- Android SDK with `ANDROID_HOME` set (or default `~/Library/Android/sdk`)
- Java 17+ (required for the template Gradle build)

### First-time setup

```bash
cd backend
chmod +x setup.sh
./setup.sh
```

`setup.sh` will:
1. Install Python dependencies (`flask`)
2. Run `gradle wrapper` inside `backend/template/` to create `gradlew`
3. Verify your `ANDROID_HOME`

### Start the server

```bash
cd backend
python server.py
```

The server listens on `http://0.0.0.0:5000`.

### API

**`GET /health`**
Returns `{"status": "ok"}`.

**`POST /build`**
Body (JSON):
```json
{
  "source_code": "package com.generated.app\n...",
  "app_name": "My Cool App"
}
```
Returns the APK binary (`application/vnd.android.package-archive`) on success,
or a JSON error body with `"error"`, `"stdout"`, and `"stderr"` on failure.

---

## How generated apps work

Each generated app is a single `MainActivity.kt` file compiled against a fixed template project:

| Setting | Value |
|---|---|
| Package | `com.generated.app` |
| AGP | 8.2.0 |
| Kotlin | 1.9.22 |
| Compose BOM | 2024.02.00 |
| minSdk | 24 |
| targetSdk | 34 |

Claude is instructed to keep apps simple and self-contained — no external network calls or extra dependencies unless explicitly requested.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| "gradlew not found" | Run `./setup.sh` in `backend/` |
| Build times out | First build downloads Gradle + dependencies (~500 MB). Subsequent builds are fast due to caching in `/tmp`. |
| "Invalid API key" | Ensure you're using a valid `sk-ant-api03-…` key with Messages API access. |
| APK installs but crashes | The generated code had a runtime error. Tap "New App", add more detail to your description, and try again. |
| Physical device: can't connect to server | Change `BUILD_SERVER_URL` in `NetworkModule.kt` to your machine's LAN IP. |

---

## Project Structure

```
AppForge/
├── app/                        # Android app
│   └── src/main/java/com/example/appforge/
│       ├── MainActivity.kt          # Navigation host
│       ├── data/
│       │   ├── ApiKeyRepository.kt  # Encrypted key storage
│       │   └── models/              # Retrofit data classes
│       ├── network/
│       │   ├── AnthropicApiService.kt
│       │   ├── BuildServerService.kt
│       │   └── NetworkModule.kt     # Retrofit singletons
│       ├── ui/screens/
│       │   ├── ApiKeyScreen.kt
│       │   └── MainScreen.kt
│       └── viewmodel/
│           └── MainViewModel.kt     # Generation state machine
└── backend/
    ├── server.py                # Flask server
    ├── requirements.txt
    ├── setup.sh                 # One-time setup
    └── template/                # Android project template for builds
```
