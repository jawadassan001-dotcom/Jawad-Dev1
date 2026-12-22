const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jarvis_123";
const BOB_UID = "bob_jarvis_456";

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

function validPreferences(ts) {
  return {
    voiceId: "JBFqnCBsd6RMkjVDRZzb",
    voiceSpeed: 1.0,
    voiceStability: 0.5,
    voiceSimilarityBoost: 0.75,
    voiceVolume: 0.9,
    wakeWord: "Hey JARVIS",
    wakeWordEnabled: false,
    autoSpeakEnabled: true,
    ttsMode: "AUTO",
    locationLabel: "Pakistan",
    preferredLanguage: "AUTO",
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/preferences/settings`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/sessions/sess_1`).set({
      title: "Hack",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can list empty subcollections, create session, messages, and partially update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/memories`).get());

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1`).set({
      title: "Morning Briefing",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1/messages/msg_1`).set({
      role: "USER",
      content: "Hello JARVIS",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1/messages/msg_2`).set({
      role: "JARVIS",
      content: "Good evening, Sir. All systems are online.",
      commandTag: "GREETING",
      createdAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1`).update({
      lastMessagePreview: "Good evening, Sir. All systems are online.",
      messageCount: 2,
      updatedAt: updated,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_1`).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/sessions/sess_2`).set({
      id: "sess_2",
      title: "Bad Session",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user access is strictly denied across sessions, memories, and preferences", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/sessions/bob_sess`).set({
      title: "Bob Private",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    });
    await db.doc(`users/${BOB_UID}/memories/mem_1`).set({
      fact: "Bob prefers chai",
      category: "PREFERENCE",
      createdAt: created,
      updatedAt: created,
    });
    await db.doc(`users/${BOB_UID}/preferences/settings`).set(validPreferences(created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/sessions/bob_sess`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/sessions`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/memories/mem_1`).delete());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/preferences/settings`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/preferences/settings`).set(validPreferences(created)));
});

test("Memories and preferences enforce strict schema, bounds, and no shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_1`).set({
      fact: "My birthday is August 21",
      category: "FACT",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/memories/mem_bad_cat`).set({
      fact: "Invalid category",
      category: "SECRET_ADMIN",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).set(validPreferences(created))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).set(
      validPreferences(new Date(Date.now() + 60000))
    )
  );

  // Reject out-of-range voice speed
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      voiceSpeed: 3.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject shadow field (e.g., apiKey mistakenly stored in preferences)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      apiKey: "should-never-be-stored",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid preference doc ID
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/preferences/other`).set(validPreferences(created))
  );
});
