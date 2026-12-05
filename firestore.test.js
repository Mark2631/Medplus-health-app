const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "clinician_alice_1";
const BOB_UID = "outsider_bob_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 2000) {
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

test("Unauthenticated users cannot read or write any Med+ collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("institutions").get());
  await assertFails(unauthDb.collection("patients").get());
  await assertFails(unauthDb.collection("encounters").get());
  await assertFails(unauthDb.collection("audit_logs").get());
  await assertFails(
    unauthDb.collection("institutions").doc("inst_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Nairobi West Clinic",
      county: "Nairobi",
      facilityTier: "PRIVATE_CLINIC",
      bedCount: 24,
      registrationCode: "KMPDC-102",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User account: owner can create/update profile; cross-user PII & shadow fields blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Dr. Wanjiku",
      email: "wanjiku@clinic.co.ke",
      activeRole: "CLINICIAN",
      activeSurface: "INSTITUTION",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      activeRole: "ADMIN",
      updatedAt: pastTime(1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeRole: "NURSE",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid role, surface & accountType update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeRole: "NURSE",
      activeSurface: "PATIENT",
      accountType: "INDIVIDUAL",
      updatedAt: pastTime(500),
    })
  );

  // Invalid accountType rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "SUPER_ADMIN",
      updatedAt: pastTime(400),
    })
  );
});

