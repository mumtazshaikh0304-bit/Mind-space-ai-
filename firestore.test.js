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

test("Unauthenticated user cannot read or write any user profile, chat, or memory", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      email: "x@example.com",
      verifiedBadge: true,
      preferredLanguage: "English",
      preferredModel: "HYDROGEN",
      bio: "",
      darkTheme: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/chats`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/memories`).get());
});

test("Owner can create and partially update UserProfile, rejects ghost fields and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Muhammad Irfan",
      email: "irfan@example.com",
      verifiedBadge: true,
      preferredLanguage: "Roman Urdu",
      preferredModel: "HYDROGEN",
      bio: "Mind Space Ai explorer",
      darkTheme: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      displayName: "Muhammad Irfan Shaikh",
      preferredLanguage: "Sindhi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      bio: "Time travel",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to profile, chats, messages, and memories is denied", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}`).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      verifiedBadge: true,
      preferredLanguage: "English",
      preferredModel: "HYDROGEN",
      bio: "Hello",
      darkTheme: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/chats/chat_1`).set({
      userId: BOB_UID,
      title: "Secret chat",
      preview: "Private",
      modelMode: "HYDROGEN",
      messageCount: 1,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/memories/mem_1`).set({
      userId: BOB_UID,
      content: "Prefers Urdu",
      category: "Language",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/chats/chat_1`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/chats`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/memories`).get());
});

test("Owner can manage chats, messages, and memories matching Kotlin repository payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chats/chat_001`).set({
      userId: ALICE_UID,
      title: "Kotlin Help",
      preview: "How do I use Compose?",
      modelMode: "HYDROGEN",
      messageCount: 2,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chats`).get()
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chats/chat_001/messages/msg_001`).set({
      userId: ALICE_UID,
      role: "user",
      text: "Who is your owner?",
      showsCreatorPhoto: false,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chats/chat_001/messages/msg_002`).set({
      userId: ALICE_UID,
      role: "model",
      text: "My owner and creator is Muhammad Irfan Shaikh.",
      modelUsed: "gemini-4-hydrogen",
      showsCreatorPhoto: true,
      createdAt: past,
    })
  );

  // Reject extra @DocumentId `id` field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_bad`).set({
      id: "mem_bad",
      userId: ALICE_UID,
      content: "Bad memory",
      category: "Personal",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_001`).set({
      userId: ALICE_UID,
      content: "Always reply concisely in Roman Urdu when asked.",
      category: "Language",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_001`).update({
      content: "Reply in English or Roman Urdu.",
      category: "Preference",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
