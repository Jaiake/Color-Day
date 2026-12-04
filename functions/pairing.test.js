const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const {
  redeemChildInvitationCore,
  revokeChildDeviceCore,
  MAX_FAILED_ATTEMPTS,
  RATE_LIMIT_WINDOW_MS,
} = require("./lib/pairingService");

const EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085";
process.env.FIRESTORE_EMULATOR_HOST = EMULATOR_HOST;

const PROJECT_ID = "demo-pairing-tests";
const FAMILY_ID = "fam_test_001";
const PARENT_A = "parent_a_uid";
const PARENT_B = "parent_b_uid";
const STRANGER = "stranger_uid";

let app;
let db;

class FakeAuthService {
  constructor() {
    this.users = new Map();
    this.claimsHistory = [];
    this.revokedRefreshTokens = [];
    this.failSetClaims = false;
    this.failRevokeTokens = false;
  }

  registerUser(uid, providerIds = [], customClaims = {}) {
    this.users.set(uid, {
      uid,
      providerData: providerIds.map((providerId) => ({ providerId })),
      customClaims,
    });
  }

  async getUser(uid) {
    const user = this.users.get(uid);
    if (!user) {
      const err = new Error(`User ${uid} not found`);
      err.code = "auth/user-not-found";
      throw err;
    }
    return user;
  }

  async setCustomUserClaims(uid, claims) {
    if (this.failSetClaims) {
      throw new Error("Simulated Auth setCustomUserClaims outage");
    }
    const existing = this.users.get(uid);
    if (existing) {
      existing.customClaims = claims;
    }
    this.claimsHistory.push({ uid, claims });
  }

  async revokeRefreshTokens(uid) {
    if (this.failRevokeTokens) {
      throw new Error("Simulated Auth revokeRefreshTokens outage");
    }
    this.revokedRefreshTokens.push(uid);
  }
}

async function clearEmulatorFirestore() {
  const res = await fetch(
    `http://${EMULATOR_HOST}/emulator/v1/projects/${PROJECT_ID}/databases/(default)/documents`,
    { method: "DELETE" }
  );
  if (!res.ok) {
    throw new Error(`Failed to clear Firestore emulator: ${res.status} ${await res.text()}`);
  }
}

async function seedFamilyAndInvite({
  inviteCode = "K8M4P2ZT",
  inviteType = "CHILD_DEVICE",
  status = "PENDING",
  expiresAtMs = Date.now() + 15 * 60 * 1000,
  childProfileId = "primary",
  seedExistingProfile = true,
  existingAvatarId = "robot",
} = {}) {
  const now = Timestamp.fromMillis(Date.now() - 5000);
  await db.collection("families").doc(FAMILY_ID).set({
    ownerUid: PARENT_A,
    memberUids: [PARENT_A, PARENT_B],
    memberNames: { [PARENT_A]: "Mom", [PARENT_B]: "Dad" },
    childName: "Maya",
    childAvatarId: "star",
    currentColor: "GREEN",
    currentDayKey: "2026-12-03",
    colorLabels: {
      PINK: "Outstanding",
      PURPLE: "Great choices",
      GREEN: "Ready to learn",
      YELLOW: "Time to reset",
      RED: "Support needed",
    },
    celebrationsEnabled: true,
    chartVersion: 2,
    createdAt: now,
    updatedAt: now,
  });

  if (seedExistingProfile) {
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc(childProfileId)
      .set({
        familyId: FAMILY_ID,
        childProfileId,
        childName: "Maya",
        childAvatarId: existingAvatarId,
        selectedTheme: "MATH_LAB",
        currentColor: "GREEN",
        chartVersion: 2,
        earnedAchievements: { math_explorer: 1700000000000 },
        updatedAt: now,
      });
  }

  await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("events")
    .doc("evt_preserve_1")
    .set({
      familyId: FAMILY_ID,
      childProfileId,
      memberUids: [PARENT_A, PARENT_B],
      dayKey: "2026-12-03",
      eventType: "CLIP_UP",
      previousColor: "GREEN",
      newColor: "PURPLE",
      caregiverUid: PARENT_A,
      caregiverName: "Mom",
      createdAt: now,
      updatedAt: now,
    });

  if (inviteCode) {
    await db.collection("invitations").doc(inviteCode).set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType,
      childProfileId,
      status,
      expiresAt: Timestamp.fromMillis(expiresAtMs),
      createdAt: now,
      updatedAt: now,
    });
  }
}

before(async () => {
  app = initializeApp({ projectId: PROJECT_ID }, "pairing-service-test-app");
  db = getFirestore(app);
});

