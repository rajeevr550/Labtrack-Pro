import {
  watchAuth,
  signInWithGoogle,
  resolveRedirectSignIn,
  signOutUser,
  bootstrapUserAndCenter,
  joinCenterByCode,
  switchBackToOwnCenter,
  subscribeWorkspace,
  saveSampleRecord,
  deleteSampleRecord,
  renameSampleId,
  toggleReportDeliveryStatus,
  updateSampleDispatch,
  collectSampleDue,
  toggleCaseCommissionPaid,
  settleDoctorCases,
  saveDoctorItem,
  deleteDoctorItem,
  recordManualDoctorPayment,
  deleteManualDoctorPayment,
  saveTestItem,
  deleteTestItem,
  saveLabItem,
  deleteLabItem,
  updateCenterProfile
} from "./firebase-client.js";
import {
  esc,
  formatInr,
  formatDateTime,
  calculateCommission,
  formatDoctorRateLabel,
  computeDoctorBreakdown
} from "./utils.js";
import {
  initModalDismiss,
  openReceiptModal,
  openTestPickerModal,
  openDoctorFormModal,
  openTestFormModal,
  openLabFormModal,
  openChangeSampleIdModal,
  openCollectDueModal,
  openManualPayModal,
  openDoctorStatementModal
} from "./modals.js";

const SAMPLE_TYPES = ["EDTA Blood", "Serum", "Urine", "Fluoride", "Swab"];
const DISPATCH_OPTIONS = ["Received at Center", "Dispatched to Lab", "Report Received from Lab"];
const FILTERS = [
  ["ALL", "All"],
  ["UNDELIVERED", "Undelivered"],
  ["DELIVERED", "Delivered"],
  ["PENDING_DISPATCH", "Pending Lab"],
  ["PAYMENT_DUE", "Payment Due"]
];

const state = {
  user: null,
  centerId: null,
  center: {},
  samples: [],
  tests: [],
  doctors: [],
  payments: [],
  labs: [],
  unsubWorkspace: null,
  activeTab: "overview",
  activeSubtab: "tests",
  sampleFilter: "ALL",
  sampleSearch: "",
  testSearch: "",
  editingSample: null,
  formTests: [],
  formSampleTypes: new Set(),
  sampleIdEdited: false,
  paidEdited: false
};

let toastTimer = null;
function showToast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 4000);
}

function showView(view) {
  document.getElementById("loading-screen").classList.toggle("hidden", view !== "loading");
  document.getElementById("auth-screen").classList.toggle("hidden", view !== "auth");
  document.getElementById("app-shell").classList.toggle("hidden", view !== "app");
}

function nextSampleId() {
  const year = new Date().getFullYear();
  const prefix = `SMP-${year}-`;
  let maxSeq = 0;
  state.samples.forEach((s) => {
    if ((s.sampleId || "").startsWith(prefix)) {
      const n = parseInt(s.sampleId.slice(prefix.length), 10);
      if (!Number.isNaN(n) && n > maxSeq) maxSeq = n;
    }
  });
  return `${prefix}${String(maxSeq + 1).padStart(3, "0")}`;
}

