const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_vijay";
const ADMIN_EMAIL = "vijaykamble072004@gmail.com";
const OWNER_A_UID = "owner_alpha";
const OWNER_B_UID = "owner_beta";
const CUSTOMER_UID = "cust_1";
const STAFF_UID = "staff_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validBusinessPayload(ownerUid) {
  const ts = nowMinus(5000);
  return {
    ownerId: ownerUid,
    memberUids: [ownerUid],
    businessCode: "",
    name: "Sahyadri Spice Kitchen",
    ownerName: "Aarav Kulkarni",
    mobile: "9876543210",
    email: "owner@sahyadrispice.in",
    category: "Restaurant",
    address: "FC Road, Shivajinagar",
    city: "Pune",
    pinCode: "411004",
    description: "Authentic Maharashtrian & North Indian dining.",
    status: "PENDING",
    active: false,
    planTier: "TRIAL",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPublicBusiness(businessId, ownerUid) {
  return {
    businessId,
    ownerId: ownerUid,
    businessCode: "NGQ-100001",
    name: "Sahyadri Spice Kitchen",
    category: "Restaurant",
    description: "Authentic Maharashtrian & North Indian dining.",
    city: "Pune",
    upiId: "sahyadri@upi",
    taxPercent: 5,
    currency: "INR",
    acceptingOrders: true,
    active: true,
    updatedAt: nowMinus(2000),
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

test("Unauthenticated users cannot read private businesses, orders, payments, or audit logs", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("businesses").doc("biz_a").get());
  await assertFails(unauth.collection("businesses").get());
  await assertFails(unauth.collection("orders").get());
  await assertFails(unauth.collection("payments").get());
  await assertFails(unauth.collection("audit_logs").get());
  await assertFails(unauth.collection("businesses").doc("biz_x").set(validBusinessPayload("anon")));
});

test("Business registration enforces PENDING status, ownerId match, and rejects self-approval", async () => {
  const ownerA = testEnv.authenticatedContext(OWNER_A_UID).firestore();
  await assertSucceeds(ownerA.collection("businesses").doc("biz_a").set(validBusinessPayload(OWNER_A_UID)));

  // Reject self-approval
  await assertFails(
    ownerA.collection("businesses").doc("biz_bad1").set({
      ...validBusinessPayload(OWNER_A_UID),
      status: "APPROVED",
      active: true,
      businessCode: "NGQ-999999",
    })
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    ownerA.collection("businesses").doc("biz_bad2").set({
      ...validBusinessPayload(OWNER_A_UID),
      id: "biz_bad2",
    })
  );

  // Reject future timestamp
  await assertFails(
    ownerA.collection("businesses").doc("biz_bad3").set({
      ...validBusinessPayload(OWNER_A_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Reject owner trying to approve own existing business
  await assertFails(
    ownerA.collection("businesses").doc("biz_a").update({
      status: "APPROVED",
      active: true,
      updatedAt: nowMinus(1000),
    })
  );
});

test("Super Admin with verified email can approve businesses; unverified spoofed email is denied", async () => {
  const ownerA = testEnv.authenticatedContext(OWNER_A_UID).firestore();
  await assertSucceeds(ownerA.collection("businesses").doc("biz_a").set(validBusinessPayload(OWNER_A_UID)));

  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofAdmin.collection("businesses").doc("biz_a").update({
      status: "APPROVED",
      active: true,
      businessCode: "NGQ-SPOOF",
      updatedAt: nowMinus(1000),
    })
  );

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("businesses").doc("biz_a").update({
      status: "APPROVED",
      active: true,
      businessCode: "NGQ-100001",
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("businesses_public").doc("biz_a").set(validPublicBusiness("biz_a", OWNER_A_UID))
  );
});

test("Cross-tenant data isolation blocks Business B from reading or editing Business A", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("businesses").doc("biz_a").set({
      ...validBusinessPayload(OWNER_A_UID),
      status: "APPROVED",
      active: true,
      businessCode: "NGQ-100001",
      memberUids: [OWNER_A_UID, STAFF_UID],
    });
    await db.collection("businesses_public").doc("biz_a").set(validPublicBusiness("biz_a", OWNER_A_UID));
    await db.collection("products").doc("prod_1").set({
      businessId: "biz_a",
      ownerId: OWNER_A_UID,
      memberUids: [OWNER_A_UID, STAFF_UID],
      categoryName: "Starters",
      name: "Paneer Tikka",
      description: "Smoky grilled cottage cheese",
      price: 260,
      vegType: "VEG",
      unit: "plate",
      stockQty: 40,
      variants: ["Half", "Full"],
      addOns: ["Mint Chutney"],
      available: true,
      createdAt: nowMinus(5000),
      updatedAt: nowMinus(5000),
    });
  });

  const ownerB = testEnv.authenticatedContext(OWNER_B_UID).firestore();
  await assertFails(ownerB.collection("businesses").doc("biz_a").get());
  await assertFails(ownerB.collection("products").doc("prod_1").update({ price: 1, updatedAt: nowMinus(1000) }));
  await assertFails(ownerB.collection("products").doc("prod_1").delete());

  // Unfiltered business list denied
  await assertFails(ownerB.collection("businesses").get());

  // Staff member CAN read business & query member-scoped businesses/products/orders
  const staff = testEnv.authenticatedContext(STAFF_UID).firestore();
  await assertSucceeds(staff.collection("businesses").doc("biz_a").get());
  await assertSucceeds(
    staff.collection("businesses").where("memberUids", "array-contains", STAFF_UID).get()
  );
  await assertSucceeds(
    staff.collection("products").where("memberUids", "array-contains", STAFF_UID).get()
  );
  await assertSucceeds(
    staff.collection("orders").where("memberUids", "array-contains", STAFF_UID).get()
  );

  // Unauthenticated QR customer CAN read PII-free businesses_public & available products
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauth.collection("businesses_public").doc("biz_a").get());
  await assertSucceeds(
    unauth.collection("products").where("businessId", "==", "biz_a").where("available", "==", true).get()
  );
  // Customer cannot read private PII business record
  await assertFails(unauth.collection("businesses").doc("biz_a").get());
});

test("Orders enforce initial NEW/PENDING state, terminal locking, and payment isolation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("businesses").doc("biz_a").set({
      ...validBusinessPayload(OWNER_A_UID),
      status: "APPROVED",
      active: true,
      businessCode: "NGQ-100001",
    });
    await db.collection("businesses_public").doc("biz_a").set(validPublicBusiness("biz_a", OWNER_A_UID));
  });

  const cust = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const baseOrder = {
    businessId: "biz_a",
    ownerId: OWNER_A_UID,
    memberUids: [OWNER_A_UID],
    placedByUid: CUSTOMER_UID,
    orderNumber: "ORD-1001",
    clientOrderKey: "idem_key_1001",
    tableLabel: "Table 04",
    items: [{ name: "Paneer Tikka", qty: 2, price: 260 }],
    subtotal: 520,
    taxAmount: 26,
    totalAmount: 546,
    paymentMethod: "UPI",
    paymentStatus: "PENDING",
    status: "NEW",
    createdAt: nowMinus(3000),
    updatedAt: nowMinus(3000),
  };

  await assertSucceeds(cust.collection("orders").doc("ord_1").set(baseOrder));

  // Customer cannot spoof VERIFIED payment on create
  await assertFails(
    cust.collection("orders").doc("ord_spoof").set({
      ...baseOrder,
      clientOrderKey: "idem_key_spoof",
      paymentStatus: "VERIFIED",
    })
  );

  // Customer cannot advance own order status
  await assertFails(
    cust.collection("orders").doc("ord_1").update({
      status: "COMPLETED",
      updatedAt: nowMinus(1000),
    })
  );

  // Owner advances order to COMPLETED, then further owner edits are locked
  const ownerA = testEnv.authenticatedContext(OWNER_A_UID).firestore();
  await assertSucceeds(
    ownerA.collection("orders").doc("ord_1").update({
      status: "PREPARING",
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    ownerA.collection("orders").doc("ord_1").update({
      status: "COMPLETED",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    ownerA.collection("orders").doc("ord_1").update({
      status: "NEW",
      updatedAt: nowMinus(200),
    })
  );
});

test("Audit logs are append-only and readable only by Super Admin", async () => {
  const ownerA = testEnv.authenticatedContext(OWNER_A_UID).firestore();
  await assertSucceeds(
    ownerA.collection("audit_logs").doc("log_1").set({
      actorUid: OWNER_A_UID,
      actorEmail: "owner@test.com",
      action: "BUSINESS_REGISTERED",
      targetType: "business",
      targetId: "biz_a",
      businessId: "biz_a",
      details: "Registered Sahyadri Spice Kitchen",
      createdAt: nowMinus(2000),
    })
  );
  await assertFails(ownerA.collection("audit_logs").get());
  await assertFails(ownerA.collection("audit_logs").doc("log_1").update({ details: "tampered" }));
  await assertFails(ownerA.collection("audit_logs").doc("log_1").delete());

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("audit_logs").get());
});
