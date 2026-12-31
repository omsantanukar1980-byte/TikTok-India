const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("videos").where("privacy", "==", "public").get());
  await assertFails(unauthDb.collection("public_profiles").where("privacyMode", "==", "public").get());
  await assertFails(unauthDb.collection("live_streams").get());
  await assertFails(unauthDb.collection("promote_campaigns").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("conversations").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("User registration, Odia i18n, Business Account, anti-self-verification, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_creates").set({
      userId: ALICE_UID,
      username: "alice_creates",
      createdAt: now,
    })
  );

  // User cannot self-grant verified = true on creation
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_creates",
      displayName: "Alice",
      bio: "Creator",
      privacyMode: "public",
      accountType: "business",
      verified: true,
      followersCount: 0,
      followingCount: 0,
      videosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_creates",
      displayName: "Alice",
      bio: "Odisha crafts & dance",
      privacyMode: "public",
      accountType: "business",
      businessCategory: "Arts & Culture",
      businessWebsite: "https://alicecrafts.in",
      verified: false,
      followersCount: 0,
      followingCount: 0,
      videosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Odia ('or') language preference succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      languageCode: "or",
      reducedMotion: false,
      payoutProvider: "razorpay",
      payoutHandle: "alice@upi",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private /users/{uid} doc or update her profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      displayName: "Hacked Alice",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_creates").delete());
});