function toDatetimeLocalValue(ms) {
  const d = new Date(ms || Date.now());
  const pad = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function switchTab(tab) {
  state.activeTab = tab;
  document.querySelectorAll(".nav-item, .mobile-nav-item").forEach((b) =>
    b.classList.toggle("active", b.dataset.tab === tab)
  );
  document.querySelectorAll(".tab-panel").forEach((p) =>
    p.classList.toggle("active", p.id === `tab-${tab}`)
  );
  const titles = {
    overview: ["Overview", "Today's operations & real-time cloud sync"],
    samples: ["Samples Tracking", "Search, update dispatch, deliver reports & print receipts"],
    "new-entry": [state.editingSample ? `Edit ${state.editingSample.sampleId}` : "New Sample Entry", "Patient registration, tests & billing"],
    masters: ["Masters & Settings", "Tests, referring doctors, partner labs & center sync"]
  };
  document.getElementById("page-title").textContent = titles[tab][0];
  document.getElementById("page-subtitle").textContent = titles[tab][1];
  if (tab === "new-entry" && !state.editingSample) ensureEntryDefaults();
}

function switchSubtab(sub) {
  state.activeSubtab = sub;
  document.querySelectorAll(".subtab").forEach((b) => b.classList.toggle("active", b.dataset.subtab === sub));
  document.querySelectorAll(".subtab-panel").forEach((p) => p.classList.toggle("active", p.id === `subtab-${sub}`));
}

function renderAll() {
  renderHeaderAndSync();
  renderOverview();
  renderSamples();
  renderEntryDropdowns();
  renderMasters();
}

function renderHeaderAndSync() {
  const c = state.center || {};
  const code = c.joinCode || "------";
  document.getElementById("sidebar-center-name").textContent = c.centerName || "Diagnostic Center";
  document.getElementById("sync-code-pill").textContent = `☁️ ${code}`;
  document.getElementById("topbar-sync-btn").textContent = `☁️ ${code}`;
  document.getElementById("settings-sync-code").textContent = code;
  const email = state.user?.email || "";
  document.getElementById("sidebar-user-email").textContent = email;
  document.getElementById("settings-user-email").textContent = email || "Signed in";
  document.getElementById("joined-center-bar").classList.toggle("hidden", !state.user || state.centerId === state.user.uid);
  if (document.activeElement?.closest("#center-settings-form") == null) {
    document.getElementById("s-center-name").value = c.centerName || "";
    document.getElementById("s-center-phone").value = c.centerPhone || "";
    document.getElementById("s-center-address").value = c.centerAddress || "";
  }
}

function renderEmptySyncTip(itemLabel) {
  const email = esc(state.user?.email || "this account");
  const code = esc(state.center?.joinCode || "------");
  return `
    <div class="sync-tip-card">
      <strong>No ${esc(itemLabel)} found in this workspace (${code})</strong>
      <p class="muted">
        Signed in as <strong>${email}</strong>. If your data is in your Android app, either
        <strong>Switch Google Account</strong> to the same Gmail used on Android, or enter your Android app's
        6-character <strong>Sync Code</strong> to join that center.
      </p>
      <div class="row-gap wrap">
        <button type="button" class="btn btn-primary btn-sm" data-open-sync>☁️ Open Sync / Switch Account</button>
      </div>
    </div>`;
}

function renderOverview() {
  const todayStr = new Date().toDateString();
  const isToday = (ms) => ms && new Date(ms).toDateString() === todayStr;

  const samplesToday = state.samples.filter((s) => isToday(s.collectedAtMillis));
  const pendingLab = state.samples.filter((s) => s.dispatchStatus !== "Report Received from Lab").length;
  const undelivered = state.samples.filter((s) => s.reportStatus !== "Delivered").length;
  const deliveredToday = state.samples.filter((s) => s.reportStatus === "Delivered" && isToday(s.reportDeliveredAtMillis)).length;
  const revToday = samplesToday.reduce((a, s) => a + Number(s.paidAmount || 0), 0);
  const pendingDues = state.samples.reduce((a, s) => a + Number(s.balanceDue || 0), 0);
  const pendingComm = state.doctors.reduce((a, d) => a + computeDoctorBreakdown(d, state.samples, state.payments).commissionPending, 0);

  const kpis = [
    ["Samples Today", samplesToday.length, "Registered today", "#0b646a", () => { state.sampleFilter = "ALL"; switchTab("samples"); renderSamples(); }],
    ["Pending Lab Dispatch", pendingLab, "Awaiting lab report", "#3730a3", () => { state.sampleFilter = "PENDING_DISPATCH"; switchTab("samples"); renderSamples(); }],
    ["Undelivered Reports", undelivered, "Tap to review", "#b45309", () => { state.sampleFilter = "UNDELIVERED"; switchTab("samples"); renderSamples(); }],
    ["Delivered Today", deliveredToday, "Completed today", "#0f9d58", () => { state.sampleFilter = "DELIVERED"; switchTab("samples"); renderSamples(); }],
    ["Collection Today", formatInr(revToday), "Cash / UPI / Card", "#0f9d58", () => { state.sampleFilter = "ALL"; switchTab("samples"); renderSamples(); }],
    ["Pending Patient Dues", formatInr(pendingDues), "Unpaid balance", "#dc2626", () => { state.sampleFilter = "PAYMENT_DUE"; switchTab("samples"); renderSamples(); }],
    ["Pending Doctor Comm.", formatInr(pendingComm), "Open Doctors Master", "#3730a3", () => { switchTab("masters"); switchSubtab("doctors"); }]
  ];

  const grid = document.getElementById("kpi-grid");
  grid.innerHTML = kpis.map(([lbl, val, sub, color], idx) => `
    <div class="kpi-card" data-kpi="${idx}">
      <span class="kpi-label">${esc(lbl)}</span>
      <span class="kpi-value" style="color:${color};">${esc(val)}</span>
      <span class="kpi-sub">${esc(sub)}</span>
    </div>`).join("");
  grid.querySelectorAll("[data-kpi]").forEach((el) => {
    el.onclick = () => kpis[Number(el.dataset.kpi)][4]();
  });

  const recentEl = document.getElementById("recent-samples-list");
  const recent = state.samples.slice(0, 6);
  if (!recent.length) {
    recentEl.innerHTML = renderEmptySyncTip("samples");
    recentEl.querySelectorAll("[data-open-sync]").forEach((b) => {
      b.onclick = () => { switchTab("masters"); switchSubtab("sync"); };
    });
    return;
  }
  recentEl.innerHTML = recent.map((s) => `
    <div class="test-row-item">
      <div style="min-width:0;">
        <div><strong class="mono" style="color:#0b646a;">${esc(s.sampleId)}</strong> • <strong>${esc(s.patientName)}</strong> (${s.age}y/${esc(s.gender)})</div>
        <div class="muted">${esc((s.selectedTests || []).map((t) => t.name).join(", "))} • ${esc(s.partnerLabName)}</div>
      </div>
      <div class="row-gap">
        <button class="pill pill-btn ${s.reportStatus === "Delivered" ? "pill-success" : "pill-warning"}" data-recent-deliv="${esc(s.id)}">
          ${s.reportStatus === "Delivered" ? "Delivered" : "Undelivered"}
        </button>
        <button class="btn btn-outline btn-sm" data-recent-slip="${esc(s.id)}">🖨️ Slip</button>
      </div>
    </div>`).join("");

  recentEl.querySelectorAll("[data-recent-deliv]").forEach((b) => {
    b.onclick = async () => {
      const s = state.samples.find((x) => x.id === b.dataset.recentDeliv);
      if (s) await toggleReportDeliveryStatus(state.centerId, s);
    };
  });
  recentEl.querySelectorAll("[data-recent-slip]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.recentSlip);
      if (s) openReceiptModal(s, state.center);
    };
  });
}

