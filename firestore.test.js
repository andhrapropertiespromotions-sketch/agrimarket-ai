const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_01";
const BOB_UID = "bob_buyer_02";
const ADMIN_UID = "admin_mod_01";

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

test("Unauthenticated users cannot read or write any AgriMarket collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/marketObservations`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/listings`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/soilReports`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/insuranceDrafts`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/alerts`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/cropCycles`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/farmExpenses`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/buyerRequirements`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/profile`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/enquiries`).get());
});

test("Owner can list empty user-scoped subcollections", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/marketObservations`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/listings`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/soilReports`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/insuranceDrafts`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/alerts`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/cropCycles`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/farmExpenses`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/buyerRequirements`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/profile`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/enquiries`).get());
});

test("Market observations: valid create/update succeed; cross-user, ghost keys, future timestamp, and bad bounds fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const validDoc = {
    crop: "Tomato",
    district: "Guntur",
    market: "Tenali Mandi",
    observationDate: "2026-12-22",
    minPrice: 1800,
    maxPrice: 2450,
    modalPrice: 2150,
    arrivalsTonnes: 42.5,
    sourceType: "MANUAL_USER",
    notes: "Grade A morning lot",
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_1").set(validDoc)
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_1").update({
      modalPrice: 2200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cross-user read/write blocked
  await assertFails(bob.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_1").get());
  await assertFails(bob.collection(`users/${ALICE_UID}/marketObservations`).get());
  // Ghost field (@DocumentId 'id') blocked
  await assertFails(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_2").set({
      ...validDoc,
      id: "obs_2",
    })
  );
  // Future timestamp blocked
  await assertFails(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_3").set({
      ...validDoc,
      createdAt: new Date(Date.now() + 60000),
    })
  );
  // maxPrice < minPrice blocked
  await assertFails(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_4").set({
      ...validDoc,
      minPrice: 3000,
      maxPrice: 2000,
    })
  );
  // Immutable createdAt mutation blocked
  await assertFails(
    alice.collection(`users/${ALICE_UID}/marketObservations`).doc("obs_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Produce listings: create must be 'open', terminal 'sold' state locks further edits", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const validListing = {
    crop: "Dry Chilli",
    district: "Guntur",
    quantityQuintals: 25,
    expectedPrice: 17200,
    grade: "A",
    status: "open",
    createdAt: ts,
    updatedAt: ts,
  };

  await assertFails(
    alice.collection(`users/${ALICE_UID}/listings`).doc("list_bad").set({
      ...validListing,
      status: "sold",
    })
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/listings`).doc("list_1").set(validListing)
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/listings`).doc("list_1").update({
      status: "sold",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal state lock
  await assertFails(
    alice.collection(`users/${ALICE_UID}/listings`).doc("list_1").update({
      status: "open",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Soil reports, insurance drafts, and price alerts enforce strict validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/soilReports`).doc("soil_1").set({
      crop: "Tomato",
      testDate: "2026-06-15",
      nitrogen: 210,
      phosphorus: 18,
      potassium: 195,
      ph: 6.4,
      ec: 0.9,
      moisturePct: 58,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/soilReports`).doc("soil_bad").set({
      crop: "Tomato",
      testDate: "2026-06-15",
      nitrogen: 210,
      phosphorus: 18,
      potassium: 195,
      ph: 18,
      ec: 0.9,
      moisturePct: 58,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/insuranceDrafts`).doc("ins_1").set({
      crop: "Paddy",
      district: "East Godavari",
      season: "KHARIF",
      areaHectares: 2.5,
      sumInsured: 125000,
      estimatedPremium: 2500,
      status: "PREPARED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/alerts`).doc("alert_1").set({
      crop: "Onion",
      district: "Kurnool",
      condition: "ABOVE",
      thresholdPrice: 3200,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/alerts`).doc("alert_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Crop cycles enforce active create status, owner isolation, and valid season", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const validCycle = {
    crop: "Paddy",
    district: "East Godavari",
    season: "KHARIF",
    sowingDate: "2026-07-10",
    areaHectares: 3.0,
    expectedYieldQuintals: 150,
    status: "active",
    notes: "Canal-irrigated block",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/cropCycles`).doc("cycle_1").set(validCycle));
  await assertFails(bob.collection(`users/${ALICE_UID}/cropCycles`).doc("cycle_1").get());
  await assertFails(alice.collection(`users/${ALICE_UID}/cropCycles`).doc("cycle_bad").set({ ...validCycle, status: "harvested" }));
  await assertFails(alice.collection(`users/${ALICE_UID}/cropCycles`).doc("cycle_bad2").set({ ...validCycle, season: "WINTER" }));
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/cropCycles`).doc("cycle_1").update({
      status: "harvested",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Farm expenses enforce valid category, positive amount, and owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const validExpense = {
    crop: "Dry Chilli",
    category: "FERTILIZER",
    amount: 8500,
    expenseDate: "2026-10-05",
    notes: "Basal NPK dose",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/farmExpenses`).doc("exp_1").set(validExpense));
  await assertFails(bob.collection(`users/${ALICE_UID}/farmExpenses`).doc("exp_1").get());
  await assertFails(alice.collection(`users/${ALICE_UID}/farmExpenses`).doc("exp_bad").set({ ...validExpense, amount: -500 }));
  await assertFails(alice.collection(`users/${ALICE_UID}/farmExpenses`).doc("exp_bad2").set({ ...validExpense, category: "CRYPTO" }));
});

test("Buyer requirements enforce verification status enum and owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const validReq = {
    companyName: "Godavari Agro Foods",
    crop: "Tomato",
    district: "Guntur",
    requiredQtyQuintals: 200,
    offeredPricePerQuintal: 2450,
    contactRef: "procurement@example.org",
    verificationStatus: "PENDING_ADMIN",
    notes: "Crate delivery preferred",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/buyerRequirements`).doc("req_1").set(validReq));
  await assertFails(bob.collection(`users/${ALICE_UID}/buyerRequirements`).doc("req_1").get());
  await assertFails(alice.collection(`users/${ALICE_UID}/buyerRequirements`).doc("req_bad").set({ ...validReq, verificationStatus: "ADMIN_ROOT" }));
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/buyerRequirements`).doc("req_1").update({
      offeredPricePerQuintal: 2550,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Owner cannot self-verify buyer requirement
  await assertFails(
    alice.collection(`users/${ALICE_UID}/buyerRequirements`).doc("req_1").update({
      verificationStatus: "VERIFIED_BY_USER_DOC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile prevents admin self-promotion and allows admin custom-claim verification only", async () => {
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const ts = new Date(Date.now() - 5000);
  const validProfile = {
    displayName: "Sri Krishna Traders",
    role: "buyer",
    district: "Guntur",
    contactRef: "LIC-AP-2026-88",
    verificationStatus: "unverified",
    preferredLanguage: "te",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(bob.collection(`users/${BOB_UID}/profile`).doc("main").set(validProfile));
  // Cannot self-promote role to admin or verificationStatus to verified
  await assertFails(bob.collection(`users/${BOB_UID}/profile`).doc("bad_admin").set({ ...validProfile, role: "admin" }));
  await assertFails(bob.collection(`users/${BOB_UID}/profile`).doc("bad_ver").set({ ...validProfile, verificationStatus: "verified" }));
  await assertFails(bob.collection(`users/${BOB_UID}/profile`).doc("main").update({ verificationStatus: "verified", updatedAt: new Date(Date.now() - 1000) }));
  // Another farmer cannot read or modify buyer profile
  await assertFails(alice.collection(`users/${BOB_UID}/profile`).doc("main").get());
  // Admin custom claim CAN read and verify buyer profile
  await assertSucceeds(admin.collection(`users/${BOB_UID}/profile`).doc("main").get());
  await assertSucceeds(
    admin.collection(`users/${BOB_UID}/profile`).doc("main").update({
      verificationStatus: "verified",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Admin custom claim can moderate listings and buyerRequirements; non-admin cannot", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const ts = new Date(Date.now() - 5000);
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/listings`).doc("list_mod").set({
      crop: "Dry Chilli",
      district: "Guntur",
      quantityQuintals: 40,
      expectedPrice: 17000,
      grade: "A",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bob.collection(`users/${ALICE_UID}/listings`).doc("list_mod").update({ status: "closed", updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(admin.collection(`users/${ALICE_UID}/listings`).doc("list_mod").update({ status: "closed", updatedAt: new Date(Date.now() - 1000) }));
});

test("ProduceEnquiry enforces pending create status, owner isolation, and terminal completed lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const validEnq = {
    listingCrop: "Onion",
    district: "Kurnool",
    counterpartyName: "Rayalaseema Cold Chain",
    quantityQuintals: 50,
    offeredPricePerQuintal: 2700,
    status: "pending",
    notes: "Pickup within 48h",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/enquiries`).doc("enq_1").set(validEnq));
  await assertFails(bob.collection(`users/${ALICE_UID}/enquiries`).doc("enq_1").get());
  await assertFails(alice.collection(`users/${ALICE_UID}/enquiries`).doc("enq_bad").set({ ...validEnq, status: "accepted" }));
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/enquiries`).doc("enq_1").update({ status: "completed", updatedAt: new Date(Date.now() - 1000) }));
  // Terminal 'completed' locks further edits
  await assertFails(alice.collection(`users/${ALICE_UID}/enquiries`).doc("enq_1").update({ offeredPricePerQuintal: 3000, updatedAt: new Date(Date.now() - 500) }));
});


