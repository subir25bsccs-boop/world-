# AccessAudit (Native Android + Node.js/Express)

**Web Accessibility Checker for Developers** — built natively with **Kotlin, Jetpack Compose, Material 3, Gradle**, and a **Node.js + Express + Playwright + axe-core** backend (no Flutter, no Dart, no React Native).

- **Application Name:** AccessAudit
- **Package ID:** `com.accessaudit.app`
- **Minimum SDK:** 24 (Android 7.0+) · **Target SDK:** 35

---

## Project Structure

```text
AccessAudit-Android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── .github/workflows/build-native-apk.yml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       │   ├── drawable/ic_accessaudit_logo.xml
│       │   ├── mipmap-anydpi-v26/ic_launcher.xml
│       │   └── values/{strings,themes}.xml
│       └── java/com/accessaudit/app/
│           ├── MainActivity.kt
│           ├── model/Models.kt
│           ├── data/AppState.kt
│           ├── network/ApiClient.kt
│           └── ui/
│               ├── theme/Theme.kt
│               └── screens/
│                   ├── SplashAndAuthScreens.kt
│                   ├── DashboardAndScannerScreens.kt
│                   ├── ResultsAndIssuesScreens.kt
│                   └── HistoryAndSettingsScreens.kt
└── backend/
    ├── package.json
    ├── .env.example
    └── src/
        ├── server.js
        ├── scanner.js
        ├── security.js
        └── db.js
```

---

## Backend Setup (Node.js + Express + Playwright + axe-core)

```bash
cd backend
npm install
npx playwright install chromium
cp .env.example .env
npm start
```

- Set `DATABASE_URL` in `.env` for **PostgreSQL** (tables auto-create on startup). If omitted, the backend persists real users, tokens, and scan records to `backend/data/store.json`.
- REST Endpoints:
  - `GET /api/health`
  - `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/forgot-password`, `POST /api/auth/logout`, `GET /api/auth/me`
  - `GET /api/dashboard`
  - `POST /api/scan`
  - `GET /api/scan/:id`
  - `DELETE /api/scan/:id`
  - `GET /api/history?search=...`

---

## Building the Android APKs

Requires **JDK 17+**, **Android SDK (API 35)**, and **Gradle 8.9+** (or open the `AccessAudit-Android/` folder directly in **Android Studio**).

```bash
# Debug APK
gradle assembleDebug -PAPI_BASE_URL=https://YOUR-DEPLOYED-API

# Release APK
gradle assembleRelease -PAPI_BASE_URL=https://YOUR-DEPLOYED-API
```

Expected APK outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

> Note: `./gradlew` can be generated with `gradle wrapper` once Gradle is installed locally, or run automatically via Android Studio / `.github/workflows/build-native-apk.yml`.

### Installing the APK
1. Copy `app-release.apk` to your Android device (API 24+).
2. Tap the APK and allow **Install unknown apps** when prompted.
3. Open **AccessAudit**, configure your deployed backend URL in **Settings** (or pass `-PAPI_BASE_URL=...` at build time), register/sign in, and scan a public URL.
