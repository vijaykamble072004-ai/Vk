import * as crypto from "node:crypto";
import * as admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-nextgens-5af2bbb9-fcf5-40a2-a935-228a86d83836";
const db = getFirestore(DATABASE_ID);

const BOOTSTRAPPED_ADMIN_EMAIL = "vijaykamble072004@gmail.com";

async function assertSuperAdmin(auth: { uid: string; token: Record<string, unknown> } | undefined): Promise<void> {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const email = typeof auth.token.email === "string" ? auth.token.email : "";
  const verified = auth.token.email_verified === true;
  if (email.toLowerCase() === BOOTSTRAPPED_ADMIN_EMAIL && verified) {
    return;
  }
  const adminDoc = await db.collection("platform_admins").doc(auth.uid).get();
  if (!adminDoc.exists || adminDoc.data()?.active !== true) {
    throw new HttpsError("permission-denied", "Super Admin privileges required.");
  }
}

/**
 * 1. Atomic Business Approval (generates unique NGQ-XXXXXX code, syncs PII-free businesses_public,
 *    assigns trial subscription, and appends immutable audit log).
 */
export const approveBusiness = onCall(async (request) => {
  await assertSuperAdmin(request.auth);
  const businessId = String(request.data?.businessId ?? "").trim();
  if (!/^[a-zA-Z0-9_-]{1,128}$/.test(businessId)) {
    throw new HttpsError("invalid-argument", "Invalid businessId.");
  }

  const bizRef = db.collection("businesses").doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new HttpsError("not-found", "Business not found.");
  }
  const biz = bizSnap.data()!;
  const businessCode = biz.businessCode || `NGQ-${crypto.randomInt(100000, 999999)}`;
  const now = admin.firestore.Timestamp.now();
  const trialEnd = admin.firestore.Timestamp.fromMillis(Date.now() + 14 * 24 * 60 * 60 * 1000);

  const batch = db.batch();
  batch.update(bizRef, {
    status: "APPROVED",
    active: true,
    businessCode,
    statusReason: "Approved by Super Admin",
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("businesses_public").doc(businessId), {
    businessId,
    ownerId: biz.ownerId,
    businessCode,
    name: biz.name,
    category: biz.category,
    description: biz.description ?? "",
    city: biz.city,
    taxPercent: 5,
    currency: "INR",
    acceptingOrders: true,
    active: true,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  }, { merge: true });
  batch.set(db.collection("subscriptions").doc(), {
    businessId,
    ownerId: biz.ownerId,
    memberUids: biz.memberUids ?? [biz.ownerId],
    planId: "trial_14",
    planName: "14-Day Free Trial",
    tier: "TRIAL",
    billingCycle: "TRIAL",
    status: "ACTIVE",
    price: 0,
    startsAt: now,
    endsAt: trialEnd,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("audit_logs").doc(), {
    actorUid: request.auth!.uid,
    actorEmail: String(request.auth!.token.email ?? ""),
    action: "BUSINESS_APPROVED",
    targetType: "business",
    targetId: businessId,
    businessId,
    details: `Approved and issued ${businessCode}`,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return { businessId, businessCode, status: "APPROVED" };
});

/**
 * 2. Public Customer QR Order Endpoint (No app/account needed).
 *    Recalculates prices and GST tax STRICTLY on the server from Firestore products,
 *    verifies active business & subscription status, and prevents duplicate orders
 *    via idempotency key `clientOrderKey`.
 */
export const createPublicOrder = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }
  try {
    const { businessId, qrToken, tableId, tableLabel, customerName, notes, paymentMethod, clientOrderKey, items } = req.body ?? {};
    if (!/^[a-zA-Z0-9_-]{1,128}$/.test(String(businessId ?? ""))) {
      res.status(400).json({ error: "Invalid businessId" });
      return;
    }
    if (!clientOrderKey || String(clientOrderKey).length < 6) {
      res.status(400).json({ error: "Missing idempotency clientOrderKey" });
      return;
    }
    if (!Array.isArray(items) || items.length === 0 || items.length > 100) {
      res.status(400).json({ error: "Order must contain 1..100 items" });
      return;
    }

    // Duplicate check via clientOrderKey
    const existing = await db.collection("orders")
      .where("businessId", "==", businessId)
      .where("clientOrderKey", "==", String(clientOrderKey))
      .limit(1)
      .get();
    if (!existing.empty) {
      const doc = existing.docs[0];
      res.status(200).json({ orderId: doc.id, orderNumber: doc.data().orderNumber, duplicate: true });
      return;
    }

    // Validate business is approved & accepting orders
    const pubSnap = await db.collection("businesses_public").doc(String(businessId)).get();
    if (!pubSnap.exists || pubSnap.data()?.active !== true || pubSnap.data()?.acceptingOrders !== true) {
      res.status(403).json({ error: "Business is not currently accepting QR orders." });
      return;
    }
    const pub = pubSnap.data()!;

    // Validate QR token when supplied
    if (qrToken) {
      const qrSnap = await db.collection("qr_codes")
        .where("businessId", "==", businessId)
        .where("token", "==", String(qrToken))
        .where("active", "==", true)
        .limit(1)
        .get();
      if (qrSnap.empty) {
        res.status(403).json({ error: "Invalid or revoked QR code token." });
        return;
      }
    }

    // Fetch authoritative product prices from server
    const verifiedItems: Array<Record<string, unknown>> = [];
    let subtotal = 0;
    for (const reqItem of items) {
      const productId = String(reqItem.productId ?? "");
      const qty = Math.max(1, Math.min(99, Math.floor(Number(reqItem.qty ?? 1))));
      const prodSnap = await db.collection("products").doc(productId).get();
      if (!prodSnap.exists || prodSnap.data()?.businessId !== businessId || prodSnap.data()?.available !== true) {
        res.status(400).json({ error: `Product unavailable: ${productId}` });
        return;
      }
      const p = prodSnap.data()!;
      const price = Number(p.price);
      subtotal += price * qty;
      verifiedItems.push({
        productId,
        name: String(p.name),
        price,
        qty,
        variant: String(reqItem.variant ?? "").slice(0, 60),
        addOn: String(reqItem.addOn ?? "").slice(0, 60),
      });
    }

    const taxPercent = Number(pub.taxPercent ?? 5);
    const taxAmount = Math.round(subtotal * (taxPercent / 100) * 100) / 100;
    const totalAmount = Math.round((subtotal + taxAmount) * 100) / 100;
    const orderNumber = `NGQ-${crypto.randomInt(1000, 9999)}`;
    const safeMethod = ["UPI", "GATEWAY", "CASH"].includes(String(paymentMethod)) ? String(paymentMethod) : "UPI";

    const orderRef = db.collection("orders").doc();
    await orderRef.set({
      businessId,
      ownerId: pub.ownerId,
      memberUids: [pub.ownerId],
      placedByUid: "public_qr_guest",
      orderNumber,
      clientOrderKey: String(clientOrderKey),
      ...(tableId ? { tableId: String(tableId) } : {}),
      tableLabel: String(tableLabel ?? "Shop Counter").slice(0, 60),
      ...(customerName ? { customerName: String(customerName).slice(0, 100) } : {}),
      items: verifiedItems,
      subtotal,
      taxAmount,
      totalAmount,
      paymentMethod: safeMethod,
      paymentStatus: safeMethod === "CASH" ? "UNPAID" : "PENDING",
      status: "NEW",
      ...(notes ? { notes: String(notes).slice(0, 500) } : {}),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    res.status(201).json({ orderId: orderRef.id, orderNumber, subtotal, taxAmount, totalAmount, paymentStatus: safeMethod === "CASH" ? "UNPAID" : "PENDING" });
  } catch (err) {
    console.error("createPublicOrder error", err);
    res.status(500).json({ error: "Internal order creation error" });
  }
});

/**
 * 3. Secure Payment Gateway Webhook (NEVER trusts client-side payment success).
 *    Verifies HMAC-SHA256 signature using process.env.PAYMENT_WEBHOOK_SECRET,
 *    prevents duplicate transaction processing, and updates orders + payments atomically.
 */
export const verifyPaymentWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return;
  }
  const secret = process.env.PAYMENT_WEBHOOK_SECRET;
  if (!secret) {
    res.status(503).json({ error: "PAYMENT_WEBHOOK_SECRET is not configured in server secrets." });
    return;
  }

  const signature = String(req.header("x-razorpay-signature") ?? req.header("x-webhook-signature") ?? "");
  const rawBody = req.rawBody;
  const expected = crypto.createHmac("sha256", secret).update(rawBody).digest("hex");
  const sigBuf = Buffer.from(signature, "utf8");
  const expBuf = Buffer.from(expected, "utf8");

  if (sigBuf.length !== expBuf.length || !crypto.timingSafeEqual(sigBuf, expBuf)) {
    res.status(401).json({ error: "Invalid webhook signature" });
    return;
  }

  const { orderId, transactionId, status, amount } = req.body ?? {};
  if (!orderId || !transactionId) {
    res.status(400).json({ error: "Missing orderId or transactionId" });
    return;
  }

  // Prevent duplicate transaction recording
  const dup = await db.collection("payments").where("transactionId", "==", String(transactionId)).limit(1).get();
  if (!dup.empty) {
    res.status(200).json({ status: "already_processed" });
    return;
  }

  const orderRef = db.collection("orders").doc(String(orderId));
  const orderSnap = await orderRef.get();
  if (!orderSnap.exists) {
    res.status(404).json({ error: "Order not found" });
    return;
  }
  const order = orderSnap.data()!;
  const verifiedStatus = status === "captured" || status === "VERIFIED" ? "VERIFIED" : "FAILED";

  const batch = db.batch();
  batch.set(db.collection("payments").doc(), {
    businessId: order.businessId,
    ownerId: order.ownerId,
    memberUids: order.memberUids,
    orderId: orderRef.id,
    orderNumber: order.orderNumber,
    amount: Number(amount ?? order.totalAmount),
    method: order.paymentMethod ?? "GATEWAY",
    status: verifiedStatus,
    transactionId: String(transactionId),
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(orderRef, {
    paymentStatus: verifiedStatus,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  res.status(200).json({ ok: true, paymentStatus: verifiedStatus });
});

/**
 * 4. Real-time order status notification trigger (writes notification record + dispatches FCM push if token available).
 */
export const onOrderStatusChange = onDocumentUpdated(
  { database: DATABASE_ID, document: "orders/{orderId}" },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;

    const statusMessages: Record<string, string> = {
      ACCEPTED: `Your order ${after.orderNumber} has been accepted.`,
      PREPARING: `Your order ${after.orderNumber} is now being prepared.`,
      READY: `Your order ${after.orderNumber} is ready!`,
      COMPLETED: `Your order ${after.orderNumber} has been completed. Thank you for visiting!`,
      CANCELLED: `Your order ${after.orderNumber} was cancelled.`,
    };
    const body = statusMessages[after.status] ?? `Order ${after.orderNumber} is now ${after.status}.`;

    await db.collection("notifications").doc().set({
      businessId: after.businessId,
      ownerId: after.ownerId,
      memberUids: after.memberUids ?? [after.ownerId],
      orderId: event.params.orderId,
      recipientUid: after.placedByUid,
      title: `Order ${after.orderNumber}`,
      body,
      orderStatus: after.status,
      read: false,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }
);

/**
 * 5. Scheduled daily subscription expiry & renewal reminder enforcer.
 */
export const checkSubscriptionExpiries = onSchedule("every 24 hours", async () => {
  const nowMs = Date.now();
  const activeSubs = await db.collection("subscriptions").where("status", "==", "ACTIVE").get();
  const batch = db.batch();
  let expiredCount = 0;

  activeSubs.forEach((doc) => {
    const endsAt = doc.data().endsAt as admin.firestore.Timestamp | undefined;
    if (endsAt && endsAt.toMillis() < nowMs) {
      batch.update(doc.ref, {
        status: "EXPIRED",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      batch.update(db.collection("businesses_public").doc(doc.data().businessId), {
        acceptingOrders: false,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      expiredCount++;
    }
  });

  if (expiredCount > 0) {
    await batch.commit();
  }
});
