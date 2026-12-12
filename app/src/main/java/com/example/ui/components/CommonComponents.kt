package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionType
import com.example.data.model.DoctorItem
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.SampleRecord
import com.example.data.model.SampleType
import com.example.data.model.TestCatalogItem
import com.example.ui.theme.JetBrainsMono
import com.example.util.FormatUtils

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentBg: Color,
    modifier: Modifier = Modifier,
    useMonoValue: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = if (useMonoValue) JetBrainsMono else MaterialTheme.typography.headlineSmall.fontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickDoctorDialog(
    initialDoctor: DoctorItem? = null,
    onDismiss: () -> Unit,
    onSave: (DoctorItem) -> Unit
) {
    var name by remember { mutableStateOf(initialDoctor?.name ?: "") }
    var clinicName by remember { mutableStateOf(initialDoctor?.clinicName ?: "") }
    var specialty by remember { mutableStateOf(initialDoctor?.specialty ?: "") }
    var phone by remember { mutableStateOf(initialDoctor?.phone ?: "") }
    var commissionType by remember {
        mutableStateOf(initialDoctor?.commissionType ?: CommissionType.PERCENTAGE)
    }
    var commissionText by remember {
        mutableStateOf(
            if (initialDoctor != null && initialDoctor.commissionValue > 0) {
                if (initialDoctor.commissionValue % 1.0 == 0.0) initialDoctor.commissionValue.toInt().toString()
                else initialDoctor.commissionValue.toString()
            } else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialDoctor == null) "Add Referring Doctor" else "Edit Doctor & Commission",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Doctor Name *") },
                    placeholder = { Text("e.g., Dr. Rajesh Sharma") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("doctor_name_input")
                )
                OutlinedTextField(
                    value = clinicName,
                    onValueChange = { clinicName = it },
                    label = { Text("Clinic / Hospital Name") },
                    placeholder = { Text("e.g., City Care Clinic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("Degree / Specialty") },
                    placeholder = { Text("e.g., MBBS, MD (Medicine)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("Mobile (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Doctor Commission Setting",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommissionType.entries.forEach { type ->
                        FilterChip(
                            selected = commissionType == type,
                            onClick = { commissionType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = commissionText,
                    onValueChange = { commissionText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = {
                        Text(
                            if (commissionType == CommissionType.PERCENTAGE) "Commission (%)"
                            else "Fixed Commission (₹ per case)"
                        )
                    },
                    placeholder = {
                        Text(if (commissionType == CommissionType.PERCENTAGE) "e.g., 20" else "e.g., 100")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("doctor_commission_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val rawComm = commissionText.toDoubleOrNull() ?: 0.0
                        val clampedComm = if (commissionType == CommissionType.PERCENTAGE) {
                            rawComm.coerceIn(0.0, 100.0)
                        } else {
                            rawComm.coerceIn(0.0, 100000.0)
                        }
                        onSave(
                            DoctorItem(
                                id = initialDoctor?.id ?: "",
                                centerId = initialDoctor?.centerId ?: "",
                                memberUids = initialDoctor?.memberUids ?: emptyList(),
                                name = name.trim(),
                                clinicName = clinicName.trim().ifBlank { "Private Practice" },
                                specialty = specialty.trim().ifBlank { "Consultant Physician" },
                                phone = phone.trim(),
                                selfDirect = initialDoctor?.selfDirect ?: false,
                                commissionType = commissionType,
                                commissionValue = clampedComm
                            )
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_doctor_button")
            ) {
                Text("Save Doctor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun QuickPartnerLabDialog(
    initialLab: PartnerLabItem? = null,
    onDismiss: () -> Unit,
    onSave: (PartnerLabItem) -> Unit
) {
    var name by remember { mutableStateOf(initialLab?.name ?: "") }
    var contactPerson by remember { mutableStateOf(initialLab?.contactPerson ?: "") }
    var phone by remember { mutableStateOf(initialLab?.phone ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialLab == null) "Add Partner Lab / Company" else "Edit Partner Lab",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Lab / Company Name *") },
                    placeholder = { Text("e.g., SRL Diagnostics") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("lab_name_input")
                )
                OutlinedTextField(
                    value = contactPerson,
                    onValueChange = { contactPerson = it },
                    label = { Text("Contact / Runner Desk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("Helpline / Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            PartnerLabItem(
                                id = initialLab?.id ?: "",
                                centerId = initialLab?.centerId ?: "",
                                memberUids = initialLab?.memberUids ?: emptyList(),
                                name = name.trim(),
                                contactPerson = contactPerson.trim(),
                                phone = phone.trim(),
                                inHouse = initialLab?.inHouse ?: false
                            )
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_lab_button")
            ) {
                Text("Save Lab")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTestDialog(
    initialTest: TestCatalogItem? = null,
    showSaveToCatalogOption: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (item: TestCatalogItem, saveToCatalog: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialTest?.name ?: "") }
    var category by remember { mutableStateOf(initialTest?.category ?: "Biochemistry") }
    var mrpText by remember { mutableStateOf(initialTest?.mrpRate?.toInt()?.toString() ?: "") }
    var b2bText by remember { mutableStateOf(initialTest?.b2bCost?.toInt()?.toString() ?: "") }
    var sampleType by remember { mutableStateOf(initialTest?.defaultSampleType ?: SampleType.SERUM.label) }
    var saveToCatalog by remember { mutableStateOf(true) }
    var typeExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTest == null) "Add Diagnostic Test" else "Edit Test",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Test Name *") },
                    placeholder = { Text("e.g., Vitamin B12") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("test_name_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Department / Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Patient MRP (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("test_mrp_input")
                    )
                    OutlinedTextField(
                        value = b2bText,
                        onValueChange = { b2bText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("B2B Cost (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = sampleType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Default Sample Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        SampleType.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    sampleType = st.label
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                if (showSaveToCatalogOption) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { saveToCatalog = !saveToCatalog }
                    ) {
                        Checkbox(
                            checked = saveToCatalog,
                            onCheckedChange = { saveToCatalog = it }
                        )
                        Text(
                            text = "Also save to Master Test Price List",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            val mrp = mrpText.toDoubleOrNull()
            Button(
                onClick = {
                    if (name.isNotBlank() && mrp != null && mrp >= 0) {
                        onSave(
                            TestCatalogItem(
                                id = initialTest?.id ?: "",
                                centerId = initialTest?.centerId ?: "",
                                memberUids = initialTest?.memberUids ?: emptyList(),
                                name = name.trim(),
                                category = category.trim().ifBlank { "General" },
                                mrpRate = mrp,
                                b2bCost = b2bText.toDoubleOrNull() ?: 0.0,
                                defaultSampleType = sampleType
                            ),
                            saveToCatalog
                        )
                    }
                },
                enabled = name.isNotBlank() && mrp != null && mrp >= 0,
                modifier = Modifier.testTag("save_test_button")
            ) {
                Text("Save Test")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CollectDueDialog(
    sample: SampleRecord,
    onDismiss: () -> Unit,
    onConfirmCollect: (PaymentMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(PaymentMode.CASH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Collect Balance Due") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Patient: ${sample.patientName} (${sample.sampleId})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Pending Amount: ${FormatUtils.formatInr(sample.balanceDue)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
                Text("Payment Mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.CARD).forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmCollect(selectedMode) }) {
                Text("Mark Full Paid")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun openWhatsAppNotification(
    context: Context,
    sample: SampleRecord,
    center: CenterSettings,
    onError: (String) -> Unit
) {
    val digits = sample.mobile.filter { it.isDigit() }
    if (digits.length < 10) {
        onError("Valid 10-digit mobile number required for WhatsApp.")
        return
    }
    val url = FormatUtils.buildWhatsAppUrl(sample, center)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("No browser or WhatsApp app found to open notification link.")
    }
}

fun printReceiptWithAndroidPrint(
    context: Context,
    sample: SampleRecord,
    center: CenterSettings,
    onError: (String) -> Unit
) {
    try {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager == null) {
                    onError("Print service unavailable on this device.")
                    return
                }
                val jobName = "LabTrack_${sample.sampleId}"
                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    printAdapter,
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
                        .build()
                )
            }
        }
        val html = FormatUtils.buildReceiptHtml(sample, center)
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    } catch (e: Exception) {
        onError("Unable to open print preview: ${e.message}")
    }
}

fun shareReceiptText(context: Context, sample: SampleRecord, center: CenterSettings) {
    val testsLines = sample.selectedTests.joinToString("\n") {
        "• ${it.name}: ${FormatUtils.formatInr(it.mrpRate)}"
    }
    val text = buildString {
        appendLine("*${center.centerName}*")
        appendLine("${center.centerAddress} | ${center.centerPhone}")
        appendLine("----------------------------")
        appendLine("Sample ID: ${sample.sampleId}")
        appendLine("Date: ${FormatUtils.formatDateTime(sample.collectedAtMillis)}")
        appendLine("Patient: ${sample.patientName} (${sample.age}y / ${sample.gender.label})")
        appendLine("Mobile: ${sample.mobile}")
        appendLine("Referred By: ${sample.doctorName}")
        appendLine("Lab: ${sample.partnerLabName}")
        appendLine("----------------------------")
        appendLine("Tests:")
        appendLine(testsLines)
        appendLine("----------------------------")
        appendLine("Total: ${FormatUtils.formatInr(sample.totalPrice)}")
        if (sample.discount > 0) appendLine("Discount: -${FormatUtils.formatInr(sample.discount)}")
        appendLine("Net Payable: ${FormatUtils.formatInr(sample.netPayable)}")
        appendLine("Paid (${sample.paymentMode.label}): ${FormatUtils.formatInr(sample.paidAmount)}")
        appendLine("Balance Due: ${FormatUtils.formatInr(sample.balanceDue)}")
        appendLine("Expected Report: ${center.defaultDeliveryWindow}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Diagnostic Receipt - ${sample.sampleId}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Diagnostic Slip"))
}

fun openDoctorWhatsAppStatement(
    context: Context,
    doctor: DoctorItem,
    center: CenterSettings,
    samples: List<SampleRecord>,
    periodLabel: String,
    statusFilterLabel: String,
    onError: (String) -> Unit
) {
    val digits = doctor.phone.filter { it.isDigit() }
    if (digits.length < 10) {
        onError("Valid 10-digit mobile number required on doctor profile for direct WhatsApp.")
        return
    }
    val url = FormatUtils.buildDoctorStatementWhatsAppUrl(
        doctor = doctor,
        center = center,
        samples = samples,
        periodLabel = periodLabel,
        statusFilterLabel = statusFilterLabel
    )
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("No browser or WhatsApp app found to open statement link.")
    }
}

fun printDoctorStatementWithAndroidPrint(
    context: Context,
    doctor: DoctorItem,
    center: CenterSettings,
    samples: List<SampleRecord>,
    periodLabel: String,
    statusFilterLabel: String,
    onError: (String) -> Unit
) {
    try {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager == null) {
                    onError("Print service unavailable on this device.")
                    return
                }
                val safeName = doctor.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Doctor" }
                val jobName = "LabTrack_Commission_${safeName}"
                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(
                    jobName,
                    printAdapter,
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .build()
                )
            }
        }
        val html = FormatUtils.buildDoctorStatementHtml(
            doctor = doctor,
            center = center,
            samples = samples,
            periodLabel = periodLabel,
            statusFilterLabel = statusFilterLabel
        )
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    } catch (e: Exception) {
        onError("Unable to open statement PDF preview: ${e.message}")
    }
}

fun shareDoctorStatementText(
    context: Context,
    doctor: DoctorItem,
    center: CenterSettings,
    samples: List<SampleRecord>,
    periodLabel: String,
    statusFilterLabel: String
) {
    val text = FormatUtils.buildDoctorStatementText(
        doctor = doctor,
        center = center,
        samples = samples,
        periodLabel = periodLabel,
        statusFilterLabel = statusFilterLabel
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Commission Statement - ${doctor.name} ($periodLabel)")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Commission Statement"))
}
