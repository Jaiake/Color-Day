import * as crypto from "crypto";
import { FieldValue, Firestore, Timestamp } from "firebase-admin/firestore";

export const MAX_FAILED_ATTEMPTS = 5;
export const RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000; // 15 minutes

const SAFE_ID_REGEX = /^[A-Za-z0-9_-]{1,128}$/;
const INVITE_CODE_REGEX = /^[A-Z0-9]{8}$/;
const INSTALL_ID_REGEX = /^[A-Za-z0-9_-]{8,128}$/;

export interface AuthUserLike {
  uid: string;
  providerData: ReadonlyArray<{ providerId?: string }>;
  customClaims?: Record<string, unknown>;
}

export interface AuthServiceLike {
  getUser(uid: string): Promise<AuthUserLike>;
  setCustomUserClaims(uid: string, claims: Record<string, unknown> | null): Promise<void>;
  revokeRefreshTokens(uid: string): Promise<void>;
}

export interface PairingServiceDeps {
  db: Firestore;
  auth: AuthServiceLike;
  nowMs?: () => number;
}

export interface RedeemChildInvitationInput {
  deviceUid: string;
  signInProvider?: string;
  rawInviteCode: unknown;
  rawDeviceNickname: unknown;
  rawInstallId?: unknown;
  clientIp?: string;
}

export interface RedeemChildInvitationResult {
  ok: boolean;
  status: number;
  code?: string;
  error?: string;
  familyId?: string;
  childProfileId?: string;
  childName?: string;
  claimsApplied?: boolean;
  warning?: string;
  attemptsRemaining?: number;
}

export interface RevokeChildDeviceInput {
  callerUid: string;
  callerSignInProvider?: string;
  rawFamilyId: unknown;
  rawDeviceUid: unknown;
}

export interface RevokeChildDeviceResult {
  ok: boolean;
  status: number;
  code?: string;
  error?: string;
  firestoreRevoked?: boolean;
  authRevoked?: boolean;
  alreadyRevoked?: boolean;
  warning?: string;
}

export function normalizeCode(raw: unknown): string {
  if (typeof raw !== "string") return "";
  return raw.trim().toUpperCase().replace(/[-\s]/g, "");
}

export function sanitizeNickname(raw: unknown): string {
  if (typeof raw !== "string") return "Child Device";
  const trimmed = raw.trim().slice(0, 40);
  return trimmed.length > 0 ? trimmed : "Child Device";
}

export function normalizeInstallId(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  return INSTALL_ID_REGEX.test(trimmed) ? trimmed : null;
}

export function normalizeClientIp(raw: string | undefined): string | null {
  if (!raw) return null;
  const first = raw.split(",")[0]?.trim() ?? "";
  if (!first || first.toLowerCase() === "unknown") return null;
  return first.slice(0, 64);
}

export function hashBucketKey(prefix: string, rawValue: string): string {
  const digest = crypto.createHash("sha256").update(rawValue).digest("hex").slice(0, 32);
  return `${prefix}_${digest}`;
}

function readTimestampMillis(value: unknown): number | null {
  if (!value) return null;
  if (value instanceof Timestamp) return value.toMillis();
  if (typeof value === "object" && value !== null && "toMillis" in value) {
    const fn = (value as { toMillis?: unknown }).toMillis;
    if (typeof fn === "function") {
      return (fn as () => number).call(value);
    }
  }
  if (typeof value === "number" && Number.isFinite(value)) return value;
  return null;
}

/**
 * Core atomic redemption logic for CHILD_DEVICE invitations.
 *
 * Security guarantees:
 * 1. Failed attempts are ALWAYS committed to Firestore before returning an error response
 *    (never aborted by throwing inside runTransaction).
 * 2. Rate limiting tracks UID, hashed client IP, and persistent app installation ID
 *    so rotating anonymous UIDs cannot bypass the 5-attempt / 15-minute window.
 * 3. All reads occur strictly before all writes inside a single Firestore transaction,
 *    making concurrent brute-force and concurrent duplicate-redemption attempts atomic.
 * 4. Caregiver invitations, expired/revoked/already-used invitations, and non-anonymous
 *    callers are rejected.
 */
