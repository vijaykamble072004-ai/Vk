import { initializeApp } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js";
import {
  getFirestore,
  doc,
  getDoc,
  collection,
  query,
  where,
  getDocs
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";

const COPY = {
  en: {
    loading: "Loading storefront…",
    missingParams: "Invalid QR link. Please scan the table or shop QR code again.",
    missingConfig: "Firebase web config is not configured yet. Update firebase-config.js after deployment.",
    unavailable: "This storefront is currently unavailable.",
    open: "Open for orders",
    closed: "Currently closed",
    all: "All",
    search: "Search dishes or products…",
    add: "Add",
    viewCart: "View Cart",
    yourOrder: "Your Order",
    customerName: "Your name (optional)",
    customerPhone: "Mobile number (optional)",
    specialNotes: "Special instructions",
    payCounter: "Pay at counter",
    payUpi: "Pay via UPI",
    subtotal: "Subtotal",
    tax: "GST (5%)",
    total: "Total",
    placeOrder: "Place Order",
    placing: "Placing order…",
    emptyMenu: "No menu items match your search.",
    orderPlaced: "Order placed",
    orderRef: "Order ID",
    statusLabel: "Status",
    upiCta: "Open UPI App to Pay",
    newOrder: "Order more items",
    tablePrefix: "Table",
    shopQr: "Shop Menu",
    endpointMissing: "Order API endpoint is not deployed yet. Deploy Cloud Functions and set publicOrderEndpoint in firebase-config.js."
  },
  mr: {
    loading: "मेनू लोड होत आहे…",
    missingParams: "अवैध QR लिंक. कृपया टेबल किंवा दुकानाचा QR कोड पुन्हा स्कॅन करा.",
    missingConfig: "Firebase वेब कॉन्फिगरेशन अद्याप सेट केलेले नाही. डिप्लॉयमेंटनंतर firebase-config.js अपडेट करा.",
    unavailable: "हे दुकान सध्या उपलब्ध नाही.",
    open: "ऑर्डरसाठी सुरू",
    closed: "सध्या बंद",
    all: "सर्व",
    search: "पदार्थ किंवा वस्तू शोधा…",
    add: "जोडा",
    viewCart: "कार्ट पहा",
    yourOrder: "तुमची ऑर्डर",
    customerName: "तुमचे नाव (पर्यायी)",
    customerPhone: "मोबाईल नंबर (पर्यायी)",
    specialNotes: "विशेष सूचना",
    payCounter: "काउंटरवर पैसे द्या",
    payUpi: "UPI ने पैसे द्या",
    subtotal: "उप-एकूण",
    tax: "GST (5%)",
    total: "एकूण",
    placeOrder: "ऑर्डर नोंदवा",
    placing: "ऑर्डर नोंदवत आहे…",
    emptyMenu: "कोणतेही पदार्थ सापडले नाहीत.",
    orderPlaced: "ऑर्डर नोंदवली गेली",
    orderRef: "ऑर्डर आयडी",
    statusLabel: "स्थिती",
    upiCta: "UPI अ‍ॅप उघडून पैसे भरा",
    newOrder: "आणखी ऑर्डर करा",
    tablePrefix: "टेबल",
    shopQr: "दुकानाचा मेनू",
    endpointMissing: "ऑर्डर API अद्याप डिप्लॉय केलेला नाही. Cloud Functions डिप्लॉय करून firebase-config.js मध्ये publicOrderEndpoint सेट करा."
  }
};

const params = new URLSearchParams(window.location.search);
const businessId = (params.get("b") || "").trim();
const tableId = (params.get("t") || "").trim();
const qrToken = (params.get("tok") || "").trim();

const state = {
  lang: localStorage.getItem("ng_lang") === "mr" ? "mr" : "en",
  theme: localStorage.getItem("ng_theme") === "dark" ? "dark" : "light",
  business: null,
  products: [],
  categories: [],
  selectedCategory: "ALL",
  searchTerm: "",
  cart: new Map(),
  clientOrderKey: crypto.randomUUID ? crypto.randomUUID() : String(Date.now())
};

function t(key) {
  return COPY[state.lang][key] || COPY.en[key] || key;
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

function formatInr(amount) {
  const n = Number(amount || 0);
  return "₹" + n.toFixed(2);
}

function initialsOf(name) {
  const parts = String(name || "QR").trim().split(/\s+/).filter(Boolean);
  return parts.slice(0, 2).map((p) => p[0].toUpperCase()).join("") || "QR";
}

function applyStaticLabels() {
  document.documentElement.setAttribute("data-theme", state.theme);
  document.documentElement.setAttribute("lang", state.lang);
  document.getElementById("langToggle").textContent = state.lang === "en" ? "मराठी" : "EN";
  document.getElementById("themeToggle").textContent = state.theme === "dark" ? "Light" : "Dark";
  document.getElementById("searchInput").placeholder = t("search");
  document.getElementById("cartFabLabel").textContent = t("viewCart");
  document.getElementById("cartTitle").textContent = t("yourOrder");
  document.getElementById("lblCustomerName").textContent = t("customerName");
  document.getElementById("lblCustomerPhone").textContent = t("customerPhone");
  document.getElementById("lblSpecialNotes").textContent = t("specialNotes");
  document.getElementById("lblPayCounter").textContent = t("payCounter");
  document.getElementById("lblPayUpi").textContent = t("payUpi");
  document.getElementById("lblSubtotal").textContent = t("subtotal");
  document.getElementById("lblTax").textContent = t("tax");
  document.getElementById("lblTotal").textContent = t("total");
  document.getElementById("placeOrderBtn").textContent = t("placeOrder");
  document.getElementById("tableBadge").textContent = tableId ? `${t("tablePrefix")} ${tableId}` : t("shopQr");
  renderCategories();
  renderMenu();
  renderCart();
}

function showBanner(message, isError = false) {
  const banner = document.getElementById("stateBanner");
  banner.textContent = message;
  banner.classList.remove("hidden");
  banner.classList.toggle("error", isError);
}

function hideBanner() {
  document.getElementById("stateBanner").classList.add("hidden");
}

function renderStorefront() {
  const biz = state.business;
  if (!biz) return;
  document.getElementById("businessName").textContent = biz.name || "NextGen Store";
  document.getElementById("businessInitials").textContent = initialsOf(biz.name);
  document.getElementById("businessMeta").textContent = [biz.category, biz.city].filter(Boolean).join(" • ");
  document.getElementById("businessDesc").textContent = biz.description || "";
  document.getElementById("openStatus").textContent = biz.acceptingOrders ? t("open") : t("closed");
}

function renderCategories() {
  const row = document.getElementById("categoryChips");
  row.replaceChildren();
  const options = ["ALL", ...state.categories];
  options.forEach((cat) => {
    const btn = el("button", "chip" + (state.selectedCategory === cat ? " active" : ""), cat === "ALL" ? t("all") : cat);
    btn.type = "button";
    btn.setAttribute("role", "tab");
    btn.setAttribute("aria-selected", String(state.selectedCategory === cat));
    btn.addEventListener("click", () => {
      state.selectedCategory = cat;
      renderCategories();
      renderMenu();
    });
    row.appendChild(btn);
  });
}

function renderMenu() {
  const grid = document.getElementById("menuList");
  grid.replaceChildren();
  const term = state.searchTerm.toLowerCase();
  const filtered = state.products.filter((p) => {
    const matchesCat = state.selectedCategory === "ALL" || p.categoryName === state.selectedCategory;
    const matchesSearch = !term || String(p.name || "").toLowerCase().includes(term) || String(p.description || "").toLowerCase().includes(term);
    return matchesCat && matchesSearch;
  });

  if (filtered.length === 0) {
    grid.appendChild(el("p", "muted", t("emptyMenu")));
    return;
  }

  filtered.forEach((item) => {
    const card = el("article", "menu-card");
    const info = el("div", "menu-card-info");
    const title = el("h3");
    const diet = String(item.vegType || "GENERAL").toUpperCase();
    if (diet === "VEG" || diet === "NON_VEG" || diet === "EGG") {
      const dot = el("span", "diet-dot " + (diet === "VEG" ? "diet-veg" : diet === "EGG" ? "diet-egg" : "diet-nonveg"));
      dot.setAttribute("aria-label", diet);
      title.appendChild(dot);
    }
    title.appendChild(document.createTextNode(item.name || "Item"));
    info.appendChild(title);

    if (item.description) {
      info.appendChild(el("p", "desc", item.description));
    }
    info.appendChild(el("div", "price mono", formatInr(item.price)));

    const qty = state.cart.get(item.id) || 0;
    const actions = el("div", "qty-box");
    if (qty === 0) {
      const addBtn = el("button", "add-btn", t("add"));
      addBtn.type = "button";
      addBtn.addEventListener("click", () => updateQty(item.id, 1));
      actions.appendChild(addBtn);
    } else {
      const minusBtn = el("button", "qty-btn", "−");
      minusBtn.type = "button";
      minusBtn.setAttribute("aria-label", "Decrease quantity");
      minusBtn.addEventListener("click", () => updateQty(item.id, -1));

      const plusBtn = el("button", "qty-btn", "+");
      plusBtn.type = "button";
      plusBtn.setAttribute("aria-label", "Increase quantity");
      plusBtn.addEventListener("click", () => updateQty(item.id, 1));

      actions.append(minusBtn, el("span", "qty-value mono", String(qty)), plusBtn);
    }

    card.append(info, actions);
    grid.appendChild(card);
  });
}

function updateQty(productId, delta) {
  const next = (state.cart.get(productId) || 0) + delta;
  if (next <= 0) state.cart.delete(productId);
  else state.cart.set(productId, Math.min(next, 50));
  renderMenu();
  renderCart();
}

function computeTotals() {
  let count = 0;
  let subtotal = 0;
  const items = [];
  state.cart.forEach((qty, id) => {
    const product = state.products.find((p) => p.id === id);
    if (!product) return;
    count += qty;
    const line = Number(product.price || 0) * qty;
    subtotal += line;
    items.push({ productId: id, name: product.name, unitPrice: Number(product.price || 0), quantity: qty });
  });
  const tax = Math.round(subtotal * 0.05 * 100) / 100;
  const total = Math.round((subtotal + tax) * 100) / 100;
  return { count, subtotal, tax, total, items };
}

function renderCart() {
  const totals = computeTotals();
  const fab = document.getElementById("floatingCartBtn");
  fab.classList.toggle("hidden", totals.count === 0);
  document.getElementById("cartFabCount").textContent = String(totals.count);
  document.getElementById("cartFabTotal").textContent = formatInr(totals.total);

  const body = document.getElementById("cartItems");
  body.replaceChildren();
  totals.items.forEach((line) => {
    const row = el("div", "cart-line");
    const left = el("div");
    left.appendChild(el("strong", "", line.name));
    left.appendChild(el("div", "muted mono", `${formatInr(line.unitPrice)} × ${line.quantity}`));

    const controls = el("div", "qty-box");
    const minus = el("button", "qty-btn", "−");
    minus.type = "button";
    minus.addEventListener("click", () => updateQty(line.productId, -1));
    const plus = el("button", "qty-btn", "+");
    plus.type = "button";
    plus.addEventListener("click", () => updateQty(line.productId, 1));
    controls.append(minus, el("span", "qty-value mono", String(line.quantity)), plus);

    row.append(left, controls);
    body.appendChild(row);
  });

  document.getElementById("sumSubtotal").textContent = formatInr(totals.subtotal);
  document.getElementById("sumTax").textContent = formatInr(totals.tax);
  document.getElementById("sumTotal").textContent = formatInr(totals.total);
  document.getElementById("placeOrderBtn").disabled = totals.count === 0;
}

function toggleDrawer(open) {
  document.getElementById("cartBackdrop").classList.toggle("hidden", !open);
  document.getElementById("cartDrawer").classList.toggle("hidden", !open);
  document.getElementById("orderError").classList.add("hidden");
}

function buildSafeUpiUri(upiId, payeeName, amount, orderId) {
  if (!upiId || !/^[a-zA-Z0-9._-]+@[a-zA-Z0-9._-]+$/.test(upiId)) return null;
  const qp = new URLSearchParams({
    pa: upiId,
    pn: payeeName || "Merchant",
    am: Number(amount || 0).toFixed(2),
    cu: "INR",
    tn: `Order ${orderId}`
  });
  return `upi://pay?${qp.toString()}`;
}

async function submitOrder() {
  const errEl = document.getElementById("orderError");
  errEl.classList.add("hidden");
  const totals = computeTotals();
  if (totals.items.length === 0) return;

  const cfg = window.NEXTGEN_CONFIG || {};
  if (!cfg.publicOrderEndpoint) {
    errEl.textContent = t("endpointMissing");
    errEl.classList.remove("hidden");
    return;
  }

  const paymentRadio = document.querySelector('input[name="paymentMethod"]:checked');
  const paymentMethod = paymentRadio ? paymentRadio.value : "CASH";
  const btn = document.getElementById("placeOrderBtn");
  btn.disabled = true;
  btn.textContent = t("placing");

  try {
    const res = await fetch(cfg.publicOrderEndpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        businessId,
        tableId,
        tableLabel: tableId ? `Table ${tableId}` : "Shop Counter",
        qrToken,
        clientOrderKey: state.clientOrderKey,
        customerName: document.getElementById("customerName").value.trim(),
        notes: document.getElementById("specialInstructions").value.trim(),
        paymentMethod,
        items: totals.items.map((i) => ({ productId: i.productId, qty: i.quantity }))
      })
    });
    const data = await res.json();
    if (!res.ok) {
      throw new Error(data.error || "Unable to place order.");
    }
    state.cart.clear();
    state.clientOrderKey = crypto.randomUUID ? crypto.randomUUID() : String(Date.now());
    toggleDrawer(false);
    renderMenu();
    renderCart();
    renderOrderConfirmation(data, paymentMethod);
  } catch (err) {
    errEl.textContent = err.message || "Unable to place order.";
    errEl.classList.remove("hidden");
  } finally {
    btn.disabled = false;
    btn.textContent = t("placeOrder");
  }
}

