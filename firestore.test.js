const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARENT_A = "parent_a_uid";
const PARENT_B = "parent_b_uid";
const STRANGER = "stranger_uid";
const CHILD_DEVICE_1 = "child_device_anon_1";
const CHILD_DEVICE_2 = "child_device_anon_2";
const FAMILY_ID = "family_demo_001";
const INVITE_CODE = "A7K9M2XP";
const CHILD_INVITE_CODE = "C8M4R2ZT";
const CHILD_INVITE_CODE_2 = "D9P5S3WU";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function caregiverContext(uid) {
  return testEnv.authenticatedContext(uid, {
    firebase: { sign_in_provider: "google.com" },
  });
}

function childDeviceContext(uid) {
  return testEnv.authenticatedContext(uid, {
    firebase: { sign_in_provider: "anonymous" },
  });
}

function pastTimestamp(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestamp(msAhead = 48 * 3600 * 1000) {
  return new Date(Date.now() + msAhead);
}

function validFamilyPayload(ownerUid = PARENT_A, ownerName = "Mom") {
  const ts = pastTimestamp(5000);
  return {
    ownerUid,
    memberUids: [ownerUid],
    memberNames: { [ownerUid]: ownerName },
    childName: "Maya",
    childAvatarId: "star",
    currentColor: "GREEN",
    currentDayKey: "2026-12-03",
    lastUpdatedByUid: ownerUid,
    lastUpdatedByName: ownerName,
    chartVersion: 1,
    colorLabels: {
      PINK: "Outstanding",
      PURPLE: "Great choices",
      GREEN: "Ready to learn",
      YELLOW: "Time to reset",
      RED: "Support needed",
    },
    customPositiveCategories: [],
    customSupportCategories: [],
    timeZoneId: "America/Los_Angeles",
    autoResetEnabled: true,
    resetHour: 5,
    resetMinute: 0,
    celebrationsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validChildProfilePayload(overrides = {}) {
  const ts = pastTimestamp(3000);
  return {
    familyId: FAMILY_ID,
    childProfileId: "primary",
    childName: "Maya",
    childAvatarId: "star",
    avatarOutfit: "classic",
    avatarAccessory: "none",
    selectedTheme: "BLOCK_BUILDER",
    favoriteColors: ["Teal", "Purple"],
    interests: ["Building & Circuits", "Math Puzzles"],
    enabledModules: ["MY_WORLD", "MATH_LAB", "MY_TOOLBOX", "MY_DISCOVERIES", "EXPLORER_STUDIO"],
    mathDifficulty: "EXPLORER",
    calmModeEnabled: false,
    reduceAnimations: false,
    soundEffectsEnabled: false,
    customEncouragements: [],
    reminders: [],
    worldScene: {
      backgroundId: "meadow_hills",
      slots: { "1": "pine_tree", "4": "cozy_cabin" },
    },
    worldSavesCount: 0,
    mathTopicsSolved: {},
    mathStreakBest: 0,
    bodyDetectiveCount: 0,
    explorerSolvedCount: 0,
    earnedAchievements: { math_explorer: 1700000000000 },
    caregiverAwardedAchievements: {},
    currentColor: "GREEN",
    colorLabels: {
      PINK: "Outstanding",
      PURPLE: "Great choices",
      GREEN: "Ready to learn",
      YELLOW: "Time to reset",
      RED: "Support needed",
    },
    currentDayKey: "2026-12-03",
    celebrationsEnabled: true,
    chartVersion: 1,
    updatedAt: ts,
    ...overrides,
  };
}

function validEventPayload({
  familyId = FAMILY_ID,
  childProfileId = "primary",
  memberUids = [PARENT_A],
  dayKey = "2026-12-03",
  eventType = "CLIP_UP",
  previousColor = "GREEN",
  newColor = "PURPLE",
  caregiverUid = PARENT_A,
  caregiverName = "Mom",
  category = "Showing kindness",
  categoryPolarity = "POSITIVE",
  recoveryEvent = false,
  notes = "Shared art supplies with her brother.",
  clientRequestId = "evt_1001",
  hourOfDay = 15,
} = {}) {
  const ts = pastTimestamp(1500);
  const payload = {
    familyId,
    childProfileId,
    memberUids,
    dayKey,
    eventType,
    previousColor,
    newColor,
    caregiverUid,
    caregiverName,
    categoryPolarity,
    recoveryEvent,
    undone: false,
    clientRequestId,
    hourOfDay,
    createdAt: ts,
    updatedAt: ts,
  };
  if (category != null) payload.category = category;
  if (notes != null) payload.notes = notes;
  return payload;
}

async function seedTwoCaregiverFamilyWithProjection() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const fam = validFamilyPayload();
    fam.memberUids = [PARENT_A, PARENT_B];
    fam.memberNames = { [PARENT_A]: "Mom", [PARENT_B]: "Dad" };
    await db.collection("families").doc(FAMILY_ID).set(fam);
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc("primary")
      .set(validChildProfilePayload());
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_private_1")
      .set(validEventPayload({ memberUids: [PARENT_A, PARENT_B], clientRequestId: "evt_private_1" }));
  });
}

