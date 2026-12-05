const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANUEL_UID = "manuel_admin_uid";
const MANUEL_EMAIL = "manutoa1@gmail.com";
const DERRICK_UID = "derrick_uid_123";
const DERRICK_EMAIL = "derrick@gmail.com";
const ROBERT_UID = "robert_uid_456";
const ROBERT_EMAIL = "robert.blajos@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function buildEmployeePayload(
  uid,
  name,
  email,
  role = "employee",
  rosterKey = "derrick",
  phoneNumber = "(555) 201-4400"
) {
  const now = pastDate();
  return {
    userId: uid,
    fullName: name,
    email,
    phoneNumber,
    rosterKey,
    role,
    hourlyRate: 24.0,
    federalTaxRate: 0.12,
    stateTaxRate: 0.05,
    ficaTaxRate: 0.0765,
    activeShiftId: "",
    autoExportEnabled: true,
    createdAt: now,
    updatedAt: now,
  };
}

function buildRosterPayload(slotKey, name, email, phoneNumber = "(555) 301-8899") {
  const now = pastDate();
  return {
    slotKey,
    employeeName: name,
    assignedEmail: email,
    phoneNumber,
    linkedUid: "",
    roleTitle: "Team Specialist",
    hourlyRate: 24.0,
    federalTaxRate: 0.12,
    stateTaxRate: 0.05,
    ficaTaxRate: 0.0765,
    createdAt: now,
    updatedAt: now,
  };
}

function buildTimeEntryPayload(uid, name, email, rosterKey = "derrick") {
  const now = pastDate();
  const clockInMs = Date.now() - 3600000;
  return {
    userId: uid,
    rosterKey,
    employeeName: name,
    employeeEmail: email,
    workDate: "2026-12-05",
    weekStartDate: "2026-11-30",
    status: "CLOCKED_IN",
    approvalStatus: "PENDING",
    clockInMillis: clockInMs,
    breakStartMillis: 0,
    breakEndMillis: 0,
    breakDurationMinutes: 0,
    clockOutMillis: 0,
    workedMinutes: 0,
    hourlyRate: 24.0,
    grossPay: 0.0,
    federalTax: 0.0,
    stateTax: 0.0,
    ficaTax: 0.0,
    totalTaxes: 0.0,
    netTakeHomePay: 0.0,
    adminNotes: "",
    approvedBy: "",
    createdAt: now,
    updatedAt: now,
  };
}

function buildNotificationPayload(uid, type = "TIMESHEET_SUBMITTED") {
  const now = pastDate();
  return {
    userId: uid,
    timeEntryId: "shift_1",
    title: "Timesheet Update",
    message: "Your shift was recorded for Cappuccino Family LLC.",
    type,
    readStatus: false,
    workDate: "2026-12-05",
    netPay: 145.5,
    createdAt: now,
    updatedAt: now,
  };
}

function buildPickupMessagePayload(
  threadUserId,
  employeeName,
  senderUid,
  senderName,
  senderRole,
  category = "PICK_UP"
) {
  const now = pastDate();
  return {
    threadUserId,
    employeeName,
    senderUid,
    senderName,
    senderRole,
    senderPhone: "(555) 201-4400",
    category,
    locationNote: "Main Coffee Depot",
    body: "Ready for pick-up at the front entrance.",
    sentAtMillis: Date.now() - 2000,
    createdAt: now,
    updatedAt: now,
  };
}

