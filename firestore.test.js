const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_123";
const BOB_UID = "bob_qa_456";
const CHARLIE_UID = "charlie_viewer_789";
const OUTSIDER_UID = "outsider_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function validProjectPayload(ownerUid = ALICE_UID) {
  const ts = pastDate(10000);
  return {
    ownerUid,
    memberUids: [ownerUid],
    memberRoles: { [ownerUid]: "Administrator" },
    projectName: "Al Fujairah Road Package 1",
    contractNumber: "CMW-2016-NO15",
    employer: "Ministry of Infrastructure",
    consultant: "Parsons International",
    contractor: "GTL Civil Works",
    location: "Fujairah Corridor",
    startDate: "2025-01-15",
    completionDate: "2027-06-30",
    description: "Main corridor earthworks and subgrade QA/QC register",
    active: true,
    employerLogoDataUri: "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
    consultantLogoDataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    contractorLogoDataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    projectDocuments: [
      {
        docId: "doc_1",
        title: "Earthworks Spec Section 301",
        category: "Specification",
        fileName: "spec_301.pdf",
        mimeType: "application/pdf",
        summaryNotes: "Embankment 95%, Subgrade 98%",
        uploadedByName: "Alice",
        uploadedAtDisplay: "2026-11-18"
      }
    ],
    refPrefix: "GTL-EW-FDT-",
    nextRefSequence: 1539,
    defaultAcceptanceCriteria: 95.0,
    layerAcceptanceCriteria: {
      "Embankment": 95.0,
      "Formation": 95.0,
      "Subgrade": 98.0,
      "Backfilling": 95.0,
    },
    packageOptions: ["Pkg-1", "Pkg-2"],
    roadOptions: ["Main Carriageway", "Service Road"],
    layerOptions: ["Embankment", "Formation", "Emb FDN", "Backfilling"],
    sideOptions: ["LHS", "RHS", "LHS & RHS", "N/A"],
    spotPositionOptions: ["L", "C", "R", "LHS", "RHS"],
    archived: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validFdtPayload(projectId, ownerUid = ALICE_UID, createdBy = ownerUid) {
  const ts = pastDate(8000);
  return {
    projectId,
    ownerUid,
    memberUids: [ownerUid],
    serialNumber: 1,
    testingDate: "2026-11-18",
    wirNumber: "WIR-EMB-042",
    senderRefNumber: "GTL-EW-FDT-1539",
    packageName: "Pkg-1",
    roadStructure: "Main Carriageway",
    chainageFrom: "10+200",
    chainageTo: "10+400",
    locationDisplay: "Ch 10+200 to 10+400",
    side: "LHS",
    requiredTests: 2,
    totalTestsDone: 2,
    layerRefNo: "L-12",
    layerReference: "Embankment",
    soilType: "Clayey Sand (SC)",
    layerThicknessMm: 250.0,
    mdd: 2.18,
    omc: 7.4,
    acceptanceThreshold: 95.0,
    hasConfiguredCriteria: true,
    overallResult: "PASS",
    testCategory: "REGULAR",
    status: "SAVED",
    retestCount: 0,
    remarks: "Compaction satisfactory",
    spots: [
      {
        spotId: "spot_1",
        spotChainage: "10+250",
        spotPosition: "L",
        mddOverride: 2.18,
        omcOverride: 7.4,
        wetDensity: 2.25,
        moistureContentPct: 7.1,
        fieldDryDensity: 2.10,
        compactionPct: 96.3,
        result: "PASS",
        manualAssessed: false,
        remarks: "",
      },
      {
        spotId: "spot_2",
        spotChainage: "10+350",
        spotPosition: "R",
        mddOverride: 2.18,
        omcOverride: 7.4,
        wetDensity: 2.24,
        moistureContentPct: 7.2,
        fieldDryDensity: 2.09,
        compactionPct: 95.9,
        result: "PASS",
        manualAssessed: false,
        remarks: "",
      },
    ],
    sitePhotos: [
      {
        photoId: "photo_1",
        dataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
        caption: "Sand cone test at Ch 10+250",
        capturedByUid: createdBy,
        capturedByName: "Alice Engineer",
        capturedAtDisplay: "2026-11-18 10:15",
      },
    ],
    archived: false,
    labReportNumber: "LAB-2026-0042",
    labReportStatus: "RECEIVED",
    labReportDate: "2026-11-18",
    labFieldDensity: 2.10,
    labCompactionPct: 96.3,
    labReportNotes: "Verified by ABC Labs",
    createdBy,
    createdByName: "Alice Engineer",
    modifiedBy: createdBy,
    modifiedByName: "Alice Engineer",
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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("projects").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("projects").doc("proj_1").set(validProjectPayload()));
});