async function seedActiveChildDevice(deviceUid = CHILD_DEVICE_1, childProfileId = "primary", code = CHILD_INVITE_CODE) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastTimestamp(2000);
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childDevices")
      .doc(deviceUid)
      .set({
        deviceUid,
        familyId: FAMILY_ID,
        childProfileId,
        childName: "Maya",
        deviceNickname: "Living Room Tablet",
        role: "CHILD_DEVICE",
        status: "ACTIVE",
        pairedViaInviteCode: code,
        pairedByUid: PARENT_A,
        pairedAt: ts,
        lastSyncAt: ts,
        updatedAt: ts,
      });
    await db.collection("deviceSessions").doc(deviceUid).set({
      deviceUid,
      familyId: FAMILY_ID,
      childProfileId,
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: code,
      updatedAt: ts,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("1. Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(PARENT_A).get());
  await assertFails(unauthDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(unauthDb.collection("families").get());
  await assertFails(unauthDb.collection("invitations").doc(INVITE_CODE).get());
  await assertFails(unauthDb.collection("deviceSessions").doc(CHILD_DEVICE_1).get());
  await assertFails(unauthDb.collection("pairingRateLimits").doc("uid_any").get());
  await assertFails(
    unauthDb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );
});

test("2. User profile PII is strictly isolated to the authenticated caregiver owner", async () => {
  const parentADb = caregiverContext(PARENT_A).firestore();
  const parentBDb = caregiverContext(PARENT_B).firestore();
  const ts = pastTimestamp(3000);

  await assertSucceeds(
    parentADb.collection("users").doc(PARENT_A).set({
      uid: PARENT_A,
      displayName: "Mom",
      email: "mom@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(parentADb.collection("users").doc(PARENT_A).get());
  await assertSucceeds(
    parentADb.collection("users").doc(PARENT_A).update({
      familyId: FAMILY_ID,
      updatedAt: pastTimestamp(1000),
    })
  );

  await assertFails(parentBDb.collection("users").doc(PARENT_A).get());
  await assertFails(parentBDb.collection("users").get());
  await assertFails(
    parentBDb.collection("users").doc(PARENT_A).update({
      displayName: "Spoofed",
      updatedAt: pastTimestamp(500),
    })
  );
});

test("3. Family creation validates exact Kotlin schema and rejects ghost fields or @DocumentId 'id'", async () => {
  const parentADb = caregiverContext(PARENT_A).firestore();

  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );

  await assertFails(
    parentADb.collection("families").doc("family_ghost").set({
      ...validFamilyPayload(),
      isAdminOverride: true,
    })
  );

  await assertFails(
    parentADb.collection("families").doc("family_with_id").set({
      ...validFamilyPayload(),
      id: "family_with_id",
    })
  );

  await assertFails(
    parentADb.collection("families").doc("family_future").set({
      ...validFamilyPayload(),
      createdAt: futureTimestamp(60_000),
      updatedAt: futureTimestamp(60_000),
    })
  );
});

test("4. Single-use expiring caregiver invitation flow & atomic two-caregiver sync", async () => {
  const parentADb = caregiverContext(PARENT_A).firestore();
  const parentBDb = caregiverContext(PARENT_B).firestore();
  const strangerDb = caregiverContext(STRANGER).firestore();

  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );

  await assertFails(parentBDb.collection("families").doc(FAMILY_ID).get());

  const ts = pastTimestamp(3000);
  await assertSucceeds(
    parentADb.collection("invitations").doc(INVITE_CODE).set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType: "CAREGIVER",
      status: "PENDING",
      expiresAt: futureTimestamp(48 * 3600 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    parentADb.collection("invitations").where("createdByUid", "==", PARENT_A).get()
  );
  await assertFails(strangerDb.collection("invitations").get());

  const acceptBatch = parentBDb.batch();
  const acceptTs = pastTimestamp(1000);
  acceptBatch.update(parentBDb.collection("invitations").doc(INVITE_CODE), {
    status: "ACCEPTED",
    usedByUid: PARENT_B,
    updatedAt: acceptTs,
  });
  acceptBatch.update(parentBDb.collection("families").doc(FAMILY_ID), {
    memberUids: [PARENT_A, PARENT_B],
    "memberNames.parent_b_uid": "Dad",
    lastAcceptedInviteCode: INVITE_CODE,
    updatedAt: acceptTs,
  });
  await assertSucceeds(acceptBatch.commit());

  const familySnap = await assertSucceeds(
    parentBDb.collection("families").doc(FAMILY_ID).get()
  );
  assert.equal(familySnap.data().childName, "Maya");

  const replayBatch = strangerDb.batch();
  replayBatch.update(strangerDb.collection("invitations").doc(INVITE_CODE), {
    status: "ACCEPTED",
    usedByUid: STRANGER,
    updatedAt: pastTimestamp(500),
  });
  replayBatch.update(strangerDb.collection("families").doc(FAMILY_ID), {
    memberUids: [PARENT_A, PARENT_B, STRANGER],
    "memberNames.stranger_uid": "Intruder",
    lastAcceptedInviteCode: INVITE_CODE,
    updatedAt: pastTimestamp(500),
  });
  await assertFails(replayBatch.commit());
});

test("5. Expired caregiver invitations are strictly rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(validFamilyPayload());
    await db.collection("invitations").doc("EXPIRED1").set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType: "CAREGIVER",
      status: "PENDING",
      expiresAt: pastTimestamp(60_000),
      createdAt: pastTimestamp(120_000),
      updatedAt: pastTimestamp(120_000),
    });
  });

  const parentBDb = caregiverContext(PARENT_B).firestore();
  const batch = parentBDb.batch();
  batch.update(parentBDb.collection("invitations").doc("EXPIRED1"), {
    status: "ACCEPTED",
    usedByUid: PARENT_B,
    updatedAt: pastTimestamp(500),
  });
  batch.update(parentBDb.collection("families").doc(FAMILY_ID), {
    memberUids: [PARENT_A, PARENT_B],
    "memberNames.parent_b_uid": "Dad",
    lastAcceptedInviteCode: "EXPIRED1",
    updatedAt: pastTimestamp(500),
  });
  await assertFails(batch.commit());
});