function renderSamples() {
  const counts = {
    ALL: state.samples.length,
    UNDELIVERED: state.samples.filter((s) => s.reportStatus !== "Delivered").length,
    DELIVERED: state.samples.filter((s) => s.reportStatus === "Delivered").length,
    PENDING_DISPATCH: state.samples.filter((s) => s.dispatchStatus !== "Report Received from Lab").length,
    PAYMENT_DUE: state.samples.filter((s) => Number(s.balanceDue || 0) > 0).length
  };

  const chipsEl = document.getElementById("sample-filter-chips");
  chipsEl.innerHTML = FILTERS.map(([key, lbl]) =>
    `<button class="chip ${state.sampleFilter === key ? "active" : ""}" data-filter="${key}">${lbl} (${counts[key]})</button>`
  ).join("");
  chipsEl.querySelectorAll("[data-filter]").forEach((b) => {
    b.onclick = () => { state.sampleFilter = b.dataset.filter; renderSamples(); };
  });

  const q = state.sampleSearch.trim().toLowerCase();
  const filtered = state.samples.filter((s) => {
    if (state.sampleFilter === "UNDELIVERED" && s.reportStatus === "Delivered") return false;
    if (state.sampleFilter === "DELIVERED" && s.reportStatus !== "Delivered") return false;
    if (state.sampleFilter === "PENDING_DISPATCH" && s.dispatchStatus === "Report Received from Lab") return false;
    if (state.sampleFilter === "PAYMENT_DUE" && !(Number(s.balanceDue || 0) > 0)) return false;
    if (!q) return true;
    return [s.patientName, s.mobile, s.sampleId, s.doctorName, s.partnerLabName, ...(s.selectedTests || []).map((t) => t.name)]
      .some((v) => String(v || "").toLowerCase().includes(q));
  });

  const grid = document.getElementById("samples-grid");
  if (!filtered.length) {
    grid.innerHTML = `<div class="card"><p class="muted">No matching samples found.</p></div>`;
    return;
  }

  grid.innerHTML = filtered.map((s) => {
    const contact = [s.mobile, s.address].filter(Boolean).join(" • ");
    const hasDue = Number(s.balanceDue || 0) > 0;
    const isDeliv = s.reportStatus === "Delivered";
    return `
      <div class="card sample-card">
        <div class="row-between">
          <div class="row-gap wrap">
            <button class="pill pill-teal pill-btn mono" data-rename-id="${esc(s.id)}" title="Click to change Sample ID">
              ${esc(s.sampleId)} ✏️
            </button>
            <span class="muted" style="font-size:0.76rem;">${esc(formatDateTime(s.collectedAtMillis))}</span>
          </div>
          ${hasDue
            ? `<button class="pill pill-danger pill-btn mono" data-collect-due="${esc(s.id)}">Due ${formatInr(s.balanceDue)}</button>`
            : `<span class="pill pill-success mono">Paid ${formatInr(s.netPayable)}</span>`}
        </div>

        <div>
          <strong style="font-size:1.02rem;">${esc(s.patientName)} (${s.age}y / ${esc(s.gender)})</strong>
          ${contact ? `<div class="muted">${s.mobile ? "📞 " : ""}${esc(contact)}</div>` : ""}
        </div>

        <div class="sample-meta-grid">
          <div class="meta-box"><span class="lbl">Ref. Doctor</span><strong>${esc(s.doctorName)}</strong></div>
          <div class="meta-box">
            <span class="lbl">${esc(s.partnerLabName)}</span>
            <select class="input" style="padding:3px 6px;font-size:0.78rem;margin-top:2px;" data-dispatch="${esc(s.id)}">
              ${DISPATCH_OPTIONS.map((opt) => `<option ${s.dispatchStatus === opt ? "selected" : ""}>${opt}</option>`).join("")}
            </select>
          </div>
        </div>

        <div class="chip-row">
          ${(s.selectedTests || []).map((t) => `<span class="pill pill-neutral">${esc(t.name)} • ${formatInr(t.mrpRate)}</span>`).join("")}
        </div>

        <hr class="divider" style="margin:4px 0;"/>
        <div class="row-between wrap">
          <button class="pill pill-btn ${isDeliv ? "pill-success" : "pill-danger"}" data-toggle-deliv="${esc(s.id)}">
            ${isDeliv ? "✓ Delivered" : "⏳ Undelivered"}
          </button>
          <div class="row-gap wrap">
            ${s.mobile ? `<button class="btn btn-outline btn-sm" data-wa="${esc(s.id)}">💬 WA</button>` : ""}
            <button class="btn btn-primary btn-sm" data-slip="${esc(s.id)}">🖨️ Receipt</button>
            <button class="btn btn-outline btn-sm" data-edit-sample="${esc(s.id)}">Edit</button>
            <button class="btn btn-ghost btn-sm text-danger" data-del-sample="${esc(s.id)}">🗑</button>
          </div>
        </div>
      </div>`;
  }).join("");

  grid.querySelectorAll("[data-rename-id]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.renameId);
      if (s) openChangeSampleIdModal(s, async (newId) => {
        await renameSampleId(state.centerId, s.id, newId);
        showToast(`Sample ID updated to ${newId}`);
      });
    };
  });
  grid.querySelectorAll("[data-collect-due]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.collectDue);
      if (s) openCollectDueModal(s, async (mode) => {
        await collectSampleDue(state.centerId, s, mode);
        showToast(`Balance due collected (${mode})`);
      });
    };
  });
  grid.querySelectorAll("[data-dispatch]").forEach((sel) => {
    sel.onchange = async () => {
      await updateSampleDispatch(state.centerId, sel.dataset.dispatch, sel.value);
      showToast(`Status: ${sel.value}`);
    };
  });
  grid.querySelectorAll("[data-toggle-deliv]").forEach((b) => {
    b.onclick = async () => {
      const s = state.samples.find((x) => x.id === b.dataset.toggleDeliv);
      if (s) await toggleReportDeliveryStatus(state.centerId, s);
    };
  });
  grid.querySelectorAll("[data-wa]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.wa);
      if (!s) return;
      const digits = (s.mobile || "").replace(/\D/g, "");
      if (digits.length < 10) return showToast("Valid 10-digit mobile required for WhatsApp.");
      const phone = digits.length === 10 ? `91${digits}` : digits;
      const text = `Hello ${s.patientName}, your diagnostic report for Sample ID ${s.sampleId} (${(s.selectedTests || []).map((t) => t.name).join(", ")}) from ${state.center.centerName || "our lab"} is ${s.reportStatus === "Delivered" ? "delivered" : "ready for collection"}.`;
      window.open(`https://wa.me/${phone}?text=${encodeURIComponent(text)}`, "_blank");
    };
  });
  grid.querySelectorAll("[data-slip]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.slip);
      if (s) openReceiptModal(s, state.center);
    };
  });
  grid.querySelectorAll("[data-edit-sample]").forEach((b) => {
    b.onclick = () => {
      const s = state.samples.find((x) => x.id === b.dataset.editSample);
      if (s) loadSampleIntoForm(s);
    };
  });
  grid.querySelectorAll("[data-del-sample]").forEach((b) => {
    b.onclick = async () => {
      const s = state.samples.find((x) => x.id === b.dataset.delSample);
      if (s && confirm(`Delete ${s.sampleId} (${s.patientName}) permanently?`)) {
        await deleteSampleRecord(state.centerId, s.id);
        showToast("Sample deleted.");
      }
    };
  });
}