test("Full Med+ Core Loop: Institution -> Patient -> Encounter -> Sign -> Prescription -> FollowUp -> Release -> MedLog -> Message -> Audit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = pastTime(20000);

  // 1. Institution created
  await assertSucceeds(
    aliceDb.collection("institutions").doc("inst_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Nairobi West Care Clinic",
      county: "Nairobi",
      facilityTier: "PRIVATE_CLINIC",
      bedCount: 28,
      registrationCode: "KMPDC-0412",
      phoneSupport: "+254712345678",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 2. Patient registered
  await assertSucceeds(
    aliceDb.collection("patients").doc("pat_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      clinicFileNumber: "MRN-1001",
      fullName: "Amina Ochieng",
      phone: "+254722111222",
      yearOfBirth: 1978,
      sex: "FEMALE",
      chronicConditions: ["Hypertension", "Type 2 Diabetes"],
      consentToCoordinate: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 3. Encounter created (DRAFT, INTERNAL_ONLY)
  await assertSucceeds(
    aliceDb.collection("encounters").doc("enc_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      patientName: "Amina Ochieng",
      clinicianName: "Dr. Wanjiku Mwangi",
      clinicianRole: "CLINICIAN",
      visitType: "CHRONIC_FOLLOW_UP",
      chiefComplaint: "BP review & metformin refill",
      clinicianNote: "BP 138/86 mmHg. Continue regimen and monitor home readings.",
      patientSummary: "Continue daily BP and blood sugar medication. Return in 14 days.",
      status: "DRAFT",
      releaseState: "INTERNAL_ONLY",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Encounter cannot be released before it is SIGNED
  await assertFails(
    aliceDb.collection("encounters").doc("enc_1").update({
      releaseState: "RELEASED_TO_PATIENT",
      releasedByName: "Nurse Grace",
      releasedAt: pastTime(5000),
      updatedAt: pastTime(5000),
    })
  );

  // Clinician cannot mutate chiefComplaint or clinicianNote (append-only!)
  await assertFails(
    aliceDb.collection("encounters").doc("enc_1").update({
      clinicianNote: "Altered clinical note",
      updatedAt: pastTime(5000),
    })
  );

  // 4. Clinician signs encounter
  await assertSucceeds(
    aliceDb.collection("encounters").doc("enc_1").update({
      status: "SIGNED",
      patientSummary: "Take morning dose with food and check BP twice weekly.",
      signedAt: pastTime(4000),
      updatedAt: pastTime(4000),
    })
  );

  // 5. Clinician issues prescription
  await assertSucceeds(
    aliceDb.collection("prescriptions").doc("rx_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      encounterId: "enc_1",
      medicationName: "Amlodipine",
      dosage: "5 mg",
      frequency: "Once daily (morning)",
      durationDays: 30,
      instructions: "Take at the same time each morning.",
      prescribedBy: "Dr. Wanjiku Mwangi",
      releaseState: "INTERNAL_ONLY",
      activeFlag: true,
      renewalStatus: "NONE",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 6. Nurse releases Encounter & Prescription to Patient
  await assertSucceeds(
    aliceDb.collection("encounters").doc("enc_1").update({
      releaseState: "RELEASED_TO_PATIENT",
      patientSummary: "Take morning dose with food and check BP twice weekly.",
      releasedByName: "Nurse Grace Njeri",
      releasedAt: pastTime(3000),
      updatedAt: pastTime(3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("prescriptions").doc("rx_1").update({
      releaseState: "RELEASED_TO_PATIENT",
      releasedByName: "Nurse Grace Njeri",
      releasedAt: pastTime(3000),
      updatedAt: pastTime(3000),
    })
  );

  // Patient requests renewal, Staff approves renewal
  await assertSucceeds(
    aliceDb.collection("prescriptions").doc("rx_1").update({
      renewalStatus: "REQUESTED",
      updatedAt: pastTime(2500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("prescriptions").doc("rx_1").update({
      renewalStatus: "APPROVED",
      updatedAt: pastTime(2400),
    })
  );

  // Encounters & Prescriptions cannot be deleted
  await assertFails(aliceDb.collection("encounters").doc("enc_1").delete());
  await assertFails(aliceDb.collection("prescriptions").doc("rx_1").delete());

  // 7. Follow-up task created & progressed to COMPLETED (then terminal-locked)
  await assertSucceeds(
    aliceDb.collection("follow_ups").doc("fu_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      patientName: "Amina Ochieng",
      encounterId: "enc_1",
      title: "7-day BP check-in call",
      instructions: "Verify home blood pressure readings and tolerance.",
      assignedRole: "NURSE",
      dueDateEpochMs: Date.now() + 86400000 * 7,
      status: "OPEN",
      releaseState: "RELEASED_TO_PATIENT",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("follow_ups").doc("fu_1").update({
      status: "COMPLETED",
      completionNote: "Patient called, tolerating Amlodipine well.",
      completedByName: "Nurse Grace Njeri",
      completedAt: pastTime(1500),
      updatedAt: pastTime(1500),
    })
  );

  // Terminal lock on COMPLETED follow-up
  await assertFails(
    aliceDb.collection("follow_ups").doc("fu_1").update({
      status: "OPEN",
      updatedAt: pastTime(500),
    })
  );

  // 8. Patient logs medication (PATIENT_REPORTED) -> Pharmacist reviews
  await assertSucceeds(
    aliceDb.collection("medication_logs").doc("log_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      patientName: "Amina Ochieng",
      prescriptionId: "rx_1",
      medicationName: "Amlodipine",
      adherenceStatus: "TAKEN",
      patientNote: "Taken after breakfast",
      reportedSource: "PATIENT_REPORTED",
      reviewState: "PENDING_REVIEW",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("medication_logs").doc("log_1").update({
      reviewState: "REVIEWED",
      reviewedByName: "Pharm. Otieno",
      reviewNote: "Adherence noted for next clinic visit.",
      reviewedAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // 9. Patient & Staff Care Messages
  await assertSucceeds(
    aliceDb.collection("care_messages").doc("msg_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      patientName: "Amina Ochieng",
      senderType: "PATIENT",
      senderName: "Amina Ochieng",
      senderRole: "PATIENT",
      body: "Should I take Amlodipine before or after morning tea?",
      inboxState: "NEEDS_RESPONSE",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("care_messages").doc("msg_1").update({
      inboxState: "RESPONDED",
      updatedAt: pastTime(800),
    })
  );

  // 10. Appointment scheduled (by PATIENT) & confirmed
  await assertSucceeds(
    aliceDb.collection("appointments").doc("appt_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      patientName: "Amina Ochieng",
      clinicianName: "Dr. Wanjiku Mwangi",
      reason: "14-day chronic care review",
      scheduledAtEpochMs: Date.now() + 86400000 * 14,
      status: "SCHEDULED",
      patientConfirmed: true,
      bookedBy: "PATIENT",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("appointments").doc("appt_1").update({
      status: "CONFIRMED",
      patientConfirmed: true,
      updatedAt: pastTime(600),
    })
  );

  // 10b. Care Reminders CRUD & Cross-user isolation
  await assertSucceeds(
    aliceDb.collection("care_reminders").doc("rem_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      title: "Morning Amlodipine 5mg",
      category: "MEDICATION",
      timeLabel: "08:00 AM",
      enabledFlag: true,
      completedToday: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("care_reminders").doc("rem_1").update({
      completedToday: true,
      updatedAt: pastTime(400),
    })
  );

  // Bob (outsider) cannot read or update Alice's reminders
  await assertFails(bobDb.collection("care_reminders").doc("rem_1").get());
  await assertFails(
    bobDb.collection("care_reminders").doc("rem_1").update({
      completedToday: false,
      updatedAt: pastTime(300),
    })
  );

  // Unauthenticated context cannot create reminders
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("care_reminders").doc("rem_2").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      title: "Unauth checkup",
      category: "CHECKUP",
      timeLabel: "09:00 AM",
      enabledFlag: true,
      completedToday: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 11. Append-only Audit Log entry (create allowed, update & delete forbidden!)
  await assertSucceeds(
    aliceDb.collection("audit_logs").doc("aud_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      institutionId: "inst_1",
      patientId: "pat_1",
      actorName: "Nurse Grace Njeri",
      actorRole: "NURSE",
      actionType: "ITEM_RELEASED",
      entityType: "ENCOUNTER",
      entityId: "enc_1",
      summary: "Released encounter summary and Amlodipine 5mg prescription to patient.",
      createdAt: pastTime(500),
    })
  );

  await assertFails(
    aliceDb.collection("audit_logs").doc("aud_1").update({
      summary: "Tampered audit summary",
    })
  );
  await assertFails(aliceDb.collection("audit_logs").doc("aud_1").delete());

  // 12. Query Alignment & Cross-User Isolation
  await assertSucceeds(
    aliceDb.collection("encounters").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("care_reminders").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("audit_logs").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("encounters").get());
  await assertFails(bobDb.collection("patients").doc("pat_1").get());
  await assertFails(
    bobDb.collection("encounters").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Owner can delete care_reminder
  await assertSucceeds(aliceDb.collection("care_reminders").doc("rem_1").delete());
});
