import {
  esc,
  formatInr,
  formatDateTime,
  formatDateOnly,
  formatDoctorRateLabel,
  computeDoctorBreakdown,
  buildReceiptPrintHtml,
  buildStatementPrintHtml,
  openPrintWindow
} from "./utils.js";

const backdrop = () => document.getElementById("modal-backdrop");
const dialog = () => document.getElementById("modal-dialog");

export function closeModal() {
  backdrop().classList.add("hidden");
  dialog().classList.remove("wide");
  dialog().innerHTML = "";
}

export function initModalDismiss() {
  backdrop().addEventListener("click", (e) => {
    if (e.target === backdrop()) closeModal();
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && !backdrop().classList.contains("hidden")) closeModal();
  });
}

function showModal(html, wide = false) {
  dialog().classList.toggle("wide", wide);
  dialog().innerHTML = html;
  backdrop().classList.remove("hidden");
}

export function openReceiptModal(sample, center) {
  let hidePrices = false;
  const render = () => {
    const testRows = (sample.selectedTests || []).map((t) => `
      <div class="row-between" style="padding:5px 0;border-bottom:1px solid #f1f5f9;">
        <span>${esc(t.name)}</span>
        ${hidePrices ? "" : `<strong class="mono">${formatInr(t.mrpRate)}</strong>`}
      </div>
    `).join("");

    showModal(`
      <div class="row-between">
        <div>
          <h3 style="margin:0;">Patient Receipt / Slip</h3>
          <span class="mono muted">${esc(sample.sampleId)}</span>
        </div>
        <button class="btn btn-ghost btn-sm" id="m-close">✕</button>
      </div>
      <label class="row-gap" style="background:#f8fafc;padding:10px 12px;border-radius:10px;border:1px solid #e2e8f0;cursor:pointer;">
        <input type="checkbox" id="m-hide-prices" ${hidePrices ? "checked" : ""} />
        <span><strong>Hide Individual Test Prices</strong> (Total amount still shown)</span>
      </label>
      <div class="card" style="box-shadow:none;">
        <div class="center-text" style="margin-bottom:10px;">
          <strong style="font-size:1.05rem;color:#07474c;">${esc(center.centerName || "LabTrack Diagnostic Center")}</strong>
          <div class="muted">${esc(center.centerAddress || "")} ${center.centerPhone ? "• " + esc(center.centerPhone) : ""}</div>
        </div>
        <div class="stack-sm" style="font-size:0.86rem;">
          <div class="row-between"><span class="muted">Collected</span><span>${esc(formatDateTime(sample.collectedAtMillis))}</span></div>
          <div class="row-between"><span class="muted">Patient</span><strong>${esc(sample.patientName)} (${sample.age}y / ${esc(sample.gender)})</strong></div>
          ${sample.mobile ? `<div class="row-between"><span class="muted">Mobile</span><span>${esc(sample.mobile)}</span></div>` : ""}
          ${sample.address ? `<div class="row-between"><span class="muted">Address</span><span>${esc(sample.address)}</span></div>` : ""}
          <div class="row-between"><span class="muted">Referred By</span><span>${esc(sample.doctorName)}</span></div>
          <div class="row-between"><span class="muted">Lab</span><span>${esc(sample.partnerLabName)}</span></div>
        </div>
        <hr class="divider"/>
        <div class="muted" style="font-size:0.75rem;font-weight:700;margin-bottom:6px;">ORDERED INVESTIGATIONS</div>
        ${testRows}
        <div class="stack-sm" style="margin-top:10px;font-size:0.9rem;">
          <div class="row-between"><span>Subtotal</span><strong class="mono">${formatInr(sample.totalPrice)}</strong></div>
          ${Number(sample.discount) > 0 ? `<div class="row-between"><span>Discount</span><span class="mono">-${formatInr(sample.discount)}</span></div>` : ""}
          <div class="row-between"><strong>Net Payable</strong><strong class="mono">${formatInr(sample.netPayable)}</strong></div>
          <div class="row-between"><span class="text-success">Paid (${esc(sample.paymentMode)})</span><strong class="mono text-success">${formatInr(sample.paidAmount)}</strong></div>
          <div class="row-between"><span>Balance Due</span><strong class="mono ${Number(sample.balanceDue) > 0 ? "text-danger" : "text-success"}">${formatInr(sample.balanceDue)}</strong></div>
        </div>
      </div>
      <div class="row-between">
        <button class="btn btn-outline" id="m-close-2">Close</button>
        <button class="btn btn-primary" id="m-print">🖨️ Print / Save PDF</button>
      </div>
    `);

    dialog().querySelector("#m-close").onclick = closeModal;
    dialog().querySelector("#m-close-2").onclick = closeModal;
    dialog().querySelector("#m-hide-prices").onchange = (e) => {
      hidePrices = e.target.checked;
      render();
    };
    dialog().querySelector("#m-print").onclick = () => {
      openPrintWindow(buildReceiptPrintHtml(sample, center, hidePrices));
    };
  };
  render();
}