function renderOrderConfirmation(order, paymentMethod) {
  const card = document.getElementById("orderSuccessCard");
  card.replaceChildren();
  card.classList.remove("hidden");
  card.appendChild(el("h2", "", t("orderPlaced")));
  const orderRef = order.orderNumber || order.orderId || order.id || "—";
  card.appendChild(el("p", "mono", `${t("orderRef")}: ${orderRef}`));
  card.appendChild(el("p", "", `${t("statusLabel")}: ${order.paymentStatus || "PENDING"}`));
  card.appendChild(el("p", "mono", `${t("total")}: ${formatInr(order.totalAmount ?? order.total ?? 0)}`));

  if (paymentMethod === "UPI" && state.business && state.business.upiId) {
    const upiHref = buildSafeUpiUri(state.business.upiId, state.business.name, order.totalAmount ?? order.total ?? 0, orderRef);
    if (upiHref) {
      const link = el("a", "upi-link", t("upiCta"));
      link.href = upiHref;
      card.appendChild(link);
    }
  }

  const resetBtn = el("button", "primary-btn", t("newOrder"));
  resetBtn.type = "button";
  resetBtn.addEventListener("click", () => card.classList.add("hidden"));
  card.appendChild(resetBtn);
  card.scrollIntoView({ behavior: "smooth" });
}

