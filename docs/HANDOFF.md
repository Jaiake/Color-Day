# Color-Day handoff

## Tester 1 baseline

- Integration branch is `develop`. Tester APK source is `ef795c0e2bdd0366b4ad94b6e5571fcc6d08dd29`, built from a clean checkout. The original pairing baseline was `602edc1`.
- Tester version is `0.1.0-tester.1`, Android version code 3. The application ID is `com.aistudio.mycolorday.rkwpnm`. The APK supports arm64-v8a, has min SDK 24, and targets API 36. Its manifest and ABI are suitable for a Pixel 9 running Android 17. Installation and runtime behavior on that device still need verification.
- Changes are the tester version, reproducible build and signing checks, and hosted Firestore emulator checks. The application ID, release signing configuration, application logic, Firestore rules, data formats, and child-device session handling remain as in the integration baseline.

## Verification and artifact

- JDK 21.0.9, Gradle wrapper 9.3.1, Android SDK Platform 36.1, and Build Tools 36.0.0. Both Android APKs built, both signatures verified, and all 19 JVM tests passed, including Robolectric UI tests.
- Node 20.20.2 with `npm ci` and TypeScript compilation passed. The [source revision's hosted Functions job](https://github.com/Jaiake/Color-Day/actions/runs/47379050861) passed the Firestore rules and pairing suites using the Firestore emulator and a demo project. No Android device or emulator was available for connected instrumentation.
- APK filename is `Color-Day-0.1.0-tester.1.apk`. SHA-256 is `5813b4eae30ccfb985e26d735f44c23233df6b2639d05de7e1d85196e7b4d4b2`. Signer certificate SHA-256 is `69c67a9c1996730ad8c8f1dc481857c991ddf29e04b43854313cbc0167caf6ba`.
- [GitHub prerelease draft](https://github.com/Jaiake/Color-Day/releases/tag/untagged-5f7ece3371297e9e80c2) targets the APK's source commit. The hosted upload is blocked on Cloud egress to `uploads.github.com`. The [direct download URL](https://github.com/Jaiake/Color-Day/releases/download/0.1.0-tester.1/Color-Day-0.1.0-tester.1.apk) is pending asset upload and publication. The verified APK and checksum file are in `/workspace/scratch/color-day-tester/` in the build workspace.

## Firebase and signing

The APK embeds the Android client configuration from the owner-supplied AI Studio export. The source JSON and keystore are ignored local files. The build used the workspace's existing debug signer for fresh tester installs. Preserve that private key in approved secure storage for subsequent builds using this signer. An upgrade from another signer requires the established key and a compatible version code.

Google sign-in requires Firebase to register the tester certificate for this Android client. The supplied OAuth configuration does not include the tester signer. The tester SHA-1 is `fee31625869d4baac8797475aba36046b0e322bb`. Check Google and Anonymous Authentication, the deployed invitation and revocation functions, and the matching Firestore rules as documented in [Firebase setup](../FIREBASE_SETUP.md). Production deployment and live configuration were neither changed nor verified.

## Owner acceptance on Pixel 9 and a second device

1. Fresh install in an unused test profile and cold-launch to the welcome screen. Use test accounts and test family data.
2. Sign in with Google as a caregiver. Create or open a family and verify parent controls and the child profile.
3. Record a behavior entry, restart the app, and confirm the entry, current chart state, and caregiver session persist.
4. Create a child-device invitation and redeem it on the second device. Verify that it opens the intended child profile with no caregiver controls or data.
5. Restart the child app and confirm its session and child-only view persist. Create or update an entry on the parent device and verify synchronization on the child device.
6. Revoke the child device as caregiver. Confirm access stops online and remains revoked after restart and reconnect.
7. Where an existing install is available, compare APK package, signer, and version code first. If compatible, install as an update and verify that family history, profiles, and active sessions survive. If incompatible, preserve the existing install and use a fresh profile.

## Next milestone

Complete fresh-install testing and authorized Firebase validation, then confirm upgrade behavior with the established signer and representative existing data. Record device build, package version, tested signer, and defects here before considering stable promotion.
