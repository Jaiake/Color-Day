# Color-Day handoff

## Tester 1 baseline

- Integration branch is `develop`. Tester APK source is `ef795c0e2bdd0366b4ad94b6e5571fcc6d08dd29`, built from a clean checkout. The original pairing baseline was `602edc1`.
- Tester version is `0.1.0-tester.1`, Android version code 3. The application ID is `com.aistudio.mycolorday.rkwpnm`. The APK supports arm64-v8a, has min SDK 24, and targets API 36. The owner confirmed installation on a Pixel 9 and a Samsung SM-X210 tablet.
- Changes are the tester version, reproducible build and signing checks, and hosted Firestore emulator checks. The application ID, release signing configuration, application logic, Firestore rules, data formats, and child-device session handling remain as in the integration baseline.

## Verification and artifact

- JDK 21.0.9, Gradle wrapper 9.3.1, Android SDK Platform 36.1, and Build Tools 36.0.0. Both Android APKs built, both signatures verified, and all 19 JVM tests passed, including Robolectric UI tests.
- Node 20.20.2 with `npm ci` and TypeScript compilation passed. The [source revision's hosted Functions job](https://github.com/Jaiake/Color-Day/actions/runs/47379050861) passed the Firestore rules and pairing suites using the Firestore emulator and a demo project. No Android device or emulator was available for connected instrumentation.
- APK filename is `Color-Day-0.1.0-tester.1.apk`. SHA-256 is `5813b4eae30ccfb985e26d735f44c23233df6b2639d05de7e1d85196e7b4d4b2`. Signer certificate SHA-256 is `69c67a9c1996730ad8c8f1dc481857c991ddf29e04b43854313cbc0167caf6ba`.
- [GitHub prerelease draft](https://github.com/Jaiake/Color-Day/releases/tag/untagged-5f7ece3371297e9e80c2) targets the APK's source commit. The hosted upload is blocked on Cloud egress to `uploads.github.com`. The [direct download URL](https://github.com/Jaiake/Color-Day/releases/download/0.1.0-tester.1/Color-Day-0.1.0-tester.1.apk) is pending asset upload and publication. The verified APK and checksum file are in `/workspace/scratch/color-day-tester/` in the build workspace.

## Firebase and signing

The APK embeds the Android client configuration from the owner-supplied AI Studio export. The source JSON and keystore are ignored local files. The build used the workspace's existing debug signer for fresh tester installs. Preserve that private key in approved secure storage for subsequent builds using this signer. An upgrade from another signer requires the established key and a compatible version code.

The owner confirmed Google sign-in on the Pixel 9 after registering both tester certificate fingerprints. The tablet initially returned an administrator-only authentication error. The owner enabled Anonymous Authentication, and the next pairing attempt reported that Cloud Functions was unavailable.

## Production stabilization

- Integration source at the start of this milestone was `3590e6f7aee79b4df1efac213fd23c03cde77c4c`. [Draft PR #1](https://github.com/Jaiake/Color-Day/pull/1) contains the deployment candidate at `eb072a4b25bc90cd98c4179d489815b8c330b701`. This handoff is committed separately to `develop`.
- The Node 22 Functions build and generated v2 manifests passed local validation. The candidate sets each function in `us-central1` to 0–2 instances, 256 MiB, one CPU, a 60-second timeout, and eight concurrent requests per instance. Seven-day Artifact Registry cleanup is proposed and requires review of the existing regional repository and rollback images.
- All 12 Firestore rules tests and 8 pairing tests passed on the exact candidate revision in the [Firebase verification run](https://github.com/Jaiake/Color-Day/actions/runs/47387330949). The emulator suites exercise caregiver access, child isolation, invitation expiry and single use, durable rate limits, session revocation, and preservation of child profiles and behavior history.
- The owner reports Blaze billing and a $1 monthly budget alert. The alert does not cap spending. Firebase CLI 14.24.2 still reports no authorized accounts, and the Cloud proxy denied the Firebase, billing, Firestore, Rules, and Functions endpoints. Billing, live resources, active rules, and endpoints remain independently unverified.
- Nothing was deployed. The named Firestore database is configured in the candidate as `ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3`. With authenticated read-only access, confirm the exact live database, diff its active rules against the unchanged candidate rules, and retain the current ruleset and existing function revision details for rollback. Confirm billing, providers, IAM and current resource settings before requesting deployment approval. No Gemini resources, records, accounts, or device sessions were changed.
- To unblock access, apply the pending Google API allowlist in the Cloud environment settings and connect an authorized Google Cloud identity, or complete official Firebase CLI login in the Cloud terminal. Use secure settings and the official sign-in flow. The owner must explicitly approve the scoped Functions, named-database rules, and cleanup changes after inventory. The [candidate runbook](https://github.com/Jaiake/Color-Day/blob/feature/firebase-deployment-prep/FIREBASE_SETUP.md) lists the read-only checks and approved execution sequence.
- Tester 1 remains the build for this milestone. The candidate changes deployment settings only, and the owner already confirmed sign-in. No APK was rebuilt.

## Owner acceptance after verified deployment

1. On the Pixel 9, sign in as the caregiver and generate a fresh pairing code for the intended child profile.
2. On the Samsung SM-X210, redeem the code and verify that the intended child profile opens with no caregiver controls or unrelated family data.
3. Record a behavior event on the Pixel and confirm it appears on the tablet.
4. Restart both apps and verify the caregiver and child sessions persist and stay in their correct roles.
5. Revoke the tablet from the Pixel. Verify the tablet loses access, then reconnect it and confirm access stays blocked.
6. Confirm the caregiver can still see existing family records and behavior history. Keep existing app data and accounts in place.

The owner has confirmed installation and caregiver sign-in only. Pairing, synchronization, session persistence, and revocation still need device acceptance after deployment. The next milestone is authenticated production preflight, explicit owner approval, and the scoped deployment followed by endpoint and device verification.
