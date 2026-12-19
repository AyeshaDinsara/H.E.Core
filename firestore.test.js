const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_showroom_1";
const BOB_UID = "bob_showroom_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProduct(userId = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    name: "HydroSeal PU Sealant",
    category: "Sealants",
    variant: "1L Tin",
    sku: "HE-SEAL-1L",
    unitPrice: 18.5,
    stockQty: 40,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validInvoice(userId = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    invoiceNo: "HE-20261218-1001",
    branchName: "Main Showroom",
    customerName: "Apex Builders",
    customerPhone: "555-0198",
    items: [
      {
        productId: "prod_sealant_1l",
        name: "HydroSeal PU Sealant",
        variant: "1L Tin",
        sku: "HE-SEAL-1L",
        unitPrice: 18.5,
        qty: 2,
        lineTotal: 37.0,
      },
    ],
    subtotal: 37.0,
    discount: 2.0,
    total: 35.0,
    paymentMethod: "Cash",
    createdAt: now,
    ...overrides,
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

test("Unauthenticated user cannot read or write products or invoices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").get());
  await assertFails(unauthDb.collection("products").doc("prod_1").set(validProduct()));
  await assertFails(unauthDb.collection("invoices").get());
  await assertFails(unauthDb.collection("invoices").doc("inv_1").set(validInvoice()));
});

test("Owner can create, list (filtered), decrement stockQty, and delete product", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("products").doc("prod_sealant_1l").set(validProduct())
  );

  // Filtered query matches Kotlin repository
  await assertSucceeds(
    aliceDb.collection("products").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered list query must be rejected
  await assertFails(aliceDb.collection("products").get());

  // Stock decrement partial update (matches POS sale batch write)
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_sealant_1l").update({
      stockQty: 38,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative stockQty
  await assertFails(
    aliceDb.collection("products").doc("prod_sealant_1l").update({
      stockQty: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("products").doc("prod_sealant_1l").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field and @DocumentId `id` field
  await assertFails(
    aliceDb.collection("products").doc("prod_bad_id").set({
      ...validProduct(),
      id: "prod_bad_id",
    })
  );
  await assertFails(
    aliceDb.collection("products").doc("prod_ghost").set({
      ...validProduct(),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("products").doc("prod_future").set(
      validProduct(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(
    aliceDb.collection("products").doc("prod_sealant_1l").delete()
  );
});

test("Cross-user product access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("products").doc("bob_prod").set(validProduct(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("products").doc("bob_prod").get());
  await assertFails(
    aliceDb.collection("products").doc("bob_prod").update({
      stockQty: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("products").doc("bob_prod").delete());
  await assertFails(
    aliceDb.collection("products").where("userId", "==", BOB_UID).get()
  );
});

test("Owner can create and query invoices; optional customer fields can be omitted; invoices are immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // With customer info
  await assertSucceeds(
    aliceDb.collection("invoices").doc("inv_1").set(validInvoice())
  );

  // Without optional customerName / customerPhone (mirrors .filterValues { it != null })
  const minimalInvoice = validInvoice();
  delete minimalInvoice.customerName;
  delete minimalInvoice.customerPhone;
  await assertSucceeds(
    aliceDb.collection("invoices").doc("inv_2").set(minimalInvoice)
  );

  // Filtered query matches Kotlin repository
  await assertSucceeds(
    aliceDb.collection("invoices").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query must fail
  await assertFails(aliceDb.collection("invoices").get());

  // Reject invalid paymentMethod
  await assertFails(
    aliceDb.collection("invoices").doc("inv_bad_pm").set(
      validInvoice(ALICE_UID, { paymentMethod: "Crypto" })
    )
  );

  // Reject discount greater than subtotal
  await assertFails(
    aliceDb.collection("invoices").doc("inv_bad_disc").set(
      validInvoice(ALICE_UID, { discount: 999.0, total: 0.0 })
    )
  );

  // Reject empty items array
  await assertFails(
    aliceDb.collection("invoices").doc("inv_empty_items").set(
      validInvoice(ALICE_UID, { items: [] })
    )
  );

  // Reject update and delete (immutable sales history)
  await assertFails(
    aliceDb.collection("invoices").doc("inv_1").update({ total: 0.0 })
  );
  await assertFails(aliceDb.collection("invoices").doc("inv_1").delete());
});

test("Cross-user invoice access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("invoices").doc("bob_inv").set(validInvoice(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("invoices").doc("bob_inv").get());
  await assertFails(
    aliceDb.collection("invoices").where("userId", "==", BOB_UID).get()
  );
});
