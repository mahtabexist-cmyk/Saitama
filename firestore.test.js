const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hsc_123";
const BOB_UID = "bob_hsc_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 5000) {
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastTimestamp();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("subjects").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("main").set({
      userId: ALICE_UID,
      examTitle: "HSC 2027",
      routineStartEpochDay: 20500,
      shiftDays: 0,
      selectedRoutineDayIndex: 0,
      weeklyTargetHours: 14,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("mentor_memories").get()
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  const created = pastTimestamp(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobRef = ctx.firestore().collection("users").doc(BOB_UID);
    await bobRef.collection("settings").doc("main").set({
      userId: BOB_UID,
      examTitle: "Bob HSC",
      routineStartEpochDay: 20500,
      shiftDays: 0,
      selectedRoutineDayIndex: 0,
      weeklyTargetHours: 14,
      createdAt: created,
      updatedAt: created,
    });
    await bobRef.collection("chapters").doc("ch_bob_1").set({
      userId: BOB_UID,
      subjectName: "Physics",
      paperNumber: 1,
      title: "ভেক্টর",
      sortOrder: 1,
      completed: false,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobUserRef = aliceDb.collection("users").doc(BOB_UID);

  await assertFails(bobUserRef.collection("settings").doc("main").get());
  await assertFails(bobUserRef.collection("chapters").get());
  await assertFails(
    bobUserRef.collection("chapters").doc("ch_bob_1").update({
      completed: true,
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(bobUserRef.collection("chapters").doc("ch_bob_1").delete());
  await assertFails(
    bobUserRef.collection("weak_topics").doc("wt_hijack").set({
      userId: BOB_UID,
      subject: "Physics",
      topicTitle: "Optics",
      problemNote: "",
      resolved: false,
      createdEpochDay: 20500,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner settings, syllabus subjects/chapters, missions, and routine_days create + partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastTimestamp(10000);

  await assertSucceeds(
    userRef.collection("settings").doc("main").set({
      userId: ALICE_UID,
      examTitle: "HSC Science 2027",
      examDateEpochDay: 21000,
      routineStartEpochDay: 20500,
      shiftDays: 1,
      selectedRoutineDayIndex: 4,
      weeklyTargetHours: 16,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("settings").doc("main").update({
      shiftDays: 2,
      weeklyTargetHours: 18,
      updatedAt: pastTimestamp(1000),
    })
  );

  await assertSucceeds(
    userRef.collection("subjects").doc("sub_physics").set({
      userId: ALICE_UID,
      name: "Physics",
      colorKey: "teal",
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Chapter without null optional keys (mirrors .filterValues { it != null })
  await assertSucceeds(
    userRef.collection("chapters").doc("ch_vec").set({
      userId: ALICE_UID,
      subjectName: "Physics",
      paperNumber: 1,
      title: "ভেক্টর",
      sortOrder: 1,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("chapters").doc("ch_vec").update({
      completed: true,
      completedAtEpochDay: 20501,
      completedAtTimestamp: Date.now() - 1000,
      updatedAt: pastTimestamp(1000),
    })
  );

  await assertSucceeds(
    userRef.collection("missions").doc("m_sprint1").set({
      userId: ALICE_UID,
      title: "Physics 1st Paper Sprint",
      startEpochDay: 20500,
      endEpochDay: 20514,
      targetChapterCount: 5,
      dailyTargetCount: 1,
      createdAtTimestamp: Date.now() - 10000,
      chapterKeys: ["Physics::1::ভেক্টর"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("routine_days").doc("day_0").set({
      userId: ALICE_UID,
      dayIndex: 0,
      completed: false,
      check0: true,
      check1: false,
      check2: false,
      check3: false,
      check4: false,
      dailyNote: "Finished vector cross product",
      studySeconds: 1800,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(userRef.collection("subjects").get());
  await assertSucceeds(userRef.collection("chapters").get());
  await assertSucceeds(userRef.collection("routine_days").get());
});

test("Owner study lab, focus watch courses/episodes, daily logs, mentor conversations/messages/memories succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastTimestamp(10000);

  await assertSucceeds(
    userRef.collection("extra_missions").doc("em_1").set({
      userId: ALICE_UID,
      dayIndex: 0,
      title: "Solve 20 MCQs",
      done: false,
      createdAtTimestamp: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("revision_tasks").doc("rev_1").set({
      userId: ALICE_UID,
      chapterId: "phy_1_1",
      chapterTitle: "ভেক্টর",
      subjectLabel: "Physics",
      sourceDayIndex: 1,
      intervalDays: 7,
      dueEpochDay: 20508,
      done: false,
      manual: false,
      cycleNumber: 1,
      autoRepeat: true,
      sourceType: "ROUTINE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("exam_results").doc("ex_1").set({
      userId: ALICE_UID,
      examName: "Model Test 1",
      subject: "Physics 1st",
      examDateEpochDay: 20500,
      obtainedMarks: 46.5,
      totalMarks: 50,
      createdAtTimestamp: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("weak_topics").doc("wt_1").set({
      userId: ALICE_UID,
      subject: "Chemistry",
      topicTitle: "Organic SN1 vs SN2",
      problemNote: "Reagent stereochemistry",
      resolved: false,
      createdEpochDay: 20500,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("study_videos").doc("sv_1").set({
      userId: ALICE_UID,
      title: "Physics Vector Full Playlist",
      originalUrl: "https://www.youtube.com/playlist?list=PLVector12345",
      playlistId: "PLVector12345",
      subjectLabel: "Physics",
      playlist: true,
      watched: false,
      createdAtTimestamp: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("playlist_episodes").doc("ep_1").set({
      userId: ALICE_UID,
      courseOriginalUrl: "https://www.youtube.com/playlist?list=PLVector12345",
      videoId: "vidAlpha111",
      episodeIndex: 1,
      title: "Lecture 1",
      durationText: "42:10",
      watched: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("daily_logs").doc("day_20500").set({
      userId: ALICE_UID,
      epochDay: 20500,
      pomodoroSeconds: 3600,
      onlineStudySeconds: 1800,
      chaptersCompleted: 1,
      revisionsCompleted: 0,
      routineDaysCompleted: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("mentor_conversations").doc("conv_1").set({
      userId: ALICE_UID,
      localConversationId: 1,
      title: "Vector Doubts",
      summary: "Discussed dot and cross products.",
      messageCountAtSummary: 0,
      createdAtTimestamp: Date.now() - 5000,
      updatedAtTimestamp: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("mentor_messages").doc("msg_1").set({
      userId: ALICE_UID,
      conversationKey: "conv_1",
      fromUser: true,
      text: "Explain dot product briefly.",
      hasImage: false,
      error: false,
      createdAtTimestamp: Date.now() - 4000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userRef.collection("mentor_memories").doc("mem_goal").set({
      userId: ALICE_UID,
      category: "GOAL",
      memoryKey: "goal_academic_target",
      content: "Targeting BUET and HSC GPA 5",
      importance: 5,
      createdAtTimestamp: Date.now() - 3000,
      updatedAtTimestamp: Date.now() - 3000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("mentor_memories").doc("mem_goal").update({
      content: "Targeting BUET CSE & HSC GPA 5",
      updatedAtTimestamp: Date.now() - 1000,
      updatedAt: pastTimestamp(500),
    })
  );
});

test("Rejects forged timestamps, extra ghost keys (including id), immutable mutations, invalid enums, and poisoned IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastTimestamp(10000);

  // 1. Future timestamp (+60s)
  await assertFails(
    userRef.collection("subjects").doc("sub_future").set({
      userId: ALICE_UID,
      name: "Chemistry",
      colorKey: "indigo",
      sortOrder: 2,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // 2. Extra @DocumentId 'id' ghost field
  await assertFails(
    userRef.collection("subjects").doc("sub_ghost_id").set({
      id: "sub_ghost_id",
      userId: ALICE_UID,
      name: "Chemistry",
      colorKey: "indigo",
      sortOrder: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Invalid enum on mentor_memories
  await assertFails(
    userRef.collection("mentor_memories").doc("mem_bad_cat").set({
      userId: ALICE_UID,
      category: "HACKED_ADMIN",
      memoryKey: "goal_bad",
      content: "Invalid category",
      importance: 3,
      createdAtTimestamp: Date.now() - 1000,
      updatedAtTimestamp: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 4. obtainedMarks > totalMarks rejected
  await assertFails(
    userRef.collection("exam_results").doc("ex_bad").set({
      userId: ALICE_UID,
      examName: "Fake Exam",
      subject: "Physics",
      examDateEpochDay: 20500,
      obtainedMarks: 60,
      totalMarks: 50,
      createdAtTimestamp: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 5. Poisoned document ID (>128 chars or invalid characters)
  await assertFails(
    userRef.collection("subjects").doc("a".repeat(129)).set({
      userId: ALICE_UID,
      name: "Math",
      colorKey: "blue",
      sortOrder: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // 6. Immutable createdAt / userId update rejected
  await assertSucceeds(
    userRef.collection("weak_topics").doc("wt_imm").set({
      userId: ALICE_UID,
      subject: "Math",
      topicTitle: "Integration",
      problemNote: "By parts",
      resolved: false,
      createdEpochDay: 20500,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    userRef.collection("weak_topics").doc("wt_imm").update({
      createdAt: pastTimestamp(500),
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(
    userRef.collection("weak_topics").doc("wt_imm").update({
      userId: BOB_UID,
      updatedAt: pastTimestamp(500),
    })
  );
});
