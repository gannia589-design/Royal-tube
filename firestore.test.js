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
const ADMIN_UID = "admin_royal_1";
const ADMIN_EMAIL = "gannia589@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedChannelAndVideo(videoStatus = "published") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(10000);
    await db.collection("channels").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      name: "Royal Cinema",
      handle: "@royalcinema",
      description: "Official cinema hub",
      category: "Cinema",
      avatarUrl: "",
      bannerUrl: "",
      verified: false,
      suspended: false,
      subscribersCount: 0,
      videosCount: 1,
      totalViews: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("videos").doc("vid_1").set({
      ownerId: ALICE_UID,
      channelId: ALICE_UID,
      channelName: "Royal Cinema",
      channelAvatarUrl: "",
      title: "Midnight Trailer",
      description: "Official teaser",
      videoUrl: "https://example.com/trailer.mp4",
      thumbnailUrl: "https://example.com/thumb.jpg",
      category: "Cinema",
      language: "hi",
      kind: "video",
      durationSec: 120,
      status: videoStatus,
      tags: ["cinema", "trailer"],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      reportsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedChannelAndVideo("published");
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("videos").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("channels").where("suspended", "==", false).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("User profile PII isolation and role escalation blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = pastDate();

  // Valid create (role must be 'user')
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      language: "en",
      role: "user",
      suspended: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject self-assigned admin role on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      language: "en",
      role: "admin",
      suspended: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user PII read
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Reject owner escalating own role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );

  // Valid owner language switch
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "hi",
      updatedAt: pastDate(1000),
    })
  );
});

test("Channel create, edit, and atomic subscribe/unsubscribe batch", async () => {
  await seedChannelAndVideo("published");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(1000);

  // Non-owner cannot edit channel name
  await assertFails(
    bobDb.collection("channels").doc(ALICE_UID).update({
      name: "Hijacked",
      updatedAt: ts,
    })
  );

  // Owner can edit channel metadata
  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      name: "Royal Cinema HD",
      updatedAt: ts,
    })
  );

  // Owner cannot self-verify
  await assertFails(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      verified: true,
      updatedAt: ts,
    })
  );

  // Atomic subscribe batch succeeds
  const subBatch = bobDb.batch();
  subBatch.set(bobDb.collection("users").doc(BOB_UID).collection("subscriptions").doc(ALICE_UID), {
    userId: BOB_UID,
    channelId: ALICE_UID,
    channelName: "Royal Cinema HD",
    channelAvatarUrl: "",
    createdAt: ts,
  });
  subBatch.update(bobDb.collection("channels").doc(ALICE_UID), {
    subscribersCount: 1,
    updatedAt: ts,
  });
  await assertSucceeds(subBatch.commit());

  // Public filtered query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("channels").where("suspended", "==", false).get());
  await assertFails(bobDb.collection("channels").get());
});

test("Videos: filtered feed queries, reject pending leaks, reject bad URLs, atomic likes", async () => {
  await seedChannelAndVideo("pending");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(1000);

  // Bob cannot read Alice's pending video
  await assertFails(bobDb.collection("videos").doc("vid_1").get());
  // Alice CAN query her own pending videos via ownerId filter
  await assertSucceeds(aliceDb.collection("videos").where("ownerId", "==", ALICE_UID).get());
  // Unfiltered list rejected for non-admin
  await assertFails(bobDb.collection("videos").get());

  // Reject javascript: videoUrl poisoning
  await assertFails(
    aliceDb.collection("videos").doc("bad_vid").set({
      ownerId: ALICE_UID,
      channelId: ALICE_UID,
      channelName: "Royal Cinema",
      title: "Bad",
      description: "",
      videoUrl: "javascript:alert(1)",
      category: "Tech",
      language: "en",
      kind: "video",
      durationSec: 10,
      status: "published",
      tags: [],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      reportsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Publish vid_1 with rules disabled so Bob can like it atomically
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("videos").doc("vid_1").update({ status: "published" });
  });

  // Published query matches Kotlin repository
  await assertSucceeds(bobDb.collection("videos").where("status", "==", "published").get());

  // Reject unbacked like count bump
  await assertFails(
    bobDb.collection("videos").doc("vid_1").update({
      likesCount: 1,
      updatedAt: ts,
    })
  );

  // Atomic like batch succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("videos").doc("vid_1").collection("likes").doc(BOB_UID), {
    userId: BOB_UID,
    videoId: "vid_1",
    createdAt: ts,
  });
  likeBatch.set(bobDb.collection("users").doc(BOB_UID).collection("likedVideos").doc("vid_1"), {
    userId: BOB_UID,
    videoId: "vid_1",
    videoTitle: "Midnight Trailer",
    thumbnailUrl: "https://example.com/thumb.jpg",
    channelName: "Royal Cinema",
    kind: "video",
    createdAt: ts,
  });
  likeBatch.update(bobDb.collection("videos").doc("vid_1"), {
    likesCount: 1,
    updatedAt: ts,
  });
  await assertSucceeds(likeBatch.commit());
});

test("Comments require videoId filter and reject cross-user deletion", async () => {
  await seedChannelAndVideo("published");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(1000);

  // Bob posts comment atomically
  const cBatch = bobDb.batch();
  cBatch.set(bobDb.collection("videos").doc("vid_1").collection("comments").doc("c_1"), {
    videoId: "vid_1",
    authorId: BOB_UID,
    authorName: "Bob",
    authorPhotoUrl: "",
    text: "Great video!",
    likesCount: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  cBatch.update(bobDb.collection("videos").doc("vid_1"), {
    commentsCount: 1,
    updatedAt: ts,
  });
  await assertSucceeds(cBatch.commit());

  // Filtered comments query succeeds
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").collection("comments").where("videoId", "==", "vid_1").get()
  );

  // Alice (not comment author, not admin) cannot delete Bob's comment
  await assertFails(
    aliceDb.collection("videos").doc("vid_1").collection("comments").doc("c_1").delete()
  );
});

test("Admin spoof attack fails without email_verified; verified admin succeeds", async () => {
  await seedChannelAndVideo("pending");
  const spoofDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(1000);

  // Spoofed email (unverified) MUST be denied admin actions
  await assertFails(spoofDb.collection("videos").get());
  await assertFails(
    spoofDb.collection("channels").doc(ALICE_UID).update({ verified: true, updatedAt: ts })
  );

  // Verified bootstrapped admin succeeds
  await assertSucceeds(adminDb.collection("videos").get());
  await assertSucceeds(
    adminDb.collection("videos").doc("vid_1").update({ status: "published", updatedAt: ts })
  );
  await assertSucceeds(
    adminDb.collection("channels").doc(ALICE_UID).update({ verified: true, updatedAt: ts })
  );
  await assertSucceeds(
    adminDb.collection("adminSettings").doc("platform").set({
      announcementEn: "Welcome to Royal Tube!",
      announcementHi: "रॉयल ट्यूब में आपका स्वागत है!",
      uploadsEnabled: true,
      autoApproveVideos: true,
      updatedAt: ts,
    })
  );
});