after(async () => {
  if (app) {
    await deleteApp(app);
  }
});

beforeEach(async () => {
  await clearEmulatorFirestore();
});

test("1. Failed pairing attempt commits rate-limit counters to Firestore before returning error (no transaction rollback)", async () => {
  await seedFamilyAndInvite();
  const auth = new FakeAuthService();
  auth.registerUser("anon_child_1", []);

  const res = await redeemChildInvitationCore(
    { db, auth },
    {
      deviceUid: "anon_child_1",
      signInProvider: "anonymous",
      rawInviteCode: "WRNG2345",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_uuid_0001",
      clientIp: "203.0.113.10",
    }
  );

  assert.equal(res.ok, false);
  assert.equal(res.status, 404);
  assert.equal(res.code, "NOT_FOUND");
  assert.equal(res.attemptsRemaining, MAX_FAILED_ATTEMPTS - 1);

  const rlSnap = await db.collection("pairingRateLimits").get();
  // Expect 3 distinct buckets persisted: uid, install, and ip
  assert.equal(rlSnap.size, 3);
  for (const doc of rlSnap.docs) {
    assert.equal(doc.data().failedAttempts, 1);
  }
});

test("2. Five failed attempts within 15 minutes trigger HTTP 429 RATE_LIMITED even for a valid code", async () => {
  await seedFamilyAndInvite({ inviteCode: "VALD2345" });
  const auth = new FakeAuthService();
  auth.registerUser("anon_brute", []);
  const fixedNow = Date.now();

  for (let i = 1; i <= MAX_FAILED_ATTEMPTS; i++) {
    const attempt = await redeemChildInvitationCore(
      { db, auth, nowMs: () => fixedNow + i * 1000 },
      {
        deviceUid: "anon_brute",
        signInProvider: "anonymous",
        rawInviteCode: `FAIL000${i}`,
        rawDeviceNickname: "Tablet",
        rawInstallId: "install_brute_01",
        clientIp: "203.0.113.20",
      }
    );
    assert.equal(attempt.ok, false);
    assert.equal(attempt.status, 404);
    assert.equal(attempt.attemptsRemaining, MAX_FAILED_ATTEMPTS - i);
  }

  // 6th attempt with the REAL invite code must be blocked with 429
  const blocked = await redeemChildInvitationCore(
    { db, auth, nowMs: () => fixedNow + 10_000 },
    {
      deviceUid: "anon_brute",
      signInProvider: "anonymous",
      rawInviteCode: "VALD2345",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_brute_01",
      clientIp: "203.0.113.20",
    }
  );
  assert.equal(blocked.ok, false);
  assert.equal(blocked.status, 429);
  assert.equal(blocked.code, "RATE_LIMITED");
  assert.equal(blocked.attemptsRemaining, 0);

  // Invite must still be PENDING (untouched)
  const inviteSnap = await db.collection("invitations").doc("VALD2345").get();
  assert.equal(inviteSnap.data().status, "PENDING");
});