function renderEntryDropdowns() {
  const docSel = document.getElementById("f-doctor");
  const prevDoc = docSel.value;
  docSel.innerHTML = state.doctors.map((d) =>
    `<option value="${esc(d.id)}">${esc(d.selfDirect ? d.name : `${d.name} (${d.clinicName || "Private"})`)}</option>`
  ).join("");
  if (prevDoc && state.doctors.some((d) => d.id === prevDoc)) docSel.value = prevDoc;

  const labSel = document.getElementById("f-lab");
  const prevLab = labSel.value;
  labSel.innerHTML = state.labs.map((l) => `<option value="${esc(l.id)}">${esc(l.name)}</option>`).join("");
  if (prevLab && state.labs.some((l) => l.id === prevLab)) labSel.value = prevLab;

  if (!state.editingSample && !state.sampleIdEdited) {
    document.getElementById("f-sample-id").value = nextSampleId();
  }
}

function renderSampleTypeChips() {
  const el = document.getElementById("sample-type-chips");
  el.innerHTML = SAMPLE_TYPES.map((st) =>
    `<button type="button" class="chip ${state.formSampleTypes.has(st) ? "active" : ""}" data-st="${esc(st)}">${st}</button>`
  ).join("");
  el.querySelectorAll("[data-st]").forEach((b) => {
    b.onclick = () => {
      const st = b.dataset.st;
      if (state.formSampleTypes.has(st)) state.formSampleTypes.delete(st);
      else state.formSampleTypes.add(st);
      renderSampleTypeChips();
    };
  });
}

function renderSelectedTests() {
  const el = document.getElementById("selected-tests-list");
  if (!state.formTests.length) {
    el.innerHTML = `<p class="muted">No tests selected yet. Click "Select Tests" or "+ Custom Test".</p>`;
  } else {
    el.innerHTML = state.formTests.map((t, idx) => `
      <div class="test-row-item">
        <strong style="flex:1;">${esc(t.name)}</strong>
        <div class="row-gap">
          <span class="muted">₹</span>
          <input type="number" class="input mono amount-input" min="0" step="1" data-idx-rate="${idx}" value="${t.mrpRate}" />
          <button type="button" class="btn btn-ghost btn-sm text-danger" data-idx-del="${idx}">✕</button>
        </div>
      </div>`).join("");
    el.querySelectorAll("[data-idx-rate]").forEach((inp) => {
      inp.oninput = () => {
        state.formTests[Number(inp.dataset.idxRate)].mrpRate = Math.max(0, Number(inp.value) || 0);
        recalcFormTotals();
      };
    });
    el.querySelectorAll("[data-idx-del]").forEach((b) => {
      b.onclick = () => {
        state.formTests.splice(Number(b.dataset.idxDel), 1);
        renderSelectedTests();
        recalcFormTotals();
      };
    });
  }
  recalcFormTotals();
}

function recalcFormTotals() {
  const total = state.formTests.reduce((a, t) => a + Number(t.mrpRate || 0), 0);
  const disc = Math.min(total, Math.max(0, Number(document.getElementById("f-discount").value) || 0));
  const net = Math.max(0, total - disc);
  const paidInput = document.getElementById("f-paid");
  if (!state.paidEdited) paidInput.value = String(Math.round(net));
  const paid = Math.min(net, Math.max(0, Number(paidInput.value) || 0));
  const due = Math.max(0, net - paid);
  document.getElementById("sum-total").textContent = formatInr(total);
  document.getElementById("sum-net").textContent = formatInr(net);
  const dueEl = document.getElementById("sum-due");
  dueEl.textContent = formatInr(due);
  dueEl.className = `mono ${due > 0 ? "text-danger" : "text-success"}`;
}

function ensureEntryDefaults() {
  if (!state.sampleIdEdited) document.getElementById("f-sample-id").value = nextSampleId();
  if (!document.getElementById("f-collected-at").value) {
    document.getElementById("f-collected-at").value = toDatetimeLocalValue(Date.now());
  }
  renderSampleTypeChips();
  renderSelectedTests();
}

function resetEntryForm() {
  state.editingSample = null;
  state.formTests = [];
  state.formSampleTypes = new Set();
  state.sampleIdEdited = false;
  state.paidEdited = false;
  document.getElementById("sample-form").reset();
  document.getElementById("f-sample-id").value = nextSampleId();
  document.getElementById("f-collected-at").value = toDatetimeLocalValue(Date.now());
  document.getElementById("f-discount").value = "0";
  document.getElementById("f-paid").value = "0";
  document.getElementById("btn-cancel-edit").classList.add("hidden");
  document.getElementById("entry-form-title").textContent = "1. Patient Details";
  document.getElementById("form-error").classList.add("hidden");
  renderEntryDropdowns();
  renderSampleTypeChips();
  renderSelectedTests();
}