test("6. Simultaneous updates, event queries with childProfileId, undo lock, & caregiver revocation", async () => {
  await seedTwoCaregiverFamilyWithProjection();

  const parentADb = caregiverContext(PARENT_A).firestore();
  const parentBDb = caregiverContext(PARENT_B).firestore();
  const strangerDb = caregiverContext(STRANGER).firestore();

  // Valid event with childProfileId succeeds
  await assertSucceeds(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_1001")
      .set(validEventPayload({ memberUids: [PARENT_A, PARENT_B], clientRequestId: "evt_1001", childProfileId: "primary" }))
  );

  // Invalid childProfileId format on event is rejected
  await assertFails(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_bad_profile")
      .set(validEventPayload({ memberUids: [PARENT_A, PARENT_B], clientRequestId: "evt_bad_profile", childProfileId: "invalid space!" }))
  );

  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).update({
      currentColor: "PURPLE",
      currentDayKey: "2026-12-03",
      lastEventId: "evt_1001",
      lastUpdatedByUid: PARENT_A,
      lastUpdatedByName: "Mom",
      chartVersion: 2,
      updatedAt: pastTimestamp(1000),
    })
  );

  const bEvents = await assertSucceeds(
    parentBDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .where("memberUids", "array-contains", PARENT_B)
      .get()
  );
  assert.equal(bEvents.size, 2);

  await assertFails(
    parentBDb.collection("families").doc(FAMILY_ID).collection("events").get()
  );
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .where("memberUids", "array-contains", PARENT_A)
      .get()
  );
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_1001")
      .get()
  );

  // Stale chartVersion rejected
  await assertFails(
    parentBDb.collection("families").doc(FAMILY_ID).update({
      currentColor: "PINK",
      currentDayKey: "2026-12-03",
      lastEventId: "evt_stale",
      lastUpdatedByUid: PARENT_B,
      lastUpdatedByName: "Dad",
      chartVersion: 2,
      updatedAt: pastTimestamp(900),
    })
  );

  // Undo succeeds once, fails second time
  const undoBatch = parentBDb.batch();
  undoBatch.update(
    parentBDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1001"),
    {
      undone: true,
      undoneByUid: PARENT_B,
      undoneByName: "Dad",
      updatedAt: pastTimestamp(800),
    }
  );
  undoBatch.update(parentBDb.collection("families").doc(FAMILY_ID), {
    currentColor: "GREEN",
    lastUpdatedByUid: PARENT_B,
    lastUpdatedByName: "Dad",
    chartVersion: 3,
    updatedAt: pastTimestamp(800),
  });
  await assertSucceeds(undoBatch.commit());

  await assertFails(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_1001")
      .update({
        undone: true,
        undoneByUid: PARENT_A,
        undoneByName: "Mom",
        updatedAt: pastTimestamp(700),
      })
  );

  // Revoking Parent B immediately blocks access
  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).update({
      memberUids: [PARENT_A],
      memberNames: { [PARENT_A]: "Mom" },
      updatedAt: pastTimestamp(500),
    })
  );
  await assertSucceeds(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_1001")
      .update({
        memberUids: [PARENT_A],
        updatedAt: pastTimestamp(400),
      })
  );

  await assertFails(parentBDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(
    parentBDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1001").get()
  );
});