test("3. Rotating anonymous UID cannot bypass rate limiting (blocked by IP and by persisted installId)", async () => {
  const baseNow = Date.now();
  await seedFamilyAndInvite({
    inviteCode: "GOOD8765",
    expiresAtMs: baseNow + 30 * 60 * 1000, // 30m so invite is still valid after 15m window reset
  });
  const auth = new FakeAuthService();

  // Part A: 5 fresh anonymous UIDs + fresh installIds, SAME client IP
  for (let i = 1; i <= MAX_FAILED_ATTEMPTS; i++) {
    const res = await redeemChildInvitationCore(
      { db, auth, nowMs: () => baseNow + i * 500 },
      {
        deviceUid: `anon_rot_ip_${i}`,
        signInProvider: "anonymous",
        rawInviteCode: `BADIP00${i}`,
        rawDeviceNickname: "Tablet",
        rawInstallId: `install_rot_ip_${i}_uuid`,
        clientIp: "198.51.100.77",
      }
    );
    assert.equal(res.status, 404);
  }
  const blockedByIp = await redeemChildInvitationCore(
    { db, auth, nowMs: () => baseNow + 5000 },
    {
      deviceUid: "anon_rot_ip_6",
      signInProvider: "anonymous",
      rawInviteCode: "GOOD8765",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_rot_ip_6_uuid",
      clientIp: "198.51.100.77",
    }
  );
  assert.equal(blockedByIp.status, 429);
  assert.equal(blockedByIp.code, "RATE_LIMITED");

  // Part B: 5 fresh anonymous UIDs + 5 DIFFERENT IPs, SAME persisted installId
  for (let i = 1; i <= MAX_FAILED_ATTEMPTS; i++) {
    const res = await redeemChildInvitationCore(
      { db, auth, nowMs: () => baseNow + i * 500 },
      {
        deviceUid: `anon_rot_inst_${i}`,
        signInProvider: "anonymous",
        rawInviteCode: `BADIN00${i}`,
        rawDeviceNickname: "Tablet",
        rawInstallId: "persisted_device_install_xyz",
        clientIp: `192.0.2.${i}`,
      }
    );
    assert.equal(res.status, 404);
  }
  const blockedByInstall = await redeemChildInvitationCore(
    { db, auth, nowMs: () => baseNow + 5000 },
    {
      deviceUid: "anon_rot_inst_6",
      signInProvider: "anonymous",
      rawInviteCode: "GOOD8765",
      rawDeviceNickname: "Tablet",
      rawInstallId: "persisted_device_install_xyz",
      clientIp: "192.0.2.99",
    }
  );
  assert.equal(blockedByInstall.status, 429);
  assert.equal(blockedByInstall.code, "RATE_LIMITED");

  // After 15 minutes + 1 second, window expires and valid redemption succeeds
  const afterWindow = await redeemChildInvitationCore(
    { db, auth, nowMs: () => baseNow + RATE_LIMIT_WINDOW_MS + 10_000 },
    {
      deviceUid: "anon_after_window",
      signInProvider: "anonymous",
      rawInviteCode: "GOOD8765",
      rawDeviceNickname: "Playroom Tablet",
      rawInstallId: "persisted_device_install_xyz",
      clientIp: "192.0.2.99",
    }
  );
  assert.equal(afterWindow.ok, true);
  assert.equal(afterWindow.status, 200);
  assert.equal(afterWindow.familyId, FAMILY_ID);
  assert.equal(afterWindow.childProfileId, "primary");
});

test("4. Simultaneous redemption attempts cannot pair two devices with one single-use invitation", async () => {
  await seedFamilyAndInvite({ inviteCode: "RACE2345" });
  const auth = new FakeAuthService();
  auth.registerUser("anon_race_1", []);
  auth.registerUser("anon_race_2", []);

  const [r1, r2] = await Promise.all([
    redeemChildInvitationCore(
      { db, auth },
      {
        deviceUid: "anon_race_1",
        signInProvider: "anonymous",
        rawInviteCode: "RACE2345",
        rawDeviceNickname: "Tablet One",
        rawInstallId: "install_race_0001",
        clientIp: "203.0.113.41",
      }
    ),
    redeemChildInvitationCore(
      { db, auth },
      {
        deviceUid: "anon_race_2",
        signInProvider: "anonymous",
        rawInviteCode: "RACE2345",
        rawDeviceNickname: "Tablet Two",
        rawInstallId: "install_race_0002",
        clientIp: "203.0.113.42",
      }
    ),
  ]);

  const successes = [r1, r2].filter((r) => r.ok);
  const failures = [r1, r2].filter((r) => !r.ok);
  assert.equal(successes.length, 1);
  assert.equal(failures.length, 1);
  assert.equal(failures[0].status, 409);
  assert.equal(failures[0].code, "ALREADY_USED");

  // Exactly 1 childDevice & 1 deviceSession exist, and existing childProfile was preserved (not duplicated)
  const devicesSnap = await db.collection("families").doc(FAMILY_ID).collection("childDevices").get();
  const sessionsSnap = await db.collection("deviceSessions").get();
  const profilesSnap = await db.collection("families").doc(FAMILY_ID).collection("childProfiles").get();
  assert.equal(devicesSnap.size, 1);
  assert.equal(sessionsSnap.size, 1);
  assert.equal(profilesSnap.size, 1);
  assert.equal(profilesSnap.docs[0].data().childAvatarId, "robot"); // Preserved existing avatar!
});

test("5. Concurrent failed requests cannot bypass the 5-attempt limit", async () => {
  await seedFamilyAndInvite({ inviteCode: "CONC2345" });
  const auth = new FakeAuthService();
  const fixedNow = Date.now();

  const results = await Promise.all(
    Array.from({ length: 7 }, (_, i) =>
      redeemChildInvitationCore(
        { db, auth, nowMs: () => fixedNow },
        {
          deviceUid: `anon_conc_${i}`,
          signInProvider: "anonymous",
          rawInviteCode: `NOPE000${i}`,
          rawDeviceNickname: "Tablet",
          rawInstallId: "same_concurrent_install",
          clientIp: "203.0.113.88",
        }
      )
    )
  );

  const notFoundCount = results.filter((r) => r.status === 404).length;
  const rateLimitedCount = results.filter((r) => r.status === 429).length;
  assert.equal(notFoundCount, MAX_FAILED_ATTEMPTS);
  assert.equal(rateLimitedCount, 2);
});