function buildBankDetailsPayload(
  userId,
  employeeName,
  employeeEmail,
  rosterKey = "derrick",
  verifiedByAdmin = false
) {
  const now = pastDate();
  return {
    userId,
    rosterKey,
    employeeName,
    employeeEmail,
    payoutMethod: "DIRECT_DEPOSIT",
    accountHolderName: employeeName,
    bankName: "Chase Bank",
    accountType: "CHECKING",
    routingNumber: "021000021",
    accountNumber: "123456789012",
    accountLast4: "9012",
    zelleContact: "",
    verifiedByAdmin,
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
  await assertFails(unauthDb.collection("employees").doc(DERRICK_UID).get());
  await assertFails(unauthDb.collection("time_entries").get());
  await assertFails(unauthDb.collection("team_roster").get());
  await assertFails(unauthDb.collection("pickup_messages").get());
  await assertFails(unauthDb.collection("bank_details").get());
  await assertFails(unauthDb.collection("bank_details").doc(DERRICK_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(DERRICK_UID).collection("notifications").get()
  );
});

test("Exclusive Manuel Cappuccino Admin Lock: ONLY Manuel can be admin, never any other family member", async () => {
  const manuelDb = testEnv
    .authenticatedContext(MANUEL_UID, { email: MANUEL_EMAIL, email_verified: true })
    .firestore();
  const derrickDb = testEnv
    .authenticatedContext(DERRICK_UID, { email: DERRICK_EMAIL, email_verified: true })
    .firestore();
  const spoofedManuelDb = testEnv
    .authenticatedContext("spoof_uid", { email: MANUEL_EMAIL, email_verified: false })
    .firestore();

  // Manuel creates his own admin profile
  await assertSucceeds(
    manuelDb
      .collection("employees")
      .doc(MANUEL_UID)
      .set(buildEmployeePayload(MANUEL_UID, "Manuel Cappuccino", MANUEL_EMAIL, "admin", "manuel_cappuccino"))
  );

  // Even Manuel CANNOT assign role='admin' to another employee or family member
  await assertFails(
    manuelDb
      .collection("employees")
      .doc(DERRICK_UID)
      .set(buildEmployeePayload(DERRICK_UID, "Derrick", DERRICK_EMAIL, "admin", "derrick"))
  );

  // Derrick creates own employee profile with phone number
  await assertSucceeds(
    derrickDb
      .collection("employees")
      .doc(DERRICK_UID)
      .set(buildEmployeePayload(DERRICK_UID, "Derrick", DERRICK_EMAIL, "employee", "derrick"))
  );

  // Even Manuel cannot promote Derrick to admin via update
  await assertFails(
    manuelDb.collection("employees").doc(DERRICK_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );

  // Derrick can update own phone number, cannot change hourlyRate or role
  await assertSucceeds(
    derrickDb.collection("employees").doc(DERRICK_UID).update({
      phoneNumber: "(555) 999-1212",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    derrickDb.collection("employees").doc(DERRICK_UID).update({
      hourlyRate: 99.0,
      updatedAt: pastDate(500),
    })
  );

  // Unverified spoofed Manuel email is completely blocked
  await assertFails(spoofedManuelDb.collection("employees").get());
  await assertFails(spoofedManuelDb.collection("team_roster").get());
});

test("Dynamic roster management: Manuel adds new employees with phone numbers; non-admin cannot", async () => {
  const manuelDb = testEnv
    .authenticatedContext(MANUEL_UID, { email: MANUEL_EMAIL, email_verified: true })
    .firestore();
  const derrickDb = testEnv
    .authenticatedContext(DERRICK_UID, { email: DERRICK_EMAIL, email_verified: true })
    .firestore();
  const robertDb = testEnv
    .authenticatedContext(ROBERT_UID, { email: ROBERT_EMAIL, email_verified: true })
    .firestore();

  // Seed Manuel & Derrick & a newly hired employee
  await assertSucceeds(
    manuelDb
      .collection("team_roster")
      .doc("manuel_cappuccino")
      .set(buildRosterPayload("manuel_cappuccino", "Manuel Cappuccino", MANUEL_EMAIL, "(555) 100-0001"))
  );
  await assertSucceeds(
    manuelDb
      .collection("team_roster")
      .doc("derrick")
      .set(buildRosterPayload("derrick", "Derrick", DERRICK_EMAIL, "(555) 200-0002"))
  );
  await assertSucceeds(
    manuelDb
      .collection("team_roster")
      .doc("emp_sarah_a1b2c3")
      .set(buildRosterPayload("emp_sarah_a1b2c3", "Sarah Lee", "sarah@gmail.com", "(555) 300-0003"))
  );

  // Non-admin CANNOT add employees
  await assertFails(
    derrickDb
      .collection("team_roster")
      .doc("emp_unauth_111")
      .set(buildRosterPayload("emp_unauth_111", "Fake", "fake@gmail.com"))
  );

  // Manuel CANNOT delete his own owner slot, CAN delete other added employees
  await assertFails(manuelDb.collection("team_roster").doc("manuel_cappuccino").delete());
  await assertSucceeds(manuelDb.collection("team_roster").doc("emp_sarah_a1b2c3").delete());

  // Derrick can claim his slot & update his phone number; Robert cannot read Derrick's slot
  await assertSucceeds(
    derrickDb.collection("team_roster").where("assignedEmail", "==", DERRICK_EMAIL).get()
  );
  await assertSucceeds(
    derrickDb.collection("team_roster").doc("derrick").update({
      linkedUid: DERRICK_UID,
      phoneNumber: "(555) 777-8888",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(robertDb.collection("team_roster").doc("derrick").get());
  await assertFails(robertDb.collection("team_roster").get());
});

test("Pick-Up & Drop-Off chat: isolated employee threads + Manuel admin dispatch & broadcast", async () => {
  const manuelDb = testEnv
    .authenticatedContext(MANUEL_UID, { email: MANUEL_EMAIL, email_verified: true })
    .firestore();
  const derrickDb = testEnv
    .authenticatedContext(DERRICK_UID, { email: DERRICK_EMAIL, email_verified: true })
    .firestore();
  const robertDb = testEnv
    .authenticatedContext(ROBERT_UID, { email: ROBERT_EMAIL, email_verified: true })
    .firestore();

  // Derrick sends a Pick-Up message in his own thread
  await assertSucceeds(
    derrickDb
      .collection("pickup_messages")
      .doc("msg_derrick_1")
      .set(
        buildPickupMessagePayload(
          DERRICK_UID,
          "Derrick",
          DERRICK_UID,
          "Derrick",
          "employee",
          "PICK_UP"
        )
      )
  );

  // Derrick CANNOT spoof senderRole='admin' or post into Robert's thread
  await assertFails(
    derrickDb
      .collection("pickup_messages")
      .doc("msg_spoof_admin")
      .set(
        buildPickupMessagePayload(
          DERRICK_UID,
          "Derrick",
          DERRICK_UID,
          "Derrick",
          "admin",
          "PICK_UP"
        )
      )
  );
  await assertFails(
    derrickDb
      .collection("pickup_messages")
      .doc("msg_wrong_thread")
      .set(
        buildPickupMessagePayload(
          ROBERT_UID,
          "Robert Blajos",
          DERRICK_UID,
          "Derrick",
          "employee",
          "DROP_OFF"
        )
      )
  );

  // Manuel reads all team pick-up/drop-off threads and replies to Derrick as Admin
  await assertSucceeds(manuelDb.collection("pickup_messages").get());
  await assertSucceeds(
    manuelDb
      .collection("pickup_messages")
      .doc("msg_manuel_reply")
      .set(
        buildPickupMessagePayload(
          DERRICK_UID,
          "Derrick",
          MANUEL_UID,
          "Manuel Cappuccino",
          "admin",
          "ON_THE_WAY"
        )
      )
  );

  // Derrick queries his own thread (matches Kotlin observeMyPickupMessages)
  await assertSucceeds(
    derrickDb.collection("pickup_messages").where("threadUserId", "==", DERRICK_UID).get()
  );

  // Robert CANNOT read Derrick's pick-up messages or list all messages
  await assertFails(robertDb.collection("pickup_messages").doc("msg_derrick_1").get());
  await assertFails(robertDb.collection("pickup_messages").get());
});

test("Time clock lifecycle & terminal lock + future timestamp rejection", async () => {
  const derrickDb = testEnv
    .authenticatedContext(DERRICK_UID, { email: DERRICK_EMAIL, email_verified: true })
    .firestore();
  const manuelDb = testEnv
    .authenticatedContext(MANUEL_UID, { email: MANUEL_EMAIL, email_verified: true })
    .firestore();

  const shiftRef = derrickDb.collection("time_entries").doc("shift_derrick_1");
  const payload = buildTimeEntryPayload(DERRICK_UID, "Derrick", DERRICK_EMAIL);

  // Future timestamp rejected
  await assertFails(shiftRef.set({ ...payload, createdAt: futureDate() }));

  // Clock in -> 1-hr break -> clock out -> Manuel approves
  await assertSucceeds(shiftRef.set(payload));
  const breakStart = payload.clockInMillis + 1800000;
  await assertSucceeds(
    shiftRef.update({ status: "ON_BREAK", breakStartMillis: breakStart, updatedAt: pastDate(3000) })
  );
  const breakEnd = breakStart + 3600000;
  await assertSucceeds(
    shiftRef.update({
      status: "CLOCKED_IN",
      breakEndMillis: breakEnd,
      breakDurationMinutes: 60,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    shiftRef.update({
      status: "CLOCKED_OUT",
      approvalStatus: "PENDING",
      clockOutMillis: breakEnd + 3600000,
      workedMinutes: 90,
      grossPay: 36.0,
      federalTax: 4.32,
      stateTax: 1.8,
      ficaTax: 2.75,
      totalTaxes: 8.87,
      netTakeHomePay: 27.13,
      breakEndMillis: breakEnd,
      breakDurationMinutes: 60,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    manuelDb.collection("time_entries").doc("shift_derrick_1").update({
      approvalStatus: "APPROVED",
      adminNotes: "Approved by Manuel",
      approvedBy: "Manuel Cappuccino",
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock: Derrick cannot mutate approved shift
  await assertFails(
    shiftRef.update({
      status: "ON_BREAK",
      breakStartMillis: breakStart + 500,
      updatedAt: pastDate(100),
    })
  );

  // Manuel sends private approval notification to Derrick
  await assertSucceeds(
    manuelDb
      .collection("users")
      .doc(DERRICK_UID)
      .collection("notifications")
      .doc("notif_1")
      .set(buildNotificationPayload(DERRICK_UID, "TIMESHEET_APPROVED"))
  );
});

test("Private bank details: strict owner + Manuel-only access, routing validation, and non-admin isolation", async () => {
  const manuelDb = testEnv
    .authenticatedContext(MANUEL_UID, { email: MANUEL_EMAIL, email_verified: true })
    .firestore();
  const derrickDb = testEnv
    .authenticatedContext(DERRICK_UID, { email: DERRICK_EMAIL, email_verified: true })
    .firestore();
  const robertDb = testEnv
    .authenticatedContext(ROBERT_UID, { email: ROBERT_EMAIL, email_verified: true })
    .firestore();

  // Derrick cannot self-verify bank details on create
  await assertFails(
    derrickDb
      .collection("bank_details")
      .doc(DERRICK_UID)
      .set(buildBankDetailsPayload(DERRICK_UID, "Derrick", DERRICK_EMAIL, "derrick", true))
  );

  // Invalid routing number (not 9 digits) is rejected
  await assertFails(
    derrickDb
      .collection("bank_details")
      .doc(DERRICK_UID)
      .set({
        ...buildBankDetailsPayload(DERRICK_UID, "Derrick", DERRICK_EMAIL, "derrick", false),
        routingNumber: "12345",
      })
  );

  // Derrick submits valid direct deposit bank info
  await assertSucceeds(
    derrickDb
      .collection("bank_details")
      .doc(DERRICK_UID)
      .set(buildBankDetailsPayload(DERRICK_UID, "Derrick", DERRICK_EMAIL, "derrick", false))
  );

  // Derrick can read his own bank details; Robert CANNOT read or list anyone else's bank details
  await assertSucceeds(derrickDb.collection("bank_details").doc(DERRICK_UID).get());
  await assertFails(robertDb.collection("bank_details").doc(DERRICK_UID).get());
  await assertFails(robertDb.collection("bank_details").get());

  // Manuel (Admin) can list all bank details and mark Derrick's bank details verified for payouts
  await assertSucceeds(manuelDb.collection("bank_details").get());
  await assertSucceeds(
    manuelDb.collection("bank_details").doc(DERRICK_UID).update({
      verifiedByAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Derrick updating his own bank info must reset verifiedByAdmin to false (cannot keep true)
  await assertFails(
    derrickDb.collection("bank_details").doc(DERRICK_UID).update({
      bankName: "Bank of America",
      verifiedByAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    derrickDb.collection("bank_details").doc(DERRICK_UID).update({
      bankName: "Bank of America",
      verifiedByAdmin: false,
      updatedAt: pastDate(500),
    })
  );

  // Manuel can pre-enter bank details for an unlinked roster member (roster_robert_blajos)
  await assertSucceeds(
    manuelDb
      .collection("bank_details")
      .doc("roster_robert_blajos")
      .set(
        buildBankDetailsPayload(
          "roster_robert_blajos",
          "Robert Blajos",
          ROBERT_EMAIL,
          "robert_blajos",
          true
        )
      )
  );
  // Non-admin cannot delete bank details; Manuel can
  await assertFails(derrickDb.collection("bank_details").doc(DERRICK_UID).delete());
  await assertSucceeds(manuelDb.collection("bank_details").doc("roster_robert_blajos").delete());
});
