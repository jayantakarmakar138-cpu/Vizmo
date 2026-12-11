const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_viewer_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatorPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Sonali Studio",
    handle: "@sonali_vizmo",
    avatarInitials: "SS",
    avatarColorHex: 0xFFFF6600,
    subscriberCount: 0,
    totalViews: 0,
    shortsViews: 0,
    watchHours: 0.0,
    shortsMonetized: false,
    longFormatMonetized: false,
    publicCreator: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validVideoPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    creatorId: uid,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    creatorAvatarColorHex: 0xFFFF6600,
    title: "Vizmo Creator Session",
    description: "Long-format streaming tutorial",
    videoUrl: "https://www.youtube.com/watch?v=M7lc1UVf-VE",
    fallbackStreamUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    youtubeVideoId: "M7lc1UVf-VE",
    formatType: "LONG_FORMAT",
    category: "TECH",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "08:15",
    liveStream: false,
    keywords: ["tech", "vizmo"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write users or videos", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("publicCreator", "==", true).get());
  await assertFails(unauthDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("videos").doc("vid_1").set(validVideoPayload(ALICE_UID))
  );
});

test("Creator profile rejects spoofed monetization status and restricts eligibility approval to Master Admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();

  // Reject spoofing monetization flags or non-zero initial metrics on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        subscriberCount: 120,
        shortsMonetized: true,
      })
    )
  );

  // Valid creation starting at 0 counters succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID))
  );

  // Creator CANNOT self-inflate subscriberCount or self-enable monetization flags
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriberCount: 520,
      shortsViews: 120000,
      watchHours: 2150.5,
      shortsMonetized: true,
      longFormatMonetized: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriberCount: 1020,
      shortsViews: 120000,
      watchHours: 2150.5,
      shortsMonetized: true,
      longFormatMonetized: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Master Admin CAN update verified monetization thresholds & flags
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).update({
      subscriberCount: 1020,
      shortsViews: 120000,
      watchHours: 2150.5,
      shortsMonetized: true,
      longFormatMonetized: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner library subcollection is strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("library").doc("state").set({
      userId: ALICE_UID,
      subscribedChannelIds: ["ch_lofi_girl"],
      likedVideoIds: [],
      dislikedVideoIds: [],
      watchLaterIds: ["yt_LXb3EKWsInQ"],
      likedShortIds: [],
      historyVideoIds: ["yt_4xDzrJKXOOY"],
      categoryInterests: { COMEDY: 18, MUSIC: 25, SHORTS: 12 },
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("library").doc("state").update({
      categoryInterests: { COMEDY: 24, MUSIC: 30, DEVOTIONAL: 15, VLOGS: 10, SHORTS: 16 },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Oversized categoryInterests map (> 20 entries) or wrong type must fail
  const oversizedInterests = {};
  for (let i = 0; i < 21; i++) oversizedInterests[`CAT_${i}`] = i + 1;
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("library").doc("state").update({
      categoryInterests: oversizedInterests,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("library").doc("state").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("library").doc("state").update({
      categoryInterests: { COMEDY: 99 },
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Videos queries must align with PUBLIC or owner filter and public view increments stay bounded", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_long_1").set(validVideoPayload(ALICE_UID))
  );

  // Aligned queries succeed
  await assertSucceeds(aliceDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("videos").where("userId", "==", ALICE_UID).get());

  // Unfiltered list fails
  await assertFails(bobDb.collection("videos").get());

  // Valid +1 view increment by viewer succeeds; arbitrary tampering fails
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_long_1").update({
      viewCount: 1,
      watchSeconds: 30,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_long_1").update({
      viewCount: 999999,
      watchSeconds: 30,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_long_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Original direct creator uploads allow category, location, and tags while rejecting external YouTube IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const originalUploadPayload = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    creatorAvatarColorHex: 0xFFFF6600,
    title: "Kolkata Street Food Vlog",
    description: "Shot on phone in 4K",
    videoUrl: "content://media/picker/0/com.android.providers.media.photopicker/media/100042",
    fallbackStreamUrl: "content://media/picker/0/com.android.providers.media.photopicker/media/100042",
    thumbnailUrl: "content://media/picker/0/com.android.providers.media.photopicker/media/100042",
    formatType: "LONG_FORMAT",
    category: "VLOGS",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "04:12",
    liveStream: false,
    subtitleBadge: "ORIGINAL",
    location: "Kolkata, India",
    uploadCategory: "Vlogs & Daily Life",
    originalFileName: "kolkata_vlog_4k.mp4",
    originalUpload: true,
    keywords: ["vlogs", "kolkata", "street food", "daily life"],
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_original_1").set(originalUploadPayload)
  );

  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_original_1").update({
      location: "Howrah Bridge, Kolkata",
      keywords: ["vlogs", "kolkata", "howrah", "travel"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject originalUpload containing a YouTube embed loophole
  await assertFails(
    aliceDb.collection("videos").doc("vid_original_bad").set({
      ...originalUploadPayload,
      youtubeVideoId: "M7lc1UVf-VE",
    })
  );
});

test("Real-time videoEngagement, comments, and channelStats enforce bounded increments and authorship", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").get());

  // Initialize engagement doc
  await assertSucceeds(
    aliceDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").set({
      videoId: "yt_4xDzrJKXOOY",
      likesCount: 100,
      dislikesCount: 2,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Viewer Bob can atomically +1 like or switch like->dislike (-1/+1)
  await assertSucceeds(
    bobDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").update({
      likesCount: 101,
      dislikesCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampering likesCount by +500 must fail
  await assertFails(
    bobDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").update({
      likesCount: 601,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Posting a comment under own uid succeeds; spoofing another uid fails
  await assertSucceeds(
    bobDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").collection("comments").doc("c_bob_1").set({
      commentId: "c_bob_1",
      videoId: "yt_4xDzrJKXOOY",
      userId: BOB_UID,
      authorName: "Bob Viewer",
      authorInitials: "BV",
      authorColorHex: 0xFFFF6600,
      text: "Great stream!",
      likesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").collection("comments").doc("c_spoof").set({
      commentId: "c_spoof",
      videoId: "yt_4xDzrJKXOOY",
      userId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "A",
      authorColorHex: 0xFFFF6600,
      text: "Spoofed",
      likesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot delete Bob's comment; Bob can delete his own
  await assertFails(
    aliceDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").collection("comments").doc("c_bob_1").delete()
  );
  await assertSucceeds(
    bobDb.collection("videoEngagement").doc("yt_4xDzrJKXOOY").collection("comments").doc("c_bob_1").delete()
  );

  // ChannelStats bounded +1/-1 subscriber update
  await assertSucceeds(
    aliceDb.collection("channelStats").doc("ch_lofi_girl").set({
      channelId: "ch_lofi_girl",
      subscriberCount: 14800000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("channelStats").doc("ch_lofi_girl").update({
      subscriberCount: 14800001,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("channelStats").doc("ch_lofi_girl").update({
      subscriberCount: 99999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Revenue ledger enforces 70/30 Shorts, 65/35 Long-format, 0/100 Pre-Monetization and Master-Admin payout lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Master Admin seeds Alice as Shorts-monetized creator (500+ subs + 100k+ views)
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        subscriberCount: 510,
        totalViews: 12450,
        shortsViews: 105000,
        watchHours: 400.0,
        shortsMonetized: true,
        longFormatMonetized: false,
        creatorBalanceUsd: 12.5,
        lifetimeCreatorEarningsUsd: 12.5,
        totalPaidOutUsd: 0.0,
        adSenseProfileStatus: "LINKED_GOOGLE_PROFILE",
        payoutThresholdUsd: 50.0,
      })
    )
  );

  // Valid 70/30 Shorts creator partner revenue ledger entry
  await assertSucceeds(
    bobDb.collection("revenueLedger").doc("rev_shorts_70_30").set({
      entryId: "rev_shorts_70_30",
      videoId: "vid_short_1",
      creatorId: ALICE_UID,
      viewerUserId: BOB_UID,
      formatType: "SHORTS",
      beneficiary: "CREATOR_PARTNER",
      creatorSharePercent: 70,
      platformSharePercent: 30,
      grossRevenueUsd: 0.01,
      creatorRevenueUsd: 0.007,
      platformRevenueUsd: 0.003,
      adUnitType: "BANNER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid 65/35 Long-format creator partner revenue ledger entry
  await assertSucceeds(
    bobDb.collection("revenueLedger").doc("rev_long_65_35").set({
      entryId: "rev_long_65_35",
      videoId: "vid_long_1",
      creatorId: ALICE_UID,
      viewerUserId: BOB_UID,
      formatType: "LONG_FORMAT",
      beneficiary: "CREATOR_PARTNER",
      creatorSharePercent: 65,
      platformSharePercent: 35,
      grossRevenueUsd: 0.02,
      creatorRevenueUsd: 0.013,
      platformRevenueUsd: 0.007,
      adUnitType: "INTERSTITIAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid 100% pre-monetization platform AdMob entry (hosting & ops)
  await assertSucceeds(
    bobDb.collection("revenueLedger").doc("rev_pre_platform_100").set({
      entryId: "rev_pre_platform_100",
      videoId: "vid_long_pending",
      creatorId: ALICE_UID,
      viewerUserId: BOB_UID,
      formatType: "LONG_FORMAT",
      beneficiary: "PLATFORM_ADMOB",
      creatorSharePercent: 0,
      platformSharePercent: 100,
      grossRevenueUsd: 0.01,
      creatorRevenueUsd: 0.0,
      platformRevenueUsd: 0.01,
      adUnitType: "BANNER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject wrong split ratio (e.g., 65/35 on Shorts or non-zero creator on PLATFORM_ADMOB)
  await assertFails(
    bobDb.collection("revenueLedger").doc("rev_bad_shorts_split").set({
      entryId: "rev_bad_shorts_split",
      videoId: "vid_short_1",
      creatorId: ALICE_UID,
      viewerUserId: BOB_UID,
      formatType: "SHORTS",
      beneficiary: "CREATOR_PARTNER",
      creatorSharePercent: 65,
      platformSharePercent: 35,
      grossRevenueUsd: 0.01,
      creatorRevenueUsd: 0.0065,
      platformRevenueUsd: 0.0035,
      adUnitType: "BANNER",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("revenueLedger").doc("rev_bad_pre_split").set({
      entryId: "rev_bad_pre_split",
      videoId: "vid_long_pending",
      creatorId: ALICE_UID,
      viewerUserId: BOB_UID,
      formatType: "LONG_FORMAT",
      beneficiary: "PLATFORM_ADMOB",
      creatorSharePercent: 65,
      platformSharePercent: 35,
      grossRevenueUsd: 0.01,
      creatorRevenueUsd: 0.0065,
      platformRevenueUsd: 0.0035,
      adUnitType: "BANNER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bounded viewer +1 view increment on Alice's public creator profile succeeds; balance tampering by viewer fails
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).update({
      totalViews: 12451,
      shortsViews: 105001,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      totalViews: 12452,
      creatorBalanceUsd: 999.0,
      lifetimeCreatorEarningsUsd: 999.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular creator CANNOT create fake payout records directly; Master Admin CAN record >= $50 payouts
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payouts").doc("pay_small").set({
      payoutId: "pay_small",
      userId: ALICE_UID,
      amountUsd: 49.99,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@gmail.com",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payouts").doc("pay_spoof_50").set({
      payoutId: "pay_spoof_50",
      userId: ALICE_UID,
      amountUsd: 52.40,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@gmail.com",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).collection("payouts").doc("pay_auto_50").set({
      payoutId: "pay_auto_50",
      userId: ALICE_UID,
      amountUsd: 52.40,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@gmail.com",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Creator profile customization supports bio, avatarPhotoUri, and coverPhotoUri for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        bio: "Filming indie acoustic covers & studio logs from Kolkata.",
        avatarPhotoUri: "file:///data/user/0/com.aistudio.vizmo.qxrktm/files/profile_media/avatar.jpg",
        coverPhotoUri: "file:///data/user/0/com.aistudio.vizmo.qxrktm/files/profile_media/cover.jpg",
      })
    )
  );

  // Owner updates profile bio and cover photo
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Sonali Acoustic Studio",
      handle: "@sonali_acoustic",
      avatarInitials: "SA",
      bio: "New weekly acoustic vlogs & live studio sessions every Friday.",
      coverPhotoUri: "file:///data/user/0/com.aistudio.vizmo.qxrktm/files/profile_media/cover_v2.jpg",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-owner cannot overwrite creator bio or cover photo
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bio: "Defaced bio",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bio exceeding 500 chars fails validation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "x".repeat(501),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("FCM device tokens, real-time notifications, and follower links enforce ownership and actor identity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob registers his FCM device token; Alice cannot read or overwrite Bob's device
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("devices").doc("fcm_bob_1").set({
      deviceId: "fcm_bob_1",
      userId: BOB_UID,
      fcmToken: "fcm_token_example_1234567890",
      platform: "ANDROID",
      pushEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("devices").doc("fcm_bob_1").get()
  );

  // Bob follows Alice via creatorFollowerLinks; Bob and Alice can query aligned links
  const linkId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    bobDb.collection("creatorFollowerLinks").doc(linkId).set({
      linkId,
      creatorId: ALICE_UID,
      followerUserId: BOB_UID,
      followerName: "Bob Viewer",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("creatorFollowerLinks").where("creatorId", "==", ALICE_UID).get()
  );
  await assertFails(
    aliceDb.collection("creatorFollowerLinks").doc(linkId).delete()
  );

  // Creator Alice fans out an UPLOAD alert to follower Bob; Bob receives it and marks read
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("notif_upload_1").set({
      notificationId: "notif_upload_1",
      recipientUserId: BOB_UID,
      actorUserId: ALICE_UID,
      actorName: "Sonali Studio",
      actorColorHex: 0xFFFF6600,
      type: "UPLOAD",
      title: "New video from Sonali Studio",
      message: "Kolkata Acoustic Night just premiered on Vizmo",
      videoId: "vid_original_1",
      channelId: ALICE_UID,
      unread: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot read Bob's private notifications inbox
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );

  // Bob reads his notifications and marks notif_upload_1 read
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("notif_upload_1").update({
      unread: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed actorUserId on notification create must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_spoof").set({
      notificationId: "notif_spoof",
      recipientUserId: ALICE_UID,
      actorUserId: ALICE_UID,
      actorName: "Fake",
      actorColorHex: 0xFFFF6600,
      type: "LIKE",
      title: "Spoofed",
      message: "Spoofed actor",
      unread: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Top-level creators collection enforces owner writes, public discovery, and bounded viewer increments", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const creatorDoc = {
    creatorId: ALICE_UID,
    userId: ALICE_UID,
    displayName: "Sonali Studio",
    handle: "@sonali_vizmo",
    avatarInitials: "SS",
    avatarColorHex: 0xFFFF6600,
    subscriberCount: 0,
    totalViews: 0,
    shortsViews: 0,
    watchHours: 0.0,
    shortsMonetized: false,
    longFormatMonetized: false,
    publicCreator: true,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("creators").doc(ALICE_UID).set(creatorDoc));
  await assertSucceeds(aliceDb.collection("creators").doc(ALICE_UID).set(creatorDoc));
  await assertSucceeds(bobDb.collection("creators").where("publicCreator", "==", true).get());
  await assertFails(bobDb.collection("creators").get());

  // Bounded +1 subscriber update by viewer succeeds
  await assertSucceeds(
    bobDb.collection("creators").doc(ALICE_UID).update({
      subscriberCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered displayName edit by non-owner fails
  await assertFails(
    bobDb.collection("creators").doc(ALICE_UID).update({
      displayName: "Hijacked Studio",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("ad_reports and revenue_ledger enforce immutable AdMob impression and split records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const ledgerEntry = {
    entryId: "rev_001",
    videoId: "vid_1",
    creatorId: ALICE_UID,
    viewerUserId: BOB_UID,
    formatType: "SHORTS",
    beneficiary: "CREATOR_PARTNER",
    creatorSharePercent: 70,
    platformSharePercent: 30,
    grossRevenueUsd: 0.02,
    creatorRevenueUsd: 0.014,
    platformRevenueUsd: 0.006,
    adUnitType: "INTERSTITIAL",
    createdAt: now,
    updatedAt: now,
  };

  const adReport = {
    reportId: "adr_001",
    adUnitId: "ca-app-pub-8812356484715598/8757815549",
    adFormat: "SHORTS_VERTICAL_INTERSTITIAL",
    surface: "SHORTS_VERTICAL_FEED",
    videoId: "vid_1",
    creatorId: ALICE_UID,
    viewerUserId: BOB_UID,
    formatType: "SHORTS",
    beneficiary: "CREATOR_PARTNER",
    grossRevenueUsd: 0.02,
    creatorRevenueUsd: 0.014,
    platformRevenueUsd: 0.006,
    impressionsCount: 1,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("revenue_ledger").doc("rev_001").set(ledgerEntry));
  await assertFails(unauthDb.collection("ad_reports").doc("adr_001").set(adReport));

  // Valid writes by signed-in viewer succeed
  await assertSucceeds(bobDb.collection("revenue_ledger").doc("rev_001").set(ledgerEntry));
  await assertSucceeds(bobDb.collection("ad_reports").doc("adr_001").set(adReport));

  // Creator Alice can query her own revenue_ledger and ad_reports
  await assertSucceeds(aliceDb.collection("revenue_ledger").where("creatorId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("ad_reports").where("creatorId", "==", ALICE_UID).get());

  // Unfiltered list or mutation/delete fails
  await assertFails(aliceDb.collection("ad_reports").get());
  await assertFails(bobDb.collection("ad_reports").doc("adr_001").delete());
  await assertFails(bobDb.collection("revenue_ledger").doc("rev_001").delete());

  // Tampered split percent (90/10) fails
  await assertFails(
    bobDb.collection("revenue_ledger").doc("rev_bad").set({
      ...ledgerEntry,
      entryId: "rev_bad",
      creatorSharePercent: 90,
      platformSharePercent: 10,
    })
  );
});

test("creator_earnings, payout_requests, and payout_transactions enforce owner read-only isolation and Master Admin write lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const earningsDoc = {
    creatorId: ALICE_UID,
    userId: ALICE_UID,
    balanceUsd: 52.5,
    lifetimeEarningsUsd: 52.5,
    shortsEarningsUsd: 30.0,
    longFormatEarningsUsd: 22.5,
    totalPaidOutUsd: 0.0,
    payoutThresholdUsd: 50.0,
    shortsMonetized: true,
    longFormatMonetized: true,
    adSenseProfileStatus: "ACTIVE_REVENUE_SPLIT",
    createdAt: now,
    updatedAt: now,
  };

  // Regular creator CANNOT forge non-zero balances; Master Admin CAN credit earnings
  await assertFails(aliceDb.collection("creator_earnings").doc(ALICE_UID).set(earningsDoc));
  await assertSucceeds(masterDb.collection("creator_earnings").doc(ALICE_UID).set(earningsDoc));
  await assertSucceeds(aliceDb.collection("creator_earnings").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("creator_earnings").doc(ALICE_UID).get());

  // Neither Bob nor Alice can directly tamper with creator_earnings; Master Admin CAN update
  await assertFails(
    bobDb.collection("creator_earnings").doc(ALICE_UID).update({
      balanceUsd: 500.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("creator_earnings").doc(ALICE_UID).update({
      balanceUsd: 500.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    masterDb.collection("creator_earnings").doc(ALICE_UID).update({
      balanceUsd: 52.52,
      lifetimeEarningsUsd: 52.52,
      shortsEarningsUsd: 30.02,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular creators CANNOT forge payout_requests or payout_transactions; Master Admin CAN
  await assertFails(
    aliceDb.collection("payout_requests").doc("preq_spoof").set({
      requestId: "preq_spoof",
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      amountUsd: 52.52,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@vizmo.app",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_requests").doc("preq_1").set({
      requestId: "preq_1",
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      amountUsd: 52.52,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@vizmo.app",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_transactions").doc("ptx_1").set({
      transactionId: "ptx_1",
      requestId: "preq_1",
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      amountUsd: 52.52,
      paymentMethod: "GOOGLE_ADSENSE_ADMOB",
      linkedEmail: "alice@vizmo.app",
      status: "AUTO_COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner read queries succeed; cross-user reads fail
  await assertSucceeds(aliceDb.collection("payout_requests").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("payout_transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("payout_requests").doc("preq_1").get());
  await assertFails(bobDb.collection("payout_transactions").doc("ptx_1").get());
});

test("Private payoutSettings, monetization_applications, Master admin approval/payouts, and milestone_gifts isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const validPayoutSettings = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    accountHolderName: "Sonali Karmakar",
    bankName: "State Bank of India",
    accountNumber: "123456789012",
    ifscCode: "SBIN0001234",
    panNumber: "ABCDE1234F",
    streetAddress: "14B Park Street, Sector 5",
    cityDistrict: "Kolkata",
    state: "West Bengal",
    pinCode: "700016",
    contactPhone: "9876543210",
    fullAddress: "14B Park Street, Sector 5, Kolkata, West Bengal - 700016",
    kycStatus: "PENDING",
    createdAt: now,
    updatedAt: now,
  };

  // Invalid IFSC or PAN fails validation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").set({
      ...validPayoutSettings,
      ifscCode: "BADIFSC123",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").set({
      ...validPayoutSettings,
      panNumber: "12345ABCDE",
    })
  );
  // Owner cannot self-approve KYC
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").set({
      ...validPayoutSettings,
      kycStatus: "APPROVED",
    })
  );

  // Valid payoutSettings create succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").set(validPayoutSettings)
  );
  // Another user Bob cannot read Alice's private bank/PAN settings; Master admin CAN read
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").get()
  );
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).collection("payoutSettings").doc("default").get()
  );

  const validApp = {
    applicationId: ALICE_UID,
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    creatorEmail: "alice@vizmo.app",
    subscriberCount: 540,
    totalViews: 125000,
    shortsViews: 125000,
    watchHours: 420.0,
    accountHolderName: "Sonali Karmakar",
    bankName: "State Bank of India",
    maskedAccountNumber: "XXXXXXXX9012",
    ifscCode: "SBIN0001234",
    panNumber: "ABCDE1234F",
    streetAddress: "14B Park Street, Sector 5",
    cityDistrict: "Kolkata",
    state: "West Bengal",
    pinCode: "700016",
    contactPhone: "9876543210",
    fullAddress: "14B Park Street, Sector 5, Kolkata, West Bengal - 700016",
    status: "PENDING",
    shortsSplitPercent: 70,
    longSplitPercent: 65,
    payoutThresholdUsd: 50.0,
    createdAt: now,
    updatedAt: now,
  };

  // Below 500 followers or 100K views fails
  await assertFails(
    aliceDb.collection("monetization_applications").doc(ALICE_UID).set({
      ...validApp,
      subscriberCount: 499,
    })
  );
  // Valid application succeeds
  await assertSucceeds(
    aliceDb.collection("monetization_applications").doc(ALICE_UID).set(validApp)
  );
  // Bob cannot read Alice's application; Alice cannot self-approve; Master admin CAN list & approve
  await assertFails(bobDb.collection("monetization_applications").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("monetization_applications").doc(ALICE_UID).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(masterDb.collection("monetization_applications").get());
  await assertSucceeds(
    masterDb.collection("monetization_applications").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewNotes: "Verified PAN & Bank details",
      reviewedBy: "karmakarsonali769@gmail.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Creators CANNOT forge payout_requests client-side; Master admin creates & marks PAID + writes payout_transaction
  const bankPayoutDoc = {
    requestId: "preq_bank_1",
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    amountUsd: 64.5,
    transferAmountUsd: 64.5,
    shortsSplitPercent: 70,
    longSplitPercent: 65,
    paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
    linkedEmail: "alice@vizmo.app",
    accountHolderName: "Sonali Karmakar",
    bankName: "State Bank of India",
    ifscCode: "SBIN0001234",
    maskedAccountNumber: "XXXXXXXX9012",
    panNumber: "ABCDE1234F",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("payout_requests").doc("preq_bank_1").set(bankPayoutDoc));
  await assertSucceeds(masterDb.collection("payout_requests").doc("preq_bank_1").set(bankPayoutDoc));
  await assertSucceeds(masterDb.collection("payout_requests").get());
  await assertSucceeds(
    masterDb.collection("payout_requests").doc("preq_bank_1").update({
      status: "PAID",
      transactionRef: "UTR20261120999",
      processedBy: "karmakarsonali769@gmail.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_transactions").doc("ptx_bank_1").set({
      transactionId: "ptx_bank_1",
      requestId: "preq_bank_1",
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      amountUsd: 64.5,
      transferAmountUsd: 64.5,
      paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
      linkedEmail: "alice@vizmo.app",
      status: "PAID",
      utrReference: "UTR20261120999",
      processedBy: "karmakarsonali769@gmail.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Secret milestone_gifts collection is strictly Master-Admin only (regular creators denied)
  await assertSucceeds(
    masterDb.collection("milestone_gifts").doc("gift_100k_alice").set({
      creatorId: ALICE_UID,
      milestoneTier: 100000,
      status: "READY_TO_DISPATCH",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("milestone_gifts").doc("gift_100k_alice").get());
  await assertFails(bobDb.collection("milestone_gifts").get());
});

test("Live cheers enforce sender identity, 70/30 creator share vs. platform commission, and immutability", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);

  const validCheer = {
    cheerId: "cheer_live_1",
    videoId: "live_stream_1",
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    senderUserId: BOB_UID,
    senderName: "Bob Viewer",
    senderColorHex: 0xFFFF6600,
    giftId: "SUPER_HEART",
    giftName: "Super Heart",
    giftEmoji: "💖",
    coinsAmount: 500,
    grossAmountUsd: 4.99,
    creatorSharePercent: 70,
    platformSharePercent: 30,
    creatorShareUsd: 3.493,
    platformCommissionUsd: 1.497,
    message: "Awesome live session!",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated reads/writes fail
  await assertFails(unauthDb.collection("live_cheers").doc("cheer_live_1").set(validCheer));
  await assertFails(unauthDb.collection("live_cheers").where("videoId", "==", "live_stream_1").get());

  // Spoofed senderUserId fails
  await assertFails(
    aliceDb.collection("live_cheers").doc("cheer_spoof").set({
      ...validCheer,
      cheerId: "cheer_spoof",
    })
  );

  // Tampered platform commission split (e.g. 90/10 instead of 70/30) fails
  await assertFails(
    bobDb.collection("live_cheers").doc("cheer_bad_split").set({
      ...validCheer,
      cheerId: "cheer_bad_split",
      creatorSharePercent: 90,
      platformSharePercent: 10,
      creatorShareUsd: 4.491,
      platformCommissionUsd: 0.499,
    })
  );

  // Valid cheer succeeds and can be read by viewers and host
  await assertSucceeds(bobDb.collection("live_cheers").doc("cheer_live_1").set(validCheer));
  await assertSucceeds(
    aliceDb.collection("live_cheers").where("videoId", "==", "live_stream_1").get()
  );

  // Immutable: updates and deletes fail
  await assertFails(
    bobDb.collection("live_cheers").doc("cheer_live_1").update({
      coinsAmount: 9999,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobDb.collection("live_cheers").doc("cheer_live_1").delete());
});

test("Channel memberships enforce member/creator isolation, tier validation, and 70/30 platform commission", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_other_3").firestore();
  const now = new Date(Date.now() - 1500);
  const membershipId = `${ALICE_UID}_${BOB_UID}`;

  const validMembership = {
    membershipId,
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    memberUserId: BOB_UID,
    memberName: "Bob Viewer",
    tierId: "SUPPORTER",
    tierName: "Supporter",
    monthlyPriceUsd: 1.99,
    creatorSharePercent: 70,
    platformSharePercent: 30,
    creatorShareUsd: 1.393,
    platformCommissionUsd: 0.597,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated denied
  await assertFails(unauthDb.collection("channel_memberships").doc(membershipId).set(validMembership));

  // Bad commission split denied
  await assertFails(
    bobDb.collection("channel_memberships").doc(membershipId).set({
      ...validMembership,
      creatorShareUsd: 1.99,
      platformCommissionUsd: 0.0,
    })
  );

  // Member joins successfully
  await assertSucceeds(bobDb.collection("channel_memberships").doc(membershipId).set(validMembership));

  // Both member and creator can query/read their membership; unrelated third user is denied
  await assertSucceeds(
    bobDb.collection("channel_memberships").where("memberUserId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("channel_memberships").where("creatorId", "==", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("channel_memberships").doc(membershipId).get());

  // Member can upgrade tier to VIP_BACKER with valid 70/30 split
  await assertSucceeds(
    bobDb.collection("channel_memberships").doc(membershipId).update({
      tierId: "VIP_BACKER",
      tierName: "VIP Backer",
      monthlyPriceUsd: 9.99,
      creatorSharePercent: 70,
      platformSharePercent: 30,
      creatorShareUsd: 6.993,
      platformCommissionUsd: 2.997,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Unrelated user cannot cancel Bob's membership
  await assertFails(
    charlieDb.collection("channel_memberships").doc(membershipId).update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Member can cancel their own membership
  await assertSucceeds(
    bobDb.collection("channel_memberships").doc(membershipId).update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Automated Boost system enforces zero-UTR instant active creation, bounded boostExpiresAt, isolation, and verified paymentId", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 1500);
  const futureExpiry = new Date(Date.now() + 72 * 3600 * 1000);

  // Alice uploads a video (cannot self-set isBoosted on create)
  const videoBase = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    creatorAvatarColorHex: 0xffff6600,
    title: "Boost Candidate Video",
    description: "Original upload ready for automated boost",
    videoUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    fallbackStreamUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    formatType: "LONG_FORMAT",
    category: "TECH",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "03:20",
    liveStream: false,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(
    aliceDb.collection("videos").doc("vid_boost_1").set({
      ...videoBase,
      isBoosted: true,
    })
  );
  await assertSucceeds(aliceDb.collection("videos").doc("vid_boost_1").set(videoBase));

  // Automated instant boost record created strictly on payment_success callback
  const validAutomatedBoost = {
    requestId: "boost_auto_001",
    videoId: "vid_boost_1",
    mediaTitle: "Boost Candidate Video",
    formatType: "LONG_FORMAT",
    creatorId: ALICE_UID,
    userId: ALICE_UID,
    uid: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    packageId: "GROWTH_3D",
    packageName: "Growth Boost",
    durationHours: 72,
    estimatedReachLabel: "8K - 18K views",
    amountInr: 299,
    amountUsd: 3.56,
    utrNumber: "pay_RzpAutoBoost987654",
    paymentId: "pay_RzpAutoBoost987654",
    orderId: "order_vizmo_boost_001",
    paymentGateway: "razorpay",
    paymentMethod: "Google Pay (UPI)",
    voucherNumber: "VZM-2026-BOOST1",
    paymentStatus: "captured",
    boostExpiresAt: futureExpiry,
    status: "active",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated, legacy PENDING status, or short/invalid paymentId are denied
  await assertFails(unauthDb.collection("boost_requests").doc("boost_auto_001").set(validAutomatedBoost));
  await assertFails(
    aliceDb.collection("boost_requests").doc("boost_bad_pending").set({
      ...validAutomatedBoost,
      requestId: "boost_bad_pending",
      status: "PENDING",
    })
  );
  await assertFails(
    aliceDb.collection("boost_requests").doc("boost_short_pay").set({
      ...validAutomatedBoost,
      requestId: "boost_short_pay",
      paymentId: "123",
    })
  );

  // Valid automated active boost succeeds immediately with ZERO manual admin approval
  await assertSucceeds(aliceDb.collection("boost_requests").doc("boost_auto_001").set(validAutomatedBoost));

  // Owner & Master Admin can query/read; Bob is denied
  await assertSucceeds(aliceDb.collection("boost_requests").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(masterDb.collection("boost_requests").doc("boost_auto_001").get());
  await assertFails(bobDb.collection("boost_requests").doc("boost_auto_001").get());

  // Unverified video boost without boostPaymentId or by another user (Bob) FAILS
  await assertFails(
    aliceDb.collection("videos").doc("vid_boost_1").update({
      isBoosted: true,
      boostExpiresAt: futureExpiry,
      boostPackageId: "GROWTH_3D",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_boost_1").update({
      isBoosted: true,
      boostExpiresAt: futureExpiry,
      boostPackageId: "GROWTH_3D",
      boostPaymentId: "pay_RzpAutoBoost987654",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner instant video boost activation with captured boostPaymentId & valid future Timestamp SUCCEEDS
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_boost_1").update({
      isBoosted: true,
      boostExpiresAt: futureExpiry,
      boostPackageId: "GROWTH_3D",
      boostPaymentId: "pay_RzpAutoBoost987654",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("17. Top-level /notifications cross-user Like & Comment alerts and owner-only video deletion", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com" }).firestore();
  const now = new Date(Date.now() - 1000);

  const likeNotif = {
    notificationId: "like_vid1_bob_100",
    recipientUserId: ALICE_UID,
    actorUserId: BOB_UID,
    actorName: "Bob Viewer",
    actorColorHex: 0xff2196f3,
    type: "LIKE",
    title: "New like on your video",
    message: "Bob Viewer liked \"Vizmo Travel Vlog\"",
    videoId: "vid_1",
    channelId: ALICE_UID,
    unread: true,
    createdAt: now,
    updatedAt: now,
  };

  const commentNotif = {
    notificationId: "comment_short1_bob_101",
    recipientUserId: ALICE_UID,
    actorUserId: BOB_UID,
    actorName: "Bob Viewer",
    actorColorHex: 0xff2196f3,
    type: "COMMENT",
    title: "New comment on your Short",
    message: "Bob Viewer commented: Awesome edit!",
    videoId: "short_1",
    channelId: ALICE_UID,
    unread: true,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated or spoofed actor cannot create notifications
  await assertFails(unauthDb.collection("notifications").doc(likeNotif.notificationId).set(likeNotif));
  await assertFails(
    bobDb.collection("notifications").doc("spoof_notif").set({
      ...likeNotif,
      notificationId: "spoof_notif",
      actorUserId: ALICE_UID,
    })
  );

  // Bob directly creates Like & Comment notifications for Alice (without needing get() first)
  await assertSucceeds(bobDb.collection("notifications").doc(likeNotif.notificationId).set(likeNotif));
  await assertSucceeds(bobDb.collection("notifications").doc(commentNotif.notificationId).set(commentNotif));

  // Alice can list, read, mark as read, and delete her own notifications
  await assertSucceeds(
    aliceDb.collection("notifications").where("recipientUserId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("notifications").doc(likeNotif.notificationId).update({
      unread: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection("notifications").doc(commentNotif.notificationId).delete());

  // Bob cannot read, update, or delete Alice's notifications
  await assertFails(bobDb.collection("notifications").doc(likeNotif.notificationId).get());
  await assertFails(
    bobDb.collection("notifications").doc(likeNotif.notificationId).update({
      unread: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobDb.collection("notifications").doc(likeNotif.notificationId).delete());

  // Owner-only deletion of uploaded videos/Shorts
  await aliceDb.collection("videos").doc("vid_delete_me").set({
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    creatorAvatarColorHex: 0xffe53935,
    title: "Draft Video To Remove",
    description: "Testing owner delete",
    videoUrl: "https://example.com/draft.mp4",
    fallbackStreamUrl: "https://example.com/draft.mp4",
    formatType: "LONG_FORMAT",
    category: "Vlogs",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "02:10",
    liveStream: false,
    createdAt: now,
    updatedAt: now,
  });

  // Non-owner Bob cannot delete Alice's video
  await assertFails(bobDb.collection("videos").doc("vid_delete_me").delete());
  // Owner Alice can cleanly delete her own video
  await assertSucceeds(aliceDb.collection("videos").doc("vid_delete_me").delete());
});

test("AI moderation 3-strike suspension, flagged_comments logging, and monetization Terms + Address Proof gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Master Admin seeds Alice's monetized user doc with strikeCount = 0
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Creator",
      handle: "@alice_creator",
      avatarInitials: "AC",
      avatarColorHex: 0xffff6600,
      subscriberCount: 1200,
      totalViews: 200000,
      shortsViews: 150000,
      watchHours: 2400.0,
      shortsMonetized: false,
      longFormatMonetized: true,
      publicCreator: true,
      strikeCount: 0,
      monetizationEnabled: true,
      accountSuspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Increment strike 1 and 2 cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      strikeCount: 2,
      lastStrikeReason: "copyright_violation: Re-uploaded clip",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Trying to reach strikeCount = 3 while keeping monetizationEnabled = true or accountSuspended = false MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      strikeCount: 3,
      monetizationEnabled: true,
      accountSuspended: false,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Reaching strikeCount = 3 with monetizationEnabled = false, accountSuspended = true, and formats disabled SUCCEEDS
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      strikeCount: 3,
      monetizationEnabled: false,
      shortsMonetized: false,
      longFormatMonetized: false,
      accountSuspended: true,
      suspensionReason: "Account suspended after 3 policy strikes.",
      lastStrikeReason: "blocked_policy_violation: Harmful content",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Owner CANNOT clear their own strikes or un-suspend themselves
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      strikeCount: 0,
      accountSuspended: false,
      monetizationEnabled: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Flagged abusive/threatening comment logging in /flagged_comments
  const flaggedDoc = {
    flagId: "flag_001",
    videoId: "vid_123",
    mediaType: "SHORT",
    authorUserId: BOB_UID,
    authorName: "Bob Viewer",
    commentText: "Abusive threat removed by AI",
    violationCategory: "THREAT_VIOLENCE",
    severity: "HIGH",
    reason: "Contains violent threat against creator",
    status: "BLOCKED",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(bobDb.collection("flagged_comments").doc("flag_001").set(flaggedDoc));
  // Alice cannot read Bob's flagged comment, Master Admin CAN read & review it
  await assertFails(aliceDb.collection("flagged_comments").doc("flag_001").get());
  await assertSucceeds(masterDb.collection("flagged_comments").doc("flag_001").get());
  await assertSucceeds(
    masterDb.collection("flagged_comments").doc("flag_001").update({
      status: "REVIEWED",
      reviewNotes: "Confirmed threat",
      reviewedBy: "karmakarsonali769@gmail.com",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Monetization application with termsAccepted = false MUST FAIL; termsAccepted = true + addressProof SUCCEEDS
  const appWithTerms = {
    applicationId: BOB_UID,
    userId: BOB_UID,
    creatorId: BOB_UID,
    creatorName: "Bob Studio",
    creatorHandle: "@bob_vizmo",
    creatorEmail: "bob@vizmo.app",
    subscriberCount: 650,
    totalViews: 140000,
    shortsViews: 140000,
    watchHours: 510.0,
    accountHolderName: "Bob Kumar",
    bankName: "HDFC Bank",
    maskedAccountNumber: "XXXXXXXX4321",
    ifscCode: "HDFC0001234",
    panNumber: "ABCDE1234F",
    streetAddress: "22 MG Road, Sector 4",
    cityDistrict: "Bengaluru",
    state: "Karnataka",
    pinCode: "560001",
    contactPhone: "9876543210",
    fullAddress: "22 MG Road, Sector 4, Bengaluru, Karnataka - 560001",
    addressProofType: "Aadhaar Card",
    addressProofNumber: "XXXX-XXXX-9012",
    termsAccepted: true,
    termsAcceptedAt: now,
    status: "PENDING",
    shortsSplitPercent: 70,
    longSplitPercent: 65,
    payoutThresholdUsd: 50.0,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(
    bobDb.collection("monetization_applications").doc(BOB_UID).set({
      ...appWithTerms,
      termsAccepted: false,
    })
  );
  await assertSucceeds(
    bobDb.collection("monetization_applications").doc(BOB_UID).set(appWithTerms)
  );
});

test("Brand collaborations enforce sender identity, creator accept/decline isolation, terminal lock, and video Paid Partnership fields", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_other_9").firestore();
  const now = new Date(Date.now() - 1500);

  const validCollab = {
    collabId: "collab_001",
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    senderUserId: BOB_UID,
    senderName: "Bob Brand Manager",
    brandName: "NovaTech Audio",
    contactInfo: "partnerships@novatech.io",
    campaignBrief: "Looking for a 60-second sponsored integration showcasing our wireless studio headphones.",
    offeredBudget: "$1,500",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated, spoofed sender, pre-accepted status, or invalid short brief must fail
  await assertFails(unauthDb.collection("brand_collabs").doc("collab_001").set(validCollab));
  await assertFails(
    aliceDb.collection("brand_collabs").doc("collab_spoof").set({
      ...validCollab,
      collabId: "collab_spoof",
    })
  );
  await assertFails(
    bobDb.collection("brand_collabs").doc("collab_preaccepted").set({
      ...validCollab,
      collabId: "collab_preaccepted",
      status: "ACCEPTED",
    })
  );
  await assertFails(
    bobDb.collection("brand_collabs").doc("collab_short_brief").set({
      ...validCollab,
      collabId: "collab_short_brief",
      campaignBrief: "Hi",
    })
  );

  // Valid PENDING brand collab request submitted by Bob succeeds
  await assertSucceeds(bobDb.collection("brand_collabs").doc("collab_001").set(validCollab));

  // Target creator (Alice) and sender (Bob) can query/read; unrelated user (Charlie) and unfiltered queries are denied
  await assertSucceeds(aliceDb.collection("brand_collabs").where("creatorId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("brand_collabs").where("senderUserId", "==", BOB_UID).get());
  await assertFails(charlieDb.collection("brand_collabs").doc("collab_001").get());
  await assertFails(aliceDb.collection("brand_collabs").get());

  // Sender Bob cannot accept his own request; unrelated Charlie cannot decline it
  await assertFails(
    bobDb.collection("brand_collabs").doc("collab_001").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    charlieDb.collection("brand_collabs").doc("collab_001").update({
      status: "DECLINED",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Target creator Alice accepts the request cleanly
  await assertSucceeds(
    aliceDb.collection("brand_collabs").doc("collab_001").update({
      status: "ACCEPTED",
      creatorResponseNote: "Excited to collaborate! Reaching out via your brand email.",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state lock: once ACCEPTED, creator cannot flip status again or delete
  await assertFails(
    aliceDb.collection("brand_collabs").doc("collab_001").update({
      status: "DECLINED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("brand_collabs").doc("collab_001").delete()
  );

  // Video upload with Paid Partnership flag and sponsorBrandName succeeds; invalid sponsorBrandName (>80 chars) fails
  const sponsoredVideo = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    creatorAvatarColorHex: 0xffff6600,
    title: "Studio Headphones Review",
    description: "Honest hands-on studio audio review",
    videoUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    fallbackStreamUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    formatType: "LONG_FORMAT",
    category: "TECH",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "05:30",
    liveStream: false,
    paidPartnership: true,
    sponsorBrandName: "NovaTech Audio",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("videos").doc("vid_sponsored_1").set(sponsoredVideo));
  await assertFails(
    aliceDb.collection("videos").doc("vid_sponsored_bad").set({
      ...sponsoredVideo,
      sponsorBrandName: "x".repeat(81),
    })
  );
});

test("Videos support Unicode Bengali/English keywords (<=250), searchableText (<=3500), and 10-item cursor pagination", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const bengaliVideo = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Kitchen",
    creatorHandle: "@sonalikitchen",
    creatorAvatarColorHex: 0xffff6600,
    title: "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি",
    description: "সহজ উপায়ে চিকেন বিরিয়ানি বানানোর রেসিপি",
    videoUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    fallbackStreamUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    formatType: "LONG_FORMAT",
    category: "VLOGS",
    visibility: "PUBLIC",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "08:20",
    liveStream: false,
    keywords: ["চিকেন বিরিয়ানি", "চিকেন", "বিরিয়ানি", "chicken biryani", "recipe"],
    searchableText: "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি chicken biryani recipe sonali kitchen",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(aliceDb.collection("videos").doc("vid_bengali_1").set(bengaliVideo));

  // Oversized searchableText (>3500 chars) or >250 keywords must fail
  await assertFails(
    aliceDb.collection("videos").doc("vid_bad_searchable").set({
      ...bengaliVideo,
      searchableText: "a".repeat(3501),
    })
  );
  await assertFails(
    aliceDb.collection("videos").doc("vid_bad_keywords").set({
      ...bengaliVideo,
      keywords: Array.from({ length: 251 }, (_, i) => `tag_${i}`),
    })
  );

  // 10-item cursor pagination query succeeds for any signed-in viewer
  const page1Snap = await assertSucceeds(
    bobDb.collection("videos").where("visibility", "==", "PUBLIC").limit(10).get()
  );
  if (page1Snap.docs.length > 0) {
    const lastDoc = page1Snap.docs[page1Snap.docs.length - 1];
    await assertSucceeds(
      bobDb.collection("videos").where("visibility", "==", "PUBLIC").startAfter(lastDoc).limit(10).get()
    );
  }
});

test("Smart copyright unlisting hides flagged videos from viewers while letting owner fix & restore within 48h and edit SEO tags", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const deadline = new Date(Date.now() + 48 * 60 * 60 * 1000);

  const originalVideo = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Kitchen",
    creatorHandle: "@sonalikitchen",
    creatorAvatarColorHex: 0xffff6600,
    title: "Authentic Kolkata Biryani",
    titleLowercase: "authentic kolkata biryani",
    description: "Step by step original biryani video",
    videoUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    fallbackStreamUrl: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    formatType: "LONG_FORMAT",
    category: "VLOGS",
    visibility: "PUBLIC",
    status: "public",
    isPublic: true,
    moderationStatus: "CLEAN",
    videoHash: "a1b2c3d4e5f60718293a4b5c6d7e8f90",
    contentFingerprint: "fp_kolkata_biryani_v1_001",
    tags: ["kolkata biryani", "চিকেন বিরিয়ানি", "recipe"],
    keywords: ["kolkata biryani", "চিকেন বিরিয়ানি", "recipe"],
    searchableText: "authentic kolkata biryani চিকেন বিরিয়ানি recipe sonali kitchen",
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    durationLabel: "09:15",
    liveStream: false,
    strikeLocked: false,
    audioMutedTrimmed: false,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(aliceDb.collection("videos").doc("vid_smart_1").set(originalVideo));

  // Public video is readable by viewer Bob
  await assertSucceeds(bobDb.collection("videos").doc("vid_smart_1").get());

  // Unlist flagged video with 48h correction window (no permanent strike locked yet)
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_smart_1").update({
      visibility: "UNLISTED",
      status: "unlisted",
      isPublic: false,
      moderationStatus: "FLAGGED",
      moderationReason: "Third-party Facebook Reels watermark detected.",
      violationCategory: "COPYRIGHT",
      correctionDeadlineAt: deadline,
      strikeLocked: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Viewer Bob CANNOT read the unlisted video; Owner Alice and Master Admin CAN read it
  await assertFails(bobDb.collection("videos").doc("vid_smart_1").get());
  await assertSucceeds(aliceDb.collection("videos").doc("vid_smart_1").get());
  await assertSucceeds(masterDb.collection("videos").doc("vid_smart_1").get());

  // Owner fixes video (mutes audio, updates SEO tags & appeal note) and restores public visibility
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_smart_1").update({
      visibility: "PUBLIC",
      status: "public",
      isPublic: true,
      moderationStatus: "CLEAN",
      moderationReason: "",
      violationCategory: "",
      strikeLocked: false,
      audioMutedTrimmed: true,
      appealNote: "Removed third-party clip and uploaded my original camera footage.",
      tags: ["kolkata biryani", "homemade biryani", "চিকেন বিরিয়ানি"],
      keywords: ["kolkata biryani", "homemade biryani", "চিকেন বিরিয়ানি"],
      titleLowercase: "authentic kolkata biryani original",
      title: "Authentic Kolkata Biryani Original",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Restored public video is readable by Bob again
  await assertSucceeds(bobDb.collection("videos").doc("vid_smart_1").get());

  // POLICY_WARNING notification is permitted for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_warn_1").set({
      notificationId: "notif_warn_1",
      recipientUserId: ALICE_UID,
      actorUserId: ALICE_UID,
      actorName: "Vizmo Safety",
      actorColorHex: 0xffff6b1a,
      type: "POLICY_WARNING",
      title: "Video Unlisted · 48h Correction Window",
      message: "Fix or delete within 48h to avoid a permanent strike.",
      videoId: "vid_smart_1",
      unread: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Flagged comments support SPAM category, 24h warningExpiresAt, and author edit/discard userActionStatus updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);
  const warningExpiry = new Date(Date.now() + 24 * 60 * 60 * 1000);

  const flaggedSpam = {
    flagId: "flag_spam_1",
    videoId: "vid_smart_1",
    mediaType: "LONG_VIDEO",
    authorUserId: BOB_UID,
    authorName: "Bob Viewer",
    commentText: "FREE MONEY click whatsapp +919999999999 crypto scam",
    violationCategory: "SPAM",
    severity: "MEDIUM",
    reason: "Blocked promotional spam / scam link before posting publicly.",
    status: "BLOCKED",
    warningExpiresAt: warningExpiry,
    userActionStatus: "WARNING_ISSUED",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(bobDb.collection("flagged_comments").doc("flag_spam_1").set(flaggedSpam));

  // Author Bob can update userActionStatus to EDITED_RESUBMITTED or DISCARDED
  await assertSucceeds(
    bobDb.collection("flagged_comments").doc("flag_spam_1").update({
      userActionStatus: "EDITED_RESUBMITTED",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Unrelated user Alice cannot tamper with Bob's flagged_comments action status
  await assertFails(
    aliceDb.collection("flagged_comments").doc("flag_spam_1").update({
      userActionStatus: "DISCARDED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("7-day live replay retention fields validate cleanly and expired replay deletion preserves live gifts, earnings, and payouts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const endedAt = new Date(Date.now() - 1000);
  const expiresAt = new Date(endedAt.getTime() + 7 * 24 * 60 * 60 * 1000);

  // 1. Creator Alice starts a live stream
  const liveVideo = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    creatorAvatarColorHex: 0xffff6b1a,
    title: "Sunday Live Q&A & Cooking",
    titleLowercase: "sunday live q&a & cooking",
    description: "Live session with viewers",
    category: "LIVE",
    formatType: "LONG_FORMAT",
    videoUrl: "https://storage.googleapis.com/vizmo-fa12f/live_replays/live_qna_1.mp4",
    fallbackStreamUrl: "https://storage.googleapis.com/vizmo-fa12f/live_replays/live_qna_1.mp4",
    storagePath: "live_replays/live_qna_1.mp4",
    durationLabel: "LIVE",
    visibility: "PUBLIC",
    status: "public",
    isPublic: true,
    moderationStatus: "CLEAN",
    liveStream: true,
    isLiveReplay: false,
    liveReplayExpired: false,
    viewCount: 0,
    watchSeconds: 0,
    baseLikesCount: 0,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("videos").doc("live_qna_1").set(liveVideo));

  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();

  // 2. Viewer Bob sends a live cheer gift & Master Admin credits creator earnings
  await assertSucceeds(
    bobDb.collection("live_cheers").doc("cheer_live_1").set({
      cheerId: "cheer_live_1",
      videoId: "live_qna_1",
      creatorId: ALICE_UID,
      creatorName: "Sonali Studio",
      senderUserId: BOB_UID,
      senderName: "Bob Viewer",
      senderColorHex: 0xff1a1d24,
      giftId: "DIAMOND_CROWN",
      giftName: "Diamond Crown",
      giftEmoji: "👑",
      coinsAmount: 1000,
      grossAmountUsd: 10.0,
      creatorSharePercent: 70,
      platformSharePercent: 30,
      creatorShareUsd: 7.0,
      platformCommissionUsd: 3.0,
      message: "Awesome live cooking!",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("creator_earnings").doc(ALICE_UID).set({
      creatorId: ALICE_UID,
      userId: ALICE_UID,
      balanceUsd: 57.0,
      lifetimeEarningsUsd: 57.0,
      shortsEarningsUsd: 20.0,
      longFormatEarningsUsd: 37.0,
      totalPaidOutUsd: 0.0,
      payoutThresholdUsd: 50.0,
      shortsMonetized: true,
      longFormatMonetized: true,
      adSenseProfileStatus: "ACTIVE_REVENUE_SPLIT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Creator Alice ends live stream -> saves isLiveReplay=true, liveEndedAt, expiresAt = endedAt + 7 days
  await assertSucceeds(
    aliceDb.collection("videos").doc("live_qna_1").update({
      liveStream: false,
      isLiveReplay: true,
      liveEndedAt: endedAt,
      expiresAt: expiresAt,
      liveReplayExpired: false,
      durationLabel: "24:15",
      subtitleBadge: "LIVE REPLAY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unrelated viewer Bob CANNOT delete Alice's live replay
  await assertFails(bobDb.collection("videos").doc("live_qna_1").delete());

  // 4. After 7 days, owner cleanup deletes ONLY the expired live replay video doc
  await assertSucceeds(aliceDb.collection("videos").doc("live_qna_1").delete());

  // Verify the video is gone while live_cheers and creator_earnings remain intact!
  const deletedReplaySnap = await assertSucceeds(aliceDb.collection("videos").doc("live_qna_1").get());
  if (deletedReplaySnap.exists) {
    throw new Error("Expired live replay video doc should be deleted");
  }
  const preservedCheerSnap = await assertSucceeds(aliceDb.collection("live_cheers").doc("cheer_live_1").get());
  if (!preservedCheerSnap.exists) {
    throw new Error("Live gift earnings record must be preserved after replay auto-delete");
  }
  const preservedEarningsSnap = await assertSucceeds(aliceDb.collection("creator_earnings").doc(ALICE_UID).get());
  if (!preservedEarningsSnap.exists || preservedEarningsSnap.data().balanceUsd !== 57.0) {
    throw new Error("Creator financial balance must be preserved after replay auto-delete");
  }
});

test("Community posts (/community_posts) enforce photo/text validation, aligned discovery queries, bounded likes/comments, and owner delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1500);

  const validPhotoPost = {
    postId: "cpost_photo_1",
    type: "photo",
    text: "Behind the scenes from our rooftop acoustic shoot!",
    caption: "Behind the scenes from our rooftop acoustic shoot!",
    imageUrl: "https://firebasestorage.googleapis.com/v0/b/vizmo-fa12f.firebasestorage.app/o/community_posts%2Falice%2Fcpost_photo_1.jpg?alt=media",
    storagePath: `community_posts/${ALICE_UID}/cpost_photo_1.jpg`,
    imageAspectRatio: 1.3333,
    keywords: ["acoustic", "rooftop"],
    searchableText: "behind the scenes from our rooftop acoustic shoot",
    creatorId: ALICE_UID,
    userId: ALICE_UID,
    creatorName: "Sonali Studio",
    creatorHandle: "@sonali_vizmo",
    authorName: "Sonali Studio",
    authorHandle: "@sonali_vizmo",
    creatorAvatarColorHex: 0xffff6b1a,
    likesCount: 0,
    commentsCount: 0,
    status: "public",
    moderationStatus: "CLEAN",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated reads & writes fail
  await assertFails(unauthDb.collection("community_posts").doc("cpost_photo_1").set(validPhotoPost));
  await assertFails(unauthDb.collection("community_posts").where("status", "==", "public").get());

  // Photo post missing imageUrl must fail
  await assertFails(
    aliceDb.collection("community_posts").doc("cpost_bad_photo").set({
      ...validPhotoPost,
      postId: "cpost_bad_photo",
      imageUrl: "",
    })
  );

  // Text-only post with empty text must fail
  await assertFails(
    aliceDb.collection("community_posts").doc("cpost_empty_text").set({
      ...validPhotoPost,
      postId: "cpost_empty_text",
      type: "text",
      text: "",
      caption: "",
      imageUrl: "",
    })
  );

  // Spoofed creatorId must fail
  await assertFails(
    bobDb.collection("community_posts").doc("cpost_spoof").set({
      ...validPhotoPost,
      postId: "cpost_spoof",
    })
  );

  // Valid photo post & valid text-only post succeed
  await assertSucceeds(aliceDb.collection("community_posts").doc("cpost_photo_1").set(validPhotoPost));
  await assertSucceeds(
    aliceDb.collection("community_posts").doc("cpost_text_1").set({
      ...validPhotoPost,
      postId: "cpost_text_1",
      type: "text",
      text: "New acoustic EP drops this Friday at 7 PM!",
      caption: "New acoustic EP drops this Friday at 7 PM!",
      imageUrl: "",
    })
  );

  // Aligned public feed query and creator channel query succeed; unfiltered list fails
  await assertSucceeds(bobDb.collection("community_posts").where("status", "==", "public").get());
  await assertSucceeds(bobDb.collection("community_posts").where("creatorId", "==", ALICE_UID).where("status", "==", "public").get());
  await assertSucceeds(aliceDb.collection("community_posts").where("creatorId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("community_posts").get());

  // Bounded +1 like and +1 comment count updates by viewer Bob succeed; tampering fails
  await assertSucceeds(
    bobDb.collection("community_posts").doc("cpost_photo_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 600),
    })
  );
  await assertFails(
    bobDb.collection("community_posts").doc("cpost_photo_1").update({
      likesCount: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("community_posts").doc("cpost_photo_1").update({
      commentsCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Comments subcollection under /community_posts/{postId}/comments
  const validComment = {
    commentId: "pcom_1",
    postId: "cpost_photo_1",
    userId: BOB_UID,
    authorName: "Bob Viewer",
    authorInitials: "BV",
    authorColorHex: 0xff2e7d9b,
    text: "Love the lighting in this photo!",
    likesCount: 0,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    bobDb.collection("community_posts").doc("cpost_photo_1").collection("comments").doc("pcom_1").set(validComment)
  );
  await assertSucceeds(
    aliceDb.collection("community_posts").doc("cpost_photo_1").collection("comments").get()
  );
  // Alice cannot delete Bob's comment; Bob can delete his own comment
  await assertFails(
    aliceDb.collection("community_posts").doc("cpost_photo_1").collection("comments").doc("pcom_1").delete()
  );
  await assertSucceeds(
    bobDb.collection("community_posts").doc("cpost_photo_1").collection("comments").doc("pcom_1").delete()
  );

  // Owner-only post deletion (Bob denied, Alice succeeds)
  await assertFails(bobDb.collection("community_posts").doc("cpost_photo_1").delete());
  await assertSucceeds(aliceDb.collection("community_posts").doc("cpost_photo_1").delete());
});

test("Video tags enforce 500-character total limit instead of 40-tag cap on create and SEO update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // 55 short tags totaling <= 500 characters (exceeds legacy 40-tag cap) must succeed
  const fiftyFiveTags = Array.from({ length: 55 }, (_, i) => `tag${i + 1}`);
  const fiftyFiveJoinedLen = fiftyFiveTags.join(",").length;
  if (fiftyFiveJoinedLen > 500) {
    throw new Error(`Expected <= 500 chars, got ${fiftyFiveJoinedLen}`);
  }
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_tags_500_ok").set(
      validVideoPayload(ALICE_UID, {
        tags: fiftyFiveTags,
        keywords: fiftyFiveTags,
      })
    )
  );

  // SEO update with tags totaling exactly 500 characters must succeed
  const exact500Tags = ["a".repeat(250), "b".repeat(249)]; // 250 + 1 comma + 249 = 500
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_tags_500_ok").update({
      tags: exact500Tags,
      keywords: exact500Tags,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 120 short tags totaling <= 500 characters must also succeed cleanly
  const oneTwentyTags = Array.from({ length: 120 }, (_, i) => `t${i}`);
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_tags_500_ok").update({
      tags: oneTwentyTags,
      keywords: oneTwentyTags,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // SEO update with tags totaling 501 characters must fail
  const over500Tags = ["a".repeat(250), "b".repeat(250)]; // 250 + 1 comma + 250 = 501
  await assertFails(
    aliceDb.collection("videos").doc("vid_tags_500_ok").update({
      tags: over500Tags,
      keywords: over500Tags,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Support tickets allow creator submission with Bengali/English text & screenshot, isolate per-user reads, and allow Master Admin replies", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const validTicket = {
    ticketId: "ticket_vizmo_001",
    userId: ALICE_UID,
    userName: "Sonali Kitchen",
    userHandle: "@sonalikitchen",
    userEmail: "sonali@example.com",
    category: "Video or Short Upload Issue",
    description: "ভিডিও আপলোড করার সময় 80% এ আটকে যাচ্ছে। Please help fix this upload issue.",
    screenshotUrl: "https://firebasestorage.googleapis.com/v0/b/vizmo-fa12f/o/support_tickets%2Falice_uid%2Fticket_vizmo_001.jpg?alt=media",
    storagePath: `support_tickets/${ALICE_UID}/ticket_vizmo_001.jpg`,
    deviceInfo: "Vizmo v1.0 (1) • Android 14 (API 34) • Pixel 8",
    status: "open",
    adminReply: "",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("support_tickets").doc("ticket_vizmo_001").set(validTicket));
  await assertFails(unauthDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());

  // Authenticated creator creates valid ticket (with optional screenshot)
  await assertSucceeds(aliceDb.collection("support_tickets").doc("ticket_vizmo_001").set(validTicket));

  // Ticket without screenshot (no storagePath) also succeeds
  const noScreenshotTicket = {
    ticketId: "ticket_vizmo_002",
    userId: ALICE_UID,
    userName: "Sonali Kitchen",
    userHandle: "@sonalikitchen",
    userEmail: "",
    category: "Monetization & Payouts",
    description: "Checking payout bank verification status.",
    screenshotUrl: "",
    deviceInfo: "Vizmo v1.0 (1) • Android 14 (API 34) • Pixel 8",
    status: "open",
    adminReply: "",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("support_tickets").doc("ticket_vizmo_002").set(noScreenshotTicket));

  // Reject spoofed status, pre-filled adminReply, invalid category, or >1000 char description
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_bad_status").set({
      ...validTicket,
      ticketId: "ticket_bad_status",
      status: "resolved",
    })
  );
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_bad_reply").set({
      ...validTicket,
      ticketId: "ticket_bad_reply",
      adminReply: "Fake admin reply",
    })
  );
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_bad_cat").set({
      ...validTicket,
      ticketId: "ticket_bad_cat",
      category: "Random Unknown Category",
    })
  );
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_bad_len").set({
      ...validTicket,
      ticketId: "ticket_bad_len",
      description: "x".repeat(1001),
    })
  );

  // Per-user isolation: Alice can query her own tickets; Bob cannot read Alice's or run unfiltered list
  await assertSucceeds(aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("support_tickets").doc("ticket_vizmo_001").get());
  await assertFails(bobDb.collection("support_tickets").get());
  await assertFails(bobDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());

  // Creator cannot self-update status or adminReply
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_vizmo_001").update({
      status: "resolved",
      adminReply: "Self-resolved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Master Admin can list all tickets and send in_progress / resolved replies
  await assertSucceeds(masterDb.collection("support_tickets").get());
  await assertSucceeds(
    masterDb.collection("support_tickets").doc("ticket_vizmo_001").update({
      status: "in_progress",
      adminReply: "Thanks Sonali! Our engineering team is checking the upload logs now.",
      repliedBy: "Vizmo Master Admin",
      repliedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Authorized support staff (via role claim) can list, read, reply to, and resolve any ticket
  const claimStaffDb = testEnv.authenticatedContext("support_agent_claim", {
    role: "support_staff",
  }).firestore();
  await assertSucceeds(claimStaffDb.collection("support_tickets").get());
  await assertSucceeds(claimStaffDb.collection("support_tickets").doc("ticket_vizmo_001").get());
  await assertSucceeds(
    claimStaffDb.collection("support_tickets").doc("ticket_vizmo_001").update({
      status: "resolved",
      adminReply: "Fixed in the latest server rollout — please retry your upload!",
      repliedBy: "Vizmo Support Desk",
      repliedAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Authorized support staff (via /support_staff/{uid} registry added by Master Admin) can read & reply
  const registryStaffUid = "support_agent_registry";
  const registryStaffDb = testEnv.authenticatedContext(registryStaffUid).firestore();
  // Non-admin cannot self-register into support_staff
  await assertFails(
    registryStaffDb.collection("support_staff").doc(registryStaffUid).set({ active: true })
  );
  // Master Admin registers support staff member
  await assertSucceeds(
    masterDb.collection("support_staff").doc(registryStaffUid).set({ active: true, name: "Support Desk 1" })
  );
  await assertSucceeds(registryStaffDb.collection("support_tickets").get());
  await assertSucceeds(
    registryStaffDb.collection("support_tickets").doc("ticket_vizmo_002").update({
      status: "in_progress",
      adminReply: "Checking your payout KYC verification details right now.",
      repliedBy: "Support Desk 1",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Support staff cannot tamper with immutable fields (like userId or description)
  await assertFails(
    registryStaffDb.collection("support_tickets").doc("ticket_vizmo_002").update({
      description: "Tampered description",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Unified Vizmo Main <-> Vizmo Master collections enforce strict Timestamps, Base64 support tickets, admin_notifications, and Master Admin full CRUD", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const deadline24h = new Date(Date.now() + 24 * 60 * 60 * 1000);

  // 1. Standardized users/{uid} creation & backfill update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        uid: ALICE_UID,
        name: "Sonali Creator",
        email: "sonali@vizmo.app",
        avatar: "https://example.com/avatar.jpg",
        subscriberCount: 0,
        subscribersCount: 0,
        monetizationStatus: "not_monetized",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Sonali Studio Updated",
      avatar: "https://example.com/avatar2.jpg",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. Standardized shorts/{shortId} & posts/{postId} dual-write
  await assertSucceeds(
    aliceDb.collection("shorts").doc("short_sync_001").set(
      validVideoPayload(ALICE_UID, {
        uid: ALICE_UID,
        formatType: "SHORTS",
        durationLabel: "0:32",
        title: "60s Street Food Reel",
      })
    )
  );
  await assertSucceeds(bobDb.collection("shorts").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("shorts").doc("short_sync_001").delete());
  await assertSucceeds(masterDb.collection("shorts").doc("short_sync_001").delete());

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_sync_001").set({
      postId: "post_sync_001",
      type: "photo",
      text: "New studio lighting setup!",
      caption: "New studio lighting setup!",
      imageUrl: "https://example.com/studio.jpg",
      imageAspectRatio: 1.5,
      creatorId: ALICE_UID,
      userId: ALICE_UID,
      uid: ALICE_UID,
      creatorName: "Sonali Studio",
      creatorHandle: "@sonalistudio",
      authorName: "Sonali Studio",
      authorHandle: "@sonalistudio",
      creatorAvatarColorHex: 0xffff6b1a,
      likesCount: 0,
      commentsCount: 0,
      status: "public",
      moderationStatus: "CLEAN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. strikes/{strikeId} & safety_reports/{reportId}: MUST require valid Timestamp for correctionDeadlineAt
  const validStrike = {
    strikeId: "strike_ai_001",
    uid: ALICE_UID,
    userId: ALICE_UID,
    creatorName: "Sonali Studio",
    contentId: "vid_flagged_001",
    contentType: "video",
    contentTitle: "Flagged Clip",
    violationCategory: "COPYRIGHT_MUSIC",
    reason: "Detected copyrighted audio track.",
    status: "warning_window",
    correctionDeadlineAt: deadline24h,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("strikes").doc("strike_ai_001").set(validStrike));
  // Numeric millisecond timestamp for correctionDeadlineAt MUST be rejected!
  await assertFails(
    aliceDb.collection("strikes").doc("strike_bad_num").set({
      ...validStrike,
      strikeId: "strike_bad_num",
      correctionDeadlineAt: Date.now() + 24 * 60 * 60 * 1000,
    })
  );
  // String timestamp for correctionDeadlineAt MUST be rejected!
  await assertFails(
    aliceDb.collection("strikes").doc("strike_bad_str").set({
      ...validStrike,
      strikeId: "strike_bad_str",
      correctionDeadlineAt: new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString(),
    })
  );
  await assertFails(bobDb.collection("strikes").doc("strike_ai_001").get());
  await assertSucceeds(aliceDb.collection("strikes").doc("strike_ai_001").get());
  await assertSucceeds(masterDb.collection("strikes").doc("strike_ai_001").delete());

  const validSafetyReport = {
    reportId: "srep_ai_001",
    uid: ALICE_UID,
    userId: ALICE_UID,
    creatorName: "Sonali Studio",
    contentId: "vid_flagged_001",
    contentType: "video",
    contentTitle: "Flagged Clip",
    violationCategory: "COPYRIGHT_MUSIC",
    severity: "HIGH",
    reason: "Automated AI copyright scan match.",
    status: "flagged",
    correctionDeadlineAt: deadline24h,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("safety_reports").doc("srep_ai_001").set(validSafetyReport));
  await assertFails(
    aliceDb.collection("safety_reports").doc("srep_bad_num").set({
      ...validSafetyReport,
      reportId: "srep_bad_num",
      correctionDeadlineAt: Date.now() + 86400000,
    })
  );
  await assertFails(bobDb.collection("safety_reports").doc("srep_ai_001").get());
  await assertSucceeds(masterDb.collection("safety_reports").doc("srep_ai_001").delete());

  // 4. Support tickets with Base64 screenshot (<200KB), status 'Open', replies: []
  const base64Ticket = {
    ticketId: "ticket_b64_001",
    uid: ALICE_UID,
    userId: ALICE_UID,
    userName: "Sonali Studio",
    userHandle: "@sonalistudio",
    userEmail: "sonali@vizmo.app",
    category: "Video or Short Upload Issue",
    description: "Attached Base64 screenshot showing the encoder warning.",
    screenshotUrl: "",
    screenshotBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAA==",
    deviceInfo: "Vizmo v1.0 • Android 14 • Pixel 8",
    status: "Open",
    adminReply: "",
    replies: [],
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("support_tickets").doc("ticket_b64_001").set(base64Ticket));
  // Owner can update their own ticket description while Open
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("ticket_b64_001").update({
      description: "Updated ticket details with extra context.",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Master Admin can append replies and delete tickets
  await assertSucceeds(
    masterDb.collection("support_tickets").doc("ticket_b64_001").update({
      status: "Resolved",
      adminReply: "Resolved on Vizmo Master!",
      replies: [{ sender: "admin", message: "Resolved on Vizmo Master!" }],
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(masterDb.collection("support_tickets").doc("ticket_b64_001").delete());

  // 5. Standardized payout_requests/{reqId} (Master-Admin only writes!) & kyc_requests/{uid} (status: 'pending')
  const stdPayoutDoc = {
    requestId: "payout_std_001",
    uid: ALICE_UID,
    creatorId: ALICE_UID,
    userId: ALICE_UID,
    creatorName: "Sonali Studio",
    amountUsd: 75.0,
    paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
    linkedEmail: "sonali@vizmo.app",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("payout_requests").doc("payout_std_001").set(stdPayoutDoc));
  await assertSucceeds(masterDb.collection("payout_requests").doc("payout_std_001").set(stdPayoutDoc));
  await assertSucceeds(masterDb.collection("payout_requests").doc("payout_std_001").delete());

  await assertSucceeds(
    aliceDb.collection("kyc_requests").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      creatorName: "Sonali Studio",
      creatorHandle: "@sonalistudio",
      creatorEmail: "sonali@vizmo.app",
      accountHolderName: "Sonali Karmakar",
      bankName: "State Bank of India",
      maskedAccountNumber: "XXXXXX1234",
      ifscCode: "SBIN0001234",
      panNumber: "ABCDE1234F",
      streetAddress: "12 Park Street",
      cityDistrict: "Kolkata",
      state: "West Bengal",
      pinCode: "700016",
      contactPhone: "9876543210",
      fullAddress: "12 Park Street, Kolkata, West Bengal 700016",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("kyc_requests").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("kyc_requests").doc(ALICE_UID).get());
  await assertSucceeds(masterDb.collection("kyc_requests").doc(ALICE_UID).delete());

  // 6. Real-time admin_notifications for all event types
  const validAdminAlert = {
    notificationId: "adm_alert_001",
    type: "new_upload",
    title: "New Video Uploaded",
    message: "Sonali Studio uploaded '60s Street Food Reel'",
    uid: ALICE_UID,
    creatorName: "Sonali Studio",
    contentType: "short",
    contentId: "short_sync_001",
    read: false,
    createdAt: now,
  };
  await assertFails(unauthDb.collection("admin_notifications").doc("adm_alert_001").set(validAdminAlert));
  await assertSucceeds(aliceDb.collection("admin_notifications").doc("adm_alert_001").set(validAdminAlert));
  // Spoofing another user's uid must fail
  await assertFails(
    bobDb.collection("admin_notifications").doc("adm_alert_spoof").set({
      ...validAdminAlert,
      notificationId: "adm_alert_spoof",
    })
  );
  // Owner can read/update their own alert; Bob cannot read Alice's alert
  await assertSucceeds(aliceDb.collection("admin_notifications").doc("adm_alert_001").get());
  await assertFails(bobDb.collection("admin_notifications").doc("adm_alert_001").get());
  // Master Admin has full read, update (mark read), and delete access
  await assertSucceeds(masterDb.collection("admin_notifications").get());
  await assertSucceeds(
    masterDb.collection("admin_notifications").doc("adm_alert_001").update({ read: true })
  );
  await assertSucceeds(masterDb.collection("admin_notifications").doc("adm_alert_001").delete());
});

test("Automated payment-to-delivery enforces instant Live Cheer, Membership, and Boost fulfillment, 70/30 creatorWallet credits, immutable vouchers, platform_revenue, and zero-trust isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Seed Alice's creator user profile & creator_earnings doc
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        uid: ALICE_UID,
        creatorWallet: 0.0,
        creatorBalanceUsd: 0.0,
        lifetimeCreatorEarningsUsd: 0.0,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("creator_earnings").doc(ALICE_UID).set({
      creatorId: ALICE_UID,
      userId: ALICE_UID,
      creatorWallet: 0.0,
      balanceUsd: 0.0,
      lifetimeEarningsUsd: 0.0,
      shortsEarningsUsd: 0.0,
      longFormatEarningsUsd: 0.0,
      liveCheerEarningsUsd: 0.0,
      membershipEarningsUsd: 0.0,
      totalPaidOutUsd: 0.0,
      payoutThresholdUsd: 50.0,
      shortsMonetized: false,
      longFormatMonetized: false,
      adSenseProfileStatus: "PLATFORM_ADMOB_PRE_ELIGIBILITY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 1. Bob sends an automated Live Cheer ($9.99 -> $6.993 creator 70% / $2.997 platform 30%)
  await assertSucceeds(
    bobDb.collection("live_cheers").doc("cheer_auto_001").set({
      cheerId: "cheer_auto_001",
      videoId: "vid_live_99",
      creatorId: ALICE_UID,
      creatorName: "Alice Studio",
      senderUserId: BOB_UID,
      senderName: "Bob Viewer",
      senderColorHex: 0xff1e88e5,
      giftId: "GOLDEN_MIC",
      giftName: "Golden Mic",
      giftEmoji: "🎤",
      coinsAmount: 1000,
      grossAmountUsd: 9.99,
      creatorSharePercent: 70,
      platformSharePercent: 30,
      creatorShareUsd: 6.993,
      platformCommissionUsd: 2.997,
      message: "Amazing stream!",
      paymentId: "pay_RzpCheer123456",
      orderId: "order_cheer_123456",
      paymentGateway: "razorpay",
      paymentMethod: "PhonePe (UPI)",
      voucherNumber: "VZM-2026-CHEER1",
      paymentStatus: "captured",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Anti-tampering lock: viewer Bob CANNOT directly write creator_wallets, creator_earnings, or users wallet balances; Master Admin CAN
  const walletCreditDoc = {
    uid: ALICE_UID,
    creatorId: ALICE_UID,
    creatorWallet: 6.993,
    balanceUsd: 6.993,
    lifetimeEarningsUsd: 6.993,
    liveCheerEarningsUsd: 6.993,
    membershipEarningsUsd: 0.0,
    totalPaidOutUsd: 0.0,
    payoutThresholdUsd: 50.0,
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(bobDb.collection("creator_wallets").doc(ALICE_UID).set(walletCreditDoc));
  await assertSucceeds(masterDb.collection("creator_wallets").doc(ALICE_UID).set(walletCreditDoc));
  // Bob CANNOT read Alice's private creator_wallets document; Alice & Master Admin CAN
  await assertFails(bobDb.collection("creator_wallets").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("creator_wallets").doc(ALICE_UID).get());
  await assertSucceeds(masterDb.collection("creator_wallets").doc(ALICE_UID).get());

  // Bob CANNOT tamper creator_earnings or users balances; Master Admin CAN credit them cleanly
  await assertFails(
    bobDb.collection("creator_earnings").doc(ALICE_UID).update({
      creatorWallet: 6.993,
      balanceUsd: 6.993,
      lifetimeEarningsUsd: 6.993,
      liveCheerEarningsUsd: 6.993,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    masterDb.collection("creator_earnings").doc(ALICE_UID).update({
      creatorWallet: 6.993,
      balanceUsd: 6.993,
      lifetimeEarningsUsd: 6.993,
      liveCheerEarningsUsd: 6.993,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 6.993,
      creatorBalanceUsd: 6.993,
      lifetimeCreatorEarningsUsd: 6.993,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 6.993,
      creatorBalanceUsd: 6.993,
      lifetimeCreatorEarningsUsd: 6.993,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Excessive non-owner wallet tampering (+$100) MUST FAIL
  await assertFails(
    bobDb.collection("creator_wallets").doc(ALICE_UID).update({
      creatorWallet: 106.993,
      balanceUsd: 106.993,
      lifetimeEarningsUsd: 106.993,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 106.993,
      creatorBalanceUsd: 106.993,
      lifetimeCreatorEarningsUsd: 106.993,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // 2. Auto-generated digital payment voucher & Vizmo Master platform_revenue + admin_notifications
  const validVoucher = {
    voucherId: "vch_auto_001",
    voucherNumber: "VZM-2026-CHEER1",
    uid: BOB_UID,
    payerUserId: BOB_UID,
    payerName: "Bob Viewer",
    payerEmail: "bob@vizmo.app",
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    actionType: "live_cheer",
    targetId: "vid_live_99",
    itemTitle: "Golden Mic Live Cheer",
    itemSubtitle: "1000 Coins · Instant Live Chat Delivery",
    grossAmountUsd: 9.99,
    grossAmountInr: 839.0,
    creatorShareUsd: 6.993,
    platformCommissionUsd: 2.997,
    paymentGateway: "razorpay",
    paymentId: "pay_RzpCheer123456",
    orderId: "order_cheer_123456",
    paymentMethod: "PhonePe (UPI)",
    paymentStatus: "captured",
    fulfillmentStatus: "delivered",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(unauthDb.collection("payment_vouchers").doc("vch_auto_001").set(validVoucher));
  await assertSucceeds(bobDb.collection("payment_vouchers").doc("vch_auto_001").set(validVoucher));
  // Spoofing another payer's voucher fails; payer mutating issued voucher fails
  await assertFails(
    aliceDb.collection("payment_vouchers").doc("vch_spoof_001").set({
      ...validVoucher,
      voucherId: "vch_spoof_001",
    })
  );
  await assertFails(
    bobDb.collection("payment_vouchers").doc("vch_auto_001").update({
      grossAmountUsd: 0.01,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Payer, Creator, and Master Admin can read voucher
  await assertSucceeds(bobDb.collection("payment_vouchers").where("uid", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("payment_vouchers").doc("vch_auto_001").get());
  await assertSucceeds(masterDb.collection("payment_vouchers").get());

  const validRevenue = {
    revenueId: "rev_auto_001",
    sourceType: "live_cheer",
    payerUid: BOB_UID,
    payerName: "Bob Viewer",
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    targetId: "vid_live_99",
    itemTitle: "Golden Mic Live Cheer",
    grossAmountUsd: 9.99,
    grossAmountInr: 839.0,
    creatorShareUsd: 6.993,
    platformCommissionUsd: 2.997,
    paymentGateway: "razorpay",
    paymentId: "pay_RzpCheer123456",
    orderId: "order_cheer_123456",
    voucherNumber: "VZM-2026-CHEER1",
    paymentMethod: "PhonePe (UPI)",
    status: "captured",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(bobDb.collection("platform_revenue").doc("rev_auto_001").set(validRevenue));
  await assertFails(
    bobDb.collection("platform_revenue").doc("rev_auto_001").update({
      platformCommissionUsd: 0.0,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(masterDb.collection("platform_revenue").get());

  await assertSucceeds(
    bobDb.collection("admin_notifications").doc("adm_pay_001").set({
      notificationId: "adm_pay_001",
      type: "automated_payment",
      title: "Auto-Captured: Golden Mic Live Cheer",
      message: "Bob Viewer paid ₹839 via PhonePe (UPI) · Voucher VZM-2026-CHEER1",
      uid: BOB_UID,
      creatorName: "Alice Studio",
      contentType: "live_cheer",
      contentId: "vid_live_99",
      requestId: "vch_auto_001",
      read: false,
      createdAt: now,
    })
  );

  // 3. Automated Channel Membership + 70% creatorWallet credit
  await assertSucceeds(
    bobDb.collection("channel_memberships").doc(`${ALICE_UID}_${BOB_UID}`).set({
      membershipId: `${ALICE_UID}_${BOB_UID}`,
      creatorId: ALICE_UID,
      creatorName: "Alice Studio",
      creatorHandle: "@alice_vizmo",
      memberUserId: BOB_UID,
      memberName: "Bob Viewer",
      tierId: "INSIDER",
      tierName: "Channel Insider",
      monthlyPriceUsd: 4.99,
      creatorSharePercent: 70,
      platformSharePercent: 30,
      creatorShareUsd: 3.493,
      platformCommissionUsd: 1.497,
      status: "ACTIVE",
      paymentId: "pay_RzpMember654321",
      orderId: "order_mem_654321",
      paymentGateway: "google_play_billing",
      paymentMethod: "Google Play Billing",
      voucherNumber: "VZM-2026-MEM001",
      paymentStatus: "captured",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("creator_wallets").doc(ALICE_UID).update({
      creatorWallet: 10.486,
      balanceUsd: 10.486,
      lifetimeEarningsUsd: 10.486,
      membershipEarningsUsd: 3.493,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 4. Outbound creator payout requests are strictly locked to Master Admin writes (creators are READ-ONLY)
  await assertFails(
    aliceDb.collection("payout_requests").doc("payout_below_min").set({
      requestId: "payout_below_min",
      uid: ALICE_UID,
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      amountUsd: 10.48,
      paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
      linkedEmail: "alice@vizmo.app",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  const validPayout50 = {
    requestId: "payout_valid_50",
    uid: ALICE_UID,
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    amountUsd: 55.0,
    paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
    linkedEmail: "alice@vizmo.app",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("payout_requests").doc("payout_valid_50").set(validPayout50));
  await assertSucceeds(masterDb.collection("payout_requests").doc("payout_valid_50").set(validPayout50));
  // Creator cannot self-approve outbound payout; Master Admin CAN
  await assertFails(
    aliceDb.collection("payout_requests").doc("payout_valid_50").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_requests").doc("payout_valid_50").update({
      status: "PAID",
      transactionRef: "UTR_PAYOUT_998877",
      processedBy: "karmakarsonali769@gmail.com",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Dual-schedule automated payouts enforce one-time KYC payoutStatus lock, 5th ($50+ USD) & 15th (₹2,000+ INR) thresholds, and Master Admin batch disburse", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Creator creates profile with payoutStatus: unverified; CANNOT self-verify on create or update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validCreatorPayload(ALICE_UID, {
        payoutStatus: "unverified",
        adRevenueBalance: 0.0,
        fanFundingBalance: 0.0,
        fanFundingBalanceUsd: 0.0,
        totalPaidOutInr: 0.0,
      })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      payoutStatus: "verified",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Creator submits one-time KYC -> payoutStatus: pending succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      payoutStatus: "pending",
      monetizationSetupStatus: "PENDING",
      monetizationSetupCompleted: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Master Admin approves one-time KYC -> payoutStatus: verified succeeds
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).update({
      payoutStatus: "verified",
      monetizationSetupStatus: "APPROVED",
      monetizationStatus: "approved",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 2. Non-owner fan payment CANNOT directly tamper users wallet balances; Master Admin credits Stream B fanFundingBalance (INR)
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 25.0,
      creatorBalanceUsd: 25.0,
      fanFundingBalance: 2100.0,
      fanFundingBalanceUsd: 25.0,
      lifetimeCreatorEarningsUsd: 25.0,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    masterDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 25.0,
      creatorBalanceUsd: 25.0,
      fanFundingBalance: 2100.0,
      fanFundingBalanceUsd: 25.0,
      lifetimeCreatorEarningsUsd: 25.0,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      creatorWallet: 500.0,
      creatorBalanceUsd: 500.0,
      fanFundingBalance: 42000.0,
      fanFundingBalanceUsd: 500.0,
      lifetimeCreatorEarningsUsd: 500.0,
      updatedAt: new Date(Date.now() - 650),
    })
  );

  // 3. Stream A (5th of Month, Ad Revenue) & Stream B (15th of Month, Fan Funding): client writes blocked; Master Admin schedules & disburses
  const streamAPayout = {
    requestId: `auto_ad_${ALICE_UID}_202612`,
    uid: ALICE_UID,
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    payoutStream: "ad_revenue",
    scheduleDay: 5,
    currency: "USD",
    amountUsd: 64.25,
    amountInr: 5397.0,
    transferAmountUsd: 64.25,
    billingCycle: "2026-12",
    autoTriggered: true,
    payoutStatusSnapshot: "verified",
    paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
    linkedEmail: "alice@vizmo.app",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("payout_requests").doc(`auto_ad_${ALICE_UID}_202612`).set(streamAPayout));
  await assertSucceeds(masterDb.collection("payout_requests").doc(`auto_ad_${ALICE_UID}_202612`).set(streamAPayout));

  const streamBPayout = {
    requestId: `auto_fan_${ALICE_UID}_202612`,
    uid: ALICE_UID,
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    creatorName: "Alice Studio",
    creatorHandle: "@alice_vizmo",
    payoutStream: "fan_funding",
    scheduleDay: 15,
    currency: "INR",
    amountUsd: 25.0,
    amountInr: 2100.0,
    transferAmountUsd: 25.0,
    billingCycle: "2026-12",
    autoTriggered: true,
    payoutStatusSnapshot: "verified",
    paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
    linkedEmail: "alice@vizmo.app",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(aliceDb.collection("payout_requests").doc(`auto_fan_${ALICE_UID}_202612`).set(streamBPayout));
  await assertSucceeds(masterDb.collection("payout_requests").doc(`auto_fan_${ALICE_UID}_202612`).set(streamBPayout));

  // 5. Creator cannot self-disburse; Master Admin batch disburse & immutable payout_transaction succeed
  await assertFails(
    aliceDb.collection("payout_requests").doc(`auto_fan_${ALICE_UID}_202612`).update({
      status: "paid",
      batchId: "batch_fan_fake",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_requests").doc(`auto_fan_${ALICE_UID}_202612`).update({
      status: "paid",
      batchId: "batch_fan_20261215",
      transactionRef: "UTR_FAN_15TH_001",
      processedBy: "karmakarsonali769@gmail.com",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    masterDb.collection("payout_transactions").doc("ptx_fan_20261215_001").set({
      transactionId: "ptx_fan_20261215_001",
      requestId: `auto_fan_${ALICE_UID}_202612`,
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      payoutStream: "fan_funding",
      scheduleDay: 15,
      currency: "INR",
      amountUsd: 25.0,
      amountInr: 2100.0,
      transferAmountUsd: 25.0,
      billingCycle: "2026-12",
      batchId: "batch_fan_20261215",
      paymentMethod: "BANK_TRANSFER_NEFT_IMPS",
      linkedEmail: "alice@vizmo.app",
      utrReference: "UTR_FAN_15TH_001",
      processedBy: "karmakarsonali769@gmail.com",
      status: "PAID",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Settings and Languages preferences persist cleanly to users/{uid}/library/state with strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const fullAppSettings = {
    appearanceMode: "Light theme",
    restrictedMode: false,
    doubleTapSeekSeconds: 10,
    zoomToFillScreen: true,
    supervisedExperienceEnabled: false,
    contentAgeFilter: "Explore (13+)",
    appLanguage: "Bengali (বাংলা)",
    preferredAudioLanguage: "Bengali (বাংলা)",
    preferredContentLanguage: "Bengali (বাংলা)",
    remindBreakEnabled: true,
    breakReminderMinutes: 60,
    bedtimeReminderEnabled: true,
    bedtimeWindowLabel: "10:30 PM – 6:30 AM",
    notifySubscriptions: true,
    notifyRecommended: true,
    notifyCommentsReplies: true,
    notifyLiveStreams: true,
    notifyDigestOnly: false,
    pauseWatchHistory: false,
    pauseSearchHistory: false,
    keepSubscriptionsPrivate: true,
    keepSavedPlaylistsPrivate: true,
    personalizedAdsEnabled: true,
    mobileVideoQuality: "Auto (recommended)",
    wifiVideoQuality: "Higher picture quality",
    autoplayNextVideo: true,
    playbackInFeeds: "Wi-Fi only",
    pictureInPicture: true,
    defaultPlaybackSpeed: "1.0x (Normal)",
    captionsEnabled: true,
    captionLanguage: "Bengali (বাংলা)",
    captionTextSize: "Medium",
    captionStyle: "Default (White on dark)",
    dataSavingMode: true,
    reduceVideoQualityOnMobile: true,
    reduceDownloadQuality: true,
    uploadOverWifiOnly: true,
    downloadQuality: "High (720p)",
    downloadOverWifiOnly: true,
    smartDownloadsEnabled: true,
    liveChatDefaultView: "Top chat",
    holdPotentiallyInappropriateChat: true,
    showLiveGiftAnimations: true,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("library").doc("state").set({
      userId: ALICE_UID,
      subscribedChannelIds: [],
      likedVideoIds: [],
      dislikedVideoIds: [],
      watchLaterIds: [],
      likedShortIds: [],
      historyVideoIds: [],
      categoryInterests: { TECH: 5 },
      appSettings: fullAppSettings,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("library").doc("state").update({
      appSettings: {
        ...fullAppSettings,
        appLanguage: "Hindi (हिन्दी)",
        preferredContentLanguage: "Assamese (অসমীয়া)",
        captionLanguage: "Auto-translate",
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("library").doc("state").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("library").doc("state").update({
      appSettings: { appLanguage: "Tampered" },
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Security hardening: strict creator payout details isolation, approved KYC lock, ad impression anti-tampering, strike lock, and server-clock rate limits", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const masterDb = testEnv.authenticatedContext("master_admin_uid", {
    email: "karmakarsonali769@gmail.com",
    email_verified: true,
    admin: true,
  }).firestore();
  const now = new Date(Date.now() - 1500);

  // 1. Creator payout details vaults (Bank Account + IFSC + UPI ID) — owner + Master Admin only
  const validPayoutDetails = {
    userId: ALICE_UID,
    creatorId: ALICE_UID,
    accountHolderName: "Sonali Karmakar",
    bankName: "State Bank of India",
    accountNumber: "123456789012",
    ifscCode: "SBIN0001234",
    upiId: "sonali.creator@oksbi",
    panNumber: "ABCDE1234F",
    kycStatus: "PENDING",
    createdAt: now,
    updatedAt: now,
  };

  // Invalid UPI format rejected
  await assertFails(
    aliceDb.collection("creator_payout_details").doc(ALICE_UID).set({
      ...validPayoutDetails,
      upiId: "bad-upi-no-at",
    })
  );
  // Owner cannot self-approve KYC on create
  await assertFails(
    aliceDb.collection("creator_payout_details").doc(ALICE_UID).set({
      ...validPayoutDetails,
      kycStatus: "APPROVED",
    })
  );
  // Valid owner write succeeds on both top-level and subcollection vaults
  await assertSucceeds(
    aliceDb.collection("creator_payout_details").doc(ALICE_UID).set(validPayoutDetails)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payout_details").doc("primary").set(validPayoutDetails)
  );

  // Owner & Master Admin can read; other authenticated user (Bob) & unauthenticated users are DENIED
  await assertSucceeds(aliceDb.collection("creator_payout_details").doc(ALICE_UID).get());
  await assertSucceeds(masterDb.collection("creator_payout_details").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("creator_payout_details").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("creator_payout_details").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("payout_details").doc("primary").get());
  await assertSucceeds(masterDb.collection("users").doc(ALICE_UID).collection("payout_details").doc("primary").get());

  // Master Admin approves payout details -> owner can NO LONGER tamper or overwrite bank/UPI details
  await assertSucceeds(
    masterDb.collection("creator_payout_details").doc(ALICE_UID).update({
      kycStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    aliceDb.collection("creator_payout_details").doc(ALICE_UID).update({
      upiId: "attacker@upi",
      kycStatus: "PENDING",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // 2. Approved kyc_requests lock: once Master Admin approves KYC, creator cannot overwrite bank details
  await assertSucceeds(
    aliceDb.collection("kyc_requests").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userId: ALICE_UID,
      creatorId: ALICE_UID,
      creatorName: "Sonali Studio",
      creatorHandle: "@sonalistudio",
      creatorEmail: "sonali@vizmo.app",
      accountHolderName: "Sonali Karmakar",
      bankName: "State Bank of India",
      maskedAccountNumber: "XXXXXX1234",
      ifscCode: "SBIN0001234",
      panNumber: "ABCDE1234F",
      upiId: "sonali.creator@oksbi",
      streetAddress: "12 Park Street",
      cityDistrict: "Kolkata",
      state: "West Bengal",
      pinCode: "700016",
      contactPhone: "9876543210",
      fullAddress: "12 Park Street, Kolkata, West Bengal 700016",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    masterDb.collection("kyc_requests").doc(ALICE_UID).update({
      status: "approved",
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    aliceDb.collection("kyc_requests").doc(ALICE_UID).update({
      ifscCode: "HDFC0009999",
      status: "pending",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Ad impressions & revenue ledger anti-tampering (block self-farming, inflated gross, batch > 1, wrong split)
  const validAdReport = {
    reportId: "adr_sec_valid",
    adUnitId: "ca-app-pub-vizmo/shorts",
    adFormat: "SHORTS_VERTICAL_INTERSTITIAL",
    surface: "SHORTS_VERTICAL_FEED",
    videoId: "short_sec_1",
    creatorId: ALICE_UID,
    viewerUserId: BOB_UID,
    formatType: "SHORTS",
    beneficiary: "CREATOR_PARTNER",
    grossRevenueUsd: 0.02,
    creatorRevenueUsd: 0.014,
    platformRevenueUsd: 0.006,
    impressionsCount: 1,
    createdAt: now,
    updatedAt: now,
  };
  // Legitimate non-owner impression passes
  await assertSucceeds(bobDb.collection("ad_reports").doc("adr_sec_valid").set(validAdReport));
  // Self-impression farming (creatorId == viewerUserId) DENIED
  await assertFails(
    aliceDb.collection("ad_reports").doc("adr_sec_self").set({
      ...validAdReport,
      reportId: "adr_sec_self",
      viewerUserId: ALICE_UID,
    })
  );
  // Inflated gross revenue ($4.00 > $0.50 cap) DENIED
  await assertFails(
    bobDb.collection("ad_reports").doc("adr_sec_inflated").set({
      ...validAdReport,
      reportId: "adr_sec_inflated",
      grossRevenueUsd: 4.0,
      creatorRevenueUsd: 2.8,
      platformRevenueUsd: 1.2,
    })
  );
  // Batch impression count > 1 DENIED
  await assertFails(
    bobDb.collection("ad_reports").doc("adr_sec_batch").set({
      ...validAdReport,
      reportId: "adr_sec_batch",
      impressionsCount: 5,
    })
  );
  // Tampered split (creatorRevenueUsd = 100% instead of 70%) DENIED
  await assertFails(
    bobDb.collection("ad_reports").doc("adr_sec_badsplit").set({
      ...validAdReport,
      reportId: "adr_sec_badsplit",
      creatorRevenueUsd: 0.02,
      platformRevenueUsd: 0.0,
    })
  );
  // Self-farming on revenue_ledger DENIED
  await assertFails(
    aliceDb.collection("revenue_ledger").doc("rev_sec_self").set({
      entryId: "rev_sec_self",
      videoId: "short_sec_1",
      creatorId: ALICE_UID,
      viewerUserId: ALICE_UID,
      formatType: "SHORTS",
      beneficiary: "CREATOR_PARTNER",
      creatorSharePercent: 70,
      platformSharePercent: 30,
      grossRevenueUsd: 0.02,
      creatorRevenueUsd: 0.014,
      platformRevenueUsd: 0.006,
      adUnitType: "INTERSTITIAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Fan-funding self-dealing blocked (Alice cannot cheer herself)
  await assertFails(
    aliceDb.collection("live_cheers").doc("cheer_self_01").set({
      cheerId: "cheer_self_01",
      videoId: "live_1",
      creatorId: ALICE_UID,
      creatorName: "Alice",
      senderUserId: ALICE_UID,
      senderName: "Alice",
      senderColorHex: 0xff1e88e5,
      giftId: "FIRE",
      giftName: "Fire",
      giftEmoji: "🔥",
      coinsAmount: 100,
      grossAmountUsd: 1.0,
      creatorSharePercent: 70,
      platformSharePercent: 30,
      creatorShareUsd: 0.7,
      platformCommissionUsd: 0.3,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. Strike & Safety Report anti-self-dismissal (owner cannot dismiss their own strike)
  const deadline = new Date(Date.now() + 24 * 3600 * 1000);
  await assertSucceeds(
    aliceDb.collection("strikes").doc("strike_lock_01").set({
      strikeId: "strike_lock_01",
      uid: ALICE_UID,
      creatorName: "Alice",
      contentId: "vid_x",
      contentType: "video",
      contentTitle: "Clip",
      violationCategory: "COPYRIGHT_MUSIC",
      reason: "Matched audio",
      status: "strike_locked",
      strikeLocked: true,
      strikeNumber: 1,
      correctionDeadlineAt: deadline,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("strikes").doc("strike_lock_01").update({
      status: "dismissed",
      strikeLocked: false,
      strikeNumber: 0,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Master Admin CAN resolve/dismiss strikes
  await assertSucceeds(
    masterDb.collection("strikes").doc("strike_lock_01").update({
      status: "dismissed",
      strikeLocked: false,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 6. Server-clock rate_limits collection enforces cooldown
  const rutPath = require.resolve("@firebase/rules-unit-testing");
  const firebaseCompat = require(require.resolve("firebase/compat/app", { paths: [rutPath] })).default;
  require(require.resolve("firebase/compat/firestore", { paths: [rutPath] }));
  const serverTs = firebaseCompat.firestore.FieldValue.serverTimestamp();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rate_limits").doc("ad_impression").set({
      userId: ALICE_UID,
      actionKey: "ad_impression",
      lastActionAt: serverTs,
      cooldownSeconds: 10,
      actionCount: 1,
    })
  );
  // Immediate second write within 10s cooldown MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rate_limits").doc("ad_impression").update({
      lastActionAt: serverTs,
      actionCount: 2,
    })
  );
});








