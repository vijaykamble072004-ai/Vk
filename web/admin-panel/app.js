import { initializeApp } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDocs,
  setDoc,
  updateDoc,
  addDoc,
  query,
  orderBy,
  limit,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";

const state = {
  db: null,
  auth: null,
  user: null,
  businesses: [],
  orders: [],
  subscriptions: [],
  plans: [],
  logs: []
};

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

function showBanner(msg, isError = false) {
  const b = document.getElementById("statusBanner");
  b.textContent = msg;
  b.classList.remove("hidden");
  b.classList.toggle("error", isError);
}

function hideBanner() {
  document.getElementById("statusBanner").classList.add("hidden");
}

function formatInr(val) {
  return "₹" + Number(val || 0).toLocaleString("en-IN", { maximumFractionDigits: 0 });
}

function renderKpis() {
  const grid = document.getElementById("kpiGrid");
  grid.replaceChildren();
  const total = state.businesses.length;
  const active = state.businesses.filter((b) => b.status === "APPROVED" && b.active).length;
  const pending = state.businesses.filter((b) => b.status === "PENDING" || b.status === "UNDER_REVIEW").length;
  const suspended = state.businesses.filter((b) => b.status === "SUSPENDED").length;
  const revenue = state.orders.reduce((acc, o) => acc + Number(o.totalAmount || 0), 0);
  const activeSubs = state.subscriptions.filter((s) => s.status === "ACTIVE").length;

  const cards = [
    ["Total Businesses", total],
    ["Active", active],
    ["Pending Review", pending],
    ["Suspended", suspended],
    ["Total Orders", state.orders.length],
    ["Platform GMV", formatInr(revenue)],
    ["Active Subs", activeSubs]
  ];

  cards.forEach(([label, value]) => {
    const card = el("div", "kpi-card");
    card.append(el("div", "label", label), el("div", "value mono", String(value)));
    grid.appendChild(card);
  });
}

function renderBusinesses() {
  const tbody = document.getElementById("bizTableBody");
  tbody.replaceChildren();
  const q = document.getElementById("bizSearch").value.trim().toLowerCase();
  const statusFilter = document.getElementById("bizStatusFilter").value;

  const filtered = state.businesses.filter((b) => {
    const matchStatus = statusFilter === "ALL" || b.status === statusFilter;
    const matchSearch = !q || [b.name, b.businessCode, b.city, b.ownerName].some((v) =>
      String(v || "").toLowerCase().includes(q)
    );
    return matchStatus && matchSearch;
  });

  filtered.forEach((b) => {
    const tr = document.createElement("tr");
    const nameTd = document.createElement("td");
    nameTd.append(el("strong", "", b.name || "Untitled"));
    nameTd.append(el("div", "muted mono", b.businessCode || b.id));

    const catTd = el("td", "", b.category || "—");
    const ownerTd = el("td", "", b.ownerName || b.email || "—");
    const statusTd = document.createElement("td");
    statusTd.appendChild(el("span", `badge ${b.status || "PENDING"}`, b.status || "PENDING"));
    const planTd = el("td", "mono", b.planTier || "TRIAL");

    const actTd = document.createElement("td");
    const actions = el("div", "actions-cell");

    if (b.status !== "APPROVED") {
      const btn = el("button", "action-btn approve", "Approve");
      btn.type = "button";
      btn.addEventListener("click", () => updateBusinessStatus(b, "APPROVED"));
      actions.appendChild(btn);
    }
    if (b.status === "PENDING" || b.status === "UNDER_REVIEW") {
      const btn = el("button", "action-btn danger", "Reject");
      btn.type = "button";
      btn.addEventListener("click", () => updateBusinessStatus(b, "REJECTED"));
      actions.appendChild(btn);
    }
    if (b.status === "APPROVED") {
      const btn = el("button", "action-btn danger", "Suspend");
      btn.type = "button";
      btn.addEventListener("click", () => updateBusinessStatus(b, "SUSPENDED"));
      actions.appendChild(btn);
    }

    actTd.appendChild(actions);
    tr.append(nameTd, catTd, ownerTd, statusTd, planTd, actTd);
    tbody.appendChild(tr);
  });
}

function renderPlans() {
  const grid = document.getElementById("plansGrid");
  grid.replaceChildren();
  state.plans.forEach((p) => {
    const card = el("div", "plan-card");
    card.append(
      el("h3", "", p.name || p.id),
      el("p", "mono", `Monthly: ${formatInr(p.monthlyPrice)} • Yearly: ${formatInr(p.yearlyPrice)}`),
      el("p", "muted", `Validity: ${p.validityDays || 30} days`)
    );
    grid.appendChild(card);
  });
}

function renderLogs() {
  const list = document.getElementById("logsList");
  list.replaceChildren();
  state.logs.forEach((l) => {
    const item = el("div", "log-item");
    item.append(
      el("strong", "mono", l.action || "EVENT"),
      el("div", "", l.details || ""),
      el("div", "muted mono", `${l.actorEmail || l.actorUid || "system"} • ${l.targetId || ""}`)
    );
    list.appendChild(item);
  });
}

