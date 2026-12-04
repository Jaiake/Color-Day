import * as admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";
import { onRequest } from "firebase-functions/v2/https";
import type { HttpsOptions, Request } from "firebase-functions/v2/https";
import {
  redeemChildInvitationCore,
  revokeChildDeviceCore,
  type PairingServiceDeps,
} from "./pairingService";

admin.initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-mycolord-b3f0fd38-c2ce-4690-9c16-b11dfd8fb1c3";
const db = getFirestore(DATABASE_ID);

const functionOptions = {
  region: "us-central1",
  cors: false,
  minInstances: 0,
  maxInstances: 2,
  memory: "256MiB",
  cpu: 1,
  timeoutSeconds: 60,
  concurrency: 8,
  preserveExternalChanges: true,
} satisfies HttpsOptions;

const deps: PairingServiceDeps = {
  db,
  auth: admin.auth(),
};

function extractClientIp(req: Request): string | undefined {
  const forwarded = req.headers["x-forwarded-for"];
  if (typeof forwarded === "string" && forwarded.trim().length > 0) {
    return forwarded.split(",")[0]?.trim();
  }
  if (Array.isArray(forwarded) && forwarded.length > 0) {
    return forwarded[0]?.trim();
  }
  return req.ip || req.socket?.remoteAddress || undefined;
}

async function verifyBearerToken(
  authHeader: string | undefined
): Promise<admin.auth.DecodedIdToken | null> {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    return null;
  }
  const token = authHeader.slice("Bearer ".length).trim();
  if (!token) return null;
  try {
    return await admin.auth().verifyIdToken(token, true);
  } catch {
    return null;
  }
}

/**
 * Verifies Firebase App Check header when provided, and enforces it strictly
 * when ENFORCE_APP_CHECK=true is configured on the Cloud Function environment.
 */
async function verifyAppCheck(req: Request): Promise<{ ok: boolean; error?: string }> {
  const enforce = process.env.ENFORCE_APP_CHECK === "true";
  const rawHeader = req.headers["x-firebase-appcheck"];
  const token = Array.isArray(rawHeader) ? rawHeader[0]?.trim() : rawHeader?.trim();

  if (!token) {
    if (enforce) {
      return { ok: false, error: "Valid App Check verification token is required." };
    }
    return { ok: true };
  }

  try {
    await admin.appCheck().verifyToken(token);
    return { ok: true };
  } catch {
    return { ok: false, error: "App Check verification failed." };
  }
}

/**
 * Trusted backend endpoint to atomically validate and redeem an 8-character single-use
 * CHILD_DEVICE invitation with committed server-side rate limiting across UID, hashed IP,
 * and persistent installation ID.
 */
export const redeemChildInvitation = onRequest(
  functionOptions,
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed." });
      return;
    }

    const appCheckResult = await verifyAppCheck(req);
    if (!appCheckResult.ok) {
      res.status(401).json({ error: appCheckResult.error });
      return;
    }

    const decoded = await verifyBearerToken(req.headers.authorization);
    if (!decoded) {
      res.status(401).json({ error: "Authentication required." });
      return;
    }

    try {
      const result = await redeemChildInvitationCore(deps, {
        deviceUid: decoded.uid,
        signInProvider: decoded.firebase?.sign_in_provider,
        rawInviteCode: req.body?.inviteCode,
        rawDeviceNickname: req.body?.deviceNickname,
        rawInstallId: req.body?.installId,
        clientIp: extractClientIp(req),
      });

      if (!result.ok) {
        res.status(result.status).json({
          ok: false,
          code: result.code,
          error: result.error,
          attemptsRemaining: result.attemptsRemaining,
        });
        return;
      }

      res.status(200).json({
        ok: true,
        familyId: result.familyId,
        childProfileId: result.childProfileId,
        childName: result.childName,
        claimsApplied: result.claimsApplied ?? true,
        ...(result.warning ? { warning: result.warning } : {}),
      });
    } catch {
      res.status(500).json({ error: "Unable to complete device pairing right now." });
    }
  }
);

/**
 * Trusted backend endpoint allowing an authorized caregiver to remotely revoke a paired
 * child device atomically (all reads before writes), clear its custom claims, and revoke
 * its Firebase Auth refresh tokens. Never deletes child profile or behavior history.
 */
export const revokeChildDevice = onRequest(
  functionOptions,
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed." });
      return;
    }

    const appCheckResult = await verifyAppCheck(req);
    if (!appCheckResult.ok) {
      res.status(401).json({ error: appCheckResult.error });
      return;
    }

    const decoded = await verifyBearerToken(req.headers.authorization);
    if (!decoded || decoded.firebase?.sign_in_provider === "anonymous") {
      res.status(401).json({ error: "Authorized caregiver authentication required." });
      return;
    }

    try {
      const result = await revokeChildDeviceCore(deps, {
        callerUid: decoded.uid,
        callerSignInProvider: decoded.firebase?.sign_in_provider,
        rawFamilyId: req.body?.familyId,
        rawDeviceUid: req.body?.deviceUid,
      });

      if (!result.ok) {
        res.status(result.status).json({
          ok: false,
          code: result.code,
          error: result.error,
        });
        return;
      }

      res.status(200).json({
        ok: true,
        status: "REVOKED",
        firestoreRevoked: result.firestoreRevoked ?? true,
        authRevoked: result.authRevoked ?? true,
        alreadyRevoked: result.alreadyRevoked ?? false,
        ...(result.warning ? { warning: result.warning } : {}),
      });
    } catch {
      res.status(500).json({ error: "Unable to revoke child device right now." });
    }
  }
);
