const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function sampleProfile(uid, ts = pastDate()) {
  return {
    userId: uid,
    email: "guru@sma4semarang.sch.id",
    displayName: "Budi Santoso",
    teacherName: "Budi Santoso, S.Pd",
    schoolName: "SMA Negeri 4 Semarang",
    schoolAddress: "Jl. Karangrejo Raya No. 12A",
    academicYear: "2026/2027 - Ganjil",
    classCount: 1,
    studentCount: 2,
    teacherSubjectCount: 1,
    attendanceCount: 2,
    gradeCount: 2,
    lastSyncAt: ts,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(sampleProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("classes").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("students").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("grades").get()
  );
});

test("Owner can create, read, and partially update UserProfile; list is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(sampleProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      teacherName: "Budi Updated",
      teacherNip: "198501012010011001",
      gradePresetsJson: '{"TUGAS":["T1","T2"]}',
      themeMode: "DARK",
      profilePhotoBase64: "AAAA",
      classCount: 3,
      lastSyncAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid themeMode enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "NEON",
      updatedAt: pastDate(400),
    })
  );

  // Reject overly long teacherNip
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      teacherNip: "1".repeat(51),
      updatedAt: pastDate(300),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject extra/ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...sampleProfile(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: futureDate(),
    })
  );
});

test("Cross-user access to profile and subcollections is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(10000);
    await db.collection("users").doc(BOB_UID).set(sampleProfile(BOB_UID, ts));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("students")
      .doc("stu_001")
      .set({
        userId: BOB_UID,
        nisn: "0012345678",
        fullName: "Siswa Bob",
        gender: "L",
        className: "X-1",
        localCreatedAt: Date.now() - 10000,
        createdAt: ts,
        updatedAt: ts,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ teacherName: "Hijack" })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("students").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("students")
      .doc("stu_001")
      .delete()
  );
});

test("Owner CRUD & validation across classes, students, teacherSubjects, attendance, and grades", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);
  const ts = pastDate(10000);
  const nowMs = Date.now() - 10000;

  // Classes
  await assertSucceeds(
    base.collection("classes").doc("cls_x1").set({
      userId: ALICE_UID,
      name: "X-1",
      gradeLevel: "X",
      major: "Merdeka",
      homeroomTeacher: "Wali X-1",
      localCreatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(base.collection("classes").get());
  await assertSucceeds(
    base.collection("classes").doc("cls_x1").update({
      homeroomTeacher: "Wali Baru",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    base.collection("classes").doc("cls_x2").set({
      id: "cls_x2", // forbidden @DocumentId field in payload
      userId: ALICE_UID,
      name: "X-2",
      gradeLevel: "X",
      major: "Merdeka",
      homeroomTeacher: "",
      localCreatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Students
  await assertSucceeds(
    base.collection("students").doc("stu_1").set({
      userId: ALICE_UID,
      nisn: "1234567890",
      fullName: "Raka Pratama",
      gender: "L",
      className: "X-1",
      localCreatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    base.collection("students").doc("stu_bad").set({
      userId: ALICE_UID,
      nisn: "999",
      fullName: "Bad Gender",
      gender: "X",
      className: "X-1",
      localCreatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // TeacherSubjects
  await assertSucceeds(
    base.collection("teacherSubjects").doc("ts_1").set({
      userId: ALICE_UID,
      teacherName: "Budi Santoso",
      subjectName: "Matematika",
      nip: "198501012010011001",
      localCreatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Attendance
  await assertSucceeds(
    base.collection("attendance").doc("att_1").set({
      userId: ALICE_UID,
      studentNisn: "1234567890",
      className: "X-1",
      teacherName: "Budi Santoso",
      subjectName: "Matematika",
      date: "2026-12-20",
      session: "Jam ke 1-2",
      status: "HADIR",
      note: "",
      localUpdatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    base.collection("attendance").doc("att_bad").set({
      userId: ALICE_UID,
      studentNisn: "1234567890",
      className: "X-1",
      teacherName: "Budi Santoso",
      subjectName: "Matematika",
      date: "2026-12-20",
      session: "Jam ke 1-2",
      status: "BOLOS", // invalid enum
      note: "",
      localUpdatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Grades (T / UH / Ujian)
  await assertSucceeds(
    base.collection("grades").doc("grd_1").set({
      userId: ALICE_UID,
      studentNisn: "1234567890",
      className: "X-1",
      teacherName: "Budi Santoso",
      subjectName: "Matematika",
      type: "TUGAS",
      title: "T1",
      date: "2026-12-20",
      score: 88.5,
      note: "Bagus",
      localUpdatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    base.collection("grades").doc("grd_1").update({
      type: "ULANGAN_HARIAN",
      title: "UH1",
      score: 92,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    base.collection("grades").doc("grd_bad_score").set({
      userId: ALICE_UID,
      studentNisn: "1234567890",
      className: "X-1",
      teacherName: "Budi Santoso",
      subjectName: "Matematika",
      type: "UJIAN",
      title: "PTS",
      date: "2026-12-20",
      score: 120, // > 100
      note: "",
      localUpdatedAt: nowMs,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(base.collection("grades").get());
  await assertSucceeds(base.collection("grades").doc("grd_1").delete());
});