test("User profile PII is isolated to its owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice QA/QC",
      email: "alice@civilqa.com",
      roleTitle: "QA/QC Manager",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked", updatedAt: pastDate(1000) })
  );

  // Ghost field rejected on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      email: "bob@civilqa.com",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Project create, query alignment, RBAC roles, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );

  // Reject @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection("projects").doc("proj_bad").set({
      ...validProjectPayload(ALICE_UID),
      id: "proj_bad",
    })
  );

  // Aligned array-contains query succeeds for member
  await assertSucceeds(
    aliceDb.collection("projects").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered list rejected
  await assertFails(aliceDb.collection("projects").get());

  // Outsider cannot read or query Alice's project
  await assertFails(outsiderDb.collection("projects").doc("proj_1").get());
  await assertFails(
    outsiderDb.collection("projects").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("FDT records, audit logs, import batches, and WIR entries enforce RBAC & schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Create project with Alice (Admin), Bob (QA/QC), Charlie (Viewer)
  const projPayload = validProjectPayload(ALICE_UID);
  projPayload.memberUids = [ALICE_UID, BOB_UID, CHARLIE_UID];
  projPayload.memberRoles = {
    [ALICE_UID]: "Administrator",
    [BOB_UID]: "QA_QC_Engineer",
    [CHARLIE_UID]: "Viewer",
  };
  await assertSucceeds(aliceDb.collection("projects").doc("proj_1").set(projPayload));

  // Bob (QA/QC Engineer) creates an FDT record
  const fdtPayload = validFdtPayload("proj_1", ALICE_UID, BOB_UID);
  fdtPayload.memberUids = [ALICE_UID, BOB_UID, CHARLIE_UID];
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").set(fdtPayload)
  );

  // Charlie (Viewer) can query aligned FDTs but CANNOT create or update
  await assertSucceeds(
    charlieDb
      .collection("projects")
      .doc("proj_1")
      .collection("fdt_records")
      .where("memberUids", "array-contains", CHARLIE_UID)
      .get()
  );
  const charlieFdt = validFdtPayload("proj_1", ALICE_UID, CHARLIE_UID);
  charlieFdt.memberUids = [ALICE_UID, BOB_UID, CHARLIE_UID];
  await assertFails(
    charlieDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_2").set(charlieFdt)
  );
  await assertFails(
    charlieDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").update({
      overallResult: "FAIL",
      updatedAt: pastDate(1000),
    })
  );

  // Outsider cannot read or write FDT
  await assertFails(
    outsiderDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").get()
  );

  // Bob updates corrective action, remarks, and sitePhotos, preserving immutable fields
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").update({
      correctiveAction: "Scarify and re-compact 250mm lift",
      soilType: "Granular Subbase",
      remarks: "Checked by QA",
      sitePhotos: [
        {
          photoId: "photo_2",
          dataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
          caption: "Re-compaction inspection",
          capturedByUid: BOB_UID,
          capturedByName: "Bob QA",
          capturedAtDisplay: "2026-11-18 11:00",
        },
      ],
      modifiedBy: BOB_UID,
      modifiedByName: "Bob QA",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    bobDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject hard delete by non-admin Bob; allow Alice (Admin)
  await assertFails(
    bobDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").delete()
  );

  // Audit log creation succeeds, update strictly forbidden, delete allowed only for project owner reset
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("audit_logs").doc("log_1").set({
      projectId: "proj_1",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      entityType: "FDT",
      entityId: "fdt_1",
      entityRef: "GTL-EW-FDT-1539",
      action: "CREATE_FDT",
      actorUid: BOB_UID,
      actorName: "Bob QA",
      actorRole: "QA_QC_Engineer",
      newSummary: "Created FDT with 2 spots (PASS)",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("projects").doc("proj_1").collection("audit_logs").doc("log_1").update({
      action: "TAMPERED",
    })
  );
  await assertFails(
    bobDb.collection("projects").doc("proj_1").collection("audit_logs").doc("log_1").delete()
  );
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("fdt_records").doc("fdt_1").update({
      labReportNumber: "LAB-2026-1187",
      labReportStatus: "APPROVED",
      labReportDate: "2026-11-19",
      labFieldDensity: 2.09,
      labCompactionPct: 98.6,
      modifiedBy: BOB_UID,
      modifiedByName: "Bob QA",
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("audit_logs").doc("log_1").delete()
  );

  // WIR entry & Import Batch creation
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("wir_entries").doc("wir_1").set({
      projectId: "proj_1",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      wirNumber: "WIR-EMB-042",
      packageName: "Pkg-1",
      roadStructure: "Main Carriageway",
      location: "Ch 10+200 - 10+400",
      materialCategory: "Imported Fill / Embankment",
      fdtRequired: true,
      linkedFdtId: "fdt_1",
      linkedFdtRef: "GTL-EW-FDT-1539",
      status: "FDT_LOGGED",
      createdBy: BOB_UID,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("import_batches").doc("batch_1").set({
      projectId: "proj_1",
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      fileName: "FDT_Register.xlsx",
      fileType: "XLSX",
      importKind: "FDT_REGISTER",
      totalRowsParsed: 120,
      importedCount: 112,
      skippedBlankCount: 8,
      flaggedCount: 2,
      duplicateCount: 0,
      importedBy: BOB_UID,
      importedByName: "Bob QA",
      createdAt: pastDate(1000),
    })
  );

  // Material Testing Requests & FDT-Only Material Quality Register rules
  const validMtrFdt = {
    projectId: "proj_1",
    ownerUid: ALICE_UID,
    memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    serialNumber: 1,
    requestNumber: "MTR-2026-001",
    requestDate: "2026-12-09",
    materialName: "Subgrade",
    materialSource: "Quarry B",
    layerOrStructure: "Mainline Subgrade",
    requestScope: "ALL_MATERIALS",
    relatedToFdt: true,
    testMethodStandard: "ASTM",
    requiredTests: ["MDD & OMC (Proctor)", "CBR"],
    projectRequirementNotes: "Min 98% MDD compaction",
    laboratoryName: "Central Soil Lab",
    status: "REQUESTED",
    softCopyReceived: false,
    originalReceived: false,
    archived: false,
    createdBy: BOB_UID,
    createdByName: "Bob QA",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  };
  await assertSucceeds(
    bobDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .doc("mtr_1")
      .set(validMtrFdt)
  );

  // Non-FDT material with AS_PER_REQUIREMENTS and BSEN succeeds
  await assertSucceeds(
    bobDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .doc("mtr_2")
      .set({
        ...validMtrFdt,
        serialNumber: 2,
        requestNumber: "MTR-2026-002",
        materialName: "Structural Concrete",
        requestScope: "AS_PER_REQUIREMENTS",
        relatedToFdt: false,
        testMethodStandard: "BSEN",
        requiredTests: ["Compressive Strength (7/28d)"],
      })
  );

  // Reject non-ASTM/BSEN testMethodStandard
  await assertFails(
    bobDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .doc("mtr_bad_std")
      .set({
        ...validMtrFdt,
        serialNumber: 3,
        requestNumber: "MTR-2026-BAD",
        testMethodStandard: "AASHTO",
      })
  );

  // Viewer Charlie can query but CANNOT create or update material testing requests
  await assertSucceeds(
    charlieDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .where("memberUids", "array-contains", CHARLIE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .doc("mtr_charlie")
      .set({
        ...validMtrFdt,
        createdBy: CHARLIE_UID,
      })
  );

  // Bob updates lab result metrics and softCopyReceived / originalReceived
  await assertSucceeds(
    bobDb
      .collection("projects")
      .doc("proj_1")
      .collection("material_testing_requests")
      .doc("mtr_1")
      .update({
        status: "COMPLETED_PASS",
        labReportNumber: "LAB-MTR-401",
        mddValue: 2.21,
        omcValue: 6.5,
        cbrValue: 24.0,
        softCopyReceived: true,
        originalReceived: true,
        updatedAt: pastDate(500),
      })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("projects").doc("proj_future").set({
      ...validProjectPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Google Mail team invites, verified self-join as QA/QC Engineer, and signature parity", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "sher806@gmail.com", email_verified: true })
    .firestore();
  const invitedDb = testEnv
    .authenticatedContext("teammate_qa_777", { email: "teammate@gmail.com", email_verified: true })
    .firestore();
  const unverifiedDb = testEnv
    .authenticatedContext("unverified_777", { email: "teammate@gmail.com", email_verified: false })
    .firestore();
  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, { email: "stranger@gmail.com", email_verified: true })
    .firestore();

  const ts = pastDate(5000);
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_mail").set({
      ...validProjectPayload(ALICE_UID),
      ownerEmail: "sher806@gmail.com",
      memberEmails: ["sher806@gmail.com", "teammate@gmail.com"],
      preparedByName: "Lead QA/QC Engineer",
      preparedBySignatureDataUri: "data:image/png;base64,iVBORw0KGgo=",
      checkedByName: "Witness Engineer",
      approvedByName: "Consultant RE",
    })
  );

  // Verified invited teammate can query by memberEmails and read project
  await assertSucceeds(
    invitedDb.collection("projects").where("memberEmails", "array-contains", "teammate@gmail.com").get()
  );
  await assertSucceeds(invitedDb.collection("projects").doc("proj_mail").get());

  // Unverified email and non-invited outsider are denied
  await assertFails(unverifiedDb.collection("projects").doc("proj_mail").get());
  await assertFails(outsiderDb.collection("projects").doc("proj_mail").get());

  // Self-join attempting Administrator escalation is denied
  await assertFails(
    invitedDb.collection("projects").doc("proj_mail").update({
      memberUids: [ALICE_UID, "teammate_qa_777"],
      memberRoles: { [ALICE_UID]: "Administrator", teammate_qa_777: "Administrator" },
      updatedAt: pastDate(1000),
    })
  );

  // Self-join trying to alter memberEmails is denied
  await assertFails(
    invitedDb.collection("projects").doc("proj_mail").update({
      memberUids: [ALICE_UID, "teammate_qa_777"],
      memberEmails: ["sher806@gmail.com", "teammate@gmail.com", "evil@gmail.com"],
      memberRoles: { [ALICE_UID]: "Administrator", teammate_qa_777: "QA_QC_Engineer" },
      updatedAt: pastDate(1000),
    })
  );

  // Valid self-join as QA_QC_Engineer succeeds
  await assertSucceeds(
    invitedDb.collection("projects").doc("proj_mail").update({
      memberUids: [ALICE_UID, "teammate_qa_777"],
      memberRoles: { [ALICE_UID]: "Administrator", teammate_qa_777: "QA_QC_Engineer" },
      updatedAt: pastDate(1000),
    })
  );

  // Create FDT record, audit log, and chat message as owner
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("fdt_records")
      .doc("fdt_m1")
      .set(validFdtPayload("proj_mail", ALICE_UID, ALICE_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("audit_logs")
      .doc("log_m1")
      .set({
        projectId: "proj_mail",
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        entityType: "PROJECT",
        entityId: "proj_mail",
        action: "CREATE_PROJECT",
        actorUid: ALICE_UID,
        createdAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("chat_messages")
      .doc("msg_m1")
      .set({
        projectId: "proj_mail",
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        senderUid: ALICE_UID,
        senderName: "Lead QA/QC",
        senderRole: "QA_QC_Engineer",
        activityTag: "General",
        messageText: "Welcome to the team",
        clientTimestampMs: Date.now() - 1000,
        createdAt: ts,
      })
  );

  // Owner can sync ONLY memberUids on immutable audit_logs and chat_messages
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("audit_logs")
      .doc("log_m1")
      .update({ memberUids: [ALICE_UID, "teammate_qa_777"] })
  );
  await assertFails(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("audit_logs")
      .doc("log_m1")
      .update({ action: "TAMPERED" })
  );
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("chat_messages")
      .doc("msg_m1")
      .update({ memberUids: [ALICE_UID, "teammate_qa_777"] })
  );
  await assertFails(
    aliceDb
      .collection("projects")
      .doc("proj_mail")
      .collection("chat_messages")
      .doc("msg_m1")
      .update({ messageText: "Tampered message" })
  );

  // Teammate QA/QC Engineer can verify original lab reports on FDT records
  await assertSucceeds(
    invitedDb
      .collection("projects")
      .doc("proj_mail")
      .collection("fdt_records")
      .doc("fdt_m1")
      .update({
        originalVerificationStatus: "VERIFIED",
        originalVerifiedBy: "Teammate QA/QC",
        originalVerifiedDate: "2026-12-22",
        updatedAt: pastDate(500),
      })
  );
});

