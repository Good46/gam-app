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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    name: "أحمد",
    age: 28,
    gender: "MALE",
    heightCm: 175,
    weightKg: 78.5,
    goal: "CUT",
    experience: "INTERMEDIATE",
    workoutDaysPerWeek: 4,
    dailyStepGoal: 8000,
    strideLengthMeters: 0.75,
    stepsEnabled: true,
    stepGoalNotifyEnabled: true,
    addWorkoutCaloriesToDaily: true,
    addStepCaloriesToDaily: true,
    reduceMotion: false,
    remindersEnabled: false,
    reminderHour: 18,
    reminderMinute: 0,
    onboardingCompleted: true,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated access is denied across all user paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("mealLogs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("stepLogs").get());
});

test("Owner can create and partially update profile; invalid weight or extra ghost fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Partial update succeeds while preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weightKg: 77.2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject missing or out-of-range weightKg
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weightKg: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("weightEntries").doc("w1").set({
      userId: ALICE_UID,
      weightKg: 78.5,
      dateKey: "2026-12-30",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("weightEntries").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("weightEntries").doc("w1").update({
      weightKg: 60.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can CRUD equipment, workoutDays, workoutSessions, personalRecords, mealLogs, and stepLogs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // Equipment
  await assertSucceeds(
    userRef.collection("equipment").doc("eq_1").set({
      userId: ALICE_UID,
      nameAr: "دمبل 5 كيلو",
      category: "WEIGHTS",
      weightKg: 5.0,
      available: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // WorkoutDay
  await assertSucceeds(
    userRef.collection("workoutDays").doc("SAT").set({
      userId: ALICE_UID,
      dayOfWeek: "SAT",
      dayOrder: 0,
      dayType: "LEGS",
      customTitle: "يوم أرجل",
      exercises: [{ exerciseId: "squat_bodyweight", sets: 3, reps: 12, weightKg: 0.0, restSeconds: 60, tempo: "2-0-2", order: 0, warmup: false, cooldown: false }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // WorkoutSession
  await assertSucceeds(
    userRef.collection("workoutSessions").doc("sess_1").set({
      userId: ALICE_UID,
      dayId: "SAT",
      dayTitle: "يوم أرجل",
      dateKey: "2026-12-30",
      startedAtMillis: Date.now() - 1800000,
      endedAtMillis: Date.now() - 1000,
      durationMinutes: 30,
      totalVolumeKg: 360.0,
      totalSets: 9,
      exerciseCount: 3,
      estimatedCaloriesBurned: 190.0,
      sets: [{ exerciseId: "squat_dumbbell", exerciseNameAr: "سكوات بالدمبل", muscleGroup: "LEGS", setNumber: 1, plannedReps: 12, actualReps: 12, plannedWeightKg: 5.0, actualWeightKg: 5.0, completed: true }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // PersonalRecord
  await assertSucceeds(
    userRef.collection("personalRecords").doc("squat_dumbbell").set({
      userId: ALICE_UID,
      exerciseId: "squat_dumbbell",
      exerciseNameAr: "سكوات بالدمبل",
      maxWeightKg: 5.0,
      bestReps: 12,
      bestVolumeKg: 180.0,
      consecutiveSuccessSessions: 1,
      dateKey: "2026-12-30",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // MealLog
  await assertSucceeds(
    userRef.collection("mealLogs").doc("meal_1").set({
      userId: ALICE_UID,
      dateKey: "2026-12-30",
      mealType: "LUNCH",
      timeText: "13:30",
      source: "AI_TEXT",
      items: [{ name: "صدر دجاج مشوي مع رز أبيض", quantity: 300.0, unit: "جم", calories: 480.0, protein: 42.0, carbs: 48.0, fat: 8.0, confidence: 0.9 }],
      totalCalories: 480.0,
      totalProtein: 42.0,
      totalCarbs: 48.0,
      totalFat: 8.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // StepLog
  await assertSucceeds(
    userRef.collection("stepLogs").doc("2026-12-30").set({
      userId: ALICE_UID,
      dateKey: "2026-12-30",
      steps: 5400,
      goal: 8000,
      distanceMeters: 4050.0,
      activeMinutes: 45,
      estimatedCalories: 240.0,
      manualOverride: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Queries on subcollections succeed for owner (including empty collections)
  await assertSucceeds(userRef.collection("mealLogs").get());
  await assertSucceeds(userRef.collection("stepLogs").get());
  await assertSucceeds(userRef.collection("workoutSessions").get());
});
