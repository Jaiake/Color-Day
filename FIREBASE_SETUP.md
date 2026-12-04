# Firebase Configuration & Production Deployment Guide

My Color Day is configured for **Cloud Firestore** (database ID `ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3`) and **Google Sign-In** for caregivers on Firebase project `gen-lang-client-0259314891`.

> **Important Security Change:** Direct client-side Firestore pairing for child devices has been **permanently removed** to prevent rate-limit bypasses. Production child-device pairing now **requires** the trusted Firebase Cloud Functions v2 backend (`redeemChildInvitation` and `revokeChildDevice`) and the updated `firestore.rules`.

---

## 1. Enable Firebase Anonymous Authentication (Required for Child Devices)

1. Open the [Firebase Console Authentication Providers](https://console.firebase.google.com/project/gen-lang-client-0259314891/authentication/providers).
2. Go to **Build → Authentication → Sign-in method**.
3. Click **Add new provider → Anonymous**.
4. Toggle **Enable** on and click **Save**.

> Caregivers continue to sign in with Google Sign-In. Firestore security rules block anonymous sessions from all caregiver collections (`/users`, `/families`, `/families/*/events`, `/invitations`, and `/pairingRateLimits`).

---

## 2. Deploy Trusted Cloud Functions v2 (Required for Production Child-Device Pairing & Revocation)

The `functions/` directory implements two HTTPS Cloud Functions v2:
- `redeemChildInvitation`: Enforces atomic, single-use redemption of `CHILD_DEVICE` invitations, commits failed-attempt rate-limit buckets **before** returning errors (5 failures per 15 minutes across UID, hashed client IP, and persisted app install ID), prevents UID-rotation bypasses, creates `childDevices` + `deviceSessions`, and assigns custom claims.
- `revokeChildDevice`: Executes all Firestore reads strictly before writes inside a transaction, validates caregiver membership and target device inside the transaction (refusing to revoke caregiver accounts), performs idempotent revocation preserving `revokedAt`/`revokedByUid`, marks Auth custom claims `REVOKED`, revokes refresh tokens, and never deletes child profiles, achievements, or behavior history.

### Billing Prerequisite
Firebase requires the project to be on the **Blaze (pay-as-you-go)** plan to deploy Cloud Functions v2 (Cloud Run / Artifact Registry).

### Build & Deploy Commands
```bash
cd functions
npm install
npm run build
cd ..
firebase deploy --only functions --project gen-lang-client-0259314891
```

Optional environment variables (configured in Firebase Functions runtime / Google Cloud Console):
- `FIRESTORE_DATABASE_ID`: Defaults to `ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3`.
- `ENFORCE_APP_CHECK`: Set to `"true"` after configuring Firebase App Check (see Section 4) to reject pairing/revocation calls lacking a valid `X-Firebase-AppCheck` token.

The Android client calls:
- `https://us-central1-gen-lang-client-0259314891.cloudfunctions.net/redeemChildInvitation`
- `https://us-central1-gen-lang-client-0259314891.cloudfunctions.net/revokeChildDevice`

If the backend is unreachable or not yet deployed, the pairing screen shows a clear connectivity error with a **Retry Connection** button instead of falling back to direct Firestore writes.

---

## 3. Deploy Updated Firestore Security Rules (Required)

The updated `firestore.rules` enforce:
- `allow create: if false;` on `/deviceSessions/{deviceUid}` and `/families/{familyId}/childDevices/{deviceUid}` (Admin SDK via Cloud Functions only).
- `allow read, write: if false;` on `/pairingRateLimits/{bucketId}`.
- Caregiver-only `get` on `/invitations/{inviteCode}` (anonymous devices cannot probe or redeem invitations directly).
- Optional `childProfileId` validation on `/families/{familyId}/events/{eventId}` for multi-child readiness.
- Strict allowlist, world-scene slot cap (`<= 12`), ghost-field blocking, and permanent achievement preservation on `/families/{familyId}/childProfiles/{childProfileId}`.

Deploy rules after verifying in the emulator (deploy Cloud Functions first or alongside rules so child pairing remains available):
```bash
firebase deploy --only firestore:rules --project gen-lang-client-0259314891
```

---

## 4. Configure Firebase App Check (Recommended Abuse Prevention)

To protect Cloud Functions and Firestore from scripted abuse:
1. Open **Build → App Check** in the Firebase Console.
2. Register the Android app (`com.aistudio.mycolorday.rkwpnm`) with **Play Integrity** (and configure debug tokens for local development builds).
3. Once Play Integrity attestation is active in your release builds:
   - Enable App Check enforcement for Cloud Firestore in the Firebase Console.
   - Set `ENFORCE_APP_CHECK=true` on `redeemChildInvitation` and `revokeChildDevice` (when `ENFORCE_APP_CHECK` is unset/false, valid tokens are still verified if supplied, and invalid tokens are rejected with HTTP 401).

---

## 5. Required Firestore Indexes

Current queries use single-field indexes automatically maintained by Cloud Firestore:
- `families` where `memberUids array-contains <uid>`
- `families/{familyId}/events` where `memberUids array-contains <uid>` (sorted client-side to avoid requiring custom composite indexes immediately)
- `invitations` where `createdByUid == <uid>`
- `families/{familyId}/childRequests` where `deviceUid == <uid>`

If you later add server-side `orderBy("createdAt", DESC)` alongside `where("childProfileId", "==", ...)` or `where("memberUids", "array-contains", ...)` for multi-child filtering, create the corresponding composite index in **Build → Firestore Database → Indexes** (or via `firestore.indexes.json`).

---

## 6. Local Emulator Setup & Running All Automated Tests

### Firestore Rules & Cloud Functions Integration Tests
Start the local Firestore emulator on port `8085` (matching `firebase.json` / test default):
```bash
firebase emulators:start --only firestore --project demo-no-project
```

In a second terminal:
```bash
# 1. Firestore Security Rules regression suite (12 tests)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# 2. Build Cloud Functions TypeScript & run pairing/rate-limit/revocation suite (8 tests)
npm --prefix functions install
npm --prefix functions run build
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test functions/pairing.test.js
```

### Android Domain Unit & Robolectric Compose UI Tests
```bash
gradle :app:testDebugUnitTest
```

---

## 7. Migration Notes for Existing Paired Devices & Data

- **Existing family records & behavior history:** Fully compatible with zero data deletion or destructive migrations. Existing `BehaviorEvent` documents without a `childProfileId` field automatically default to `"primary"` when read by the Android app; all newly created events persist `childProfileId`.
- **Existing paired child devices:** Already-active `/deviceSessions/{deviceUid}` and `/families/{familyId}/childDevices/{deviceUid}` documents continue syncing without interruption after deploying the new `firestore.rules`, because the lockdown restricts client `create` (not existing active sessions).
- **Optional re-pair for custom claims:** If an older child device was paired prior to Cloud Functions deployment (before `role: "CHILD_DEVICE"` custom claims were applied), it will continue functioning via its active Firestore membership record, and caregivers can remotely revoke it via `revokeChildDevice`. To ensure custom claims are populated on legacy devices, revoke and re-pair the device once after deploying Cloud Functions.
- **Offline revocation behavior:** Revocation immediately blocks all live Firestore reads and writes via security rules and revokes Auth refresh tokens. If a child device is completely offline when revoked, it may briefly view previously cached local data until connectivity resumes; as soon as the device reconnects, the revocation is detected, the local session is signed out, and the device returns to the Welcome screen.