function loadSampleIntoForm(sample) {
  state.editingSample = sample;
  state.formTests = (sample.selectedTests || []).map((t) => ({ ...t }));
  state.formSampleTypes = new Set(sample.sampleTypes || []);
  state.sampleIdEdited = true;
  state.paidEdited = true;

  renderEntryDropdowns();
  document.getElementById("f-sample-id").value = sample.sampleId || "";
  document.getElementById("f-collected-at").value = toDatetimeLocalValue(sample.collectedAtMillis);
  document.getElementById("f-patient-name").value = sample.patientName || "";
  document.getElementById("f-age").value = sample.age || "";
  document.getElementById("f-gender").value = sample.gender || "Male";
  document.getElementById("f-mobile").value = sample.mobile || "";
  document.getElementById("f-address").value = sample.address || "";
  if (sample.doctorId) document.getElementById("f-doctor").value = sample.doctorId;
  if (sample.partnerLabId) document.getElementById("f-lab").value = sample.partnerLabId;
  document.getElementById("f-discount").value = String(sample.discount || 0);
  document.getElementById("f-paid").value = String(sample.paidAmount || 0);
  document.getElementById("f-payment-mode").value = sample.paymentMode || "Cash";
  document.getElementById("f-dispatch").value = sample.dispatchStatus || "Received at Center";
  document.getElementById("f-notes").value = sample.notes || "";
  document.getElementById("btn-cancel-edit").classList.remove("hidden");
  document.getElementById("entry-form-title").textContent = `Editing Sample ${sample.sampleId}`;
  renderSampleTypeChips();
  renderSelectedTests();
  switchTab("new-entry");
}

