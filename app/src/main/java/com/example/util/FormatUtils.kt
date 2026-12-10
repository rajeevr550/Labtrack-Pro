package com.example.util

import android.net.Uri
import com.example.data.model.CenterSettings
import com.example.data.model.SampleRecord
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

    fun buildReceiptHtml(sample: SampleRecord, center: CenterSettings): String {
        val testRows = sample.selectedTests.joinToString("") { test ->
            """
            <tr>
                <td style="padding: 6px 4px; border-bottom: 1px dashed #cbd5e1;">${escapeHtml(test.name)}</td>
                <td style="padding: 6px 4px; border-bottom: 1px dashed #cbd5e1; text-align: right; font-family: monospace;">${escapeHtml(formatInr(test.mrpRate))}</td>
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
                  <td style="text-align:right;"><strong>Mobile:</strong> ${escapeHtml(sample.mobile)}</td>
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
                  <tr>
                    <th>Test Description</th>
                    <th style="text-align:right;">Amount (₹)</th>
                  </tr>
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
                  <strong>Expected Report:</strong> ${escapeHtml(center.defaultDeliveryWindow)}<br/>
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
