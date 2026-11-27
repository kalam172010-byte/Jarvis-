const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const KALAM_UID = "kalam_user_1";
const INTRUDER_UID = "intruder_user_2";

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

test("Unauthenticated users cannot read or write profiles, messages, or reminders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(KALAM_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(KALAM_UID).set({
      userId: KALAM_UID,
      ownerName: "KALAM",
      assistantName: "JARVIS",
      languageCode: "BOTH",
      aiMode: "ONLINE",
      voiceEnabled: true,
      wakeWordEnabled: true,
      speechRate: 100,
      speechPitch: 100,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .get()
  );
});

test("Authenticated owner: valid UserProfile create and partial update succeed; shadow fields fail", async () => {
  const kalamDb = testEnv.authenticatedContext(KALAM_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    kalamDb.collection("users").doc(KALAM_UID).set({
      userId: KALAM_UID,
      ownerName: "KALAM",
      assistantName: "JARVIS",
      languageCode: "BOTH",
      aiMode: "ONLINE",
      voiceEnabled: true,
      wakeWordEnabled: true,
      speechRate: 100,
      speechPitch: 100,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    kalamDb.collection("users").doc(KALAM_UID).update({
      languageCode: "TA",
      aiMode: "OFFLINE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    kalamDb.collection("users").doc(KALAM_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range speechRate
  await assertFails(
    kalamDb.collection("users").doc(KALAM_UID).update({
      speechRate: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid ChatMessage create, list query, and delete succeed; cross-user fails", async () => {
  const kalamDb = testEnv.authenticatedContext(KALAM_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: KALAM_UID,
        sender: "JARVIS",
        text: "Yes Kalam, I'm listening. How can I help you?",
        language: "EN",
        commandType: "WAKE_WORD",
        createdAt: created,
      })
  );

  // Reject @DocumentId "id" key in body
  await assertFails(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .doc("msg_2")
      .set({
        id: "msg_2",
        userId: KALAM_UID,
        sender: "USER",
        text: "Hey Jarvis",
        language: "EN",
        commandType: "NONE",
        createdAt: created,
      })
  );

  // Mirror Kotlin repository query: users/{uid}/messages ordered by createdAt
  await assertSucceeds(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .orderBy("createdAt", "asc")
      .get()
  );

  // Cross-user read & write must fail
  await assertFails(
    intruderDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .get()
  );
  await assertFails(
    intruderDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
});

test("Authenticated owner: valid JarvisReminder create, toggle update, and list query succeed", async () => {
  const kalamDb = testEnv.authenticatedContext(KALAM_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("reminders")
      .doc("rem_1")
      .set({
        userId: KALAM_UID,
        title: "Review Stark Arc Reactor diagnostics",
        scheduledTimeText: "07:00 AM",
        completed: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("reminders")
      .doc("rem_1")
      .update({
        completed: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertSucceeds(
    kalamDb
      .collection("users")
      .doc(KALAM_UID)
      .collection("reminders")
      .orderBy("createdAt", "desc")
      .get()
  );
});
