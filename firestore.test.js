const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(now = new Date(Date.now() - 5000)) {
  return {
    email: "alice@example.com",
    displayName: "Alice Reader",
    onboardingCompleted: true,
    nativeLanguage: "English",
    targetLanguage: "Spanish",
    dailyGoalMinutes: 15,
    dailySentencesTarget: 20,
    difficultyLevel: "Intermediate",
    totalXp: 120,
    currentStreak: 3,
    longestStreak: 5,
    shields: 1,
    themeMode: "System",
    appThemeStyle: "natural",
    fontSizeScale: 1.0,
    showTranslationAlways: false,
    preferredWikiSourceLang: "es",
    preferredWikiTargetLang: "en",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("stories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload()));
});

test("Authenticated owner can create, update, read, and delete their user account", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const payload = validUserPayload();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(payload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update succeeds and preserves immutable createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 180,
      themeMode: "Dark",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Attempting to mutate createdAt fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Attempting to list top-level /users fails
  await assertFails(aliceDb.collection("users").get());
});

test("Validation rejects out-of-bounds, bad enum, future timestamp, or unexpected keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const badDiff = { ...validUserPayload(), difficultyLevel: "Grandmaster" };
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(badDiff));

  const badTheme = { ...validUserPayload(), appThemeStyle: "neon" };
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(badTheme));

  const badXp = { ...validUserPayload(), totalXp: -5 };
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(badXp));

  const futureTs = { ...validUserPayload(), createdAt: new Date(Date.now() + 60000) };
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(futureTs));

  const extraKey = { ...validUserPayload(), id: ALICE_UID };
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set(extraKey));
});

test("Cross-user isolation blocks Bob from reading or writing Alice's profile and subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(now));
    await db.collection("users").doc(ALICE_UID).collection("stories").doc("story_1").set({
      groupCloudId: "group_1",
      title: "El Sol",
      language: "Spanish",
      lastReadIndex: 2,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ totalXp: 9999, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("stories").doc("story_1").delete());
});

test("Owner CRUD works for storyGroups, stories, sentences, activityLogs, and achievements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const now = new Date(Date.now() - 5000);

  // Empty collection list succeeds
  await assertSucceeds(userRef.collection("storyGroups").get());
  await assertSucceeds(userRef.collection("stories").get());
  await assertSucceeds(userRef.collection("sentences").get());
  await assertSucceeds(userRef.collection("activityLogs").get());
  await assertSucceeds(userRef.collection("achievements").get());

  // storyGroups
  await assertSucceeds(
    userRef.collection("storyGroups").doc("grp_default").set({
      name: "Classic Tales",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    userRef.collection("storyGroups").doc("grp_default").update({
      name: "Spanish Tales",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // stories & reading position update
  await assertSucceeds(
    userRef.collection("stories").doc("story_1").set({
      groupCloudId: "grp_default",
      title: "La Liebre",
      language: "Spanish",
      lastReadIndex: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    userRef.collection("stories").doc("story_1").update({
      lastReadIndex: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // sentences & bookmark toggle
  await assertSucceeds(
    userRef.collection("sentences").doc("sent_1").set({
      storyCloudId: "story_1",
      originalText: "Hola mundo.",
      translatedText: "Hello world.",
      saved: false,
      orderIndex: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    userRef.collection("sentences").doc("sent_1").update({
      saved: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // activityLogs
  await assertSucceeds(
    userRef.collection("activityLogs").doc("2026-11-28").set({
      date: "2026-11-28",
      sentencesRead: 10,
      cardsReviewed: 4,
      minutesSpent: 12,
      createdAt: now,
      updatedAt: now,
    })
  );

  // achievements
  await assertSucceeds(
    userRef.collection("achievements").doc("ach_first_story").set({
      title: "First Read",
      description: "Read your first sentence",
      iconName: "AutoStories",
      unlocked: true,
      unlockDate: "2026-11-28",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Delete cleanup works
  await assertSucceeds(userRef.collection("sentences").doc("sent_1").delete());
  await assertSucceeds(userRef.collection("stories").doc("story_1").delete());
});

test("Curated /stories catalog is read-only for signed-in users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("stories").doc("catalog_1").set({
      title: "Café en Madrid",
      category: "Daily Life",
      language: "Spanish",
      difficulty: "Beginner",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("stories").get());
  await assertSucceeds(aliceDb.collection("stories").doc("catalog_1").get());
  await assertFails(
    aliceDb.collection("stories").doc("catalog_2").set({
      title: "Hacked",
      category: "Daily Life",
      language: "Spanish",
      difficulty: "Beginner",
    })
  );
  await assertFails(aliceDb.collection("stories").doc("catalog_1").delete());
});