test("6. Rejects expired, canceled, caregiver-type, malformed, and non-anonymous pairing attempts", async () => {
  const auth = new FakeAuthService();
  const now = Date.now();

  // Expired invite
  await seedFamilyAndInvite({ inviteCode: "EXPR2345", expiresAtMs: now - 60_000 });
  const expired = await redeemChildInvitationCore(
    { db, auth, nowMs: () => now },
    {
      deviceUid: "anon_exp",
      signInProvider: "anonymous",
      rawInviteCode: "EXPR2345",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_exp_001",
      clientIp: "203.0.113.51",
    }
  );
  assert.equal(expired.status, 410);
  assert.equal(expired.code, "EXPIRED");

  // Revoked / canceled invite
  await clearEmulatorFirestore();
  await seedFamilyAndInvite({ inviteCode: "REVK2345", status: "REVOKED" });
  const revoked = await redeemChildInvitationCore(
    { db, auth, nowMs: () => now },
    {
      deviceUid: "anon_rev",
      signInProvider: "anonymous",
      rawInviteCode: "REVK2345",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_rev_001",
      clientIp: "203.0.113.52",
    }
  );
  assert.equal(revoked.status, 409);
  assert.equal(revoked.code, "ALREADY_USED");

  // Caregiver invite rejected for child pairing
  await clearEmulatorFirestore();
  await seedFamilyAndInvite({ inviteCode: "CARE2345", inviteType: "CAREGIVER" });
  const wrongType = await redeemChildInvitationCore(
    { db, auth, nowMs: () => now },
    {
      deviceUid: "anon_cg",
      signInProvider: "anonymous",
      rawInviteCode: "CARE2345",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_cg_001",
      clientIp: "203.0.113.53",
    }
  );
  assert.equal(wrongType.status, 403);
  assert.equal(wrongType.code, "WRONG_INVITE_TYPE");

  // Malformed code rejected AND counted
  const malformed = await redeemChildInvitationCore(
    { db, auth, nowMs: () => now },
    {
      deviceUid: "anon_mal",
      signInProvider: "anonymous",
      rawInviteCode: "123",
      rawDeviceNickname: "Tablet",
      rawInstallId: "install_mal_001",
      clientIp: "203.0.113.54",
    }
  );
  assert.equal(malformed.status, 400);
  assert.equal(malformed.code, "INVALID_CODE");

  // Non-anonymous (Google) caller rejected immediately
  const nonAnon = await redeemChildInvitationCore(
    { db, auth, nowMs: () => now },
    {
      deviceUid: PARENT_B,
      signInProvider: "google.com",
      rawInviteCode: "CARE2345",
      rawDeviceNickname: "Phone",
    }
  );
  assert.equal(nonAnon.status, 403);
  assert.equal(nonAnon.code, "CAREGIVER_SESSION_FORBIDDEN");
});

test("7. revokeChildDeviceCore executes all reads before writes, revokes Firestore + Auth, and preserves child profile & history", async () => {
  await seedFamilyAndInvite({ inviteCode: "PAIR2345" });
  const auth = new FakeAuthService();
  auth.registerUser("anon_dev_1", []);

  // Pair first via trusted core
  const paired = await redeemChildInvitationCore(
    { db, auth },
    {
      deviceUid: "anon_dev_1",
      signInProvider: "anonymous",
      rawInviteCode: "PAIR2345",
      rawDeviceNickname: "Bedroom Tablet",
      rawInstallId: "install_dev_0001",
      clientIp: "203.0.113.60",
    }
  );
  assert.equal(paired.ok, true);
  assert.equal(paired.claimsApplied, true);

  // Revoke via trusted core — both childDevices and deviceSessions exist (verifies read-before-write!)
  const revoked = await revokeChildDeviceCore(
    { db, auth },
    {
      callerUid: PARENT_A,
      callerSignInProvider: "google.com",
      rawFamilyId: FAMILY_ID,
      rawDeviceUid: "anon_dev_1",
    }
  );

  assert.equal(revoked.ok, true);
  assert.equal(revoked.status, 200);
  assert.equal(revoked.firestoreRevoked, true);
  assert.equal(revoked.authRevoked, true);
  assert.equal(revoked.alreadyRevoked, false);

  const deviceSnap = await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childDevices")
    .doc("anon_dev_1")
    .get();
  const sessionSnap = await db.collection("deviceSessions").doc("anon_dev_1").get();
  assert.equal(deviceSnap.data().status, "REVOKED");
  assert.equal(deviceSnap.data().revokedByUid, PARENT_A);
  assert.ok(deviceSnap.data().revokedAt);
  assert.equal(sessionSnap.data().status, "REVOKED");

  // Auth custom claims marked REVOKED (clearing family/profile) and refresh tokens revoked
  const lastClaim = auth.claimsHistory[auth.claimsHistory.length - 1];
  assert.deepEqual(lastClaim, {
    uid: "anon_dev_1",
    claims: { role: "REVOKED", familyId: null, childProfileId: null },
  });
  assert.deepEqual(auth.revokedRefreshTokens, ["anon_dev_1"]);

  // Child profile, achievements, and behavior history remain completely intact
  const profileSnap = await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childProfiles")
    .doc("primary")
    .get();
  const eventSnap = await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("events")
    .doc("evt_preserve_1")
    .get();
  assert.equal(profileSnap.exists, true);
  assert.equal(profileSnap.data().childAvatarId, "robot");
  assert.equal(profileSnap.data().earnedAchievements.math_explorer, 1700000000000);
  assert.equal(eventSnap.exists, true);
});

