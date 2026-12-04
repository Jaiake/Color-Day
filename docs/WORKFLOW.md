# Color-Day development workflow

Use `develop` for integration, `feature/*` or `fix/*` for reviewed changes, and `main` for owner-approved releases. Start each task from the current GitHub branch and use [the handoff](HANDOFF.md) to pick up open verification work. Treat AI Studio exports as inputs to review against GitHub before integrating changes.

## Host verification

Use JDK 21, the checked-in Gradle wrapper, Android SDK Platform 36.1, Build Tools 36.0.0, and Platform Tools. Set `ANDROID_HOME` to the SDK directory. From the repository root, create an ignored debug keystore if one is absent and then build and test.

```bash
if [[ ! -e debug.keystore ]]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname 'CN=Android Debug,O=Android,C=US'
fi

./gradlew --no-daemon --continue \
  --init-script .github/gradle/host-verification.init.gradle \
  :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

The [GitHub Actions workflow](../.github/workflows/host-verification.yml) runs these checks on pushes and pull requests for `develop` and `main`. It verifies both APK signatures and retains the debug APKs and JUnit results. Its debug-only init script supplies an empty OAuth resource when Firebase configuration is absent. The separate [Firebase workflow](../.github/workflows/firebase-verification.yml) builds Cloud Functions with Node 22 and `npm ci` from the checked-in lockfile.

## Device and Firebase verification

Put the Firebase Android configuration for `com.aistudio.mycolorday.rkwpnm` in the ignored `app/google-services.json` or `app/src/debug/google-services.json`. For Google sign-in, register the test signing certificate with Firebase and use the refreshed client configuration. See the [Firebase setup guide](../FIREBASE_SETUP.md) for the backend and emulator checks.

Rebuild with the Firebase configuration before device testing because the app initializes Firebase at launch. CI signs its host verification APKs with an ephemeral key. Use a separate device or emulator profile for fresh debug installs. For an in-place update, verify signer and package compatibility against the installed APK and use the established signing key. Preserve existing family data and device sessions.

On an authorized test device, run `./gradlew :app:connectedDebugAndroidTest` with the required Firebase configuration. For release review, verify cold launch, caregiver sign-in, child-device pairing and revocation, and access to existing family data using test accounts. Record the build revision, device, and outcomes in [the handoff](HANDOFF.md) before asking the owner to approve a release.

## Tester pre-releases

Use a committed revision from `develop`. Increment Android `versionCode` above the last tester build and any install being upgraded, and make `versionName` match the proposed prerelease tag. Verify the installed package and signer before using `adb install -r`. If the existing signer differs or cannot be verified, use a separate Android user or a fresh test device. Removing an existing installation can delete its local data and session.

Keep the approved tester keystore in secure storage and place a local copy at the ignored `debug.keystore` path. Host CI's generated debug key is disposable. Supply the project's Android client configuration at the ignored `app/google-services.json` path. The APK necessarily includes the Firebase Android client identifiers it uses at runtime. Keep service account credentials, deployment tokens, and signing keys out of the APK and Git.

Set `TESTER_SIGNER_SHA256` to the approved tester certificate fingerprint and run:

```bash
./scripts/build-tester-apk.sh 0.1.0-tester.1 build/tester
```

The script runs Android host checks, validates the packaged Firebase resources and signatures, and prints the exact revision and APK checksum. Attach the APK and checksum file to a GitHub **pre-release** tagged at the build revision. Use the handoff to link the release, APK, source, and check results.

The Firebase Actions workflow runs both emulator suites under a demo project. For a local run, install Firebase CLI 14.24.2, Firebase JS 11.10.0, and @firebase/rules-unit-testing 4.0.1 in an isolated directory. Set `PATH` to include its `node_modules/.bin` and `NODE_PATH` to its `node_modules`. Build Functions with Node 22 and run `./scripts/test-firebase-emulator.sh` from the checkout. The emulator needs access to download its JAR on first use. This workflow does not deploy Firebase resources.