export function openTestPickerModal(catalog, initiallySelected, onConfirm) {
  const picked = new Map(initiallySelected.map((t) => [t.name, { ...t }]));
  let search = "";

  const render = () => {
    const q = search.trim().toLowerCase();
    const list = q ? catalog.filter((c) => (c.name || "").toLowerCase().includes(q) || (c.category || "").toLowerCase().includes(q)) : catalog;
    const total = [...picked.values()].reduce((a, t) => a + Number(t.mrpRate || 0), 0);

    showModal(`
      <div class="row-between">
        <div>
          <h3 style="margin:0;">Select Diagnostic Tests</h3>
          <span class="mono muted">${picked.size} selected • Total ${formatInr(total)}</span>
        </div>
        <button class="btn btn-ghost btn-sm" id="m-close">✕</button>
      </div>
      <input id="m-test-search" type="search" class="input" placeholder="Search CBC, LFT, Thyroid…" value="${esc(search)}" />
      <div class="stack-sm" style="max-height:360px;overflow-y:auto;">
        ${list.map((item) => {
          const sel = picked.get(item.name);
          return `
            <div class="test-row-item" style="flex-direction:column;align-items:stretch;">
              <div class="row-between">
                <label class="row-gap" style="cursor:pointer;flex:1;">
                  <input type="checkbox" data-toggle="${esc(item.name)}" ${sel ? "checked" : ""} />
                  <div>
                    <div style="font-weight:600;">${esc(item.name)}</div>
                    <div class="muted" style="font-size:0.75rem;">${esc(item.category || "General")} • ${esc(item.defaultSampleType || "Serum")}</div>
                  </div>
                </label>
                <strong class="mono">${formatInr(sel ? sel.mrpRate : item.mrpRate)}</strong>
              </div>
              ${sel ? `
                <div class="row-between" style="padding-left:24px;margin-top:4px;">
                  <span class="muted">Manual Amount (₹):</span>
                  <input type="number" class="input mono amount-input" min="0" step="1" data-rate="${esc(item.name)}" value="${sel.mrpRate}" />
                </div>` : ""}
            </div>`;
        }).join("") || '<p class="muted center-text">No tests found in catalog.</p>'}
      </div>
      <div class="row-between">
        <button class="btn btn-outline" id="m-cancel">Cancel</button>
        <button class="btn btn-primary" id="m-done">Done (${picked.size})</button>
      </div>
    `, true);

    dialog().querySelector("#m-close").onclick = closeModal;
    dialog().querySelector("#m-cancel").onclick = closeModal;
    const searchEl = dialog().querySelector("#m-test-search");
    searchEl.focus();
    searchEl.setSelectionRange(search.length, search.length);
    searchEl.oninput = (e) => { search = e.target.value; render(); };

    dialog().querySelectorAll("[data-toggle]").forEach((cb) => {
      cb.onchange = () => {
        const name = cb.dataset.toggle;
        const item = catalog.find((c) => c.name === name);
        if (!item) return;
        if (cb.checked) {
          picked.set(name, { testId: item.id || "", name: item.name, mrpRate: Number(item.mrpRate || 0), b2bCost: Number(item.b2bCost || 0) });
        } else {
          picked.delete(name);
        }
        render();
      };
    });

    dialog().querySelectorAll("[data-rate]").forEach((inp) => {
      inp.oninput = () => {
        const cur = picked.get(inp.dataset.rate);
        if (cur) cur.mrpRate = Math.max(0, Number(inp.value) || 0);
      };
    });

    dialog().querySelector("#m-done").onclick = () => {
      const types = new Set();
      catalog.forEach((c) => { if (picked.has(c.name) && c.defaultSampleType) types.add(c.defaultSampleType); });
      onConfirm([...picked.values()], [...types]);
      closeModal();
    };
  };
  render();
}

