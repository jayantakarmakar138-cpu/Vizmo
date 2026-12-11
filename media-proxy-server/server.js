"use strict";

const crypto = require("node:crypto");
const express = require("express");
const helmet = require("helmet");
const admin = require("firebase-admin");

const PORT = Number(process.env.PORT || 8080);
const MASTER_ADMIN_EMAIL = (process.env.MASTER_ADMIN_EMAIL || "karmakarsonali769@gmail.com").trim().toLowerCase();

const BUNNY_STREAM_LIBRARY_ID = (process.env.BUNNY_STREAM_LIBRARY_ID || "").trim();
const BUNNY_STREAM_API_KEY = (process.env.BUNNY_STREAM_API_KEY || "").trim();
const BUNNY_STREAM_CDN_HOSTNAME = (process.env.BUNNY_STREAM_CDN_HOSTNAME || "").trim()
  .replace(/^https?:\/\//i, "")
  .replace(/\/+$/, "");

const BUNNY_STORAGE_ZONE = (process.env.BUNNY_STORAGE_ZONE || "").trim();
const BUNNY_STORAGE_API_KEY = (process.env.BUNNY_STORAGE_API_KEY || "").trim();
const BUNNY_STORAGE_HOST = (process.env.BUNNY_STORAGE_HOST || "storage.bunnycdn.com").trim();
const BUNNY_STORAGE_CDN_URL = (process.env.BUNNY_STORAGE_CDN_URL || "").trim().replace(/\/+$/, "");

const CLOUDFLARE_STREAM_ACCOUNT_ID = (process.env.CLOUDFLARE_STREAM_ACCOUNT_ID || "").trim();
const CLOUDFLARE_STREAM_API_TOKEN = (process.env.CLOUDFLARE_STREAM_API_TOKEN || "").trim();

const RAZORPAY_KEY_SECRET = (process.env.RAZORPAY_KEY_SECRET || "").trim();

const MAX_VIDEO_BYTES = 500 * 1024 * 1024;
const MAX_IMAGE_BYTES = 10 * 1024 * 1024;
const ALLOWED_IMAGE_MIME_TYPES = new Set(["image/jpeg", "image/jpg", "image/png", "image/webp"]);
const ALLOWED_STORAGE_ROOTS = new Set([
  "community_posts",
  "live_replays",
  "thumbnails",
  "avatars",
  "banners",
  "users",
]);
const GUID_REGEX = /^[0-9a-fA-F-]{32,40}$/;

function initFirebaseAdmin() {
  if (admin.apps.length > 0) return;
  const serviceAccountJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (serviceAccountJson && serviceAccountJson.trim().startsWith("{")) {
    const parsed = JSON.parse(serviceAccountJson);
    admin.initializeApp({
      credential: admin.credential.cert(parsed),
      projectId: parsed.project_id || process.env.FIREBASE_PROJECT_ID || "vizmo-fa12f",
    });
  } else {
    admin.initializeApp({
      projectId: process.env.FIREBASE_PROJECT_ID || "vizmo-fa12f",
    });
  }
}

initFirebaseAdmin();
const db = admin.firestore();

const app = express();
app.disable("x-powered-by");
app.use(helmet());

// Sliding-window in-memory rate limiter per UID + route group
const rateBuckets = new Map();
function createRateLimiter(bucketName, maxRequests, windowMs) {
  return (req, res, next) => {
    const uid = req.authUser?.uid || req.ip || "anon";
    const key = `${bucketName}:${uid}`;
    const now = Date.now();
    const list = (rateBuckets.get(key) || []).filter((ts) => now - ts < windowMs);
    if (list.length >= maxRequests) {
      return res.status(429).json({ error: "Rate limit exceeded. Please try again shortly." });
    }
    list.push(now);
    rateBuckets.set(key, list);
    return next();
  };
}

async function isMasterAdminUser(decodedToken) {
  if (!decodedToken) return false;
  if (decodedToken.admin === true || decodedToken.role === "master_admin") return true;
  if (
    decodedToken.email_verified === true &&
    typeof decodedToken.email === "string" &&
    decodedToken.email.trim().toLowerCase() === MASTER_ADMIN_EMAIL
  ) {
    return true;
  }
  try {
    const doc = await db.collection("admin_users").doc(decodedToken.uid).get();
    return doc.exists;
  } catch {
    return false;
  }
}

async function requireFirebaseAuth(req, res, next) {
  const authHeader = req.get("authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return res.status(401).json({ error: "Missing Firebase Authorization Bearer token." });
  }
  const idToken = authHeader.slice("Bearer ".length).trim();
  if (!idToken) {
    return res.status(401).json({ error: "Empty Firebase ID token." });
  }
  try {
    const decoded = await admin.auth().verifyIdToken(idToken, true);
    req.authUser = decoded;
    req.isMasterAdmin = await isMasterAdminUser(decoded);
    return next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired Firebase ID token." });
  }
}

function sanitizeIdSegment(raw) {
  return String(raw || "").replace(/[^a-zA-Z0-9_-]/g, "_");
}

function sanitizeStoragePath(rawPath) {
  const normalized = String(rawPath || "")
    .trim()
    .replace(/\\/g, "/")
    .split("/")
    .filter((seg) => seg.length > 0 && seg !== "." && seg !== "..");
  if (normalized.length < 2 || normalized.length > 5) return null;
  if (!ALLOWED_STORAGE_ROOTS.has(normalized[0])) return null;
  for (const seg of normalized) {
    if (!/^[a-zA-Z0-9._-]{1,120}$/.test(seg)) return null;
  }
  return normalized.join("/");
}

function userOwnsStoragePath(cleanPath, uid, isMasterAdmin) {
  if (isMasterAdmin) return true;
  const parts = cleanPath.split("/");
  const cleanUid = sanitizeIdSegment(uid);
  return parts.length >= 2 && (parts[1] === uid || parts[1] === cleanUid);
}

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    service: "vizmo-media-proxy",
    providers: {
      bunnyStream: Boolean(BUNNY_STREAM_LIBRARY_ID && BUNNY_STREAM_API_KEY && BUNNY_STREAM_CDN_HOSTNAME),
      bunnyStorage: Boolean(BUNNY_STORAGE_ZONE && BUNNY_STORAGE_API_KEY && BUNNY_STORAGE_CDN_URL),
      cloudflareLive: Boolean(CLOUDFLARE_STREAM_ACCOUNT_ID && CLOUDFLARE_STREAM_API_TOKEN),
      razorpayVerify: Boolean(RAZORPAY_KEY_SECRET),
    },
  });
});

