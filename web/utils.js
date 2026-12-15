export function esc(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function formatInr(amount) {
  const n = Math.round((Number(amount) || 0) * 100) / 100;
  return "₹" + (Number.isInteger(n) ? n.toLocaleString("en-IN") : n.toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 }));
}

export function formatDateTime(ms) {
  if (!ms) return "-";
  return new Date(ms).toLocaleString("en-IN", {
    day: "2-digit", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true
  });
}

export function formatDateOnly(ms) {
  if (!ms) return "-";
  return new Date(ms).toLocaleDateString("en-IN", { day: "2-digit", month: "short", year: "numeric" });
}

export function calculateCommission(doctor, netPayable, totalB2bCost = 0) {
  if (!doctor || doctor.selfDirect || !(doctor.commissionValue > 0)) return 0;
  const val = Number(doctor.commissionValue || 0);
  if (doctor.commissionType === "FIXED") return val;
  if (doctor.commissionType === "AFTER_B2B_PERCENTAGE") {
    const base = Math.max(0, Number(netPayable || 0) - Math.max(0, Number(totalB2bCost || 0)));
    return Math.round(((base * val) / 100) * 100) / 100;
  }
  return Math.round(((Number(netPayable || 0) * val) / 100) * 100) / 100;
}

export function formatDoctorRateLabel(docItem) {
  if (!docItem || docItem.selfDirect || !(docItem.commissionValue > 0)) return "No Commission";
  const pct = Number.isInteger(docItem.commissionValue) ? `${docItem.commissionValue}%` : `${docItem.commissionValue}%`;
  if (docItem.commissionType === "PERCENTAGE") return `${pct} Direct`;
  if (docItem.commissionType === "AFTER_B2B_PERCENTAGE") return `${pct} (-B2B)`;
  return `${formatInr(docItem.commissionValue)} / case`;
}

export function computeDoctorBreakdown(doctor, allSamples, allPayments) {
  const referred = allSamples.filter((s) => s.doctorId === doctor.id || s.doctorName === doctor.name);
  const payments = allPayments.filter((p) => p.doctorId === doctor.id || (!p.doctorId && p.doctorName === doctor.name));
  const totalRevenue = referred.reduce((a, s) => a + Number(s.netPayable || 0), 0);
  const totalEarned = referred.reduce((a, s) => a + Number(s.doctorCommission || 0), 0);
  const casePaid = referred.filter((s) => s.commissionStatus === "PAID").reduce((a, s) => a + Number(s.doctorCommission || 0), 0);
  const caseUnpaid = referred.filter((s) => s.commissionStatus !== "PAID").reduce((a, s) => a + Number(s.doctorCommission || 0), 0);
  const manualPaid = payments.reduce((a, p) => a + Number(p.amount || 0), 0);
  return {
    referred,
    payments,
    referralCount: referred.length,
    totalRevenue,
    totalEarned,
    commissionPaid: Math.round((casePaid + manualPaid) * 100) / 100,
    commissionPending: Math.round(Math.max(0, caseUnpaid - manualPaid) * 100) / 100,
    manualPaid
  };
}

export function buildReceiptPrintHtml(sample, center, hideTestPrices) {
  const rows = (sample.selectedTests || []).map((t) =>
    hideTestPrices
      ? `<tr><td>${esc(t.name)}</td></tr>`
      : `<tr><td>${esc(t.name)}</td><td style="text-align:right;font-family:monospace;">${formatInr(t.mrpRate)}</td></tr>`
  ).join("");
  const head = hideTestPrices
    ? `<tr><th>Test Description</th></tr>`
    : `<tr><th>Test Description</th><th style="text-align:right;">Amount</th></tr>`;
  const discountRow = Number(sample.discount || 0) > 0
    ? `<tr><td>Discount</td><td style="text-align:right;">-${formatInr(sample.discount)}</td></tr>` : "";

  return `<!DOCTYPE html><html><head><meta charset="utf-8"/><title>Receipt ${esc(sample.sampleId)}</title>
  <style>
    body{font-family:Inter,Arial,sans-serif;color:#0f172a;margin:20px;font-size:13px;}
    h1{margin:0;color:#07474c;font-size:20px;}
    .hdr{border-bottom:2px solid #0b646a;padding-bottom:10px;margin-bottom:12px;}
    .meta{width:100%;border-collapse:collapse;margin-bottom:12px;}
    .meta td{padding:3px 0;font-size:12px;}
    .items{width:100%;border-collapse:collapse;margin-top:6px;}
    .items th{background:#f1f5f9;text-align:left;padding:7px;border-bottom:1px solid #cbd5e1;font-size:12px;}
    .items td{padding:7px;border-bottom:1px solid #e2e8f0;}
    .totals{width:260px;margin-left:auto;margin-top:12px;border-collapse:collapse;}
    .totals td{padding:4px 0;}
    .totals .net td{font-weight:700;font-size:14px;border-top:1px solid #0f172a;padding-top:6px;}
  </style></head><body>
    <div class="hdr">
      <h1>${esc(center.centerName || "LabTrack Diagnostic Center")}</h1>
      <div>${esc(center.centerAddress || "")} ${center.centerPhone ? " | Ph: " + esc(center.centerPhone) : ""}</div>
      <div style="font-weight:700;color:#0b646a;margin-top:4px;letter-spacing:0.6px;">DIAGNOSTIC RECEIPT / SAMPLE SLIP</div>
    </div>
    <table class="meta">
      <tr><td><strong>Sample ID:</strong> ${esc(sample.sampleId)}</td><td style="text-align:right;"><strong>Date:</strong> ${esc(formatDateTime(sample.collectedAtMillis))}</td></tr>
      <tr><td><strong>Patient:</strong> ${esc(sample.patientName)} (${sample.age}y / ${esc(sample.gender)})</td><td style="text-align:right;"><strong>Mobile:</strong> ${esc(sample.mobile || "-")}</td></tr>
      <tr><td><strong>Referred By:</strong> ${esc(sample.doctorName)}</td><td style="text-align:right;"><strong>Lab:</strong> ${esc(sample.partnerLabName)}</td></tr>
      <tr><td><strong>Address:</strong> ${esc(sample.address || "-")}</td><td style="text-align:right;"><strong>Specimen:</strong> ${esc((sample.sampleTypes || []).join(", ") || "Standard")}</td></tr>
    </table>
    <table class="items"><thead>${head}</thead><tbody>${rows}</tbody></table>
    <table class="totals">
      <tr><td>Subtotal</td><td style="text-align:right;">${formatInr(sample.totalPrice)}</td></tr>
      ${discountRow}
      <tr class="net"><td>Net Payable</td><td style="text-align:right;">${formatInr(sample.netPayable)}</td></tr>
      <tr><td>Paid (${esc(sample.paymentMode)})</td><td style="text-align:right;color:#0f9d58;">${formatInr(sample.paidAmount)}</td></tr>
      <tr><td>Balance Due</td><td style="text-align:right;color:${Number(sample.balanceDue) > 0 ? "#dc2626" : "#0f9d58"};font-weight:700;">${formatInr(sample.balanceDue)}</td></tr>
    </table>
  </body></html>`;
}