export async function redeemChildInvitationCore(
  deps: PairingServiceDeps,
  input: RedeemChildInvitationInput
): Promise<RedeemChildInvitationResult> {
  const nowFn = deps.nowMs ?? (() => Date.now());
  const deviceUid = input.deviceUid.trim();

  if (!SAFE_ID_REGEX.test(deviceUid)) {
    return { ok: false, status: 401, code: "INVALID_UID", error: "Authentication required." };
  }

  // Only anonymous child-device sessions may redeem a CHILD_DEVICE invitation.
  if (input.signInProvider && input.signInProvider !== "anonymous") {
    return {
      ok: false,
      status: 403,
      code: "CAREGIVER_SESSION_FORBIDDEN",
      error: "Child device pairing must be initiated from Connect My Device, not a caregiver account.",
    };
  }

  const code = normalizeCode(input.rawInviteCode);
  const codeIsValidFormat = INVITE_CODE_REGEX.test(code);
  const deviceNickname = sanitizeNickname(input.rawDeviceNickname);
  const installId = normalizeInstallId(input.rawInstallId);
  const clientIp = normalizeClientIp(input.clientIp);

  const buckets: Array<{ id: string; type: "UID" | "IP" | "INSTALL" }> = [
    { id: hashBucketKey("uid", deviceUid), type: "UID" },
  ];
  if (clientIp) {
    buckets.push({ id: hashBucketKey("ip", clientIp), type: "IP" });
  }
  if (installId) {
    buckets.push({ id: hashBucketKey("install", installId), type: "INSTALL" });
  }

  const rateLimitRefs = buckets.map((b) => deps.db.collection("pairingRateLimits").doc(b.id));
  const inviteRef = codeIsValidFormat ? deps.db.collection("invitations").doc(code) : null;
  const sessionRef = deps.db.collection("deviceSessions").doc(deviceUid);

  const txResult = await deps.db.runTransaction<RedeemChildInvitationResult>(async (tx) => {
    const nowMs = nowFn();

    // PHASE 1: ALL READS BEFORE ANY WRITES
    const rlSnaps = await Promise.all(rateLimitRefs.map((ref) => tx.get(ref)));

    const bucketStates = rlSnaps.map((snap, idx) => {
      const data = snap.exists ? snap.data() : undefined;
      const windowStartMs = typeof data?.windowStartMs === "number" ? data.windowStartMs : null;
      const withinWindow = windowStartMs !== null && nowMs - windowStartMs < RATE_LIMIT_WINDOW_MS;
      const failedAttempts = withinWindow && typeof data?.failedAttempts === "number" ? data.failedAttempts : 0;
      return {
        ref: rateLimitRefs[idx],
        type: buckets[idx].type,
        exists: snap.exists,
        windowStartMs: withinWindow && windowStartMs !== null ? windowStartMs : nowMs,
        withinWindow,
        failedAttempts,
      };
    });

    const isRateLimited = bucketStates.some(
      (state) => state.withinWindow && state.failedAttempts >= MAX_FAILED_ATTEMPTS
    );
    if (isRateLimited) {
      return {
        ok: false,
        status: 429,
        code: "RATE_LIMITED",
        error: "Too many pairing attempts. Please wait 15 minutes and try again.",
        attemptsRemaining: 0,
      };
    }

    const invSnap = inviteRef ? await tx.get(inviteRef) : null;
    const invData = invSnap && invSnap.exists ? invSnap.data() : undefined;
    const familyId = typeof invData?.familyId === "string" ? invData.familyId.trim() : "";
    const childProfileId =
      typeof invData?.childProfileId === "string" && SAFE_ID_REGEX.test(invData.childProfileId.trim())
        ? invData.childProfileId.trim()
        : "primary";

    let familySnap: FirebaseFirestore.DocumentSnapshot | null = null;
    let childProfileSnap: FirebaseFirestore.DocumentSnapshot | null = null;
    const familyRef = familyId && SAFE_ID_REGEX.test(familyId) ? deps.db.collection("families").doc(familyId) : null;
    const childProfileRef = familyRef ? familyRef.collection("childProfiles").doc(childProfileId) : null;

    if (familyRef && childProfileRef) {
      [familySnap, childProfileSnap] = await Promise.all([tx.get(familyRef), tx.get(childProfileRef)]);
    }

    // Helper: commits failed attempt increments to ALL buckets and returns the error response
    // cleanly so Firestore commits the transaction rather than rolling it back.
    const commitFailure = (
      status: number,
      errorCode: string,
      errorMessage: string
    ): RedeemChildInvitationResult => {
      let maxNextAttempts = 0;
      for (const state of bucketStates) {
        const nextAttempts = state.withinWindow ? state.failedAttempts + 1 : 1;
        const nextWindowStart = state.withinWindow ? state.windowStartMs : nowMs;
        if (nextAttempts > maxNextAttempts) {
          maxNextAttempts = nextAttempts;
        }
        tx.set(state.ref, {
          bucketType: state.type,
          failedAttempts: nextAttempts,
          windowStartMs: nextWindowStart,
          expiresAtMs: nextWindowStart + RATE_LIMIT_WINDOW_MS,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      return {
        ok: false,
        status,
        code: errorCode,
        error: errorMessage,
        attemptsRemaining: Math.max(0, MAX_FAILED_ATTEMPTS - maxNextAttempts),
      };
    };

    // PHASE 2: VALIDATION (STILL NO THROWS)
    if (!codeIsValidFormat) {
      return commitFailure(
        400,
        "INVALID_CODE",
        "Please enter a valid 8-character pairing code."
      );
    }

    if (!invSnap || !invSnap.exists || !invData) {
      return commitFailure(
        404,
        "NOT_FOUND",
        "Pairing code not found. Double-check the 8 characters with a parent."
      );
    }

    const inviteType = typeof invData.inviteType === "string" ? invData.inviteType : "CAREGIVER";
    if (inviteType !== "CHILD_DEVICE") {
      return commitFailure(
        403,
        "WRONG_INVITE_TYPE",
        "That code is for a caregiver, not a child device. Ask a parent for a Child Device code."
      );
    }

    if (invData.status !== "PENDING") {
      return commitFailure(
        409,
        "ALREADY_USED",
        "This pairing code was already used or canceled. Ask a parent for a new code."
      );
    }

    const expiresAtMs = readTimestampMillis(invData.expiresAt);
    if (expiresAtMs === null || expiresAtMs <= nowMs) {
      return commitFailure(
        410,
        "EXPIRED",
        "This pairing code has expired. Child pairing codes last 15 minutes."
      );
    }

    const pairedByUid = typeof invData.createdByUid === "string" ? invData.createdByUid : "";
    if (!pairedByUid || pairedByUid === deviceUid) {
      return commitFailure(
        403,
        "INVALID_INVITATION",
        "This pairing code cannot be redeemed by the account that created it."
      );
    }

    if (!familyRef || !childProfileRef || !familySnap || !familySnap.exists) {
      return commitFailure(
        404,
        "FAMILY_NOT_FOUND",
        "The family associated with this code could not be found."
      );
    }

    const familyData = familySnap.data() ?? {};
    const memberUids = Array.isArray(familyData.memberUids) ? (familyData.memberUids as string[]) : [];
    if (memberUids.includes(deviceUid)) {
      return commitFailure(
        403,
        "CAREGIVER_CANNOT_PAIR",
        "A caregiver account cannot be paired as a child device."
      );
    }

    // PHASE 3: ATOMIC WRITES FOR VALID REDEMPTION
    const resolvedChildName =
      (typeof familyData.childName === "string" && familyData.childName.trim()) ||
      (typeof invData.familyChildName === "string" && invData.familyChildName.trim()) ||
      "Child";

    // Create child-facing projection ONLY if missing so existing child personalization is preserved.
    if (!childProfileSnap || !childProfileSnap.exists) {
      tx.set(childProfileRef, {
        familyId,
        childProfileId,
        childName: resolvedChildName,
        childAvatarId: typeof familyData.childAvatarId === "string" ? familyData.childAvatarId : "star",
        currentColor: typeof familyData.currentColor === "string" ? familyData.currentColor : "GREEN",
        currentDayKey: typeof familyData.currentDayKey === "string" ? familyData.currentDayKey : "",
        colorLabels: familyData.colorLabels ?? {
          PINK: "Outstanding",
          PURPLE: "Great choices",
          GREEN: "Ready to learn",
          YELLOW: "Time to reset",
          RED: "Support needed",
        },
        celebrationsEnabled:
          typeof familyData.celebrationsEnabled === "boolean" ? familyData.celebrationsEnabled : true,
        chartVersion: typeof familyData.chartVersion === "number" ? familyData.chartVersion : 1,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    const deviceRef = familyRef.collection("childDevices").doc(deviceUid);

    tx.update(inviteRef!, {
      status: "ACCEPTED",
      usedByUid: deviceUid,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(deviceRef, {
      deviceUid,
      familyId,
      childProfileId,
      childName: resolvedChildName,
      deviceNickname,
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: code,
      pairedByUid,
      pairedAt: FieldValue.serverTimestamp(),
      lastSyncAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(sessionRef, {
      deviceUid,
      familyId,
      childProfileId,
      role: "CHILD_DEVICE",
      status: "ACTIVE",
      pairedViaInviteCode: code,
      updatedAt: FieldValue.serverTimestamp(),
    });

    // Clear the UID bucket on successful pairing while preserving IP/install buckets against abuse.
    const uidBucket = bucketStates.find((b) => b.type === "UID");
    if (uidBucket && uidBucket.exists) {
      tx.delete(uidBucket.ref);
    }

    return {
      ok: true,
      status: 200,
      familyId,
      childProfileId,
      childName: resolvedChildName,
    };
  });

  if (!txResult.ok) {
    return txResult;
  }

  // Apply custom Auth claims outside the Firestore transaction; Firestore membership is authoritative.
  try {
    await deps.auth.setCustomUserClaims(deviceUid, {
      role: "CHILD_DEVICE",
      familyId: txResult.familyId,
      childProfileId: txResult.childProfileId,
    });
    return { ...txResult, claimsApplied: true };
  } catch {
    return {
      ...txResult,
      claimsApplied: false,
      warning: "Device paired in Firestore, but custom Auth claims could not be refreshed immediately.",
    };
  }
}

/**
 * Core remote device revocation logic.
 *
 * Security & reliability guarantees:
 * 1. All Firestore reads (family, childDevice, deviceSession) occur strictly before any writes.
 * 2. Caregiver authorization and target device validation happen inside the transaction.
 * 3. Never revokes a caregiver account or modifies another family's session.
 * 4. Idempotent: repeating revocation on an already-revoked device succeeds without
 *    overwriting original revokedAt / revokedByUid and still retries Auth token cleanup.
 * 5. Never deletes child profile, achievements, preferences, or behavior history.
 * 6. Partial Auth failures are reported cleanly via { firestoreRevoked: true, authRevoked: false, warning }.
 */
export async function revokeChildDeviceCore(
  deps: PairingServiceDeps,
  input: RevokeChildDeviceInput
): Promise<RevokeChildDeviceResult> {
  const callerUid = input.callerUid.trim();
  if (!SAFE_ID_REGEX.test(callerUid) || input.callerSignInProvider === "anonymous") {
    return {
      ok: false,
      status: 401,
      code: "CAREGIVER_AUTH_REQUIRED",
      error: "Authorized caregiver authentication required.",
    };
  }

  const familyId = typeof input.rawFamilyId === "string" ? input.rawFamilyId.trim() : "";
  const deviceUid = typeof input.rawDeviceUid === "string" ? input.rawDeviceUid.trim() : "";

  if (!SAFE_ID_REGEX.test(familyId) || !SAFE_ID_REGEX.test(deviceUid)) {
    return {
      ok: false,
      status: 400,
      code: "INVALID_PARAMS",
      error: "Valid familyId and deviceUid are required.",
    };
  }

  if (deviceUid === callerUid) {
    return {
      ok: false,
      status: 403,
      code: "CANNOT_REVOKE_CAREGIVER",
      error: "A caregiver account cannot be revoked as a child device.",
    };
  }

  const familyRef = deps.db.collection("families").doc(familyId);
  const deviceRef = familyRef.collection("childDevices").doc(deviceUid);
  const sessionRef = deps.db.collection("deviceSessions").doc(deviceUid);

  const txResult = await deps.db.runTransaction<RevokeChildDeviceResult>(async (tx) => {
    // PHASE 1: ALL READS STRICTLY BEFORE ANY WRITES
    const [familySnap, deviceSnap, sessionSnap] = await Promise.all([
      tx.get(familyRef),
      tx.get(deviceRef),
      tx.get(sessionRef),
    ]);

    if (!familySnap.exists) {
      return {
        ok: false,
        status: 404,
        code: "FAMILY_NOT_FOUND",
        error: "Family not found.",
      };
    }

    const familyData = familySnap.data() ?? {};
    const memberUids = Array.isArray(familyData.memberUids) ? (familyData.memberUids as string[]) : [];
    if (!memberUids.includes(callerUid)) {
      return {
        ok: false,
        status: 403,
        code: "NOT_CAREGIVER",
        error: "Only authorized caregivers in this family can revoke devices.",
      };
    }

    if (memberUids.includes(deviceUid)) {
      return {
        ok: false,
        status: 403,
        code: "CANNOT_REVOKE_CAREGIVER",
        error: "Target account belongs to a caregiver and cannot be revoked as a child device.",
      };
    }

    if (!deviceSnap.exists) {
      return {
        ok: false,
        status: 404,
        code: "DEVICE_NOT_FOUND",
        error: "Child device not found in this family.",
      };
    }

    const devData = deviceSnap.data() ?? {};
    if (devData.familyId !== familyId || devData.role !== "CHILD_DEVICE") {
      return {
        ok: false,
        status: 403,
        code: "INVALID_TARGET_DEVICE",
        error: "Target record is not a valid child device for this family.",
      };
    }

    const sessData = sessionSnap.exists ? sessionSnap.data() ?? {} : null;
    const sessionMatchesTarget =
      sessData !== null && sessData.familyId === familyId && sessData.role === "CHILD_DEVICE";

    const deviceAlreadyRevoked = devData.status === "REVOKED";
    const sessionAlreadyRevoked = !sessionMatchesTarget || sessData?.status === "REVOKED";

    // PHASE 2: IDEMPOTENT WRITES (STRICTLY AFTER ALL READS)
    if (!deviceAlreadyRevoked) {
      tx.update(deviceRef, {
        status: "REVOKED",
        revokedAt: FieldValue.serverTimestamp(),
        revokedByUid: callerUid,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    if (sessionMatchesTarget && !sessionAlreadyRevoked) {
      tx.update(sessionRef, {
        status: "REVOKED",
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    return {
      ok: true,
      status: 200,
      firestoreRevoked: true,
      alreadyRevoked: deviceAlreadyRevoked && sessionAlreadyRevoked,
    };
  });

  if (!txResult.ok) {
    return txResult;
  }

  // PHASE 3: AUTH CLEANUP (WITH CAREGIVER SAFETY CHECK & PARTIAL-FAILURE TRANSPARENCY)
  try {
    let targetUser: AuthUserLike | null = null;
    try {
      targetUser = await deps.auth.getUser(deviceUid);
    } catch (lookupErr: unknown) {
      const code =
        typeof lookupErr === "object" && lookupErr !== null && "code" in lookupErr
          ? String((lookupErr as { code?: unknown }).code)
          : "";
      if (code === "auth/user-not-found") {
        // User already removed from Auth; Firestore status REVOKED already blocks all access.
        return {
          ...txResult,
          authRevoked: true,
        };
      }
      throw lookupErr;
    }

    // Never touch claims or tokens of a non-anonymous caregiver account.
    if (targetUser && targetUser.providerData.length > 0) {
      return {
        ...txResult,
        authRevoked: false,
        warning:
          "Device membership was revoked in Firestore, but Auth cleanup was skipped because the target account has a linked non-anonymous sign-in provider.",
      };
    }

    await deps.auth.setCustomUserClaims(deviceUid, {
      role: "REVOKED",
      familyId: null,
      childProfileId: null,
    });
    await deps.auth.revokeRefreshTokens(deviceUid);

    return {
      ...txResult,
      authRevoked: true,
    };
  } catch {
    return {
      ...txResult,
      authRevoked: false,
      warning:
        "Firestore access was revoked immediately, but Auth token cleanup did not complete. Tap Revoke again to retry token cleanup.",
    };
  }
}
