const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_wecha_123";
const BOB_UID = "bob_wecha_456";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user cannot read or write conversations or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      title: "Unauthorized",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      role: "USER",
      text: "Hello",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can list empty collection and create/update/delete conversations matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Empty list query matching FirestoreChatRepository.observeConversations()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Create conversation (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-100").set({
      title: "قصة قصيرة",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-100").update({
      title: "قصة قصيرة عن البحر",
      updatedAt: updated,
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-100").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-future").set({
      title: "Future",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost field / @DocumentId field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-ghost").set({
      id: "conv-ghost",
      title: "Ghost",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject delete only if non-owner; owner succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-100").delete()
  );
});

test("Owner can create/update/list messages; invalid roles and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);
  const updated = new Date(Date.now() - 500);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-1").set({
      title: "درس الرياضيات",
      createdAt: created,
      updatedAt: created,
    })
  );

  const msgsRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-1").collection("messages");

  await assertSucceeds(
    msgsRef.doc("msg-1").set({
      role: "USER",
      text: "اشرح لي المعادلات التربيعية",
      hasImage: false,
      hasError: false,
      hasRefusal: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    msgsRef.doc("msg-2").set({
      role: "MODEL",
      text: "مرحباً يا أحمد...",
      hasImage: true,
      imageCaption: "رسم بياني للمعادلة",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    msgsRef.doc("msg-2").update({
      text: "مرحباً يا أحمد 👋 إليك الشرح الكامل.",
      updatedAt: updated,
    })
  );

  // List ordered messages matching Kotlin query
  await assertSucceeds(msgsRef.orderBy("createdAt", "asc").get());

  // Invalid role rejected
  await assertFails(
    msgsRef.doc("msg-bad").set({
      role: "SYSTEM",
      text: "Injected",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write/delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-1").collection("messages").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv-1").delete()
  );
});