// 1. Bunny Stream Video Upload (matches VizmoMediaCdnManager.uploadVideoToBunnyStream)
app.post(
  "/api/media/bunny-stream/upload",
  requireFirebaseAuth,
  createRateLimiter("bunny_video_upload", 10, 10 * 60 * 1000),
  async (req, res) => {
    if (!BUNNY_STREAM_LIBRARY_ID || !BUNNY_STREAM_API_KEY || !BUNNY_STREAM_CDN_HOSTNAME) {
      return res.status(503).json({ error: "Bunny Stream is not configured on server." });
    }
    const contentLength = Number(req.get("content-length") || 0);
    if (!Number.isFinite(contentLength) || contentLength <= 0 || contentLength > MAX_VIDEO_BYTES) {
      return res.status(400).json({ error: "Video file size must be between 1 byte and 500 MB." });
    }
    const title = String(req.query.title || "Vizmo Video")
      .replace(/[\r\n\t]/g, " ")
      .trim()
      .slice(0, 120) || "Vizmo Video";

    try {
      const createResp = await fetch(
        `https://video.bunnycdn.com/library/${encodeURIComponent(BUNNY_STREAM_LIBRARY_ID)}/videos`,
        {
          method: "POST",
          headers: {
            AccessKey: BUNNY_STREAM_API_KEY,
            "Content-Type": "application/json",
            Accept: "application/json",
          },
          body: JSON.stringify({ title }),
        }
      );
      if (!createResp.ok) {
        return res.status(502).json({ error: "Failed to initialize video on Bunny Stream." });
      }
      const created = await createResp.json();
      const videoGuid = String(created.guid || "").trim();
      if (!GUID_REGEX.test(videoGuid)) {
        return res.status(502).json({ error: "Invalid video identifier returned by CDN." });
      }

      const uploadResp = await fetch(
        `https://video.bunnycdn.com/library/${encodeURIComponent(BUNNY_STREAM_LIBRARY_ID)}/videos/${encodeURIComponent(videoGuid)}`,
        {
          method: "PUT",
          headers: {
            AccessKey: BUNNY_STREAM_API_KEY,
            "Content-Type": "application/octet-stream",
            "Content-Length": String(contentLength),
          },
          body: req,
          duplex: "half",
        }
      );
      if (!uploadResp.ok) {
        return res.status(502).json({ error: "Failed to upload video stream to Bunny Stream." });
      }

      // Record server-side asset ownership so only owner or Master Admin can delete later
      await db.collection("media_assets").doc(videoGuid).set({
        videoGuid,
        ownerUid: req.authUser.uid,
        provider: "bunny_stream",
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      return res.status(200).json({
        videoGuid,
        hlsPlaylistUrl: `https://${BUNNY_STREAM_CDN_HOSTNAME}/${videoGuid}/playlist.m3u8`,
        mp4FallbackUrl: `https://${BUNNY_STREAM_CDN_HOSTNAME}/${videoGuid}/play_720p.mp4`,
        thumbnailUrl: `https://${BUNNY_STREAM_CDN_HOSTNAME}/${videoGuid}/thumbnail.jpg`,
      });
    } catch {
      return res.status(500).json({ error: "Internal media upload error." });
    }
  }
);

// 2. Bunny Stream Video Delete (Owner or Master Admin only)
app.delete(
  "/api/media/bunny-stream/delete",
  requireFirebaseAuth,
  createRateLimiter("bunny_video_delete", 20, 10 * 60 * 1000),
  async (req, res) => {
    if (!BUNNY_STREAM_LIBRARY_ID || !BUNNY_STREAM_API_KEY) {
      return res.status(503).json({ error: "Bunny Stream is not configured on server." });
    }
    const guid = String(req.query.guid || "").trim();
    if (!GUID_REGEX.test(guid)) {
      return res.status(400).json({ error: "Invalid video GUID." });
    }
    try {
      if (!req.isMasterAdmin) {
        const assetDoc = await db.collection("media_assets").doc(guid).get();
        if (!assetDoc.exists || assetDoc.data()?.ownerUid !== req.authUser.uid) {
          return res.status(403).json({ error: "Not authorized to delete this video." });
        }
      }
      const delResp = await fetch(
        `https://video.bunnycdn.com/library/${encodeURIComponent(BUNNY_STREAM_LIBRARY_ID)}/videos/${encodeURIComponent(guid)}`,
        {
          method: "DELETE",
          headers: { AccessKey: BUNNY_STREAM_API_KEY },
        }
      );
      if (!delResp.ok && delResp.status !== 404) {
        return res.status(502).json({ error: "Failed to delete video on Bunny Stream." });
      }
      await db.collection("media_assets").doc(guid).delete().catch(() => {});
      return res.status(200).json({ deleted: true, videoGuid: guid });
    } catch {
      return res.status(500).json({ error: "Internal media delete error." });
    }
  }
);

// 3. Bunny Edge Storage Image Upload (matches VizmoMediaCdnManager.uploadImageToBunnyStorage)
app.post(
  "/api/media/bunny-storage/upload",
  requireFirebaseAuth,
  createRateLimiter("bunny_image_upload", 30, 10 * 60 * 1000),
  express.raw({ type: "*/*", limit: MAX_IMAGE_BYTES }),
  async (req, res) => {
    if (!BUNNY_STORAGE_ZONE || !BUNNY_STORAGE_API_KEY || !BUNNY_STORAGE_CDN_URL) {
      return res.status(503).json({ error: "Bunny Storage is not configured on server." });
    }
    const cleanPath = sanitizeStoragePath(req.query.path);
    if (!cleanPath || !userOwnsStoragePath(cleanPath, req.authUser.uid, req.isMasterAdmin)) {
      return res.status(403).json({ error: "Invalid or unauthorized storage path." });
    }
    const rawContentType = String(req.get("content-type") || "image/jpeg").split(";")[0].trim().toLowerCase();
    if (!ALLOWED_IMAGE_MIME_TYPES.has(rawContentType)) {
      return res.status(400).json({ error: "Unsupported image content type." });
    }
    if (!Buffer.isBuffer(req.body) || req.body.length === 0 || req.body.length > MAX_IMAGE_BYTES) {
      return res.status(400).json({ error: "Image payload must be between 1 byte and 10 MB." });
    }
    try {
      const targetUrl = `https://${BUNNY_STORAGE_HOST}/${encodeURIComponent(BUNNY_STORAGE_ZONE)}/${cleanPath}`;
      const putResp = await fetch(targetUrl, {
        method: "PUT",
        headers: {
          AccessKey: BUNNY_STORAGE_API_KEY,
          "Content-Type": rawContentType,
        },
        body: req.body,
      });
      if (!putResp.ok) {
        return res.status(502).json({ error: "Failed to upload image to Bunny Storage." });
      }
      const cdnBase = /^https?:\/\//i.test(BUNNY_STORAGE_CDN_URL)
        ? BUNNY_STORAGE_CDN_URL
        : `https://${BUNNY_STORAGE_CDN_URL}`;
      return res.status(200).json({
        publicCdnUrl: `${cdnBase}/${cleanPath}`,
        remotePath: cleanPath,
      });
    } catch {
      return res.status(500).json({ error: "Internal storage upload error." });
    }
  }
);

// 4. Bunny Edge Storage Image Delete (Owner or Master Admin only)
app.delete(
  "/api/media/bunny-storage/delete",
  requireFirebaseAuth,
  createRateLimiter("bunny_image_delete", 30, 10 * 60 * 1000),
  async (req, res) => {
    if (!BUNNY_STORAGE_ZONE || !BUNNY_STORAGE_API_KEY) {
      return res.status(503).json({ error: "Bunny Storage is not configured on server." });
    }
    const cleanPath = sanitizeStoragePath(req.query.path);
    if (!cleanPath || !userOwnsStoragePath(cleanPath, req.authUser.uid, req.isMasterAdmin)) {
      return res.status(403).json({ error: "Invalid or unauthorized storage path." });
    }
    try {
      const targetUrl = `https://${BUNNY_STORAGE_HOST}/${encodeURIComponent(BUNNY_STORAGE_ZONE)}/${cleanPath}`;
      const delResp = await fetch(targetUrl, {
        method: "DELETE",
        headers: { AccessKey: BUNNY_STORAGE_API_KEY },
      });
      if (!delResp.ok && delResp.status !== 404) {
        return res.status(502).json({ error: "Failed to delete file on Bunny Storage." });
      }
      return res.status(200).json({ deleted: true, remotePath: cleanPath });
    } catch {
      return res.status(500).json({ error: "Internal storage delete error." });
    }
  }
);

// 5. Cloudflare Stream Live Input Creation (matches VizmoMediaCdnManager.createCloudflareLiveInput)
app.post(
  "/api/media/cloudflare-live/create",
  requireFirebaseAuth,
  createRateLimiter("cloudflare_live_create", 5, 10 * 60 * 1000),
  express.json({ limit: "32kb" }),
  async (req, res) => {
    if (!CLOUDFLARE_STREAM_ACCOUNT_ID || !CLOUDFLARE_STREAM_API_TOKEN) {
      return res.status(503).json({ error: "Cloudflare Stream Live is not configured on server." });
    }
    const title = String(req.body?.title || "Vizmo Live").trim().slice(0, 120) || "Vizmo Live";
    const requestedCreatorId = String(req.body?.creatorId || req.authUser.uid).trim();
    if (!req.isMasterAdmin && requestedCreatorId !== req.authUser.uid) {
      return res.status(403).json({ error: "Cannot create a live stream for another creator." });
    }
    try {
      const cfResp = await fetch(
        `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(CLOUDFLARE_STREAM_ACCOUNT_ID)}/stream/live_inputs`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${CLOUDFLARE_STREAM_API_TOKEN}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            meta: { name: title, creatorId: req.authUser.uid },
            recording: { mode: "automatic", timeoutSeconds: 60 },
          }),
        }
      );
      if (!cfResp.ok) {
        return res.status(502).json({ error: "Failed to provision Cloudflare live input." });
      }
      const payload = await cfResp.json();
      const result = payload?.result || {};
      const liveInputUid = String(result.uid || "").trim();
      if (!liveInputUid) {
        return res.status(502).json({ error: "Invalid Cloudflare live response." });
      }
      return res.status(200).json({
        liveInputUid,
        rtmpsIngestUrl: String(result.rtmps?.url || "").trim(),
        streamKey: String(result.rtmps?.streamKey || "").trim(),
        hlsPlaybackUrl: `https://videodelivery.net/${liveInputUid}/manifest/video.m3u8`,
      });
    } catch {
      return res.status(500).json({ error: "Internal live input error." });
    }
  }
);