function renderMasters() {
  // Tests
  const tq = state.testSearch.trim().toLowerCase();
  const filteredTests = tq ? state.tests.filter((t) => (t.name || "").toLowerCase().includes(tq) || (t.category || "").toLowerCase().includes(tq)) : state.tests;
  const testsEl = document.getElementById("tests-list");
  testsEl.innerHTML = filteredTests.map((t) => `
    <div class="card row-between">
      <div>
        <strong>${esc(t.name)}</strong>
        <div class="muted">${esc(t.category || "General")} • ${esc(t.defaultSampleType || "Serum")}</div>
        <div class="row-gap" style="margin-top:6px;">
          <span class="pill pill-teal mono">MRP ${formatInr(t.mrpRate)}</span>
          <span class="pill pill-neutral mono">B2B ${formatInr(t.b2bCost)}</span>
        </div>
      </div>
      <div class="row-gap">
        <button class="btn btn-outline btn-sm" data-edit-test="${esc(t.id)}">Edit</button>
        <button class="btn btn-ghost btn-sm text-danger" data-del-test="${esc(t.id)}">🗑</button>
      </div>
    </div>`).join("") || (tq ? '<p class="muted">No matching tests found.</p>' : renderEmptySyncTip("tests"));

  testsEl.querySelectorAll("[data-open-sync]").forEach((b) => {
    b.onclick = () => { switchTab("masters"); switchSubtab("sync"); };
  });

  testsEl.querySelectorAll("[data-edit-test]").forEach((b) => {
    b.onclick = () => {
      const t = state.tests.find((x) => x.id === b.dataset.editTest);
      if (t) openTestFormModal(t, false, async (item) => {
        await saveTestItem(state.centerId, state.center.memberUids, state.user.uid, item);
        showToast("Test updated.");
      });
    };
  });
  testsEl.querySelectorAll("[data-del-test]").forEach((b) => {
    b.onclick = async () => {
      const t = state.tests.find((x) => x.id === b.dataset.delTest);
      if (t && confirm(`Delete test "${t.name}"?`)) {
        await deleteTestItem(state.centerId, t.id);
        showToast("Test deleted.");
      }
    };
  });

  // Doctors
  let totalPending = 0;
  let totalPaid = 0;
  const docCards = state.doctors.map((d) => {
    const bd = computeDoctorBreakdown(d, state.samples, state.payments);
    totalPending += bd.commissionPending;
    totalPaid += bd.commissionPaid;
    return `
      <div class="card stack-sm">
        <div class="row-between">
          <div>
            <strong>${esc(d.name)}</strong>
            <div class="muted">${esc(d.clinicName || "Private Practice")} • ${esc(d.specialty || "Physician")}</div>
          </div>
          ${!d.selfDirect ? `
            <div class="row-gap">
              <button class="btn btn-outline btn-sm" data-edit-doc="${esc(d.id)}">Edit</button>
              <button class="btn btn-ghost btn-sm text-danger" data-del-doc="${esc(d.id)}">🗑</button>
            </div>` : ""}
        </div>
        <div class="chip-row">
          <span class="pill pill-indigo">${esc(formatDoctorRateLabel(d))}</span>
          <span class="pill pill-teal">${bd.referralCount} Referrals</span>
          <span class="pill pill-neutral mono">Rev ${formatInr(bd.totalRevenue)}</span>
          ${(bd.totalEarned > 0 || bd.commissionPaid > 0) ? `<span class="pill pill-success mono">Paid ${formatInr(bd.commissionPaid)}</span>` : ""}
          ${bd.totalEarned > 0 ? `<span class="pill ${bd.commissionPending > 0 ? "pill-warning" : "pill-success"} mono">Pending ${formatInr(bd.commissionPending)}</span>` : ""}
        </div>
        ${(bd.referralCount > 0 || !d.selfDirect) ? `
          <div class="row-gap wrap" style="justify-content:flex-end;padding-top:6px;border-top:1px solid #eef2f5;">
            <button class="btn btn-outline btn-sm" data-stmt-doc="${esc(d.id)}">📄 Statement</button>
            ${!d.selfDirect ? `<button class="btn btn-outline btn-sm" data-pay-doc="${esc(d.id)}">💵 Manual Pay</button>` : ""}
            ${bd.commissionPending > 0 ? `<button class="btn btn-success btn-sm" data-settle-doc="${esc(d.id)}">Settle ${formatInr(bd.commissionPending)}</button>` : ""}
          </div>` : ""}
      </div>`;
  }).join("");
  document.getElementById("doctors-totals-banner").innerHTML =
    `Total Pending: <strong class="mono" style="color:#b45309;">${formatInr(totalPending)}</strong> • Total Paid: <strong class="mono text-success">${formatInr(totalPaid)}</strong>`;
  const docsEl = document.getElementById("doctors-list");
  docsEl.innerHTML = docCards || '<p class="muted">No doctors found.</p>';

  docsEl.querySelectorAll("[data-edit-doc]").forEach((b) => {
    b.onclick = () => {
      const d = state.doctors.find((x) => x.id === b.dataset.editDoc);
      if (d) openDoctorFormModal(d, async (item) => {
        await saveDoctorItem(state.centerId, state.center.memberUids, state.user.uid, item);
        showToast("Doctor updated.");
      });
    };
  });
  docsEl.querySelectorAll("[data-del-doc]").forEach((b) => {
    b.onclick = async () => {
      const d = state.doctors.find((x) => x.id === b.dataset.delDoc);
      if (d && confirm(`Delete doctor "${d.name}"?`)) {
        await deleteDoctorItem(state.centerId, d.id);
        showToast("Doctor deleted.");
      }
    };
  });
  docsEl.querySelectorAll("[data-pay-doc]").forEach((b) => {
    b.onclick = () => {
      const d = state.doctors.find((x) => x.id === b.dataset.payDoc);
      if (!d) return;
      const bd = computeDoctorBreakdown(d, state.samples, state.payments);
      openManualPayModal(d, bd.commissionPending, bd.commissionPaid, async (amt, mode, notes) => {
        await recordManualDoctorPayment(state.centerId, state.center.memberUids, state.user.uid, d, amt, mode, notes);
        showToast(`Recorded ${formatInr(amt)} payment for ${d.name}`);
      });
    };
  });
  docsEl.querySelectorAll("[data-settle-doc]").forEach((b) => {
    b.onclick = async () => {
      const d = state.doctors.find((x) => x.id === b.dataset.settleDoc);
      if (!d) return;
      const bd = computeDoctorBreakdown(d, state.samples, state.payments);
      if (!confirm(`Mark remaining pending balance (${formatInr(bd.commissionPending)}) for ${d.name} as PAID?`)) return;
      const unpaid = bd.referred.filter((s) => s.commissionStatus !== "PAID" && Number(s.doctorCommission) > 0);
      await settleDoctorCases(state.centerId, unpaid);
      showToast(`Settled pending commission for ${d.name}`);
    };
  });
  docsEl.querySelectorAll("[data-stmt-doc]").forEach((b) => {
    b.onclick = () => {
      const d = state.doctors.find((x) => x.id === b.dataset.stmtDoc);
      if (!d) return;
      openDoctorStatementModal(d, state.center, () => state, {
        toggleCaseComm: (s) => toggleCaseCommissionPaid(state.centerId, s),
        deleteManualPay: (id) => deleteManualDoctorPayment(state.centerId, id),
        recordManualPay: (docObj, amt, mode, notes) =>
          recordManualDoctorPayment(state.centerId, state.center.memberUids, state.user.uid, docObj, amt, mode, notes),
        settleCases: (unpaid) => settleDoctorCases(state.centerId, unpaid)
      });
    };
  });

  // Labs
  const labsEl = document.getElementById("labs-list");
  labsEl.innerHTML = state.labs.map((l) => {
    const fwd = state.samples.filter((s) => s.partnerLabId === l.id || s.partnerLabName === l.name);
    const b2b = fwd.reduce((a, s) => a + (s.selectedTests || []).reduce((x, t) => x + Number(t.b2bCost || 0), 0), 0);
    return `
      <div class="card row-between">
        <div>
          <strong>${esc(l.name)}</strong>
          <div class="muted">${esc(l.contactPerson || "Desk")} ${l.phone ? "• " + esc(l.phone) : ""}</div>
          <div class="row-gap" style="margin-top:6px;">
            <span class="pill pill-teal">${fwd.length} Samples</span>
            <span class="pill pill-neutral mono">B2B ${formatInr(b2b)}</span>
          </div>
        </div>
        ${!l.inHouse ? `
          <div class="row-gap">
            <button class="btn btn-outline btn-sm" data-edit-lab="${esc(l.id)}">Edit</button>
            <button class="btn btn-ghost btn-sm text-danger" data-del-lab="${esc(l.id)}">🗑</button>
          </div>` : ""}
      </div>`;
  }).join("") || '<p class="muted">No partner labs.</p>';

  labsEl.querySelectorAll("[data-edit-lab]").forEach((b) => {
    b.onclick = () => {
      const l = state.labs.find((x) => x.id === b.dataset.editLab);
      if (l) openLabFormModal(l, async (item) => {
        await saveLabItem(state.centerId, state.center.memberUids, state.user.uid, item);
        showToast("Partner lab updated.");
      });
    };
  });
  labsEl.querySelectorAll("[data-del-lab]").forEach((b) => {
    b.onclick = async () => {
      const l = state.labs.find((x) => x.id === b.dataset.delLab);
      if (l && confirm(`Delete lab "${l.name}"?`)) {
        await deleteLabItem(state.centerId, l.id);
        showToast("Partner lab deleted.");
      }
    };
  });
}