test("7. Both authorized caregivers can generate/cancel CHILD_DEVICE invites (<=60m); child devices cannot", async () => {
  await seedTwoCaregiverFamilyWithProjection();
  await seedActiveChildDevice(CHILD_DEVICE_1);

  const parentBDb = caregiverContext(PARENT_B).firestore();
  const childDb = childDeviceContext(CHILD_DEVICE_1).firestore();
  const ts = pastTimestamp(2000);

  // Non-owner authorized caregiver (Parent B) CAN generate 15-minute CHILD_DEVICE invite
  await assertSucceeds(
    parentBDb.collection("invitations").doc(CHILD_INVITE_CODE).set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_B,
      createdByName: "Dad",
      inviteType: "CHILD_DEVICE",
      childProfileId: "primary",
      status: "PENDING",
      expiresAt: futureTimestamp(15 * 60 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child invite exceeding 60-minute cap is rejected
  await assertFails(
    parentBDb.collection("invitations").doc("TOOLONG1").set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_B,
      createdByName: "Dad",
      inviteType: "CHILD_DEVICE",
      childProfileId: "primary",
      status: "PENDING",
      expiresAt: futureTimestamp(48 * 3600 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child device CANNOT create invitations
  await assertFails(
    childDb.collection("invitations").doc("CHILDCRT").set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: CHILD_DEVICE_1,
      createdByName: "Child",
      inviteType: "CHILD_DEVICE",
      childProfileId: "primary",
      status: "PENDING",
      expiresAt: futureTimestamp(15 * 60 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Parent A can cancel Parent B's pending child invite
  const parentADb = caregiverContext(PARENT_A).firestore();
  await assertSucceeds(
    parentADb.collection("invitations").doc(CHILD_INVITE_CODE).update({
      status: "REVOKED",
      updatedAt: pastTimestamp(500),
    })
  );
});

test("8. Direct client child-device pairing & pairingRateLimits access are strictly BLOCKED (trusted Cloud Function required)", async () => {
  await seedTwoCaregiverFamilyWithProjection();

  const parentADb = caregiverContext(PARENT_A).firestore();
  const childDb = childDeviceContext(CHILD_DEVICE_1).firestore();
  const ts = pastTimestamp(2000);

  await assertSucceeds(
    parentADb.collection("invitations").doc(CHILD_INVITE_CODE).set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType: "CHILD_DEVICE",
      childProfileId: "primary",
      status: "PENDING",
      expiresAt: futureTimestamp(15 * 60 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Anonymous child device CANNOT probe /invitations directly
  await assertFails(childDb.collection("invitations").doc(CHILD_INVITE_CODE).get());

  // Anonymous child device CANNOT directly redeem a CHILD_DEVICE invite or create childDevices/deviceSessions
  const pairTs = pastTimestamp(1000);
  const directBatch = childDb.batch();
  directBatch.update(childDb.collection("invitations").doc(CHILD_INVITE_CODE), {
    status: "ACCEPTED",
    usedByUid: CHILD_DEVICE_1,
    updatedAt: pairTs,
  });
  directBatch.set(
    childDb.collection("families").doc(FAMILY_ID).collection("childDevices").doc(CHILD_DEVICE_1),
    {
      deviceUid: CHILD_DEVICE_1,
      familyId: FAMILY_ID,
      childProfileId: "primary",
      childName: "Maya",
      deviceNickname: "Living Room Tablet",
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: CHILD_INVITE_CODE,
      pairedByUid: PARENT_A,
      pairedAt: pairTs,
      lastSyncAt: pairTs,
      updatedAt: pairTs,
    }
  );
  directBatch.set(childDb.collection("deviceSessions").doc(CHILD_DEVICE_1), {
    deviceUid: CHILD_DEVICE_1,
    familyId: FAMILY_ID,
    childProfileId: "primary",
    role: "CHILD_DEVICE",
    status: "ACTIVE",
    pairedViaInviteCode: CHILD_INVITE_CODE,
    updatedAt: pairTs,
  });
  await assertFails(directBatch.commit());

  // Direct creation of deviceSessions or childDevices individually is ALSO blocked for child & caregiver clients
  await assertFails(
    childDb.collection("deviceSessions").doc(CHILD_DEVICE_1).set({
      deviceUid: CHILD_DEVICE_1,
      familyId: FAMILY_ID,
      childProfileId: "primary",
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: CHILD_INVITE_CODE,
      updatedAt: pairTs,
    })
  );
  await assertFails(
    parentADb.collection("deviceSessions").doc(CHILD_DEVICE_1).set({
      deviceUid: CHILD_DEVICE_1,
      familyId: FAMILY_ID,
      childProfileId: "primary",
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: CHILD_INVITE_CODE,
      updatedAt: pairTs,
    })
  );
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).collection("childDevices").doc(CHILD_DEVICE_1).set({
      deviceUid: CHILD_DEVICE_1,
      familyId: FAMILY_ID,
      childProfileId: "primary",
      childName: "Maya",
      deviceNickname: "Spoofed Tablet",
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: CHILD_INVITE_CODE,
      pairedByUid: PARENT_A,
      pairedAt: pairTs,
      lastSyncAt: pairTs,
      updatedAt: pairTs,
    })
  );

  // Neither caregiver nor child device can read or tamper with pairingRateLimits
  await assertFails(parentADb.collection("pairingRateLimits").doc("uid_test").get());
  await assertFails(childDb.collection("pairingRateLimits").doc("uid_test").get());
  await assertFails(
    childDb.collection("pairingRateLimits").doc("uid_test").set({ failedCount: 0 })
  );

  // Once paired by the trusted Cloud Function (Admin SDK), active child device can read profile, heartbeat, & send requests
  await seedActiveChildDevice(CHILD_DEVICE_1, "primary", CHILD_INVITE_CODE);

  const projSnap = await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("childProfiles").doc("primary").get()
  );
  assert.equal(projSnap.data().childName, "Maya");

  await assertSucceeds(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childDevices")
      .doc(CHILD_DEVICE_1)
      .update({
        lastSyncAt: pastTimestamp(500),
        updatedAt: pastTimestamp(500),
      })
  );

  await assertSucceeds(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childRequests")
      .doc("req_001")
      .set({
        familyId: FAMILY_ID,
        childProfileId: "primary",
        childName: "Maya",
        deviceUid: CHILD_DEVICE_1,
        deviceNickname: "Living Room Tablet",
        requestType: "REQUEST_BREAK",
        detail: "Take a 5-minute break",
        status: "NEW",
        createdAt: pastTimestamp(400),
        updatedAt: pastTimestamp(400),
      })
  );

  // Child device paired to "primary" CANNOT submit a request impersonating another childProfileId
  await assertFails(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childRequests")
      .doc("req_wrong_profile")
      .set({
        familyId: FAMILY_ID,
        childProfileId: "sibling_profile",
        childName: "Emma",
        deviceUid: CHILD_DEVICE_1,
        deviceNickname: "Living Room Tablet",
        requestType: "REQUEST_BREAK",
        detail: "Wrong profile",
        status: "NEW",
        createdAt: pastTimestamp(400),
        updatedAt: pastTimestamp(400),
      })
  );
});

test("9. Role escalation via CAREGIVER invites and direct invite redemption by anonymous devices are blocked", async () => {
  await seedTwoCaregiverFamilyWithProjection();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("invitations").doc("CGINVITE").set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType: "CAREGIVER",
      status: "PENDING",
      expiresAt: futureTimestamp(48 * 3600 * 1000),
      createdAt: pastTimestamp(5000),
      updatedAt: pastTimestamp(5000),
    });
    await db.collection("invitations").doc("USEDCHLD").set({
      familyId: FAMILY_ID,
      familyChildName: "Maya",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      inviteType: "CHILD_DEVICE",
      childProfileId: "primary",
      status: "ACCEPTED",
      usedByUid: CHILD_DEVICE_1,
      expiresAt: futureTimestamp(10 * 60 * 1000),
      createdAt: pastTimestamp(5000),
      updatedAt: pastTimestamp(2000),
    });
  });

  const childDb = childDeviceContext(CHILD_DEVICE_2).firestore();

  // Anonymous child device CANNOT read or redeem a CAREGIVER invite or join family.memberUids
  await assertFails(childDb.collection("invitations").doc("CGINVITE").get());

  const escalateBatch = childDb.batch();
  escalateBatch.update(childDb.collection("invitations").doc("CGINVITE"), {
    status: "ACCEPTED",
    usedByUid: CHILD_DEVICE_2,
    updatedAt: pastTimestamp(500),
  });
  escalateBatch.update(childDb.collection("families").doc(FAMILY_ID), {
    memberUids: [PARENT_A, PARENT_B, CHILD_DEVICE_2],
    [`memberNames.${CHILD_DEVICE_2}`]: "Escalated",
    lastAcceptedInviteCode: "CGINVITE",
    updatedAt: pastTimestamp(500),
  });
  await assertFails(escalateBatch.commit());

  // Already-used CHILD_DEVICE invite CANNOT be reused directly
  await assertFails(
    childDb.collection("invitations").doc("USEDCHLD").update({
      status: "ACCEPTED",
      usedByUid: CHILD_DEVICE_2,
      updatedAt: pastTimestamp(500),
    })
  );
});

test("10. Zero-trust isolation: child device is blocked from users, families, events, and unassigned childProfiles", async () => {
  await seedTwoCaregiverFamilyWithProjection();
  await seedActiveChildDevice(CHILD_DEVICE_1, "primary");

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc("sibling_profile")
      .set(validChildProfilePayload({ childProfileId: "sibling_profile", childName: "Emma" }));
  });

  const childDb = childDeviceContext(CHILD_DEVICE_1).firestore();

  await assertFails(childDb.collection("users").doc(PARENT_A).get());
  await assertFails(childDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_private_1").get()
  );
  await assertFails(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_child_forge")
      .set(validEventPayload({ caregiverUid: CHILD_DEVICE_1, memberUids: [CHILD_DEVICE_1], clientRequestId: "evt_child_forge" }))
  );
  await assertFails(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .where("memberUids", "array-contains", CHILD_DEVICE_1)
      .get()
  );
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).collection("childProfiles").get()
  );
  await assertFails(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc("sibling_profile")
      .get()
  );
  await assertFails(
    childDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc("sibling_profile")
      .update({ calmModeEnabled: true, updatedAt: pastTimestamp(500) })
  );
});

