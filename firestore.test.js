const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "ishakuumaryakubu@gmail.com";
const ADMIN_UID = "admin_fud_01";
const LECTURER_UID = "lect_cyb_01";
const STUDENT_A_UID = "stud_cyb_01";
const STUDENT_B_UID = "stud_cyb_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const validHashA = "a".repeat(64);
const validHashB = "b".repeat(64);
const pastDate = () => new Date(Date.now() - 5000);
const futureDate = () => new Date(Date.now() + 3600 * 1000);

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

function adminCtx() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("departments").where("active", "==", true).get());
  await assertFails(unauth.collection("attendance_sessions").where("status", "==", "ACTIVE").get());
  await assertFails(unauth.collection("users").doc(STUDENT_A_UID).get());
});

test("Student cannot self-assign LECTURER or ADMIN role, and cannot read another student's PII", async () => {
  const studA = testEnv.authenticatedContext(STUDENT_A_UID, { email: "a@student.fud.edu.ng", email_verified: true }).firestore();
  const studB = testEnv.authenticatedContext(STUDENT_B_UID, { email: "b@student.fud.edu.ng", email_verified: true }).firestore();
  const ts = pastDate();

  // Self-escalation to LECTURER must fail
  await assertFails(
    studA.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      fullName: "Amina Garba",
      email: "a@student.fud.edu.ng",
      institutionalId: "FCP/CYB/23/1001",
      role: "LECTURER",
      facultyCode: "FCP",
      facultyName: "Faculty of Computing",
      departmentCode: "CYB",
      departmentName: "Department of Cyber Security",
      academicLevel: 300,
      academicSession: "2026/2027",
      semester: "FIRST",
      biometricBound: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid STUDENT profile creation succeeds
  await assertSucceeds(
    studA.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      fullName: "Amina Garba",
      email: "a@student.fud.edu.ng",
      institutionalId: "FCP/CYB/23/1001",
      role: "STUDENT",
      facultyCode: "FCP",
      facultyName: "Faculty of Computing",
      departmentCode: "CYB",
      departmentName: "Department of Cyber Security",
      academicLevel: 300,
      academicSession: "2026/2027",
      semester: "FIRST",
      biometricBound: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student B cannot read Student A's profile (PII protection)
  await assertFails(studB.collection("users").doc(STUDENT_A_UID).get());
});

test("Email spoofing with email_verified=false is denied Admin privileges", async () => {
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const ts = pastDate();

  await assertFails(
    spoofAdmin.collection("departments").doc("dept_cyb").set({
      code: "CYB",
      name: "Department of Cyber Security",
      facultyCode: "FCP",
      facultyName: "Faculty of Computing",
      hodName: "Dr. A. Suleiman",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("End-to-end lecture session, QR secret isolation, course registration check, and anti-proxy attendance", async () => {
  const adminDb = adminCtx().firestore();
  const lectDb = testEnv.authenticatedContext(LECTURER_UID, { email: "lect@fud.edu.ng", email_verified: true }).firestore();
  const studADb = testEnv.authenticatedContext(STUDENT_A_UID, { email: "a@student.fud.edu.ng", email_verified: true }).firestore();
  const studBDb = testEnv.authenticatedContext(STUDENT_B_UID, { email: "b@student.fud.edu.ng", email_verified: true }).firestore();
  const ts = pastDate();

  // Seed lecturer profile, course, classroom, and Student A registration
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(LECTURER_UID).set({
      userId: LECTURER_UID,
      fullName: "Dr. Abubakar Suleiman",
      email: "lect@fud.edu.ng",
      institutionalId: "FUD/FCP/CYB/014",
      role: "LECTURER",
      facultyCode: "FCP",
      facultyName: "Faculty of Computing",
      departmentCode: "CYB",
      departmentName: "Department of Cyber Security",
      academicLevel: 300,
      academicSession: "2026/2027",
      semester: "FIRST",
      biometricBound: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("courses").doc("cyb301").set({
      courseCode: "CYB 301",
      title: "Network & Systems Security",
      departmentCode: "CYB",
      departmentName: "Department of Cyber Security",
      academicLevel: 300,
      creditUnits: 3,
      semester: "FIRST",
      lecturerId: LECTURER_UID,
      lecturerName: "Dr. Abubakar Suleiman",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("classrooms").doc("fcp_lab1").set({
      code: "FCP-CYB-LAB1",
      name: "Cyber Security Forensics Lab 1",
      building: "Faculty of Computing",
      capacity: 120,
      beaconUuid: "e2c56db5-dffb-48d2-b060-d0f5a71096e0",
      beaconMajor: 101,
      beaconMinor: 1,
      expectedRssiMin: -88,
      active: true,
      createdAt: ts,
    });
  });

  // Student A registers for CYB 301
  await assertSucceeds(
    studADb.collection("course_registrations").doc(`${STUDENT_A_UID}_cyb301`).set({
      studentId: STUDENT_A_UID,
      studentMatric: "FCP/CYB/23/1001",
      studentName: "Amina Garba",
      courseId: "cyb301",
      courseCode: "CYB 301",
      courseTitle: "Network & Systems Security",
      departmentCode: "CYB",
      lecturerId: LECTURER_UID,
      semester: "FIRST",
      academicSession: "2026/2027",
      createdAt: ts,
    })
  );

  // Lecturer starts active session and writes private QR salt
  await assertSucceeds(
    lectDb.collection("attendance_sessions").doc("sess_1").set({
      courseId: "cyb301",
      courseCode: "CYB 301",
      courseTitle: "Network & Systems Security",
      departmentCode: "CYB",
      lecturerId: LECTURER_UID,
      lecturerName: "Dr. Abubakar Suleiman",
      classroomId: "fcp_lab1",
      classroomCode: "FCP-CYB-LAB1",
      classroomName: "Cyber Security Forensics Lab 1",
      beaconUuid: "e2c56db5-dffb-48d2-b060-d0f5a71096e0",
      beaconMajor: 101,
      beaconMinor: 1,
      expectedRssiMin: -88,
      topic: "Zero Trust Network Segmentation",
      activeTokenHash: validHashA,
      previousTokenHash: "",
      currentEpoch: 1,
      qrRotationSeconds: 15,
      requireBle: true,
      requireBiometric: true,
      status: "ACTIVE",
      verifiedCount: 0,
      flaggedCount: 0,
      expiresAt: futureDate(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    lectDb.collection("attendance_sessions").doc("sess_1").collection("secrets").doc("qr").set({
      lecturerId: LECTURER_UID,
      sessionSalt: "0123456789abcdef0123456789abcdef",
      createdAt: ts,
    })
  );

  // Student A cannot read the lecturer's private QR signing salt
  await assertFails(
    studADb.collection("attendance_sessions").doc("sess_1").collection("secrets").doc("qr").get()
  );

  // Unregistered Student B cannot submit attendance
  await assertFails(
    studBDb.collection("attendance_records").doc(`sess_1_${STUDENT_B_UID}`).set({
      sessionId: "sess_1",
      studentId: STUDENT_B_UID,
      studentName: "Unregistered Student",
      studentMatric: "FCP/CYB/23/1999",
      courseId: "cyb301",
      courseCode: "CYB 301",
      lecturerId: LECTURER_UID,
      classroomCode: "FCP-CYB-LAB1",
      tokenHash: validHashA,
      tokenNonce: "nonce123456",
      deviceFingerprint: "fp_1234567890",
      verificationMethod: "QR+BIOMETRIC+BLE",
      status: "VERIFIED",
      riskLevel: "LOW",
      riskScore: 0,
      bleDetected: true,
      bleRssi: -62,
      bleConfidence: "HIGH",
      biometricVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Registered Student A with forged/expired tokenHash fails
  await assertFails(
    studADb.collection("attendance_records").doc(`sess_1_${STUDENT_A_UID}`).set({
      sessionId: "sess_1",
      studentId: STUDENT_A_UID,
      studentName: "Amina Garba",
      studentMatric: "FCP/CYB/23/1001",
      courseId: "cyb301",
      courseCode: "CYB 301",
      lecturerId: LECTURER_UID,
      classroomCode: "FCP-CYB-LAB1",
      tokenHash: validHashB,
      tokenNonce: "nonce123456",
      deviceFingerprint: "fp_1234567890",
      verificationMethod: "QR+BIOMETRIC+BLE",
      status: "VERIFIED",
      riskLevel: "LOW",
      riskScore: 0,
      bleDetected: true,
      bleRssi: -62,
      bleConfidence: "HIGH",
      biometricVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Registered Student A with valid matching tokenHash succeeds
  await assertSucceeds(
    studADb.collection("attendance_records").doc(`sess_1_${STUDENT_A_UID}`).set({
      sessionId: "sess_1",
      studentId: STUDENT_A_UID,
      studentName: "Amina Garba",
      studentMatric: "FCP/CYB/23/1001",
      courseId: "cyb301",
      courseCode: "CYB 301",
      lecturerId: LECTURER_UID,
      classroomCode: "FCP-CYB-LAB1",
      tokenHash: validHashA,
      tokenNonce: "nonce123456",
      deviceFingerprint: "fp_1234567890",
      verificationMethod: "QR+BIOMETRIC+BLE",
      status: "VERIFIED",
      riskLevel: "LOW",
      riskScore: 0,
      bleDetected: true,
      bleRssi: -62,
      bleConfidence: "HIGH",
      biometricVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student A cannot tamper with their own attendance record status
  await assertFails(
    studADb.collection("attendance_records").doc(`sess_1_${STUDENT_A_UID}`).update({
      status: "VERIFIED",
      riskLevel: "LOW",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Lecturer can review and update status
  await assertSucceeds(
    lectDb.collection("attendance_records").doc(`sess_1_${STUDENT_A_UID}`).update({
      status: "UNDER_REVIEW",
      riskLevel: "MEDIUM",
      reviewedBy: LECTURER_UID,
      reviewNote: "Manual check requested",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Audit logs are append-only and restricted to Admins
  await assertSucceeds(
    studADb.collection("audit_logs").doc("log_1").set({
      actorId: STUDENT_A_UID,
      actorRole: "STUDENT",
      action: "SUBMIT_ATTENDANCE",
      targetEntity: "attendance_records",
      targetId: `sess_1_${STUDENT_A_UID}`,
      outcome: "SUCCESS",
      deviceIdentifier: "fp_1234567890",
      details: "Verified attendance",
      prevHash: "0".repeat(64),
      entryHash: validHashA,
      createdAt: ts,
    })
  );
  await assertFails(studADb.collection("audit_logs").get());
  await assertSucceeds(adminDb.collection("audit_logs").get());
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());
});
