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
const FAMILY_ID = "family_aria_001";
const INVITE_CODE = "A7K9M2XP";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
    childName: "Aria",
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

function validEventPayload({
  familyId = FAMILY_ID,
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
  await assertFails(
    unauthDb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );
});

test("2. User profile PII is strictly isolated to the authenticated owner", async () => {
  const parentADb = testEnv.authenticatedContext(PARENT_A).firestore();
  const parentBDb = testEnv.authenticatedContext(PARENT_B).firestore();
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

  // Owner can read and update own profile
  await assertSucceeds(parentADb.collection("users").doc(PARENT_A).get());
  await assertSucceeds(
    parentADb.collection("users").doc(PARENT_A).update({
      familyId: FAMILY_ID,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Another authenticated user cannot read or modify Mom's private profile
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
  const parentADb = testEnv.authenticatedContext(PARENT_A).firestore();

  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );

  // Reject ghost field (Shadow Update test)
  await assertFails(
    parentADb.collection("families").doc("family_ghost").set({
      ...validFamilyPayload(),
      isAdminOverride: true,
    })
  );

  // Reject redundant 'id' field when Kotlin model uses @DocumentId
  await assertFails(
    parentADb.collection("families").doc("family_with_id").set({
      ...validFamilyPayload(),
      id: "family_with_id",
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    parentADb.collection("families").doc("family_future").set({
      ...validFamilyPayload(),
      createdAt: futureTimestamp(60_000),
      updatedAt: futureTimestamp(60_000),
    })
  );
});

test("4. Single-use expiring invitation flow & atomic two-caregiver sync", async () => {
  const parentADb = testEnv.authenticatedContext(PARENT_A).firestore();
  const parentBDb = testEnv.authenticatedContext(PARENT_B).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER).firestore();

  // Parent A creates family
  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).set(validFamilyPayload())
  );

  // Parent B cannot read family before accepting an invitation
  await assertFails(parentBDb.collection("families").doc(FAMILY_ID).get());

  // Parent A generates expiring single-use invitation
  const ts = pastTimestamp(3000);
  await assertSucceeds(
    parentADb.collection("invitations").doc(INVITE_CODE).set({
      familyId: FAMILY_ID,
      familyChildName: "Aria",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      status: "PENDING",
      expiresAt: futureTimestamp(48 * 3600 * 1000),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Parent A can list own invitations; Stranger cannot scrape invitations
  await assertSucceeds(
    parentADb.collection("invitations").where("createdByUid", "==", PARENT_A).get()
  );
  await assertFails(strangerDb.collection("invitations").get());

  // Parent B atomically accepts invitation and joins family in a single batch (mirrors FamilyRepository.acceptInvitation)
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

  // Parent B can now read the shared family in real time
  const familySnap = await assertSucceeds(
    parentBDb.collection("families").doc(FAMILY_ID).get()
  );
  assert.equal(familySnap.data().childName, "Aria");

  // Stranger CANNOT reuse the already-accepted single-use invitation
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

test("5. Expired invitations are strictly rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(validFamilyPayload());
    await db.collection("invitations").doc("EXPIRED1").set({
      familyId: FAMILY_ID,
      familyChildName: "Aria",
      createdByUid: PARENT_A,
      createdByName: "Mom",
      status: "PENDING",
      expiresAt: pastTimestamp(60_000),
      createdAt: pastTimestamp(120_000),
      updatedAt: pastTimestamp(120_000),
    });
  });

  const parentBDb = testEnv.authenticatedContext(PARENT_B).firestore();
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

test("6. Simultaneous updates, event queries, undo lock, daily reset & caregiver revocation", async () => {
  // Seed family with both Parent A and Parent B
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const fam = validFamilyPayload();
    fam.memberUids = [PARENT_A, PARENT_B];
    fam.memberNames = { [PARENT_A]: "Mom", [PARENT_B]: "Dad" };
    await ctx.firestore().collection("families").doc(FAMILY_ID).set(fam);
  });

  const parentADb = testEnv.authenticatedContext(PARENT_A).firestore();
  const parentBDb = testEnv.authenticatedContext(PARENT_B).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER).firestore();

  // Parent A logs Clip Up (chartVersion 1 -> 2)
  await assertSucceeds(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_1001")
      .set(validEventPayload({ memberUids: [PARENT_A, PARENT_B], clientRequestId: "evt_1001" }))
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

  // Parent B queries events with exact Kotlin query filter (array-contains)
  const bEvents = await assertSucceeds(
    parentBDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .where("memberUids", "array-contains", PARENT_B)
      .get()
  );
  assert.equal(bEvents.size, 1);

  // Unfiltered events list query and cross-user queries MUST fail (Query Trust Test)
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
  const strangerOwnQuery = await assertSucceeds(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .where("memberUids", "array-contains", STRANGER)
      .get()
  );
  assert.equal(strangerOwnQuery.size, 0);

  // Stale concurrent update using chartVersion: 2 (already at 2) is REJECTED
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

  // Parent B undoes Parent A's event (marks undone: true, restores GREEN, chartVersion 2 -> 3)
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

  // Terminal undo lock: cannot undo the same event a second time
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

  // Daily reset to GREEN for next day (2026-12-04) preserves previous day's event
  await assertSucceeds(
    parentADb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("daily_reset_2026-12-04")
      .set(
        validEventPayload({
          memberUids: [PARENT_A, PARENT_B],
          dayKey: "2026-12-04",
          eventType: "DAILY_RESET",
          previousColor: "PURPLE",
          newColor: "GREEN",
          category: "Fresh start for a new day",
          categoryPolarity: "NEUTRAL",
          notes: null,
          clientRequestId: "daily_reset_2026-12-04",
          hourOfDay: 5,
        })
      )
  );
  await assertSucceeds(
    parentADb.collection("families").doc(FAMILY_ID).update({
      currentColor: "GREEN",
      currentDayKey: "2026-12-04",
      lastUpdatedByUid: PARENT_A,
      lastUpdatedByName: "Mom",
      chartVersion: 4,
      updatedAt: pastTimestamp(600),
    })
  );

  // Parent A (owner) revokes Parent B's access and syncs event memberUids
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

  // Revoked Parent B IMMEDIATELY loses access to family and events
  await assertFails(parentBDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(
    parentBDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1001").get()
  );
  await assertFails(
    parentBDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("events")
      .doc("evt_revoked_write")
      .set(
        validEventPayload({
          memberUids: [PARENT_A],
          caregiverUid: PARENT_B,
          caregiverName: "Dad",
          clientRequestId: "evt_revoked_write",
        })
      )
  );
});