test("11. Child personalization RBAC: allowlist enforced, ghost fields & >12 world slots rejected, achievements permanent", async () => {
  await seedTwoCaregiverFamilyWithProjection();
  await seedActiveChildDevice(CHILD_DEVICE_1, "primary");

  const childDb = childDeviceContext(CHILD_DEVICE_1).firestore();
  const parentADb = caregiverContext(PARENT_A).firestore();
  const childProfileRef = childDb
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childProfiles")
    .doc("primary");
  const caregiverProfileRef = parentADb
    .collection("families")
    .doc(FAMILY_ID)
    .collection("childProfiles")
    .doc("primary");

  // 1. Active child device CAN update theme, avatar/outfit/accessory, Calm Mode, Math Lab, My World, and append earnedAchievements
  await assertSucceeds(
    childProfileRef.update({
      selectedTheme: "MATH_LAB",
      childAvatarId: "robot",
      avatarOutfit: "professor_coat",
      avatarAccessory: "glasses",
      calmModeEnabled: true,
      mathDifficulty: "PROFESSOR",
      mathTopicsSolved: { PATTERNS: 2, PRIMES: 1 },
      worldScene: {
        backgroundId: "chalk_studio",
        slots: { "1": "math_tower", "4": "signal_cube", "7": "compass_pedestal" },
      },
      worldSavesCount: 1,
      earnedAchievements: {
        math_explorer: 1700000000000,
        creative_builder: 1700000500000,
      },
      updatedAt: pastTimestamp(800),
    })
  );

  // 2. Child device CANNOT change behavior color (currentColor) or chartVersion
  await assertFails(
    childProfileRef.update({
      currentColor: "PINK",
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(
    childProfileRef.update({
      chartVersion: 99,
      updatedAt: pastTimestamp(700),
    })
  );

  // 3. Child device CANNOT alter caregiver-controlled fields or inject ghost fields
  await assertFails(
    childProfileRef.update({
      childName: "HackedName",
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(
    childProfileRef.update({
      enabledModules: ["MATH_LAB"],
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(
    childProfileRef.update({
      preferredActivities: ["Everything"],
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(
    childProfileRef.update({
      caregiverAwardedAchievements: { team_player: "FakeParent" },
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(
    childProfileRef.update({
      ghostField: "should_fail",
      updatedAt: pastTimestamp(700),
    })
  );

  // 4. Child device CANNOT exceed 12 worldScene slots
  const thirteenSlots = {};
  for (let i = 0; i < 13; i++) thirteenSlots[String(i)] = "pine_tree";
  await assertFails(
    childProfileRef.update({
      worldScene: { backgroundId: "chalk_studio", slots: thirteenSlots },
      updatedAt: pastTimestamp(700),
    })
  );

  // 5. Child device CANNOT remove an existing earned achievement (permanence rule)
  await assertFails(
    childProfileRef.update({
      earnedAchievements: { creative_builder: 1700000500000 }, // dropped math_explorer!
      updatedAt: pastTimestamp(700),
    })
  );

  // 6. Caregiver CAN update caregiver personalization settings and permanently award an achievement
  await assertSucceeds(
    caregiverProfileRef.update({
      interests: ["Math Puzzles", "World Maps & Flags", "Soccer"],
      customEncouragements: ["Every challenge helps your brain grow stronger!"],
      earnedAchievements: {
        math_explorer: 1700000000000,
        creative_builder: 1700000500000,
        team_player: 1700000900000,
      },
      caregiverAwardedAchievements: { team_player: "Mom" },
      updatedAt: pastTimestamp(600),
    })
  );

  // 7. Caregiver chart update using set(..., { merge: true }) WITHOUT childAvatarId preserves child's customized avatar, worldScene & achievements
  await assertSucceeds(
    caregiverProfileRef.set(
      {
        familyId: FAMILY_ID,
        childProfileId: "primary",
        childName: "Maya",
        currentColor: "YELLOW",
        chartVersion: 2,
        updatedAt: pastTimestamp(500),
      },
      { merge: true }
    )
  );
  const afterColorChange = await assertSucceeds(childProfileRef.get());
  assert.equal(afterColorChange.data().currentColor, "YELLOW");
  assert.equal(afterColorChange.data().childAvatarId, "robot");
  assert.equal(afterColorChange.data().selectedTheme, "MATH_LAB");
  assert.equal(afterColorChange.data().worldScene.backgroundId, "chalk_studio");
  assert.ok(afterColorChange.data().earnedAchievements.math_explorer);
  assert.ok(afterColorChange.data().earnedAchievements.team_player);
});

test("12. Remote revocation immediately blocks child device, prevents self-unrevoke, preserves profile, & supports backend re-pairing", async () => {
  await seedTwoCaregiverFamilyWithProjection();
  await seedActiveChildDevice(CHILD_DEVICE_1, "primary");

  const parentADb = caregiverContext(PARENT_A).firestore();
  const child1Db = childDeviceContext(CHILD_DEVICE_1).firestore();
  const child2Db = childDeviceContext(CHILD_DEVICE_2).firestore();

  // Caregiver revokes child device 1
  const revokeBatch = parentADb.batch();
  revokeBatch.update(
    parentADb.collection("families").doc(FAMILY_ID).collection("childDevices").doc(CHILD_DEVICE_1),
    {
      status: "REVOKED",
      revokedAt: pastTimestamp(600),
      revokedByUid: PARENT_A,
      updatedAt: pastTimestamp(600),
    }
  );
  revokeBatch.update(parentADb.collection("deviceSessions").doc(CHILD_DEVICE_1), {
    status: "REVOKED",
    updatedAt: pastTimestamp(600),
  });
  await assertSucceeds(revokeBatch.commit());

  // Revoked child device 1 immediately loses read/write access to childProfiles and childRequests
  await assertFails(
    child1Db.collection("families").doc(FAMILY_ID).collection("childProfiles").doc("primary").get()
  );
  await assertFails(
    child1Db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childProfiles")
      .doc("primary")
      .update({ calmModeEnabled: true, updatedAt: pastTimestamp(500) })
  );
  await assertFails(
    child1Db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childRequests")
      .doc("req_after_revoke")
      .set({
        familyId: FAMILY_ID,
        childProfileId: "primary",
        childName: "Maya",
        deviceUid: CHILD_DEVICE_1,
        deviceNickname: "Revoked Tablet",
        requestType: "NEED_HELP",
        detail: "Blocked",
        status: "NEW",
        createdAt: pastTimestamp(500),
        updatedAt: pastTimestamp(500),
      })
  );

  // Revoked child device CANNOT restore its own status to ACTIVE
  await assertFails(
    child1Db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("childDevices")
      .doc(CHILD_DEVICE_1)
      .update({ status: "ACTIVE", updatedAt: pastTimestamp(400) })
  );
  await assertFails(
    child1Db.collection("deviceSessions").doc(CHILD_DEVICE_1).update({
      status: "ACTIVE",
      updatedAt: pastTimestamp(400),
    })
  );

  // Child profile and history remain intact for caregiver
  const profileStillIntact = await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).collection("childProfiles").doc("primary").get()
  );
  assert.equal(profileStillIntact.data().childName, "Maya");

  // Re-pairing a replacement device (CHILD_DEVICE_2) via trusted Cloud Function links to SAME childProfileId
  await seedActiveChildDevice(CHILD_DEVICE_2, "primary", CHILD_INVITE_CODE_2);

  const rePairedSnap = await assertSucceeds(
    child2Db.collection("families").doc(FAMILY_ID).collection("childProfiles").doc("primary").get()
  );
  assert.equal(rePairedSnap.data().childName, "Maya");
});
