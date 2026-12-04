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

### Production preflight (read-only)

Use Firebase CLI 14.24.2 with Node 22 and an authorized identity. Confirm the exact project, then inventory it without altering API enablement, resources, or user settings:

```bash
project=gen-lang-client-0259314891
database=ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3
firebase login:list
firebase projects:list --non-interactive
firebase functions:list --project "$project" --non-interactive
firebase firestore:databases:get "$database" --project "$project" --non-interactive
gcloud billing projects describe "$project"
gcloud artifacts repositories describe gcf-artifacts --location=us-central1 --project="$project"
```

Confirm that Firestore reports the exact named database in Native mode. In Firebase Console, review the Authentication providers, Android app and App Check enforcement. For any existing Functions, record their region, service account, ingress, invoker access, environment overrides, and backing Cloud Run revision. Review the regional repository's existing cleanup policies and other workloads before changing retention. Keep sensitive inventory out of Git.

Read the live Rules release for `cloud.firestore/ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3` in the named database's Rules tab or via the Firebase Rules API. Retain its ruleset ID and source privately for rollback. Compare that source with `firestore.rules`. Resolve any unexpected differences or database overrides before requesting approval. Confirm the deployer's permissions and that the runtime service account can access the named database and update Firebase Auth custom claims and refresh tokens. Emulator results cover the repository rules and service logic. They do not establish equality with production.

### Approved deployment sequence

Obtain explicit owner approval after the inventory and rules review. Include the two Functions, the named database's rules, and the regional cleanup policy in the approval scope. Firebase CLI's deployment dry run can still enable APIs, so use it only within the approved scope. The owner's $1 budget alert provides a notification threshold. It does not cap spending.

1. Build on Node 22 with `npm --prefix functions ci` and `npm --prefix functions run build`. Deploy only the two Functions from the reviewed commit:

   ```bash
   firebase deploy --only functions:redeemChildInvitation,functions:revokeChildDevice \
     --project gen-lang-client-0259314891
   ```

   Each v2 function uses `us-central1`, zero minimum instances and a maximum of two, 256 MiB memory, one CPU, a 60-second timeout, and at most eight concurrent requests per instance. Verify the resulting Cloud Run configuration and that HTTPS invocation reaches application authentication. Preserve existing environment and IAM settings, and stop for review if Firebase requests an unplanned change. If the first deployment prompts for artifact retention and the policy is approved, enter seven days.

2. For both function URLs below, confirm an unauthenticated GET returns HTTP 405 and an unauthenticated POST returns HTTP 401. These checks must reach the handlers and do not use production users, invitation codes, or device records. Run the authorized device acceptance tests separately.

3. Publish the reviewed rules for the named database as described below, then verify the active release and source. Keep the earlier Cloud Run revision information and ruleset ID available for rollback.

4. Confirm the regional Functions artifact repository exists, that existing retention rules are compatible, and that the rollback images that must remain available are protected. Configure seven-day retention for older deployment images. Verify the active cleanup policy afterwards:

   ```bash
   firebase functions:artifacts:setpolicy --location us-central1 --days 7 \
     --project gen-lang-client-0259314891
   gcloud artifacts repositories describe gcf-artifacts --location=us-central1 \
     --project=gen-lang-client-0259314891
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

After the live diff is reviewed, owner approval is granted, and both Functions pass their endpoint checks, deploy rules. The sole Firestore entry in `firebase.json` selects the named database:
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
The [Firebase verification workflow](.github/workflows/firebase-verification.yml) runs the repository's 12 security rules tests and 8 pairing tests using a demo project. For local verification, follow the [workflow guide](docs/WORKFLOW.md#tester-pre-releases) to install the pinned dependencies, build Functions on Node 22, and run `./scripts/test-firebase-emulator.sh`. The script uses loopback port 8185 and an isolated emulator configuration.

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
