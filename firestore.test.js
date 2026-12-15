const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_phone_1";
const BOB_UID = "bob_phone_2";
const CHARLIE_UID = "charlie_outsider";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function nowPast() {
  return new Date(Date.now() - 5000);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("centers").doc("center_1").get());
  await assertFails(
    unauthDb.collection("center_invites").doc("LAB123").get()
  );
  await assertFails(
    unauthDb.collection("centers").doc("center_1").collection("samples").get()
  );
});

test("User profile creation, update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      activeCenterId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      activeCenterId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update of activeCenterId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeCenterId: "shared_center_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Center creation, invite lookup, multi-device join, and outsider rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = nowPast();

  // Create center and invite code
  await assertSucceeds(
    aliceDb.collection("centers").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      joinCode: "LAB842",
      centerName: "LabTrack Diagnostic Center",
      centerAddress: "Main Road",
      centerPhone: "+91 9876543210",
      defaultDeliveryWindow: "Same Day 6:00 PM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("center_invites").doc("LAB842").set({
      joinCode: "LAB842",
      centerId: ALICE_UID,
      ownerId: ALICE_UID,
      createdAt: ts,
    })
  );

  // Invites cannot be listed (prevent scraping)
  await assertFails(bobDb.collection("center_invites").get());

  // Bob can look up exact 6-char invite code
  await assertSucceeds(bobDb.collection("center_invites").doc("LAB842").get());

  // Bob cannot read center before joining
  await assertFails(bobDb.collection("centers").doc(ALICE_UID).get());

  // Bob joins center by appending his UID to memberUids
  await assertSucceeds(
    bobDb.collection("centers").doc(ALICE_UID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read center
  await assertSucceeds(bobDb.collection("centers").doc(ALICE_UID).get());

  // Charlie (not in memberUids) still cannot read or list
  await assertFails(charlieDb.collection("centers").doc(ALICE_UID).get());
  await assertFails(charlieDb.collection("centers").get());

  // Bob cannot hijack ownerId
  await assertFails(
    bobDb.collection("centers").doc(ALICE_UID).update({
      ownerId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Doctors with commission, tests, labs, and samples CRUD + query alignment + security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = nowPast();
  const centerId = ALICE_UID;

  await aliceDb.collection("centers").doc(centerId).set({
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID, BOB_UID],
    joinCode: "K9M4P2",
    centerName: "Apex Diagnostics",
    centerAddress: "Sector 5",
    centerPhone: "9876543210",
    defaultDeliveryWindow: "6:00 PM",
    createdAt: ts,
    updatedAt: ts,
  });

  // Create Doctor with 20% commission
  await assertSucceeds(
    aliceDb
      .collection("centers")
      .doc(centerId)
      .collection("doctors")
      .doc("doc_1")
      .set({
        centerId,
        memberUids: [ALICE_UID, BOB_UID],
        name: "Dr. Rajesh Sharma",
        clinicName: "City Care",
        specialty: "MD Medicine",
        phone: "9876500001",
        selfDirect: false,
        commissionType: "PERCENTAGE",
        commissionValue: 20.0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create Test
  await assertSucceeds(
    aliceDb
      .collection("centers")
      .doc(centerId)
      .collection("tests")
      .doc("test_1")
      .set({
        centerId,
        memberUids: [ALICE_UID, BOB_UID],
        name: "CBC",
        category: "Hematology",
        mrpRate: 350.0,
        b2bCost: 140.0,
        defaultSampleType: "EDTA Blood",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create Sample with Doctor Commission
  await assertSucceeds(
    aliceDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_1")
      .set({
        centerId,
        memberUids: [ALICE_UID, BOB_UID],
        sampleId: "SMP-2026-001",
        collectedAtMillis: Date.now() - 2000,
        patientName: "Ramesh Verma",
        age: 42,
        gender: "Male",
        mobile: "9876543210",
        address: "Rampur",
        doctorId: "doc_1",
        doctorName: "Dr. Rajesh Sharma",
        doctorCommission: 70.0,
        commissionStatus: "UNPAID",
        partnerLabId: "lab_1",
        partnerLabName: "In-House Lab",
        sampleTypes: ["EDTA Blood"],
        dispatchStatus: "Received at Center",
        selectedTests: [
          { testId: "test_1", name: "CBC", mrpRate: 350.0, b2bCost: 140.0 },
        ],
        totalPrice: 350.0,
        discount: 0.0,
        netPayable: 350.0,
        paidAmount: 200.0,
        balanceDue: 150.0,
        paymentMode: "UPI",
        reportStatus: "Undelivered",
        notes: "",
        createdByUid: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Bob (member) queries with memberUids filter -> succeeds!
  await assertSucceeds(
    bobDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob (center member) listing center subcollection directly -> succeeds immediately after joining!
  await assertSucceeds(
    bobDb.collection("centers").doc(centerId).collection("samples").get()
  );

  // Outsider Charlie listing center subcollection -> fails!
  await assertFails(
    charlieDb.collection("centers").doc(centerId).collection("samples").get()
  );

  // Bob toggles report delivery & settles doctor commission
  await assertSucceeds(
    bobDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_1")
      .update({
        reportStatus: "Delivered",
        reportDeliveredAtMillis: Date.now(),
        dispatchStatus: "Report Received from Lab",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    bobDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_1")
      .update({
        commissionStatus: "PAID",
        commissionPaidAtMillis: Date.now(),
        updatedAt: new Date(Date.now() - 200),
      })
  );

  // Reject ghost field or @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_bad")
      .set({
        id: "smp_bad",
        centerId,
        memberUids: [ALICE_UID],
        sampleId: "SMP-2026-002",
        collectedAtMillis: Date.now(),
        patientName: "Bad",
        age: 30,
        gender: "Male",
        mobile: "9999999999",
        address: "",
        doctorId: "doc_1",
        doctorName: "Dr. Rajesh Sharma",
        doctorCommission: 0.0,
        commissionStatus: "UNPAID",
        partnerLabId: "lab_1",
        partnerLabName: "In-House Lab",
        sampleTypes: ["Serum"],
        dispatchStatus: "Received at Center",
        selectedTests: [{ testId: "t1", name: "CBC", mrpRate: 350, b2bCost: 140 }],
        totalPrice: 350,
        discount: 0,
        netPayable: 350,
        paidAmount: 350,
        balanceDue: 0,
        paymentMode: "Cash",
        reportStatus: "Undelivered",
        notes: "",
        createdByUid: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject future server timestamp spoofing
  await assertFails(
    aliceDb
      .collection("centers")
      .doc(centerId)
      .collection("tests")
      .doc("test_future")
      .set({
        centerId,
        memberUids: [ALICE_UID],
        name: "Lipid",
        category: "Bio",
        mrpRate: 700,
        b2bCost: 260,
        defaultSampleType: "Serum",
        createdAt: new Date(Date.now() + 120000),
        updatedAt: ts,
      })
  );

  // Outsider Charlie cannot read or delete Alice/Bob sample
  await assertFails(
    charlieDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("centers")
      .doc(centerId)
      .collection("samples")
      .doc("smp_1")
      .delete()
  );
});
