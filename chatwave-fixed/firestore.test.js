const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

// 1. Unauthenticated bounds
test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("publicUsers").where("searchable", "==", true).get());
  await assertFails(unauth.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("statuses").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("communities").where("visibility", "==", "public").get());
  await assertFails(
    unauth.collection("publicUsers").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      about: "Hi",
      photoUrl: "",
      online: true,
      searchable: true,
      lastSeen: pastDate(),
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

// 2. Public User Profile & Private Settings isolation
test("PublicUserProfile: owner can create/update; others can list searchable; cannot spoof or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("publicUsers").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice Rahman",
      about: "Hey there! I am using ChatWave.",
      photoUrl: "",
      online: true,
      searchable: true,
      lastSeen: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query searchable directory
  await assertSucceeds(
    bobDb.collection("publicUsers").where("searchable", "==", true).get()
  );

  // Unfiltered query on publicUsers fails
  await assertFails(bobDb.collection("publicUsers").get());

  // Bob cannot overwrite Alice's profile
  await assertFails(
    bobDb.collection("publicUsers").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    bobDb.collection("publicUsers").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      about: "Hi",
      photoUrl: "",
      online: true,
      searchable: true,
      isAdmin: true,
      lastSeen: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("publicUsers").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      about: "Hi",
      photoUrl: "",
      online: true,
      searchable: true,
      lastSeen: now,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("UserSettings (PII): strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      darkMode: "system",
      wallpaperKey: "default",
      readReceipts: true,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").update({
      darkMode: "dark",
      updatedAt: pastDate(),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").get()
  );
});

// 3. Chats & Messages
test("Chats & Messages: members can chat, react, vote; non-members blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(8000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      chatType: "direct",
      title: "",
      groupAbout: "",
      photoUrl: "",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberPhotos: { [ALICE_UID]: "", [BOB_UID]: "" },
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageType: "text",
      lastMessageTime: now,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      favoriteBy: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("chats").get());

  // Non-member Charlie cannot read or list Alice/Bob's chat
  await assertFails(charlieDb.collection("chats").doc(chatId).get());

  // Alice sends a message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Assalamu Alaikum!",
      messageType: "text",
      replyToMessageId: "",
      replyToSenderName: "",
      replyToText: "",
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deletedForEveryone: false,
      pollQuestion: "",
      pollOptions: [],
      pollVotes: {},
      sharedContactUid: "",
      sharedContactName: "",
      locationName: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob reads messages with memberUids filter
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob reacts & marks read
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "❤️" },
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(),
    })
  );

  // Bob updates chat lastMessage preview
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).update({
      lastMessageText: "Assalamu Alaikum!",
      lastMessageSenderId: ALICE_UID,
      lastMessageType: "text",
      lastMessageTime: pastDate(),
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      updatedAt: pastDate(),
    })
  );

  // Bob cannot delete Alice's message for everyone
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "This message was deleted",
      deletedForEveryone: true,
      updatedAt: pastDate(),
    })
  );

  // Charlie cannot read or send messages in Alice/Bob chat
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_2").set({
      chatId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      text: "Intruder",
      messageType: "text",
      replyToMessageId: "",
      replyToSenderName: "",
      replyToText: "",
      reactions: {},
      readBy: [CHARLIE_UID],
      starredBy: [],
      deletedForEveryone: false,
      pollQuestion: "",
      pollOptions: [],
      pollVotes: {},
      sharedContactUid: "",
      sharedContactName: "",
      locationName: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

// 4. Statuses, Communities, Calls
test("Statuses, Communities, and CallLogs enforce ownership and query filters", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorPhotoUrl: "",
      contentText: "Enjoying coffee!",
      backgroundHex: "#008069",
      fontStyle: "sans",
      viewedBy: [ALICE_UID],
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("statuses").where("visibility", "==", "public").get()
  );
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").update({
      viewedBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(),
    })
  );
  await assertFails(bobDb.collection("statuses").doc("st_1").delete());

  // Community
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_1").set({
      name: "Dhaka Developers",
      description: "Android & Compose builders",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID],
      announcementChatId: "",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("communities").doc("comm_1").update({
      name: "Hijacked Name",
      updatedAt: pastDate(),
    })
  );

  // Call logs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").set({
      userId: ALICE_UID,
      peerUid: BOB_UID,
      peerName: "Bob",
      peerPhotoUrl: "",
      callType: "video",
      direction: "outgoing",
      durationSeconds: 45,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("calls").get()
  );
});