// 6. Server-Side Razorpay Payment Signature Verification (keeps RAZORPAY_KEY_SECRET strictly on server)
app.post(
  "/api/payments/razorpay/verify",
  requireFirebaseAuth,
  createRateLimiter("razorpay_verify", 20, 5 * 60 * 1000),
  express.json({ limit: "16kb" }),
  (req, res) => {
    if (!RAZORPAY_KEY_SECRET) {
      return res.status(503).json({ error: "Razorpay verification is not configured on server." });
    }
    const orderId = String(req.body?.orderId || "").trim();
    const paymentId = String(req.body?.paymentId || "").trim();
    const signature = String(req.body?.signature || "").trim();
    if (!orderId || !paymentId || !/^[a-fA-F0-9]{64}$/.test(signature)) {
      return res.status(400).json({ verified: false, error: "Invalid payment verification payload." });
    }
    const expected = crypto
      .createHmac("sha256", RAZORPAY_KEY_SECRET)
      .update(`${orderId}|${paymentId}`)
      .digest("hex");
    const isMatch = crypto.timingSafeEqual(Buffer.from(expected, "hex"), Buffer.from(signature, "hex"));
    if (!isMatch) {
      return res.status(400).json({ verified: false, error: "Payment signature mismatch." });
    }
    return res.status(200).json({ verified: true, orderId, paymentId, uid: req.authUser.uid });
  }
);

app.listen(PORT, "0.0.0.0", () => {
  console.log(`Vizmo secure media proxy listening on 0.0.0.0:${PORT}`);
});
