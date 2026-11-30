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

async function seedServerAuthRecords() {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice Morgan",
      email: "alice@example.com",
      emailVerified: true,
      profileCompleted: true,
      username: "Alice_Dev",
      usernameNormalized: "alice_dev",
      gender: "Female",
      dateOfBirth: "10/05/1998",
      createdAt: created,
      updatedAt: created,
    });
    await adminDb.collection("usernames").doc("alice_dev").set({
      userId: ALICE_UID,
      username: "Alice_Dev",
      displayName: "Alice Morgan",
      createdAt: created,
    });
    await adminDb.collection("auth_otp_challenges").doc("ch_1").set({
      purpose: "SIGNUP",
      otpHash: "abcdef",
    });
    await adminDb.collection("auth_tokens").doc("tok_1").set({
      purpose: "SIGNUP",
      tokenHash: "123456",
    });
    await adminDb.collection("auth_rate_limits").doc("rl_1").set({
      count: 1,
    });
  });
}

test("Server-only OTP, token, and rate-limit collections block all client read/write access", async () => {
  await seedServerAuthRecords();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  for (const col of ["auth_otp_challenges", "auth_tokens", "auth_rate_limits"]) {
    const docId = col === "auth_otp_challenges" ? "ch_1" : col === "auth_tokens" ? "tok_1" : "rl_1";
    await assertFails(unauthDb.collection(col).doc(docId).get());
    await assertFails(aliceDb.collection(col).doc(docId).get());
    await assertFails(aliceDb.collection(col).get());
    await assertFails(aliceDb.collection(col).doc("new_doc").set({ fake: true }));
    await assertFails(aliceDb.collection(col).doc(docId).update({ fake: true }));
    await assertFails(aliceDb.collection(col).doc(docId).delete());
  }
});