test("8. revokeChildDeviceCore blocks unauthorized callers, refuses to revoke caregivers, is idempotent, and reports Auth partial failure", async () => {
  await seedFamilyAndInvite({ inviteCode: "PAIR9876" });
  const auth = new FakeAuthService();
  auth.registerUser("anon_dev_2", []);
  auth.registerUser(PARENT_B, ["google.com"]);

  await redeemChildInvitationCore(
    { db, auth },
    {
      deviceUid: "anon_dev_2",
      signInProvider: "anonymous",
      rawInviteCode: "PAIR9876",
      rawDeviceNickname: "Kitchen Tablet",
      rawInstallId: "install_dev_0002",
      clientIp: "203.0.113.61",
    }
  );

  // Stranger caregiver rejected
  const strangerRes = await revokeChildDeviceCore(
    { db, auth },
    {
      callerUid: STRANGER,
      callerSignInProvider: "google.com",
      rawFamilyId: FAMILY_ID,
      rawDeviceUid: "anon_dev_2",
    }
  );
  assert.equal(strangerRes.status, 403);
  assert.equal(strangerRes.code, "NOT_CAREGIVER");

  // Attempting to revoke a caregiver UID is strictly blocked
  const caregiverTargetRes = await revokeChildDeviceCore(
    { db, auth },
    {
      callerUid: PARENT_A,
      callerSignInProvider: "google.com",
      rawFamilyId: FAMILY_ID,
      rawDeviceUid: PARENT_B,
    }
  );
  assert.equal(caregiverTargetRes.status, 403);
  assert.equal(caregiverTargetRes.code, "CANNOT_REVOKE_CAREGIVER");
  assert.equal(auth.revokedRefreshTokens.length, 0);

  // Simulated Auth outage still revokes Firestore access and surfaces structured warning
  auth.failRevokeTokens = true;
  const partialRes = await revokeChildDeviceCore(
    { db, auth },
    {
      callerUid: PARENT_A,
      callerSignInProvider: "google.com",
      rawFamilyId: FAMILY_ID,
      rawDeviceUid: "anon_dev_2",
    }
  );
  assert.equal(partialRes.ok, true);
  assert.equal(partialRes.status, 200);
  assert.equal(partialRes.firestoreRevoked, true);
  assert.equal(partialRes.authRevoked, false);
  assert.ok(partialRes.warning && partialRes.warning.length > 0);

  const firstRevokedSnap = await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childDevices")
    .doc("anon_dev_2")
    .get();
  const originalRevokedAt = firstRevokedSnap.data().revokedAt.toMillis();

  // Repeated revocation by Parent B is idempotent and preserves original revokedAt / revokedByUid
  auth.failRevokeTokens = false;
  const secondRes = await revokeChildDeviceCore(
    { db, auth },
    {
      callerUid: PARENT_B,
      callerSignInProvider: "google.com",
      rawFamilyId: FAMILY_ID,
      rawDeviceUid: "anon_dev_2",
    }
  );
  assert.equal(secondRes.ok, true);
  assert.equal(secondRes.alreadyRevoked, true);
  assert.equal(secondRes.authRevoked, true);

  const secondRevokedSnap = await db
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childDevices")
    .doc("anon_dev_2")
    .get();
  assert.equal(secondRevokedSnap.data().revokedAt.toMillis(), originalRevokedAt);
  assert.equal(secondRevokedSnap.data().revokedByUid, PARENT_A);
});
