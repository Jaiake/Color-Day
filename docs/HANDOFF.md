# Color-Day handoff

## Current baseline

The workflow starts from `602edc1`, the Color-Day `main` revision that introduced child-device pairing and the Cloud Functions backend. The [development workflow](WORKFLOW.md) follows the Genesis integration and host verification model, with an Android job and a separate Functions build.

## Verification

- JDK 21, Gradle 9.3.1, Android SDK Platform 36.1 and Build Tools 36.0.0 built the debug and instrumentation APKs without Firebase configuration.
- All 19 Android JVM tests passed, including the Robolectric UI tests. Both APK signatures verified.
- On Node 20.20.2, `npm ci` and `npm run build` passed in `functions/`.
- The supplied AI Studio archive contained a matching Firebase Android client configuration. It was used as ignored local configuration.

## Release checks

Run the workflow on GitHub and review its results before promoting changes to `main`. Run the Firebase emulator suites and verify startup, Google sign-in, and child-device pairing and revocation on a supported Android target before release. Device instrumentation and live Firebase behavior remain unverified.