test("UserProfile: client create blocked; owner read and safe partial update allowed; privileged fields locked", async () => {
  await seedServerAuthRecords();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Client cannot self-create verified user profiles directly
  await assertFails(unauthDb.collection("users").doc(BOB_UID).set({ userId: BOB_UID }));
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      name: "Bob",
      email: "bob@example.com",
      emailVerified: true,
      profileCompleted: true,
      username: "bob_dev",
      usernameNormalized: "bob_dev",
      gender: "Male",
      dateOfBirth: "10/05/1995",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner read succeeds; cross-user / unauth denied
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Safe partial update by owner succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice M.",
      bio: "Always up for thoughtful chats.",
      gender: "I don't want to say",
      photoUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid gender or mutation of verified flags, email, username, DOB, or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gender: "InvalidOption",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "hijack_handle",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      emailVerified: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dateOfBirth: "01/01/2015",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("UsernameClaim: allows signed-in get only; blocks unauth reads, list scraping, and client writes", async () => {
  await seedServerAuthRecords();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("usernames").doc("alice_dev").get());
  await assertFails(aliceDb.collection("usernames").get());
  await assertSucceeds(bobDb.collection("usernames").doc("alice_dev").get());

  // Client cannot directly claim or overwrite usernames (must go through Cloud Function transaction)
  await assertFails(
    bobDb.collection("usernames").doc("bob_handle").set({
      userId: BOB_UID,
      username: "bob_handle",
      displayName: "Bob",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("alice_dev").update({ displayName: "New" })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_dev").delete());
});

test("ChatRoom & ChatMessage: member isolation, query alignment, and parent verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const memberUids = [ALICE_UID, BOB_UID];

  await assertFails(aliceDb.collection("chats").get());

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      title: "Alice & Bob",
      createdBy: ALICE_UID,
      memberUids,
      lastMessage: "Hey Bob!",
      lastSenderName: "Alice Morgan",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());

  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        chatId: "chat_1",
        senderId: BOB_UID,
        senderName: "Bob",
        senderUsername: "bob_user",
        text: "Hello Alice!",
        memberUids,
        createdAt: new Date(Date.now() - 1000),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("chats").doc("chat_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get()
  );

  // Client cannot directly inject a View Once secret or viewOnce=true message bypassing Cloud Function
  await assertFails(
    bobDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .doc("msg_vo")
      .set({
        chatId: "chat_1",
        senderId: BOB_UID,
        senderName: "Bob",
        senderUsername: "bob_user",
        text: "Secret",
        viewOnce: true,
        memberUids,
        createdAt: new Date(Date.now() - 500),
      })
  );
  await assertFails(
    bobDb
      .collection("chats")
      .doc("chat_1")
      .collection("view_once_secrets")
      .doc("msg_vo")
      .get()
  );
});

test("Presence, Blocked Users, Reports, and Live Location rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const memberUids = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      isOnline: true,
      lastSeenAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("presence").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      isOnline: false,
      lastSeenAt: now,
    })
  );

  await assertFails(aliceDb.collection("user_reports").doc("rep1").set({ reason: "spam" }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      blockedUid: BOB_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_loc").set({
      title: "Alice & Bob",
      createdBy: ALICE_UID,
      memberUids,
      lastMessage: "Live location",
      lastSenderName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("chat_loc")
      .collection("messages")
      .doc("msg_live")
      .set({
        chatId: "chat_loc",
        senderId: ALICE_UID,
        senderName: "Alice",
        senderUsername: "alice_dev",
        text: "Sharing live location",
        messageType: "LIVE_LOCATION",
        latitude: 12.9716,
        longitude: 77.5946,
        liveLocationActive: true,
        memberUids,
        createdAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("chat_loc")
      .collection("messages")
      .doc("msg_live")
      .update({
        latitude: 12.9720,
        longitude: 77.5950,
        liveLocationActive: false,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertFails(
    bobDb
      .collection("chats")
      .doc("chat_loc")
      .collection("messages")
      .doc("msg_live")
      .update({
        liveLocationActive: false,
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Real-time Read Receipts & Typing Indicators enforce participant-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const memberUids = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_rt").set({
      title: "Alice & Bob",
      createdBy: ALICE_UID,
      memberUids,
      lastMessage: "Hi",
      lastSenderName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sender cannot forge pre-read receipts on create
  await assertFails(
    aliceDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_forged")
      .set({
        chatId: "chat_rt",
        senderId: ALICE_UID,
        senderName: "Alice",
        senderUsername: "alice_dev",
        text: "Hello",
        deliveredTo: [BOB_UID],
        readBy: [BOB_UID],
        memberUids,
        createdAt: now,
      })
  );

  // Valid message create with empty receipt arrays
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .set({
        chatId: "chat_rt",
        senderId: ALICE_UID,
        senderName: "Alice",
        senderUsername: "alice_dev",
        text: "Hello Bob",
        deliveredTo: [],
        readBy: [],
        memberUids,
        createdAt: now,
      })
  );

  // Sender cannot mark their own message as read by Bob
  await assertFails(
    aliceDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        deliveredTo: [BOB_UID],
        readBy: [BOB_UID],
      })
  );

  // Recipient Bob can update his own deliveredTo and readBy receipt
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        deliveredTo: [BOB_UID],
      })
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        readBy: [BOB_UID],
      })
  );

  // Recipient cannot mutate text or inject another UID into receipts
  await assertFails(
    bobDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        readBy: [BOB_UID, CHARLIE_UID],
      })
  );
  await assertFails(
    bobDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        text: "Tampered",
      })
  );

  // Non-member Charlie cannot update receipts or typing
  await assertFails(
    charlieDb
      .collection("chats")
      .doc("chat_rt")
      .collection("messages")
      .doc("msg_rt")
      .update({
        deliveredTo: [BOB_UID, CHARLIE_UID],
      })
  );

  // Typing indicator: Bob can write only his own typing doc, Alice can list, Charlie denied
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_rt")
      .collection("typing")
      .doc(BOB_UID)
      .set({
        chatId: "chat_rt",
        userId: BOB_UID,
        userName: "Bob",
        typing: true,
        memberUids,
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("chat_rt")
      .collection("typing")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb
      .collection("chats")
      .doc("chat_rt")
      .collection("typing")
      .doc(BOB_UID)
      .set({
        chatId: "chat_rt",
        userId: BOB_UID,
        userName: "Bob",
        typing: false,
        memberUids,
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc("chat_rt")
      .collection("typing")
      .doc(CHARLIE_UID)
      .set({
        chatId: "chat_rt",
        userId: CHARLIE_UID,
        userName: "Charlie",
        typing: true,
        memberUids: [ALICE_UID, CHARLIE_UID],
        updatedAt: new Date(Date.now() - 500),
      })
  );
});