export function buildStatementPrintHtml(doctor, center, samples, payments, periodLabel, breakdown) {
  const caseRows = samples.map((s, idx) => `
    <tr>
      <td>${idx + 1}</td>
      <td>${esc(formatDateOnly(s.collectedAtMillis))}</td>
      <td>${esc(s.sampleId)}</td>
      <td>${esc(s.patientName)}</td>
      <td>${esc((s.selectedTests || []).map((t) => t.name).join(", "))}</td>
      <td style="text-align:right;">${formatInr(s.netPayable)}</td>
      <td style="text-align:right;font-weight:700;">${formatInr(s.doctorCommission)}</td>
      <td>${s.commissionStatus === "PAID" ? "PAID" : "PENDING"}</td>
    </tr>`).join("");

  const payRows = payments.length ? `
    <h3 style="margin-top:16px;color:#07474c;">Manual Payments Recorded</h3>
    <table class="items"><thead><tr><th>Date</th><th>Mode</th><th>Notes</th><th style="text-align:right;">Amount</th></tr></thead>
    <tbody>${payments.map((p) => `<tr><td>${esc(formatDateOnly(p.paidAtMillis))}</td><td>${esc(p.paymentMode)}</td><td>${esc(p.notes || "-")}</td><td style="text-align:right;color:#0f9d58;font-weight:700;">${formatInr(p.amount)}</td></tr>`).join("")}</tbody></table>` : "";

  return `<!DOCTYPE html><html><head><meta charset="utf-8"/><title>Commission Statement - ${esc(doctor.name)}</title>
  <style>
    body{font-family:Inter,Arial,sans-serif;color:#0f172a;margin:20px;font-size:12px;}
    h1{margin:0;color:#07474c;font-size:20px;}
    .hdr{border-bottom:2px solid #0b646a;padding-bottom:10px;margin-bottom:14px;}
    .items{width:100%;border-collapse:collapse;margin-top:8px;}
    .items th{background:#f1f5f9;text-align:left;padding:6px;border-bottom:1px solid #cbd5e1;}
    .items td{padding:6px;border-bottom:1px solid #e2e8f0;}
    .summary{display:flex;gap:18px;margin:12px 0;padding:10px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;}
  </style></head><body>
    <div class="hdr">
      <h1>${esc(center.centerName || "LabTrack Diagnostic Center")}</h1>
      <div>Doctor Commission Statement • <strong>${esc(doctor.name)}</strong> (${esc(formatDoctorRateLabel(doctor))}) • Period: ${esc(periodLabel)}</div>
    </div>
    <div class="summary">
      <div>Cases: <strong>${samples.length}</strong></div>
      <div>Total Billing: <strong>${formatInr(breakdown.totalRevenue)}</strong></div>
      <div>Total Commission: <strong>${formatInr(breakdown.totalEarned)}</strong></div>
      <div>Paid: <strong style="color:#0f9d58;">${formatInr(breakdown.commissionPaid)}</strong></div>
      <div>Pending: <strong style="color:#b45309;">${formatInr(breakdown.commissionPending)}</strong></div>
    </div>
    <table class="items">
      <thead><tr><th>#</th><th>Date</th><th>Sample ID</th><th>Patient</th><th>Tests</th><th style="text-align:right;">Bill</th><th style="text-align:right;">Comm.</th><th>Status</th></tr></thead>
      <tbody>${caseRows || '<tr><td colspan="8" style="text-align:center;">No referral cases in this period.</td></tr>'}</tbody>
    </table>
    ${payRows}
  </body></html>`;
}

export function openPrintWindow(html) {
  const win = window.open("", "_blank", "width=840,height=720");
  if (!win) return false;
  win.document.open();
  win.document.write(html);
  win.document.close();
  win.focus();
  setTimeout(() => win.print(), 250);
  return true;
}