function exportCsv(scope) {
  const now = new Date();
  const rows = state.samples.filter((s) => {
    if (scope === "ALL") return true;
    const d = new Date(s.collectedAtMillis || 0);
    if (scope === "TODAY") return d.toDateString() === now.toDateString();
    return d.getMonth() === now.getMonth() && d.getFullYear() === now.getFullYear();
  });
  const header = ["Sample ID","Date","Patient","Age","Gender","Mobile","Doctor","Partner Lab","Tests","Total","Discount","Net Payable","Paid","Due","Mode","Doctor Commission","Comm Status","Report Status"];
  const csvEsc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const lines = [header.join(","), ...rows.map((s) => [
    s.sampleId, formatDateTime(s.collectedAtMillis), s.patientName, s.age, s.gender, s.mobile || "",
    s.doctorName, s.partnerLabName, (s.selectedTests || []).map((t) => t.name).join("; "),
    s.totalPrice, s.discount, s.netPayable, s.paidAmount, s.balanceDue, s.paymentMode,
    s.doctorCommission, s.commissionStatus, s.reportStatus
  ].map(csvEsc).join(","))];
  const blob = new Blob([lines.join("\n")], { type: "text/csv;charset=utf-8;" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `LabTrack_${scope}_${new Date().toISOString().slice(0, 10)}.csv`;
  a.click();
  showToast(`Exported ${rows.length} record(s) to CSV.`);
}

async function attachCenter(user, centerId) {
  if (state.unsubWorkspace) state.unsubWorkspace();
  state.centerId = centerId;
  state.unsubWorkspace = subscribeWorkspace(user.uid, centerId, {
    onCenterChanged: (newCenterId) => attachCenter(user, newCenterId),
    onCenter: (c) => { state.center = c; renderAll(); },
    onSamples: (list) => { state.samples = list; renderAll(); },
    onTests: (list) => { state.tests = list; renderAll(); },
    onDoctors: (list) => { state.doctors = list; renderAll(); },
    onPayments: (list) => { state.payments = list; renderAll(); },
    onLabs: (list) => { state.labs = list; renderAll(); },
    onError: (err) => { console.error(err); showToast(`Sync error: ${err.message}`); }
  });
}

function wireEvents() {
  initModalDismiss();
  document.getElementById("current-host-label").textContent = window.location.hostname || "this domain";

  document.getElementById("btn-google-signin").onclick = async () => {
    const errEl = document.getElementById("auth-error");
    errEl.classList.add("hidden");
    try {
      await signInWithGoogle();
    } catch (e) {
      errEl.textContent = e.message || "Google Sign-In failed.";
      errEl.classList.remove("hidden");
    }
  };
  document.getElementById("btn-signout-sidebar").onclick = () => signOutUser();
  document.getElementById("btn-signout-settings").onclick = () => signOutUser();
  document.getElementById("topbar-sync-btn").onclick = () => { switchTab("masters"); switchSubtab("sync"); };
  document.getElementById("sync-code-pill").onclick = () => { switchTab("masters"); switchSubtab("sync"); };

  document.querySelectorAll(".nav-item, .mobile-nav-item").forEach((b) => {
    b.onclick = () => switchTab(b.dataset.tab);
  });
  document.getElementById("btn-quick-new").onclick = () => { resetEntryForm(); switchTab("new-entry"); };
  document.getElementById("btn-view-all-samples").onclick = () => switchTab("samples");
  document.getElementById("btn-cancel-edit").onclick = () => { resetEntryForm(); switchTab("samples"); };

  document.querySelectorAll(".subtab").forEach((b) => {
    b.onclick = () => switchSubtab(b.dataset.subtab);
  });

  document.getElementById("sample-search").oninput = (e) => { state.sampleSearch = e.target.value; renderSamples(); };
  document.getElementById("test-search").oninput = (e) => { state.testSearch = e.target.value; renderMasters(); };

  // Entry form controls
  document.getElementById("f-sample-id").oninput = () => { state.sampleIdEdited = true; };
  document.getElementById("btn-reset-sample-id").onclick = () => {
    state.sampleIdEdited = false;
    document.getElementById("f-sample-id").value = nextSampleId();
  };
  document.getElementById("f-discount").oninput = recalcFormTotals;
  document.getElementById("f-paid").oninput = () => { state.paidEdited = true; recalcFormTotals(); };
  document.getElementById("btn-full-paid").onclick = () => { state.paidEdited = false; recalcFormTotals(); };
  document.getElementById("btn-full-due").onclick = () => {
    state.paidEdited = true;
    document.getElementById("f-paid").value = "0";
    document.getElementById("f-payment-mode").value = "Due";
    recalcFormTotals();
  };

  document.getElementById("btn-pick-tests").onclick = () => {
    openTestPickerModal(state.tests, state.formTests, (picked, autoTypes) => {
      state.formTests = picked;
      autoTypes.forEach((st) => state.formSampleTypes.add(st));
      renderSampleTypeChips();
      renderSelectedTests();
    });
  };
  document.getElementById("btn-add-custom-test").onclick = () => {
    openTestFormModal(null, true, async (item, saveCatalog) => {
      let newId = "";
      if (saveCatalog) newId = await saveTestItem(state.centerId, state.center.memberUids, state.user.uid, item);
      state.formTests.push({ testId: newId, name: item.name, mrpRate: item.mrpRate, b2bCost: item.b2bCost });
      if (item.defaultSampleType) state.formSampleTypes.add(item.defaultSampleType);
      renderSampleTypeChips();
      renderSelectedTests();
    });
  };
  document.getElementById("btn-inline-add-doctor").onclick = () => {
    openDoctorFormModal(null, async (item) => {
      const id = await saveDoctorItem(state.centerId, state.center.memberUids, state.user.uid, item);
      setTimeout(() => { document.getElementById("f-doctor").value = id; }, 250);
      showToast("Doctor added.");
    });
  };

  let submitAction = "save";
  document.querySelectorAll('#sample-form button[type="submit"]').forEach((b) => {
    b.onclick = () => { submitAction = b.dataset.action || "save"; };
  });

  document.getElementById("sample-form").onsubmit = async (e) => {
    e.preventDefault();
    const errEl = document.getElementById("form-error");
    errEl.classList.add("hidden");
    const showErr = (m) => { errEl.textContent = m; errEl.classList.remove("hidden"); };

    const patientName = document.getElementById("f-patient-name").value.trim();
    const age = parseInt(document.getElementById("f-age").value, 10);
    const mobile = document.getElementById("f-mobile").value.replace(/\D/g, "");
    if (!patientName) return showErr("Please enter patient's full name.");
    if (!age || age < 1 || age > 130) return showErr("Please enter a valid patient age.");
    if (mobile.length > 0 && mobile.length !== 10) return showErr("Enter a valid 10-digit mobile number or leave it blank.");
    if (!state.formTests.length) return showErr("Please select at least one diagnostic test.");

    const docObj = state.doctors.find((d) => d.id === document.getElementById("f-doctor").value) || { id: "", name: "Self / Direct", selfDirect: true, commissionValue: 0 };
    const labObj = state.labs.find((l) => l.id === document.getElementById("f-lab").value) || { id: "", name: "In-House Lab" };

    const totalPrice = state.formTests.reduce((a, t) => a + Number(t.mrpRate || 0), 0);
    const discount = Math.min(totalPrice, Math.max(0, Number(document.getElementById("f-discount").value) || 0));
    const netPayable = Math.max(0, totalPrice - discount);
    const paidAmount = Math.min(netPayable, Math.max(0, Number(document.getElementById("f-paid").value) || 0));
    const balanceDue = Math.max(0, netPayable - paidAmount);
    const rawMode = document.getElementById("f-payment-mode").value;
    const paymentMode = balanceDue >= netPayable && netPayable > 0 ? "Due" : rawMode;
    const totalB2b = state.formTests.reduce((a, t) => a + Number(t.b2bCost || 0), 0);

    // Silent backend auto-calculation of doctor commission
    const doctorCommission = calculateCommission(docObj, netPayable, totalB2b);
    const dtVal = document.getElementById("f-collected-at").value;
    const collectedAtMillis = dtVal ? new Date(dtVal).getTime() : Date.now();

    const record = {
      id: state.editingSample?.id || "",
      sampleId: document.getElementById("f-sample-id").value.trim() || nextSampleId(),
      collectedAtMillis,
      patientName,
      age,
      gender: document.getElementById("f-gender").value,
      mobile,
      address: document.getElementById("f-address").value.trim(),
      doctorId: docObj.id || "",
      doctorName: docObj.name || "Self / Direct",
      doctorCommission,
      commissionStatus: state.editingSample?.commissionStatus || "UNPAID",
      partnerLabId: labObj.id || "",
      partnerLabName: labObj.name || "In-House Lab",
      sampleTypes: state.formSampleTypes.size ? [...state.formSampleTypes] : ["Serum"],
      dispatchStatus: document.getElementById("f-dispatch").value,
      selectedTests: state.formTests,
      totalPrice,
      discount,
      netPayable,
      paidAmount,
      balanceDue,
      paymentMode,
      reportStatus: state.editingSample?.reportStatus || "Undelivered",
      notes: document.getElementById("f-notes").value.trim()
    };

    try {
      await saveSampleRecord(state.centerId, state.center.memberUids, state.user.uid, record);
      showToast(`Saved ${record.sampleId}`);
      resetEntryForm();
      switchTab("samples");
      if (submitAction === "save-print") openReceiptModal(record, state.center);
    } catch (err) {
      showErr(`Save failed: ${err.message}`);
    }
  };

  // Master Add Buttons
  document.getElementById("btn-add-master-test").onclick = () => {
    openTestFormModal(null, false, async (item) => {
      await saveTestItem(state.centerId, state.center.memberUids, state.user.uid, item);
      showToast("Test saved.");
    });
  };
  document.getElementById("btn-add-master-doctor").onclick = () => {
    openDoctorFormModal(null, async (item) => {
      await saveDoctorItem(state.centerId, state.center.memberUids, state.user.uid, item);
      showToast("Doctor saved.");
    });
  };
  document.getElementById("btn-add-master-lab").onclick = () => {
    openLabFormModal(null, async (item) => {
      await saveLabItem(state.centerId, state.center.memberUids, state.user.uid, item);
      showToast("Partner lab saved.");
    });
  };

  // Sync & Settings
  document.getElementById("btn-copy-sync-code").onclick = async () => {
    const code = state.center.joinCode || "";
    if (!code) return;
    await navigator.clipboard?.writeText(code);
    showToast(`Copied sync code ${code}`);
  };
  document.getElementById("btn-join-center").onclick = async () => {
    const code = document.getElementById("input-join-code").value;
    try {
      const targetId = await joinCenterByCode(state.user, code);
      document.getElementById("input-join-code").value = "";
      showToast("Joined center workspace! Loading all synced records…");
      await attachCenter(state.user, targetId);
    } catch (err) {
      showToast(err.message);
    }
  };
  document.getElementById("btn-switch-own-center").onclick = async () => {
    try {
      const ownId = await switchBackToOwnCenter(state.user);
      showToast("Switched back to your own center.");
      await attachCenter(state.user, ownId);
    } catch (err) {
      showToast(err.message);
    }
  };
  document.getElementById("center-settings-form").onsubmit = async (e) => {
    e.preventDefault();
    try {
      await updateCenterProfile(
        state.centerId,
        document.getElementById("s-center-name").value,
        document.getElementById("s-center-address").value,
        document.getElementById("s-center-phone").value
      );
      showToast("Center profile saved.");
    } catch (err) {
      showToast(`Failed: ${err.message}`);
    }
  };
  document.querySelectorAll("[data-export]").forEach((b) => {
    b.onclick = () => exportCsv(b.dataset.export);
  });
}

wireEvents();
resolveRedirectSignIn();

watchAuth(async (user) => {
  if (!user) {
    if (state.unsubWorkspace) { state.unsubWorkspace(); state.unsubWorkspace = null; }
    state.user = null;
    showView("auth");
    return;
  }
  state.user = user;
  showView("loading");
  try {
    const centerId = await bootstrapUserAndCenter(user);
    await attachCenter(user, centerId);
    showView("app");
  } catch (err) {
    console.error(err);
    showToast(`Setup error: ${err.message}`);
    showView("auth");
  }
});
