package com.example.util

import android.net.Uri
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionBalanceCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorPaymentRecord
import com.example.data.model.SampleRecord
import com.example.data.model.StatementCommissionFilter
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object FormatUtils {
    private val inrLocale = Locale.forLanguageTag("en-IN")

    fun formatInr(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(inrLocale).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return "₹${formatter.format(amount)}"
    }

    fun formatInrRounded(amount: Double): String {
        val rounded = amount.roundToLong()
        val formatter = NumberFormat.getNumberInstance(inrLocale)
        return "₹${formatter.format(rounded)}"
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatDateOnly(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun isSameDay(millisA: Long, millisB: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = millisA }
        val calB = Calendar.getInstance().apply { timeInMillis = millisB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameMonth(millisA: Long, millisB: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = millisA }
        val calB = Calendar.getInstance().apply { timeInMillis = millisB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.MONTH) == calB.get(Calendar.MONTH)
    }

    fun isLastMonth(millis: Long, referenceMillis: Long = System.currentTimeMillis()): Boolean {
        val prev = Calendar.getInstance().apply {
            timeInMillis = referenceMillis
            add(Calendar.MONTH, -1)
        }
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        return target.get(Calendar.YEAR) == prev.get(Calendar.YEAR) &&
            target.get(Calendar.MONTH) == prev.get(Calendar.MONTH)
    }

    fun formatMonthYear(millis: Long): String {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun sanitizePhoneForWhatsApp(rawMobile: String): String {
        val digits = rawMobile.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun buildWhatsAppUrl(sample: SampleRecord, center: CenterSettings): String {
        val phone = sanitizePhoneForWhatsApp(sample.mobile)
        val testsText = if (sample.selectedTests.isEmpty()) {
            "diagnostic"
        } else {
            sample.selectedTests.joinToString(", ") { it.name }
        }
        val dueNote = if (sample.balanceDue > 0.0) {
            " Balance due: ${formatInr(sample.balanceDue)}."
        } else {
            ""
        }
        val message = "Namaste ${sample.patientName}, aapki $testsText ki lab report ready hai. " +
            "Kripya center se collect kar lein.$dueNote " +
            "(Sample ID: ${sample.sampleId} | ${center.centerName})"
        return "https://wa.me/$phone?text=${Uri.encode(message)}"
    }

    fun buildReceiptHtml(
        sample: SampleRecord,
        center: CenterSettings,
        hideTestPrices: Boolean = false
    ): String {
        val testRows = sample.selectedTests.joinToString("") { test ->
            if (hideTestPrices) {
                """
                <tr>
                    <td style="padding: 6px 4px; border-bottom: 1px dashed #cbd5e1;">• ${escapeHtml(test.name)}</td>
                </tr>
                """.trimIndent()
            } else {
                """
                <tr>
                    <td style="padding: 6px 4px; border-bottom: 1px dashed #cbd5e1;">${escapeHtml(test.name)}</td>
                    <td style="padding: 6px 4px; border-bottom: 1px dashed #cbd5e1; text-align: right; font-family: monospace;">${escapeHtml(formatInr(test.mrpRate))}</td>
                </tr>
                """.trimIndent()
            }
        }
        val testTableHeader = if (hideTestPrices) {
            """
            <tr>
              <th>Test Description</th>
            </tr>
            """.trimIndent()
        } else {
            """
            <tr>
              <th>Test Description</th>
              <th style="text-align:right;">Amount (₹)</th>
            </tr>
            """.trimIndent()
        }
        val deliveryBadge = if (sample.reportStatus.name == "DELIVERED") {
            "<span style=\"color:#0f9d58;font-weight:bold;\">DELIVERED</span>"
        } else {
            "<span style=\"color:#d97706;font-weight:bold;\">PENDING DELIVERY</span>"
        }
        val sampleTypes = if (sample.sampleTypes.isEmpty()) "Standard" else sample.sampleTypes.joinToString(", ")
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                @page { size: A5 portrait; margin: 10mm; }
                body { font-family: 'Segoe UI', Roboto, Arial, sans-serif; color: #0f172a; margin: 0; padding: 12px; font-size: 12px; }
                .header { text-align: center; border-bottom: 2px solid #0b646a; padding-bottom: 8px; margin-bottom: 10px; }
                .header h1 { margin: 0; font-size: 18px; color: #0b646a; letter-spacing: 0.4px; }
                .header p { margin: 2px 0; color: #475569; font-size: 11px; }
                .slip-title { display: inline-block; background: #ccfpf1; background-color: #e6f7f6; color: #0b646a; padding: 3px 10px; border-radius: 4px; font-weight: bold; font-size: 11px; margin-top: 6px; }
                .meta-grid { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
                .meta-grid td { padding: 3px 2px; vertical-align: top; }
                .mono { font-family: monospace; font-weight: bold; }
                .section-label { font-size: 10px; text-transform: uppercase; letter-spacing: 0.6px; color: #64748b; margin-top: 8px; margin-bottom: 4px; font-weight: bold; }
                table.items { width: 100%; border-collapse: collapse; margin-top: 4px; }
                table.items th { text-align: left; border-top: 1px solid #0f172a; border-bottom: 1px solid #0f172a; padding: 5px 4px; font-size: 11px; background: #f8fafc; }
                table.totals { width: 100%; border-collapse: collapse; margin-top: 8px; }
                table.totals td { padding: 3px 4px; }
                .total-row td { font-weight: bold; font-size: 13px; border-top: 1px solid #0f172a; padding-top: 6px; }
                .footer { margin-top: 14px; border-top: 1px dashed #94a3b8; padding-top: 8px; font-size: 11px; color: #475569; display: flex; justify-content: space-between; }
              </style>
            </head>
            <body>
              <div class="header">
                <h1>${escapeHtml(center.centerName)}</h1>
                <p>${escapeHtml(center.centerAddress)} | Ph: ${escapeHtml(center.centerPhone)}</p>
                <div class="slip-title">DIAGNOSTIC RECEIPT / SAMPLE SLIP</div>
              </div>

              <table class="meta-grid">
                <tr>
                  <td><strong>Sample ID:</strong> <span class="mono">${escapeHtml(sample.sampleId)}</span></td>
                  <td style="text-align:right;"><strong>Date:</strong> ${escapeHtml(formatDateTime(sample.collectedAtMillis))}</td>
                </tr>
                <tr>
                  <td><strong>Patient:</strong> ${escapeHtml(sample.patientName)} (${sample.age}y / ${escapeHtml(sample.gender.label)})</td>
                  <td style="text-align:right;"><strong>Mobile:</strong> ${escapeHtml(sample.mobile.ifBlank { "-" })}</td>
                </tr>
                <tr>
                  <td><strong>Referred By:</strong> ${escapeHtml(sample.doctorName)}</td>
                  <td style="text-align:right;"><strong>Lab:</strong> ${escapeHtml(sample.partnerLabName)}</td>
                </tr>
                <tr>
                  <td><strong>Address:</strong> ${escapeHtml(sample.address.ifBlank { "-" })}</td>
                  <td style="text-align:right;"><strong>Specimen:</strong> ${escapeHtml(sampleTypes)}</td>
                </tr>
              </table>

              <div class="section-label">Ordered Investigations</div>
              <table class="items">
                <thead>
                  $testTableHeader
                </thead>
                <tbody>
                  $testRows
                </tbody>
              </table>

              <table class="totals">
                <tr>
                  <td>Subtotal</td>
                  <td style="text-align:right;" class="mono">${escapeHtml(formatInr(sample.totalPrice))}</td>
                </tr>
                <tr>
                  <td>Discount</td>
                  <td style="text-align:right;" class="mono">- ${escapeHtml(formatInr(sample.discount))}</td>
                </tr>
                <tr class="total-row">
                  <td>Net Payable</td>
                  <td style="text-align:right;" class="mono">${escapeHtml(formatInr(sample.netPayable))}</td>
                </tr>
                <tr>
                  <td>Paid (${escapeHtml(sample.paymentMode.label)})</td>
                  <td style="text-align:right; color:#0f9d58;" class="mono">${escapeHtml(formatInr(sample.paidAmount))}</td>
                </tr>
                <tr>
                  <td><strong>Balance Due</strong></td>
                  <td style="text-align:right; color:${if (sample.balanceDue > 0) "#dc2626" else "#0f172a"};" class="mono">${escapeHtml(formatInr(sample.balanceDue))}</td>
                </tr>
              </table>

              <div class="footer">
                <div>
                  <strong>Status:</strong> $deliveryBadge
                </div>
                <div style="text-align:right;">
                  Authorized Signatory<br/>
                  <em>Thank you for choosing ${escapeHtml(center.centerName)}</em>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildDoctorStatementText(
        doctor: DoctorItem,
        center: CenterSettings,
        samples: List<SampleRecord>,
        periodLabel: String,
        statusFilterLabel: String,
        manualPayments: List<DoctorPaymentRecord> = emptyList(),
        statusFilter: StatementCommissionFilter = StatementCommissionFilter.ALL
    ): String {
        val totalBill = samples.sumOf { it.netPayable }
        val totalComm = samples.sumOf { it.doctorCommission }
        val (paidComm, pendingComm) = CommissionBalanceCalculator.computeStatementTotals(
            filteredSamples = samples,
            filteredPayments = manualPayments,
            statusFilter = statusFilter
        )
        val pct = if (doctor.commissionValue % 1.0 == 0.0) {
            doctor.commissionValue.toInt().toString()
        } else {
            doctor.commissionValue.toString()
        }
        val rateText = when {
            doctor.selfDirect || doctor.commissionValue <= 0.0 -> "No Commission"
            doctor.commissionType == CommissionType.PERCENTAGE -> "$pct% Direct (Net Bill)"
            doctor.commissionType == CommissionType.AFTER_B2B_PERCENTAGE -> "$pct% (After B2B Minus)"
            else -> "${formatInr(doctor.commissionValue)} / case"
        }

        return buildString {
            appendLine("*${center.centerName}*")
            appendLine("${center.centerAddress} | ${center.centerPhone}")
            appendLine("----------------------------")
            appendLine("*DOCTOR COMMISSION STATEMENT*")
            appendLine("Doctor: ${doctor.name}")
            if (doctor.clinicName.isNotBlank()) appendLine("Clinic: ${doctor.clinicName}")
            appendLine("Commission Rate: $rateText")
            appendLine("Period: $periodLabel ($statusFilterLabel)")
            appendLine("----------------------------")
            appendLine("Total Cases: ${samples.size}")
            appendLine("Total Billing: ${formatInr(totalBill)}")
            appendLine("Total Commission: ${formatInr(totalComm)}")
            appendLine("Paid: ${formatInr(paidComm)}")
            appendLine("*Pending Payable: ${formatInr(pendingComm)}*")
            if (samples.isNotEmpty()) {
                appendLine("----------------------------")
                samples.forEachIndexed { idx, s ->
                    val tests = s.selectedTests.joinToString(", ") { it.name }.ifBlank { "-" }
                    val statusTag = if (s.commissionStatus == CommissionStatus.PAID) "PAID" else "PENDING"
                    appendLine(
                        "${idx + 1}. ${s.sampleId} (${formatDateOnly(s.collectedAtMillis)}) | " +
                            "${s.patientName} | $tests | Bill: ${formatInr(s.netPayable)} | " +
                            "Comm: ${formatInr(s.doctorCommission)} [$statusTag]"
                    )
                }
            }
            if (manualPayments.isNotEmpty()) {
                appendLine("----------------------------")
                appendLine("*Manual Payments Recorded:*")
                manualPayments.forEachIndexed { idx, p ->
                    val notePart = if (p.notes.isNotBlank()) " (${p.notes})" else ""
                    appendLine(
                        "${idx + 1}. ${formatDateOnly(p.paidAtMillis)} | ${formatInr(p.amount)} [${p.paymentMode.label}]$notePart"
                    )
                }
            }
            appendLine("----------------------------")
            appendLine("Generated on ${formatDateOnly(System.currentTimeMillis())}")
        }
    }

    fun buildDoctorStatementWhatsAppUrl(
        doctor: DoctorItem,
        center: CenterSettings,
        samples: List<SampleRecord>,
        periodLabel: String,
        statusFilterLabel: String,
        manualPayments: List<DoctorPaymentRecord> = emptyList(),
        statusFilter: StatementCommissionFilter = StatementCommissionFilter.ALL
    ): String {
        val phone = sanitizePhoneForWhatsApp(doctor.phone)
        val message = buildDoctorStatementText(
            doctor = doctor,
            center = center,
            samples = samples,
            periodLabel = periodLabel,
            statusFilterLabel = statusFilterLabel,
            manualPayments = manualPayments,
            statusFilter = statusFilter
        )
        return "https://wa.me/$phone?text=${Uri.encode(message)}"
    }

    fun buildDoctorStatementHtml(
        doctor: DoctorItem,
        center: CenterSettings,
        samples: List<SampleRecord>,
        periodLabel: String,
        statusFilterLabel: String,
        manualPayments: List<DoctorPaymentRecord> = emptyList(),
        statusFilter: StatementCommissionFilter = StatementCommissionFilter.ALL
    ): String {
        val totalBill = samples.sumOf { it.netPayable }
        val totalComm = samples.sumOf { it.doctorCommission }
        val (paidComm, pendingComm) = CommissionBalanceCalculator.computeStatementTotals(
            filteredSamples = samples,
            filteredPayments = manualPayments,
            statusFilter = statusFilter
        )
        val pct = if (doctor.commissionValue % 1.0 == 0.0) {
            doctor.commissionValue.toInt().toString()
        } else {
            doctor.commissionValue.toString()
        }
        val rateText = when {
            doctor.selfDirect || doctor.commissionValue <= 0.0 -> "No Commission"
            doctor.commissionType == CommissionType.PERCENTAGE -> "$pct% Direct"
            doctor.commissionType == CommissionType.AFTER_B2B_PERCENTAGE -> "$pct% (-B2B)"
            else -> "${formatInr(doctor.commissionValue)}/case"
        }

        val caseRows = if (samples.isEmpty()) {
            """
            <tr>
                <td colspan="7" style="text-align:center; padding: 16px; color:#64748b;">
                    No referral cases found for the selected filter.
                </td>
            </tr>
            """.trimIndent()
        } else {
            samples.mapIndexed { idx, s ->
                val tests = s.selectedTests.joinToString(", ") { it.name }.ifBlank { "-" }
                val badge = if (s.commissionStatus == CommissionStatus.PAID) {
                    "<span style=\"color:#0f9d58;font-weight:bold;\">PAID</span>"
                } else {
                    "<span style=\"color:#d97706;font-weight:bold;\">PENDING</span>"
                }
                """
                <tr>
                    <td>${idx + 1}</td>
                    <td>${escapeHtml(formatDateOnly(s.collectedAtMillis))}<br/><span class="mono" style="font-size:10px;color:#475569;">${escapeHtml(s.sampleId)}</span></td>
                    <td>${escapeHtml(s.patientName)} (${s.age}y/${escapeHtml(s.gender.label)})</td>
                    <td>${escapeHtml(tests)}</td>
                    <td class="num">${escapeHtml(formatInr(s.netPayable))}</td>
                    <td class="num">${escapeHtml(formatInr(s.doctorCommission))}</td>
                    <td style="text-align:center;">$badge</td>
                </tr>
                """.trimIndent()
            }.joinToString("")
        }

        val manualPaymentSection = if (manualPayments.isEmpty()) {
            ""
        } else {
            val totalManual = manualPayments.sumOf { it.amount }
            val payRows = manualPayments.mapIndexed { idx, p ->
                """
                <tr>
                    <td>${idx + 1}</td>
                    <td>${escapeHtml(formatDateOnly(p.paidAtMillis))}</td>
                    <td>${escapeHtml(p.paymentMode.label)}</td>
                    <td>${escapeHtml(p.notes.ifBlank { "-" })}</td>
                    <td class="num">${escapeHtml(formatInr(p.amount))}</td>
                </tr>
                """.trimIndent()
            }.joinToString("")
            """
            <div style="margin-top:16px;">
              <div style="font-size:11px;font-weight:bold;color:#0b646a;text-transform:uppercase;margin-bottom:6px;">
                Manual Payments Recorded
              </div>
              <table class="cases">
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Payment Date</th>
                    <th>Mode</th>
                    <th>Notes</th>
                    <th class="num">Amount</th>
                  </tr>
                </thead>
                <tbody>
                  $payRows
                </tbody>
                <tfoot>
                  <tr>
                    <td colspan="4">TOTAL MANUAL PAYMENTS (${manualPayments.size})</td>
                    <td class="num">${escapeHtml(formatInr(totalManual))}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
            """.trimIndent()
        }

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                @page { size: A4 portrait; margin: 12mm; }
                body { font-family: 'Segoe UI', Roboto, Arial, sans-serif; color: #0f172a; margin: 0; padding: 10px; font-size: 12px; }
                .header { text-align: center; border-bottom: 2px solid #0b646a; padding-bottom: 8px; margin-bottom: 12px; }
                .header h1 { margin: 0; font-size: 19px; color: #0b646a; }
                .header p { margin: 2px 0; color: #475569; font-size: 11px; }
                .badge { display: inline-block; background: #e6f7f6; color: #0b646a; padding: 3px 10px; border-radius: 4px; font-weight: bold; font-size: 11px; margin-top: 6px; }
                .meta { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
                .meta td { padding: 3px 4px; vertical-align: top; }
                .kpi-table { width: 100%; border-collapse: collapse; margin-bottom: 14px; }
                .kpi-table td { border: 1px solid #cbd5e1; padding: 8px 10px; width: 25%; background: #f8fafc; }
                .kpi-label { font-size: 10px; color: #64748b; text-transform: uppercase; }
                .kpi-val { font-size: 14px; font-weight: bold; font-family: monospace; margin-top: 2px; }
                table.cases { width: 100%; border-collapse: collapse; font-size: 11px; }
                table.cases th { background: #0b646a; color: #ffffff; text-align: left; padding: 6px 5px; }
                table.cases td { border-bottom: 1px solid #e2e8f0; padding: 6px 5px; vertical-align: top; }
                table.cases tfoot td { border-top: 2px solid #0f172a; font-weight: bold; background: #f8fafc; padding: 7px 5px; }
                .num { text-align: right; font-family: monospace; white-space: nowrap; }
                .mono { font-family: monospace; }
                .footer { margin-top: 18px; border-top: 1px dashed #94a3b8; padding-top: 10px; display: flex; justify-content: space-between; font-size: 11px; color: #475569; }
              </style>
            </head>
            <body>
              <div class="header">
                <h1>${escapeHtml(center.centerName)}</h1>
                <p>${escapeHtml(center.centerAddress)} | Ph: ${escapeHtml(center.centerPhone)}</p>
                <div class="badge">DOCTOR REFERRAL &amp; COMMISSION STATEMENT</div>
              </div>

              <table class="meta">
                <tr>
                  <td><strong>Doctor:</strong> ${escapeHtml(doctor.name)}</td>
                  <td style="text-align:right;"><strong>Period:</strong> ${escapeHtml(periodLabel)} (${escapeHtml(statusFilterLabel)})</td>
                </tr>
                <tr>
                  <td><strong>Clinic:</strong> ${escapeHtml(doctor.clinicName)}${if (doctor.phone.isNotBlank()) " | Ph: ${escapeHtml(doctor.phone)}" else ""}</td>
                  <td style="text-align:right;"><strong>Commission Rate:</strong> ${escapeHtml(rateText)}</td>
                </tr>
              </table>

              <table class="kpi-table">
                <tr>
                  <td><div class="kpi-label">Referred Cases</div><div class="kpi-val">${samples.size}</div></td>
                  <td><div class="kpi-label">Net Patient Billing</div><div class="kpi-val">${escapeHtml(formatInr(totalBill))}</div></td>
                  <td><div class="kpi-label">Commission Paid</div><div class="kpi-val" style="color:#0f9d58;">${escapeHtml(formatInr(paidComm))}</div></td>
                  <td><div class="kpi-label">Pending Payable</div><div class="kpi-val" style="color:${if (pendingComm > 0) "#d97706" else "#0f9d58"};">${escapeHtml(formatInr(pendingComm))}</div></td>
                </tr>
              </table>

              <table class="cases">
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Date / Sample</th>
                    <th>Patient</th>
                    <th>Investigations</th>
                    <th class="num">Net Bill</th>
                    <th class="num">Comm.</th>
                    <th style="text-align:center;">Status</th>
                  </tr>
                </thead>
                <tbody>
                  $caseRows
                </tbody>
                <tfoot>
                  <tr>
                    <td colspan="4">TOTAL (${samples.size} Case${if (samples.size == 1) "" else "s"})</td>
                    <td class="num">${escapeHtml(formatInr(totalBill))}</td>
                    <td class="num">${escapeHtml(formatInr(totalComm))}</td>
                    <td style="text-align:center;">Due: ${escapeHtml(formatInr(pendingComm))}</td>
                  </tr>
                </tfoot>
              </table>

              $manualPaymentSection

              <div class="footer">
                <div>Generated: ${escapeHtml(formatDateTime(System.currentTimeMillis()))}</div>
                <div style="text-align:right;">Authorized Signatory<br/><em>${escapeHtml(center.centerName)}</em></div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