async function updateBusinessStatus(biz, nextStatus) {
  try {
    const code = biz.businessCode || `NGQ-${Math.floor(100000 + Math.random() * 899999)}`;
    const isApproved = nextStatus === "APPROVED";
    await updateDoc(doc(state.db, "businesses", biz.id), {
      status: nextStatus,
      active: isApproved,
      businessCode: isApproved ? code : (biz.businessCode || ""),
      updatedAt: serverTimestamp()
    });
    if (isApproved) {
      await setDoc(doc(state.db, "businesses_public", biz.id), {
        businessId: biz.id,
        ownerId: biz.ownerId,
        businessCode: code,
        name: biz.name || "",
        category: biz.category || "",
        description: biz.description || "",
        city: biz.city || "",
        upiId: biz.upiId || "",
        taxPercent: Number(biz.taxPercent || 5),
        currency: "INR",
        acceptingOrders: true,
        active: true,
        updatedAt: serverTimestamp()
      });
    } else {
      await setDoc(doc(state.db, "businesses_public", biz.id), {
        active: false,
        acceptingOrders: false,
        updatedAt: serverTimestamp()
      }, { merge: true });
    }
    await addDoc(collection(state.db, "audit_logs"), {
      actorUid: state.user.uid,
      actorEmail: state.user.email || "",
      action: `BUSINESS_${nextStatus}`,
      targetType: "business",
      targetId: biz.id,
      businessId: biz.id,
      details: `${biz.name} set to ${nextStatus}`,
      createdAt: serverTimestamp()
    });
    showBanner(`${biz.name} updated to ${nextStatus}.`);
    await loadAllData();
  } catch (err) {
    showBanner("Failed to update business: " + (err.message || err), true);
  }
}

async function loadAllData() {
  try {
    const [bizSnap, orderSnap, subSnap, planSnap, logSnap] = await Promise.all([
      getDocs(collection(state.db, "businesses")),
      getDocs(query(collection(state.db, "orders"), limit(200))),
      getDocs(collection(state.db, "subscriptions")),
      getDocs(collection(state.db, "subscription_plans")),
      getDocs(query(collection(state.db, "audit_logs"), orderBy("createdAt", "desc"), limit(50)))
    ]);
    state.businesses = bizSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    state.orders = orderSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    state.subscriptions = subSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    state.plans = planSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    state.logs = logSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    renderKpis();
    renderBusinesses();
    renderPlans();
    renderLogs();
    hideBanner();
  } catch (err) {
    showBanner("Access denied or failed to load admin collections: " + (err.message || err), true);
  }
}

function wireTabs() {
  const buttons = document.querySelectorAll(".tab");
  buttons.forEach((btn) => {
    btn.addEventListener("click", () => {
      buttons.forEach((b) => {
        b.classList.remove("active");
        b.setAttribute("aria-selected", "false");
      });
      btn.classList.add("active");
      btn.setAttribute("aria-selected", "true");
      const target = btn.getAttribute("data-tab");
      document.getElementById("tabBusinesses").classList.toggle("hidden", target !== "businesses");
      document.getElementById("tabPlans").classList.toggle("hidden", target !== "plans");
      document.getElementById("tabLogs").classList.toggle("hidden", target !== "logs");
    });
  });
}

function bootstrap() {
  wireTabs();
  const cfg = window.NEXTGEN_ADMIN_CONFIG || {};
  if (!cfg.firebaseConfig || String(cfg.firebaseConfig.apiKey || "").startsWith("YOUR_")) {
    showBanner("Update firebase-config.js with your Firebase Web App credentials to enable Google Sign-In.", true);
    document.getElementById("signInBtn").disabled = true;
    return;
  }

  const app = initializeApp(cfg.firebaseConfig);
  state.auth = getAuth(app);
  state.db = getFirestore(app, cfg.databaseId);

  document.getElementById("signInBtn").addEventListener("click", async () => {
    try {
      await signInWithPopup(state.auth, new GoogleAuthProvider());
    } catch (err) {
      showBanner("Sign-in failed: " + (err.message || err), true);
    }
  });

  document.getElementById("signOutBtn").addEventListener("click", () => signOut(state.auth));
  document.getElementById("bizSearch").addEventListener("input", renderBusinesses);
  document.getElementById("bizStatusFilter").addEventListener("change", renderBusinesses);

  document.getElementById("planForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = document.getElementById("planName").value.trim();
    const monthlyPrice = Number(document.getElementById("planMonthly").value || 0);
    const yearlyPrice = Number(document.getElementById("planYearly").value || 0);
    const validityDays = Number(document.getElementById("planValidity").value || 30);
    if (!name) return;
    try {
      await addDoc(collection(state.db, "subscription_plans"), {
        name,
        monthlyPrice,
        yearlyPrice,
        validityDays,
        active: true,
        features: ["QR Ordering", "Live Orders", "Reports"],
        updatedAt: serverTimestamp()
      });
      e.target.reset();
      showBanner(`Saved plan "${name}".`);
      await loadAllData();
    } catch (err) {
      showBanner("Failed to save plan: " + (err.message || err), true);
    }
  });

  onAuthStateChanged(state.auth, async (user) => {
    state.user = user;
    document.getElementById("adminEmail").textContent = user ? (user.email || user.uid) : "";
    document.getElementById("signInBtn").classList.toggle("hidden", !!user);
    document.getElementById("signOutBtn").classList.toggle("hidden", !user);
    document.getElementById("gateCard").classList.toggle("hidden", !!user);
    document.getElementById("dashboard").classList.toggle("hidden", !user);
    if (user) {
      await loadAllData();
    }
  });
}

bootstrap();