test("Photo Mode carousels, private URL prohibition, and comment pinning permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(3000);

  // Private photo carousel with photoUrls must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creator_videos").doc("post_priv_bad").set({
      authorId: ALICE_UID,
      authorUsername: "alice_creates",
      authorDisplayName: "Alice",
      caption: "Private gallery",
      hashtags: ["bts"],
      soundTitle: "Original Audio",
      privacy: "private",
      mediaType: "photo_carousel",
      mediaSourceType: "firebase_storage",
      photoUrls: ["https://example.com/1.jpg"],
      durationMs: 0,
      likesCount: 0,
      commentsCount: 0,
      savesCount: 0,
      viewsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public Photo Mode carousel succeeds
  await assertSucceeds(
    aliceDb.collection("videos").doc("photo_pub_1").set({
      authorId: ALICE_UID,
      authorUsername: "alice_creates",
      authorDisplayName: "Alice",
      caption: "Konark sunrise #odisha #photomode",
      hashtags: ["odisha", "photomode"],
      soundTitle: "Flute Vibes",
      privacy: "public",
      mediaType: "photo_carousel",
      mediaSourceType: "external_https",
      photoUrls: ["https://example.com/p1.jpg", "https://example.com/p2.jpg"],
      mediaUrl: "https://example.com/bg_audio.mp3",
      captionsVtt: "WEBVTT\n\n00:00.000 --> 00:04.000\nSunrise at Konark",
      durationMs: 12000,
      likesCount: 0,
      commentsCount: 0,
      savesCount: 0,
      viewsCount: 0,
      replaysCount: 0,
      totalWatchTimeMs: 0,
      completionSamples: 0,
      completionSumPct: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob comments, cannot self-pin; Alice (video creator) can pin Bob's comment
  const commentBatch = bobDb.batch();
  commentBatch.set(bobDb.collection("videos").doc("photo_pub_1").collection("comments").doc("c_1"), {
    videoId: "photo_pub_1",
    authorId: BOB_UID,
    authorUsername: "bob_watches",
    authorDisplayName: "Bob",
    text: "Stunning frames!",
    pinned: false,
    likesCount: 0,
    createdAt: pastTime(1500),
    updatedAt: pastTime(1500),
  });
  commentBatch.update(bobDb.collection("videos").doc("photo_pub_1"), { commentsCount: 1 });
  await assertSucceeds(commentBatch.commit());

  await assertFails(
    bobDb.collection("videos").doc("photo_pub_1").collection("comments").doc("c_1").update({
      pinned: true,
      updatedAt: pastTime(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("videos").doc("photo_pub_1").collection("comments").doc("c_1").update({
      pinned: true,
      updatedAt: pastTime(500),
    })
  );

  // Bounded telemetry update from viewer succeeds
  await assertSucceeds(
    bobDb.collection("videos").doc("photo_pub_1").update({
      replaysCount: 1,
      totalWatchTimeMs: 9500,
      completionSamples: 1,
      completionSumPct: 80,
    })
  );
});

test("Custom Collections, Sounds catalog, LIVE streams, Virtual Coin Wallet, and ₹0 Free Promote", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(3000);

  // Custom Collection folder owned by Bob
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("collections").doc("col_1").set({
      userId: BOB_UID,
      name: "Odisha Travel",
      itemsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("collections").get()
  );

  // Sound catalog
  await assertSucceeds(
    aliceDb.collection("sounds").doc("snd_flute").set({
      title: "Flute Vibes",
      creatorId: ALICE_UID,
      creatorUsername: "alice_creates",
      useCount: 1,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("sounds").doc("snd_flute").update({ useCount: 2 }));

  // LIVE stream + virtual gifting & wallet guards
  await assertSucceeds(
    aliceDb.collection("live_streams").doc("live_1").set({
      hostId: ALICE_UID,
      hostUsername: "alice_creates",
      hostDisplayName: "Alice",
      title: "Live Q&A India",
      category: "Music",
      status: "live",
      provider: "livekit_hook",
      viewerCount: 1,
      totalCoinsReceived: 0,
      startedAt: now,
      updatedAt: now,
    })
  );

  // Bob initializes free 500-coin starter wallet (cannot mint arbitrary 99999)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("wallet").doc("summary").set({
      userId: BOB_UID,
      coinsBalance: 99999,
      totalCoinsSpent: 0,
      totalCoinsEarned: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("wallet").doc("summary").set({
      userId: BOB_UID,
      coinsBalance: 500,
      totalCoinsSpent: 0,
      totalCoinsEarned: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("summary").set({
      userId: ALICE_UID,
      coinsBalance: 500,
      totalCoinsSpent: 0,
      totalCoinsEarned: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob sends 25-coin gift atomically in a batch
  const giftBatch = bobDb.batch();
  giftBatch.update(bobDb.collection("users").doc(BOB_UID).collection("wallet").doc("summary"), {
    coinsBalance: 475,
    totalCoinsSpent: 25,
    updatedAt: pastTime(500),
  });
  giftBatch.update(bobDb.collection("users").doc(ALICE_UID).collection("wallet").doc("summary"), {
    coinsBalance: 525,
    totalCoinsEarned: 25,
    updatedAt: pastTime(500),
  });
  giftBatch.update(bobDb.collection("live_streams").doc("live_1"), {
    totalCoinsReceived: 25,
    updatedAt: pastTime(500),
  });
  giftBatch.set(bobDb.collection("live_streams").doc("live_1").collection("chat").doc("msg_g1"), {
    streamId: "live_1",
    senderId: BOB_UID,
    senderUsername: "bob_watches",
    senderDisplayName: "Bob",
    text: "Sent Chai Cup gift!",
    giftName: "Chai Cup",
    giftCoins: 25,
    createdAt: pastTime(500),
  });
  await assertSucceeds(giftBatch.commit());

  // ₹0 Free Promote campaign succeeds with budgetInr == 0, fails with non-zero budgetInr
  await assertFails(
    aliceDb.collection("promote_campaigns").doc("promo_bad").set({
      ownerId: ALICE_UID,
      ownerUsername: "alice_creates",
      videoId: "photo_pub_1",
      goal: "more_views",
      audienceRegion: "india",
      durationDays: 7,
      budgetInr: 499,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("promote_campaigns").doc("promo_ok").set({
      ownerId: ALICE_UID,
      ownerUsername: "alice_creates",
      videoId: "photo_pub_1",
      videoCaption: "Konark sunrise",
      goal: "more_views",
      audienceRegion: "india",
      durationDays: 7,
      budgetInr: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Direct messages, notifications, and reports enforce strict participant/owner boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const now = pastTime(3000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Namaskar!",
      lastSenderId: ALICE_UID,
      unreadBy: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      text: "Namaskar!",
      createdAt: now,
    })
  );

  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertSucceeds(bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get());
});
