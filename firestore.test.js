const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_neet_1";
const BOB = "bob_neet_2";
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const pastDate = (msAgo = 2000) => new Date(Date.now() - msAgo);

test("Unauthenticated users cannot read or write any NEETVERSE collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).collection("mockAttempts").get());
  await assertFails(
    db.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Sneaky",
      targetYear: 2027,
      targetScore: 680,
      dailyGoalHours: 8,
      preferredLanguage: "hinglish",
      xp: 0,
      streakDays: 0,
      bestScore: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: valid create/update succeeds; cross-user, ghost field, and future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const t0 = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Aarav Sharma",
      targetYear: 2027,
      targetScore: 680,
      dailyGoalHours: 8,
      preferredLanguage: "hinglish",
      xp: 120,
      streakDays: 3,
      bestScore: 0,
      lastStudyDateKey: "2026-12-19",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      targetScore: 700,
      xp: 220,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ targetScore: 100, updatedAt: pastDate() }));

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      targetScore: 705,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB).set({
      userId: BOB,
      displayName: "Bob",
      targetYear: 2027,
      targetScore: 650,
      dailyGoalHours: 6,
      preferredLanguage: "english",
      xp: 0,
      streakDays: 0,
      bestScore: 0,
      isAdmin: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );
});

test("Chapters, mockAttempts, studySessions, questionStates match Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const t0 = pastDate(5000);

  // Chapter progress
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("chapters").doc("phy_11_kinematics").set({
      userId: ALICE,
      chapterId: "phy_11_kinematics",
      subject: "Physics",
      completed: false,
      lecturesDone: 3,
      lecturesTotal: 8,
      notes: "v = u + at",
      revisionStage: 1,
      ncertChecks: [true, false],
      difficulty: "Medium",
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("chapters").doc("phy_11_kinematics").update({
      completed: true,
      lecturesDone: 8,
      updatedAt: pastDate(500),
    })
  );

  // Mock attempt (immutable after create)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("mockAttempts").doc("attempt_1").set({
      userId: ALICE,
      testTitle: "Full NEET Mock #1",
      testType: "full",
      markCorrect: 4,
      markWrong: -1,
      totalScore: 52,
      maxScore: 80,
      correctCount: 14,
      incorrectCount: 4,
      unattemptedCount: 2,
      durationSeconds: 10800,
      totalTimeSpentSeconds: 950,
      subjectScores: { Physics: 11, Chemistry: 15, Botany: 16, Zoology: 10 },
      weakChapters: ["phy_11_kinematics"],
      wrongQuestionIds: ["q_phy_2"],
      createdAt: t0,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("mockAttempts").doc("attempt_1").update({
      totalScore: 80,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("mockAttempts").get());

  // Study session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("studySessions").doc("sess_1").set({
      userId: ALICE,
      subject: "Botany",
      mode: "pomodoro",
      sessionType: "self_study",
      durationSeconds: 1500,
      dateKey: "2026-12-19",
      chapterId: "bot_11_cell",
      createdAt: t0,
    })
  );

  // Question state
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("questionStates").doc("q_phy_1").set({
      userId: ALICE,
      questionId: "q_phy_1",
      subject: "Physics",
      chapterId: "phy_11_kinematics",
      bookmarked: true,
      inMistakeNotebook: false,
      lastAttemptCorrect: true,
      attemptCount: 1,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Empty list query works for owner without inspecting existing()
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("flashcards").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("backlogs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("plannerTasks").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("ncertDocs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("aiMessages").get());
});

test("Flashcards, backlogs, planner tasks, NCERT docs, and AI messages enforce bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const t0 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("flashcards").doc("fc_1").set({
      userId: ALICE,
      front: "Powerhouse of cell?",
      back: "Mitochondria",
      subject: "Botany",
      chapterId: "bot_11_cell",
      easeFactor: 2.5,
      intervalDays: 1,
      reps: 1,
      nextReviewEpochMs: Date.now() + 86400000,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("backlogs").doc("bl_1").set({
      userId: ALICE,
      title: "Electrostatics Lecture 4",
      subject: "Physics",
      itemType: "lecture",
      priority: "high",
      targetDateKey: "2026-12-22",
      done: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("plannerTasks").doc("pt_1").set({
      userId: ALICE,
      title: "Organic GOC Revision",
      category: "revision",
      subject: "Chemistry",
      startTimeLabel: "06:30 PM",
      durationMinutes: 90,
      dateKey: "2026-12-19",
      status: "pending",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("ncertDocs").doc("doc_1").set({
      userId: ALICE,
      classLevel: "11",
      subject: "Botany",
      title: "Cell Cycle Notes",
      personalNotes: "Prophase I has 5 substages",
      highlights: "Crossing over at Pachytene",
      bookmarked: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("aiMessages").doc("msg_1").set({
      userId: ALICE,
      role: "user",
      mode: "Explain Concept",
      language: "hinglish",
      text: "Mitosis aur Meiosis me simple difference batao",
      hasImage: false,
      createdAt: t0,
    })
  );

  // Reject invalid priority enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("backlogs").doc("bl_bad").set({
      userId: ALICE,
      title: "Bad priority",
      subject: "Physics",
      itemType: "lecture",
      priority: "urgent",
      targetDateKey: "2026-12-22",
      done: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Reject @DocumentId `id` key inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("backlogs").doc("bl_id").set({
      id: "bl_id",
      userId: ALICE,
      title: "Should reject id field",
      subject: "Physics",
      itemType: "lecture",
      priority: "low",
      targetDateKey: "2026-12-22",
      done: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );
});

test("Subscriptions & paymentHistory are strictly read-only for owner and block spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const t0 = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE).collection("subscriptions").doc("current").set({
      userId: ALICE,
      tier: "plus",
      billingCycle: "monthly",
      status: "active",
      verifiedPayment: true,
      paymentProvider: "razorpay",
      paymentRefId: "pay_verified_qr_001",
      startedAtEpochMs: Date.now() - 86400000,
      expiresAtEpochMs: Date.now() + 29 * 86400000,
      autoRenew: false,
      updatedAt: t0,
    });
    await ctx.firestore().collection("users").doc(ALICE).collection("paymentHistory").doc("tx_001").set({
      userId: ALICE,
      planTier: "plus",
      billingCycle: "monthly",
      amountInr: 49,
      status: "successful",
      paymentProvider: "razorpay",
      paymentRefId: "pay_verified_qr_001",
      createdAt: t0,
    });
  });

  // Owner can read own verified records
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("subscriptions").doc("current").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("paymentHistory").get());

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE).collection("subscriptions").doc("current").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("paymentHistory").get());

  // Client cannot self-upgrade, extend expiry, fake successful payment, or delete records
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("subscriptions").doc("current").update({
      tier: "pro",
      verifiedPayment: true,
      expiresAtEpochMs: Date.now() + 365 * 86400000,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB).collection("subscriptions").doc("current").set({
      userId: BOB,
      tier: "pro",
      status: "active",
      verifiedPayment: true,
      updatedAt: t0,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("paymentHistory").doc("tx_fake").set({
      userId: ALICE,
      planTier: "pro",
      billingCycle: "monthly",
      amountInr: 99,
      status: "successful",
      paymentProvider: "razorpay",
      paymentRefId: "fake_123",
      createdAt: t0,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("subscriptions").doc("current").delete()
  );
});