export function openDoctorFormModal(initial, onSave) {
  const docItem = initial || { name: "", clinicName: "", specialty: "", phone: "", commissionType: "PERCENTAGE", commissionValue: 0 };
  showModal(`
    <h3>${initial ? "Edit Referring Doctor" : "Add Referring Doctor"}</h3>
    <form id="m-doc-form" class="stack-sm">
      <label class="field"><span>Doctor Name *</span><input name="name" class="input" required maxlength="120" value="${esc(docItem.name)}" placeholder="e.g., Dr. Anil Sharma"/></label>
      <div class="grid-2">
        <label class="field"><span>Clinic / Hospital</span><input name="clinicName" class="input" maxlength="150" value="${esc(docItem.clinicName)}" placeholder="Private Practice"/></label>
        <label class="field"><span>Specialty</span><input name="specialty" class="input" maxlength="120" value="${esc(docItem.specialty)}" placeholder="Consultant Physician"/></label>
      </div>
      <label class="field"><span>WhatsApp / Phone</span><input name="phone" class="input" maxlength="10" value="${esc(docItem.phone)}" placeholder="10-digit mobile"/></label>
      <label class="field">
        <span>Commission Formula</span>
        <select name="commissionType" class="input">
          <option value="PERCENTAGE" ${docItem.commissionType === "PERCENTAGE" ? "selected" : ""}>Direct % (Total / Net Bill)</option>
          <option value="AFTER_B2B_PERCENTAGE" ${docItem.commissionType === "AFTER_B2B_PERCENTAGE" ? "selected" : ""}>After B2B Minus (%) — (Net − B2B) × %</option>
          <option value="FIXED" ${docItem.commissionType === "FIXED" ? "selected" : ""}>Fixed (₹ per case)</option>
        </select>
      </label>
      <label class="field"><span>Commission Value (% or ₹)</span><input name="commissionValue" type="number" step="0.5" min="0" class="input mono" value="${docItem.commissionValue || 0}"/></label>
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-primary">Save Doctor</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-doc-form").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const type = fd.get("commissionType");
    const rawVal = Math.max(0, Number(fd.get("commissionValue")) || 0);
    const val = type === "FIXED" ? Math.min(100000, rawVal) : Math.min(100, rawVal);
    await onSave({
      id: initial?.id || "",
      name: String(fd.get("name") || "").trim(),
      clinicName: String(fd.get("clinicName") || "").trim(),
      specialty: String(fd.get("specialty") || "").trim(),
      phone: String(fd.get("phone") || "").replace(/\D/g, "").slice(0, 10),
      commissionType: type,
      commissionValue: val
    });
    closeModal();
  };
}

export function openTestFormModal(initial, showSaveCatalog, onSave) {
  const t = initial || { name: "", category: "Biochemistry", mrpRate: "", b2bCost: 0, defaultSampleType: "Serum" };
  showModal(`
    <h3>${initial ? "Edit Test" : (showSaveCatalog ? "Add Custom Test" : "Add Master Test")}</h3>
    <form id="m-test-form" class="stack-sm">
      <label class="field"><span>Test Name *</span><input name="name" class="input" required maxlength="120" value="${esc(t.name)}" placeholder="e.g., Vitamin D3"/></label>
      <div class="grid-2">
        <label class="field"><span>Category</span><input name="category" class="input" maxlength="80" value="${esc(t.category)}"/></label>
        <label class="field"><span>Default Specimen</span>
          <select name="defaultSampleType" class="input">
            ${["Serum", "EDTA Blood", "Urine", "Fluoride", "Swab"].map((st) => `<option ${t.defaultSampleType === st ? "selected" : ""}>${st}</option>`).join("")}
          </select>
        </label>
      </div>
      <div class="grid-2">
        <label class="field"><span>Patient MRP (₹) *</span><input name="mrpRate" type="number" min="0" step="1" required class="input mono" value="${t.mrpRate}"/></label>
        <label class="field"><span>B2B Cost (₹)</span><input name="b2bCost" type="number" min="0" step="1" class="input mono" value="${t.b2bCost || 0}"/></label>
      </div>
      ${showSaveCatalog ? `<label class="row-gap"><input type="checkbox" name="saveToCatalog" checked/><span>Also save to Master Test Catalog</span></label>` : ""}
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-primary">Save Test</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-test-form").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    await onSave({
      id: initial?.id || "",
      name: String(fd.get("name") || "").trim(),
      category: String(fd.get("category") || "General").trim(),
      mrpRate: Math.max(0, Number(fd.get("mrpRate")) || 0),
      b2bCost: Math.max(0, Number(fd.get("b2bCost")) || 0),
      defaultSampleType: String(fd.get("defaultSampleType") || "Serum")
    }, !!fd.get("saveToCatalog"));
    closeModal();
  };
}