async function loadStorefront() {
  applyStaticLabels();
  if (!businessId) {
    showBanner(t("missingParams"), true);
    document.getElementById("openStatus").textContent = "QR required";
    return;
  }

  const cfg = window.NEXTGEN_CONFIG || {};
  if (!cfg.firebaseConfig || String(cfg.firebaseConfig.apiKey || "").startsWith("YOUR_")) {
    showBanner(t("missingConfig"), true);
    document.getElementById("businessMeta").textContent = businessId;
    document.getElementById("openStatus").textContent = "Config required";
    return;
  }

  try {
    const app = initializeApp(cfg.firebaseConfig);
    const db = getFirestore(app, cfg.databaseId);

    const bizSnap = await getDoc(doc(db, "businesses_public", businessId));
    if (!bizSnap.exists()) {
      showBanner(t("unavailable"), true);
      return;
    }
    state.business = bizSnap.data();
    if (state.business.active !== true) {
      showBanner(t("unavailable"), true);
      return;
    }
    renderStorefront();

    const productsQuery = query(
      collection(db, "products"),
      where("businessId", "==", businessId),
      where("available", "==", true)
    );
    const prodSnap = await getDocs(productsQuery);
    state.products = prodSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    const catSet = new Set();
    state.products.forEach((p) => {
      if (p.categoryName) catSet.add(String(p.categoryName));
    });
    state.categories = Array.from(catSet).sort();
    hideBanner();
    renderCategories();
    renderMenu();
  } catch (err) {
    showBanner("Failed to load menu: " + (err.message || "Unknown error"), true);
  }
}

document.getElementById("langToggle").addEventListener("click", () => {
  state.lang = state.lang === "en" ? "mr" : "en";
  localStorage.setItem("ng_lang", state.lang);
  applyStaticLabels();
});

document.getElementById("themeToggle").addEventListener("click", () => {
  state.theme = state.theme === "dark" ? "light" : "dark";
  localStorage.setItem("ng_theme", state.theme);
  applyStaticLabels();
});

document.getElementById("searchInput").addEventListener("input", (e) => {
  state.searchTerm = e.target.value || "";
  renderMenu();
});

document.getElementById("floatingCartBtn").addEventListener("click", () => toggleDrawer(true));
document.getElementById("closeCartBtn").addEventListener("click", () => toggleDrawer(false));
document.getElementById("cartBackdrop").addEventListener("click", () => toggleDrawer(false));
document.getElementById("placeOrderBtn").addEventListener("click", submitOrder);

loadStorefront();
