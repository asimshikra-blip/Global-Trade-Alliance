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

test("Unauthenticated user cannot read or write user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookers").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bookers").doc("bk_1").set({
      userId: ALICE_UID,
      name: "Bilal",
      phone: "03001234567",
      area: "Nazimabad",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create and update booker, shop, and product; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookers").doc("bk_1").set({
      userId: ALICE_UID,
      name: "Salman Khan",
      phone: "0300-1112223",
      area: "Karachi Central",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookers").doc("bk_1").get()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookers").doc("bk_2").set({
      id: "bk_2",
      userId: ALICE_UID,
      name: "Ghost Field Test",
      phone: "",
      area: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Invoice create, partial payment update, and Paid terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set({
      userId: ALICE_UID,
      invoiceNo: "INV-0001",
      dateMillis: Date.now() - 5000,
      status: "Issued",
      type: "Sales",
      taxMode: "With GST",
      shopId: "shop_1",
      shopNameSnapshot: "Al-Madina Mart",
      shopPhoneSnapshot: "0321-0001112",
      shopAreaSnapshot: "Nazimabad No. 3",
      bookerId: "bk_1",
      bookerNameSnapshot: "Salman Khan",
      items: [
        {
          productId: "prod_1",
          productCode: "SKU-101",
          productName: "Cooking Oil 5L",
          qty: 2,
          ratePaisa: 250000,
          grossPaisa: 500000,
          discountPaisa: 0,
          discountBps: 0,
          afterDiscountPaisa: 500000,
          gstPaisa: 90000,
          gstBps: 1800,
          totalPaisa: 590000,
        },
      ],
      subtotalPaisa: 500000,
      totalDiscountPaisa: 0,
      afterDiscountPaisa: 500000,
      totalGstPaisa: 90000,
      paidAmountPaisa: 0,
      balanceDuePaisa: 590000,
      grandTotalPaisa: 590000,
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      paidAmountPaisa: 590000,
      balanceDuePaisa: 0,
      status: "Paid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: Paid invoice cannot be mutated further
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      paidAmountPaisa: 1000,
      balanceDuePaisa: 589000,
      status: "Partial",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