export function openLabFormModal(initial, onSave) {
  const lab = initial || { name: "", contactPerson: "", phone: "" };
  showModal(`
    <h3>${initial ? "Edit Partner Lab" : "Add Partner Lab / Company"}</h3>
    <form id="m-lab-form" class="stack-sm">
      <label class="field"><span>Lab / Company Name *</span><input name="name" class="input" required maxlength="120" value="${esc(lab.name)}"/></label>
      <label class="field"><span>Contact Person</span><input name="contactPerson" class="input" maxlength="120" value="${esc(lab.contactPerson)}"/></label>
      <label class="field"><span>Helpline / Phone</span><input name="phone" class="input" maxlength="10" value="${esc(lab.phone)}"/></label>
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-primary">Save Lab</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-lab-form").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    await onSave({
      id: initial?.id || "",
      name: String(fd.get("name") || "").trim(),
      contactPerson: String(fd.get("contactPerson") || "").trim(),
      phone: String(fd.get("phone") || "").replace(/\D/g, "").slice(0, 10)
    });
    closeModal();
  };
}

export function openChangeSampleIdModal(sample, onConfirm) {
  showModal(`
    <h3>Change Sample ID</h3>
    <p class="muted">Patient: <strong>${esc(sample.patientName)}</strong></p>
    <form id="m-sid-form" class="stack-sm">
      <label class="field"><span>New Sample ID / Barcode *</span><input name="sampleId" class="input mono" required maxlength="60" value="${esc(sample.sampleId)}"/></label>
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-primary">Update ID</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-sid-form").onsubmit = async (e) => {
    e.preventDefault();
    const val = String(new FormData(e.target).get("sampleId") || "").trim();
    if (!val) return;
    await onConfirm(val);
    closeModal();
  };
}

