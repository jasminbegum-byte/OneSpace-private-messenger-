const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "jasminbegum7345@gmail.com";
const ALICE_UID = "alice_uid_2";
const BOB_UID = "bob_uid_3";
const CAROL_UID = "carol_uid_4";
const DAVE_UID = "dave_uid_5";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 300000) {
  return new Date(Date.now() + offsetMs);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("conversations").get());
  await assertFails(unauthDb.collection("media_items").get());
  await assertFails(unauthDb.collection("download_requests").get());
  await assertFails(unauthDb.collection("calls").get());
  await assertFails(unauthDb.collection("security_events").get());
  await assertFails(unauthDb.collection("system").doc("config").get());
});

test("Owner authentication requires verified owner email; spoofing fails", async () => {
  const spoofedOwnerDb = testEnv.authenticatedContext(ALICE_UID, {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();

  const now = pastDate();
  await assertFails(
    spoofedOwnerDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Spoofer",
      role: "OWNER",
      status: "APPROVED",
      approvedReaders: [ALICE_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    spoofedOwnerDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: OWNER_EMAIL,
      createdAt: now,
    })
  );

  const realOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    realOwnerDb.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "Owner",
      role: "OWNER",
      status: "APPROVED",
      approvedReaders: [OWNER_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    realOwnerDb.collection("system").doc("config").set({
      maxTotalAccounts: 4,
      approvedMemberCount: 0,
      ownerUid: OWNER_UID,
      screenshotProtection: true,
      hideNotificationPreviews: true,
      blockCopyPaste: true,
      defaultLowBandwidth: false,
      updatedAt: now,
    })
  );
});

test("Non-owner cannot self-assign OWNER or APPROVED status; PII is isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  const now = pastDate();

  // Reject self-assigned APPROVED or OWNER
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "MEMBER",
      status: "APPROVED",
      approvedReaders: [],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      phoneLast4: "4321",
      phoneVerified: true,
      role: "MEMBER",
      status: "PENDING",
      approvedReaders: [],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice writes isolated PII
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      uid: ALICE_UID,
      phoneNumber: "+8801712344321",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's PII
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Owner CAN read Alice's PII for approval review
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Alice cannot approve herself or inject ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Messaging, query alignment, media sharing, and owner download permission workflow", async () => {
  const now = pastDate(10000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  // Seed approved Owner and Alice
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "Owner",
      role: "OWNER",
      status: "APPROVED",
      approvedReaders: [OWNER_UID, ALICE_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "MEMBER",
      status: "APPROVED",
      approvedReaders: [OWNER_UID, ALICE_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("conversations").doc("conv_1").set({
      participantUids: [OWNER_UID, ALICE_UID],
      title: "Private Chat",
      groupChat: false,
      lastMessagePreview: "Hello",
      lastMessageSenderId: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Filtered query succeeds; unfiltered query fails; Bob (non-participant) fails
  await assertSucceeds(
    aliceDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("conversations").get());
  await assertFails(
    bobDb.collection("conversations").doc("conv_1").get()
  );

  // Send message in conversation
  await assertSucceeds(
    ownerDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      conversationId: "conv_1",
      senderId: OWNER_UID,
      senderName: "Owner",
      participantUids: [OWNER_UID, ALICE_UID],
      messageType: "TEXT",
      ciphertext: "EncryptedHello==",
      deliveryStatus: "SENT",
      deliveredTo: [OWNER_UID],
      readBy: [OWNER_UID],
      deletedForAll: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Alice marks message delivered/read
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      deliveryStatus: "READ",
      deliveredTo: [OWNER_UID, ALICE_UID],
      readBy: [OWNER_UID, ALICE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Owner shares protected photo
  await assertSucceeds(
    ownerDb.collection("media_items").doc("media_1").set({
      conversationId: "conv_1",
      senderId: OWNER_UID,
      senderName: "Owner",
      participantUids: [OWNER_UID, ALICE_UID],
      mediaType: "PHOTO",
      mimeType: "image/jpeg",
      thumbnailBase64: "thumb_data",
      encryptedDataBase64: "full_data",
      fileSizeBytes: 12000,
      requiresOwnerApproval: true,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Alice requests download permission
  await assertSucceeds(
    aliceDb.collection("download_requests").doc("req_1").set({
      mediaId: "media_1",
      conversationId: "conv_1",
      mediaOwnerId: OWNER_UID,
      ownerUid: OWNER_UID,
      requesterId: ALICE_UID,
      requesterName: "Alice",
      status: "PENDING",
      singleUseToken: "",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Alice CANNOT approve her own download request
  await assertFails(
    aliceDb.collection("download_requests").doc("req_1").update({
      status: "APPROVED",
      singleUseToken: "forged_token",
      tokenExpiresAt: futureDate(),
      decidedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Owner approves request with single-use token
  await assertSucceeds(
    ownerDb.collection("download_requests").doc("req_1").update({
      status: "APPROVED",
      singleUseToken: "one_time_secret_token_abc",
      tokenExpiresAt: futureDate(),
      decidedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Alice consumes single-use token once
  await assertSucceeds(
    aliceDb.collection("download_requests").doc("req_1").update({
      status: "CONSUMED",
      updatedAt: pastDate(500),
    })
  );

  // Consumed state is terminally locked
  await assertFails(
    aliceDb.collection("download_requests").doc("req_1").update({
      status: "APPROVED",
      updatedAt: pastDate(200),
    })
  );
});

test("WebRTC call signaling & immutable security events", async () => {
  const now = pastDate(5000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "Owner",
      role: "OWNER",
      status: "APPROVED",
      approvedReaders: [OWNER_UID, ALICE_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "MEMBER",
      status: "APPROVED",
      approvedReaders: [OWNER_UID, ALICE_UID],
      sessionEpoch: 1,
      online: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  await assertSucceeds(
    ownerDb.collection("calls").doc("call_1").set({
      callerId: OWNER_UID,
      callerName: "Owner",
      calleeId: ALICE_UID,
      calleeName: "Alice",
      participantUids: [OWNER_UID, ALICE_UID],
      callType: "VIDEO",
      status: "RINGING",
      offerSdp: "v=0...",
      answerSdp: "",
      lowBandwidthMode: false,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      answerSdp: "v=0 answer...",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    ownerDb.collection("calls").doc("call_1").collection("ice_candidates").doc("ice_1").set({
      senderId: OWNER_UID,
      participantUids: [OWNER_UID, ALICE_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      sdp: "candidate:1 1 UDP 2122260223 192.168.1.1 54321 typ host",
      createdAt: pastDate(900),
    })
  );

  // Security event: Alice can log, cannot read/list; Owner can list, nobody can delete
  await assertSucceeds(
    aliceDb.collection("security_events").doc("evt_1").set({
      actorUid: ALICE_UID,
      actorName: "Alice",
      eventType: "DOWNLOAD_REQUESTED",
      targetUid: OWNER_UID,
      details: "Requested download for media_1",
      createdAt: pastDate(500),
    })
  );
  await assertFails(aliceDb.collection("security_events").get());
  await assertSucceeds(ownerDb.collection("security_events").get());
  await assertFails(ownerDb.collection("security_events").doc("evt_1").delete());
});
