# King Amigo VPNs

Android application built with Kotlin, Jetpack Compose, Material 3, Firebase Firestore, and Google Sign-In (Jetpack Credential Manager) for discovering, uploading, inspecting, and moderating VPN configuration files and URI links across Zimbabwe, South Africa, and global carriers.

## Project Setup & Requirements

- **JDK**: 21
- **Gradle**: `9.3.1` (invoke `gradle` directly or via `gradle/actions/setup-gradle@v4` in CI; no `gradlew` binary is committed)
- **Android SDK**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`
- **Firebase Project**: `gen-lang-client-0678927405`
- **Firestore Database ID**: Configured in `app/src/main/res/values/firebase_applet_config.xml`

## Local Build & Test Commands

```bash
# Restore debug keystore if missing on a fresh clone
if [ ! -f debug.keystore ] && [ -f debug.keystore.base64 ]; then
  base64 -d debug.keystore.base64 > debug.keystore
fi

# Compile & run JVM + Robolectric tests
gradle :app:compileDebugKotlin :app:testDebugUnitTest

# Run Android Lint
gradle :app:lintDebug

# Build Debug APK
gradle :app:assembleDebug

# Run Firestore Security Rules tests (requires JDK 21 + Node 22 + Firebase CLI + @firebase/rules-unit-testing)
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

## GitHub Actions CI/CD (`.github/workflows/android-ci-cd.yml`)

The workflow runs automatically on pushes/PRs to `main`/`master`, version tags (`v*`), and manual dispatches:

1. **Unit Tests & Lint** (`gradle :app:testDebugUnitTest`, `gradle :app:lintDebug`)
2. **Firestore Security Rules Tests** (`firebase emulators:exec` + `node --test firestore.test.js`)
3. **Debug APK Build** (`gradle :app:assembleDebug`, uploaded as a workflow artifact)
4. **Release & Rules Deployment** (on `main`/`master`, `v*` tags, or `workflow_dispatch`):
   - Builds signed Release APK & AAB and attaches them to GitHub Releases on `v*` tags when signing secrets are set.
   - Deploys `firestore.rules` when Firebase CI credentials are set.

### Required GitHub Repository Secrets for Release Deployment

| Secret | Purpose |
| :--- | :--- |
| `UPLOAD_KEYSTORE_BASE64` | Base64-encoded `.jks` upload keystore (`keyAlias = "upload"`) |
| `STORE_PASSWORD` | Upload keystore store password |
| `KEY_PASSWORD` | Upload key password |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | GCP/Firebase service account JSON for deploying `firestore.rules` (or `FIREBASE_TOKEN`) |
| `FIREBASE_PROJECT_ID` | Optional override (defaults to `gen-lang-client-0678927405`) |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional Base64-encoded `app/google-services.json` if not tracked in a fork |