export function openCollectDueModal(sample, onConfirm) {
  showModal(`
    <h3>Collect Balance Due</h3>
    <p class="muted">${esc(sample.patientName)} (${esc(sample.sampleId)})</p>
    <div style="font-size:1.3rem;font-weight:800;" class="mono text-danger">Pending: ${formatInr(sample.balanceDue)}</div>
    <form id="m-due-form" class="stack-sm">
      <label class="field"><span>Payment Mode</span>
        <select name="mode" class="input"><option>Cash</option><option>UPI</option><option>Card</option></select>
      </label>
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-success">Mark Full Paid</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-due-form").onsubmit = async (e) => {
    e.preventDefault();
    await onConfirm(String(new FormData(e.target).get("mode") || "Cash"));
    closeModal();
  };
}

export function openManualPayModal(doctor, pending, paidSoFar, onConfirm) {
  showModal(`
    <h3>Manual Payment to Doctor</h3>
    <p class="muted"><strong>${esc(doctor.name)}</strong> • Pending: ${formatInr(pending)} • Paid so far: ${formatInr(paidSoFar)}</p>
    <form id="m-pay-form" class="stack-sm">
      <label class="field"><span>Amount Paid (₹) *</span><input name="amount" type="number" step="0.01" min="1" required class="input mono" value="${pending > 0 ? pending : ""}"/></label>
      <label class="field"><span>Payment Mode</span><select name="mode" class="input"><option>Cash</option><option>UPI</option><option>Card</option></select></label>
      <label class="field"><span>Note / Remark (Optional)</span><input name="notes" class="input" maxlength="300" placeholder="e.g., Advance / Part payment"/></label>
      <div class="row-between" style="margin-top:8px;">
        <button type="button" class="btn btn-outline" id="m-cancel">Cancel</button>
        <button type="submit" class="btn btn-success">Record Payment</button>
      </div>
    </form>
  `);
  dialog().querySelector("#m-cancel").onclick = closeModal;
  dialog().querySelector("#m-pay-form").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const amt = Number(fd.get("amount")) || 0;
    if (amt <= 0) return;
    await onConfirm(amt, String(fd.get("mode") || "Cash"), String(fd.get("notes") || ""));
    closeModal();
  };
}

export function openDoctorStatementModal(doctor, center, getState, actions) {
  let period = "THIS_MONTH";
  const render = () => {
    const { samples, payments } = getState();
    const now = new Date();
    const matchPeriod = (ms) => {
      if (period === "ALL_TIME") return true;
      const d = new Date(ms || 0);
      if (period === "TODAY") return d.toDateString() === now.toDateString();
      if (period === "THIS_MONTH") return d.getMonth() === now.getMonth() && d.getFullYear() === now.getFullYear();
      const prev = new Date(now.getFullYear(), now.getMonth() - 1, 1);
      return d.getMonth() === prev.getMonth() && d.getFullYear() === prev.getFullYear();
    };
    const docSamples = samples.filter((s) => (s.doctorId === doctor.id || s.doctorName === doctor.name) && matchPeriod(s.collectedAtMillis));
    const docPayments = payments.filter((p) => (p.doctorId === doctor.id || (!p.doctorId && p.doctorName === doctor.name)) && matchPeriod(p.paidAtMillis));
    const bd = computeDoctorBreakdown(doctor, docSamples, docPayments);
    const periodLabel = { THIS_MONTH: "This Month", LAST_MONTH: "Last Month", TODAY: "Today", ALL_TIME: "All Time" }[period];

    showModal(`
      <div class="row-between">
        <div>
          <h3 style="margin:0;">Doctor Commission Statement</h3>
          <span class="muted">${esc(doctor.name)} • ${esc(formatDoctorRateLabel(doctor))}</span>
        </div>
        <button class="btn btn-ghost btn-sm" id="m-close">✕</button>
      </div>
      <div class="chip-row">
        ${[["THIS_MONTH","This Month"],["LAST_MONTH","Last Month"],["TODAY","Today"],["ALL_TIME","All Time"]].map(([k, lbl]) =>
          `<button class="chip ${period === k ? "active" : ""}" data-period="${k}">${lbl}</button>`
        ).join("")}
      </div>
      <div class="kpi-grid" style="grid-template-columns:repeat(auto-fit,minmax(130px,1fr));">
        <div class="meta-box"><span class="lbl">Cases</span><strong class="mono">${docSamples.length}</strong></div>
        <div class="meta-box"><span class="lbl">Billing</span><strong class="mono">${formatInr(bd.totalRevenue)}</strong></div>
        <div class="meta-box"><span class="lbl">Paid</span><strong class="mono text-success">${formatInr(bd.commissionPaid)}</strong></div>
        <div class="meta-box"><span class="lbl">Pending</span><strong class="mono" style="color:#b45309;">${formatInr(bd.commissionPending)}</strong></div>
      </div>
      <div class="stack-sm" style="max-height:260px;overflow-y:auto;">
        ${docSamples.map((s) => `
          <div class="test-row-item">
            <div>
              <strong>${esc(s.patientName)}</strong> <span class="mono muted">(${esc(s.sampleId)})</span>
              <div class="muted" style="font-size:0.75rem;">${esc(formatDateOnly(s.collectedAtMillis))} • Bill ${formatInr(s.netPayable)}</div>
            </div>
            <div class="row-gap">
              <strong class="mono">${formatInr(s.doctorCommission)}</strong>
              <button class="pill pill-btn ${s.commissionStatus === "PAID" ? "pill-success" : "pill-warning"}" data-toggle-comm="${esc(s.id)}">
                ${s.commissionStatus === "PAID" ? "PAID" : "PENDING"}
              </button>
            </div>
          </div>`).join("") || '<p class="muted center-text">No referral cases in this period.</p>'}
      </div>
      ${docPayments.length ? `
        <div>
          <div class="muted" style="font-weight:700;margin-bottom:6px;">Manual Payments Recorded</div>
          <div class="stack-sm">
            ${docPayments.map((p) => `
              <div class="test-row-item">
                <div><strong>${esc(formatDateOnly(p.paidAtMillis))} • ${esc(p.paymentMode)}</strong><div class="muted">${esc(p.notes || "")}</div></div>
                <div class="row-gap">
                  <strong class="mono text-success">${formatInr(p.amount)}</strong>
                  <button class="btn btn-ghost btn-sm text-danger" data-del-pay="${esc(p.id)}">🗑</button>
                </div>
              </div>`).join("")}
          </div>
        </div>` : ""}
      <div class="row-between wrap">
        <div class="row-gap wrap">
          ${!doctor.selfDirect ? `<button class="btn btn-outline btn-sm" id="m-stmt-pay">+ Manual Pay</button>` : ""}
          ${bd.commissionPending > 0 ? `<button class="btn btn-success btn-sm" id="m-stmt-settle">Settle ${formatInr(bd.commissionPending)}</button>` : ""}
        </div>
        <button class="btn btn-primary btn-sm" id="m-stmt-print">🖨️ Print A4 PDF</button>
      </div>
    `, true);

    dialog().querySelector("#m-close").onclick = closeModal;
    dialog().querySelectorAll("[data-period]").forEach((b) => { b.onclick = () => { period = b.dataset.period; render(); }; });
    dialog().querySelectorAll("[data-toggle-comm]").forEach((b) => {
      b.onclick = async () => {
        const s = docSamples.find((x) => x.id === b.dataset.toggleComm);
        if (s) { await actions.toggleCaseComm(s); render(); }
      };
    });
    dialog().querySelectorAll("[data-del-pay]").forEach((b) => {
      b.onclick = async () => {
        if (confirm("Delete this manual payment entry?")) { await actions.deleteManualPay(b.dataset.delPay); render(); }
      };
    });
    dialog().querySelector("#m-stmt-pay")?.addEventListener("click", () => {
      openManualPayModal(doctor, bd.commissionPending, bd.commissionPaid, async (amt, mode, notes) => {
        await actions.recordManualPay(doctor, amt, mode, notes);
      });
    });
    dialog().querySelector("#m-stmt-settle")?.addEventListener("click", async () => {
      const unpaid = docSamples.filter((s) => s.commissionStatus !== "PAID" && Number(s.doctorCommission) > 0);
      await actions.settleCases(unpaid);
      render();
    });
    dialog().querySelector("#m-stmt-print").onclick = () => {
      openPrintWindow(buildStatementPrintHtml(doctor, center, docSamples, docPayments, periodLabel, bd));
    };
  };
  render();
}
