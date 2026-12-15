package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CommissionCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DispatchStatus
import com.example.data.model.DoctorItem
import com.example.data.model.Gender
import com.example.data.model.OrderedTest
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.data.model.SampleType
import com.example.data.model.TestCatalogItem
import com.example.ui.components.QuickDoctorDialog
import com.example.ui.components.QuickPartnerLabDialog
import com.example.ui.components.QuickTestDialog
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.JetBrainsMono
import com.example.util.FormatUtils
import java.util.Calendar
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewSampleScreen(
    suggestedSampleId: String,
    editingSample: SampleRecord?,
    doctors: List<DoctorItem>,
    partnerLabs: List<PartnerLabItem>,
    testCatalog: List<TestCatalogItem>,
    onBack: () -> Unit,
    onAddDoctor: (DoctorItem, (DoctorItem) -> Unit) -> Unit,
    onAddPartnerLab: (PartnerLabItem, (PartnerLabItem) -> Unit) -> Unit,
    onAddCatalogTest: (TestCatalogItem, (String) -> Unit) -> Unit,
    onSaveSample: (SampleRecord, openReceipt: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var sampleIdManuallyEdited by remember(editingSample) { mutableStateOf(false) }
    var sampleId by remember(editingSample) {
        mutableStateOf(editingSample?.sampleId ?: suggestedSampleId)
    }
    LaunchedEffect(suggestedSampleId, editingSample, sampleIdManuallyEdited) {
        if (editingSample == null && !sampleIdManuallyEdited) {
            sampleId = suggestedSampleId
        }
    }
    var collectedAtMillis by remember(editingSample) {
        mutableLongStateOf(editingSample?.collectedAtMillis ?: System.currentTimeMillis())
    }
    var patientName by remember(editingSample) { mutableStateOf(editingSample?.patientName ?: "") }
    var ageText by remember(editingSample) { mutableStateOf(editingSample?.age?.toString() ?: "") }
    var gender by remember(editingSample) { mutableStateOf(editingSample?.gender ?: Gender.MALE) }
    var mobile by remember(editingSample) { mutableStateOf(editingSample?.mobile ?: "") }
    var address by remember(editingSample) { mutableStateOf(editingSample?.address ?: "") }

    // Doctor Selection
    var selectedDoctor by remember(editingSample, doctors) {
        mutableStateOf(
            doctors.firstOrNull { it.id == editingSample?.doctorId }
                ?: doctors.firstOrNull { it.name == editingSample?.doctorName }
                ?: doctors.firstOrNull { it.selfDirect }
                ?: doctors.firstOrNull()
        )
    }
    var showDoctorPickerDialog by remember { mutableStateOf(false) }
    var showAddDoctorDialog by remember { mutableStateOf(false) }

    // Partner Lab Selection
    var selectedLab by remember(editingSample, partnerLabs) {
        mutableStateOf(
            partnerLabs.firstOrNull { it.id == editingSample?.partnerLabId }
                ?: partnerLabs.firstOrNull { it.name == editingSample?.partnerLabName }
                ?: partnerLabs.firstOrNull()
        )
    }
    var labDropdownExpanded by remember { mutableStateOf(false) }
    var showAddLabDialog by remember { mutableStateOf(false) }

    // Tests Selection
    val selectedTests = remember(editingSample) {
        mutableStateListOf<OrderedTest>().apply {
            if (editingSample != null) addAll(editingSample.selectedTests)
        }
    }
    val selectedAmountTexts = remember(editingSample) {
        mutableStateMapOf<String, String>().apply {
            editingSample?.selectedTests?.forEach { t ->
                put(t.name, formatEditableAmount(t.mrpRate))
            }
        }
    }
    var showTestPickerDialog by remember { mutableStateOf(false) }
    var showCustomTestDialog by remember { mutableStateOf(false) }

    // Sample Types & Dispatch
    val selectedSampleTypes = remember(editingSample) {
        mutableStateListOf<String>().apply {
            if (editingSample != null) addAll(editingSample.sampleTypes)
        }
    }
    var dispatchStatus by remember(editingSample) {
        mutableStateOf(editingSample?.dispatchStatus ?: DispatchStatus.RECEIVED)
    }

    // Billing & Doctor Commission
    val totalTestPrice = selectedTests.sumOf { it.mrpRate }
    var discountText by remember(editingSample) {
        mutableStateOf(
            if (editingSample != null && editingSample.discount > 0) editingSample.discount.toInt().toString()
            else "0"
        )
    }
    val discountValue = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalTestPrice)
    val netPayable = max(0.0, totalTestPrice - discountValue)

    var paidText by remember(editingSample) {
        mutableStateOf(editingSample?.paidAmount?.toInt()?.toString() ?: "")
    }
    var paidAutoSync by remember(editingSample) { mutableStateOf(editingSample == null) }

    LaunchedEffect(netPayable, paidAutoSync) {
        if (paidAutoSync) {
            paidText = if (netPayable > 0) netPayable.toInt().toString() else "0"
        }
    }

    var commissionModeForSample by remember(editingSample) {
        mutableStateOf(
            selectedDoctor?.commissionType?.takeIf { it != CommissionType.FIXED }
                ?: CommissionType.PERCENTAGE
        )
    }
    var syncedDoctorIdForMode by remember(editingSample) {
        mutableStateOf(selectedDoctor?.id)
    }
    LaunchedEffect(selectedDoctor?.id, editingSample) {
        val doc = selectedDoctor
        if (doc != null && doc.id != syncedDoctorIdForMode) {
            syncedDoctorIdForMode = doc.id
            if (doc.commissionType != CommissionType.FIXED) {
                commissionModeForSample = doc.commissionType
            }
        }
    }

    val selectedTestsB2bTotal = selectedTests.sumOf { it.b2bCost }
    var b2bAutoSync by remember(editingSample) { mutableStateOf(true) }
    var b2bCostText by remember(editingSample) {
        mutableStateOf(formatEditableAmount(editingSample?.selectedTests?.sumOf { it.b2bCost } ?: 0.0))
    }
    LaunchedEffect(selectedTestsB2bTotal, b2bAutoSync) {
        if (b2bAutoSync) {
            b2bCostText = formatEditableAmount(selectedTestsB2bTotal)
        }
    }
    val totalB2bCost = (b2bCostText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)

    var commissionAutoSync by remember(editingSample) { mutableStateOf(editingSample == null) }
    var doctorCommissionText by remember(editingSample) {
        mutableStateOf(
            if (editingSample != null && editingSample.doctorCommission > 0) {
                formatEditableAmount(editingSample.doctorCommission)
            } else "0"
        )
    }

    LaunchedEffect(selectedDoctor, netPayable, totalB2bCost, commissionModeForSample, commissionAutoSync) {
        if (commissionAutoSync) {
            val effectiveOverride = if (selectedDoctor?.commissionType == CommissionType.FIXED) {
                CommissionType.FIXED
            } else {
                commissionModeForSample
            }
            val computed = CommissionCalculator.calculate(
                doctor = selectedDoctor,
                netPayable = netPayable,
                totalB2bCost = totalB2bCost,
                overrideCommissionType = effectiveOverride
            )
            doctorCommissionText = if (computed > 0.0) {
                formatEditableAmount(computed)
            } else "0"
        }
    }

    val paidAmount = (paidText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, netPayable)
    val balanceDue = max(0.0, netPayable - paidAmount)
    val doctorCommissionAmount = (doctorCommissionText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)

    var paymentMode by remember(editingSample) {
        mutableStateOf(editingSample?.paymentMode ?: PaymentMode.CASH)
    }
    var notes by remember(editingSample) { mutableStateOf(editingSample?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun validateAndSave(openReceipt: Boolean) {
        if (patientName.isBlank()) {
            validationError = "Please enter patient's full name."
            return
        }
        val ageVal = ageText.toIntOrNull()
        if (ageVal == null || ageVal <= 0 || ageVal > 130) {
            validationError = "Please enter a valid patient age."
            return
        }
        val mobileDigits = mobile.filter { it.isDigit() }
        if (mobileDigits.length != 10) {
            validationError = "Please enter a valid 10-digit WhatsApp-ready mobile number."
            return
        }
        if (selectedTests.isEmpty()) {
            validationError = "Please select at least one diagnostic test."
            return
        }
        val doc = selectedDoctor ?: DoctorItem(
            name = "Self / Direct",
            clinicName = "Walk-in",
            specialty = "Direct",
            selfDirect = true
        )
        val lab = selectedLab ?: PartnerLabItem(name = "In-House Lab", inHouse = true)
        val finalPaymentMode = if (balanceDue >= netPayable && netPayable > 0) PaymentMode.DUE else paymentMode

        val record = SampleRecord(
            id = editingSample?.id ?: "",
            centerId = editingSample?.centerId ?: "",
            memberUids = editingSample?.memberUids ?: emptyList(),
            sampleId = sampleId.trim().ifBlank { suggestedSampleId },
            collectedAtMillis = collectedAtMillis,
            patientName = patientName.trim(),
            age = ageVal,
            gender = gender,
            mobile = mobileDigits,
            address = address.trim(),
            doctorId = doc.id,
            doctorName = doc.name,
            doctorCommission = doctorCommissionAmount,
            commissionStatus = editingSample?.commissionStatus ?: CommissionStatus.UNPAID,
            commissionPaidAtMillis = editingSample?.commissionPaidAtMillis,
            partnerLabId = lab.id,
            partnerLabName = lab.name,
            sampleTypes = if (selectedSampleTypes.isEmpty()) listOf(SampleType.SERUM.label) else selectedSampleTypes.toList(),
            dispatchStatus = dispatchStatus,
            selectedTests = selectedTests.toList(),
            totalPrice = totalTestPrice,
            discount = discountValue,
            netPayable = netPayable,
            paidAmount = paidAmount,
            balanceDue = balanceDue,
            paymentMode = finalPaymentMode,
            reportStatus = editingSample?.reportStatus ?: ReportStatus.UNDELIVERED,
            reportDeliveredAtMillis = editingSample?.reportDeliveredAtMillis,
            notes = notes.trim()
        )
        validationError = null
        onSaveSample(record, openReceipt)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = if (editingSample == null) "New Sample Registration" else "Edit Sample ${editingSample.sampleId}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Patient registration, tests, billing, doctor commission & lab forwarding",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (validationError != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }

            // 1. Patient Details Card
            FormSectionCard(title = "1. Patient Details") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sampleId,
                        onValueChange = {
                            sampleId = it.take(60)
                            sampleIdManuallyEdited = true
                        },
                        label = { Text("Sample ID (Editable)") },
                        trailingIcon = if (editingSample == null && sampleIdManuallyEdited && sampleId != suggestedSampleId) {
                            {
                                IconButton(onClick = {
                                    sampleId = suggestedSampleId
                                    sampleIdManuallyEdited = false
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset Sample ID")
                                }
                            }
                        } else null,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sample_id_input")
                    )
                    OutlinedTextField(
                        value = FormatUtils.formatDateTime(collectedAtMillis),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Collection Date & Time") },
                        trailingIcon = {
                            IconButton(onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = collectedAtMillis }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val updated = Calendar.getInstance().apply {
                                            timeInMillis = collectedAtMillis
                                            set(y, m, d)
                                        }
                                        TimePickerDialog(
                                            context,
                                            { _, hr, min ->
                                                updated.set(Calendar.HOUR_OF_DAY, hr)
                                                updated.set(Calendar.MINUTE, min)
                                                collectedAtMillis = updated.timeInMillis
                                            },
                                            updated.get(Calendar.HOUR_OF_DAY),
                                            updated.get(Calendar.MINUTE),
                                            false
                                        ).show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = "Pick date and time")
                            }
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                }

                OutlinedTextField(
                    value = patientName,
                    onValueChange = { patientName = it },
                    label = { Text("Patient Full Name *") },
                    placeholder = { Text("e.g., Ramesh Kumar Verma") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("patient_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Age *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(100.dp).testTag("patient_age_input")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gender",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Gender.entries.forEach { g ->
                                FilterChip(
                                    selected = gender == g,
                                    onClick = { gender = g },
                                    label = { Text(g.label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text("Mobile (10-digit WhatsApp) *") },
                        supportingText = { Text("${mobile.length}/10 digits") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("patient_mobile_input")
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address / Village") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("patient_address_input")
                    )
                }
            }

            // 2. Referral & Doctor Details + Commission
            FormSectionCard(title = "2. Referral, Doctor & Commission") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = selectedDoctor?.let {
                            if (it.selfDirect) it.name else "${it.name} (${it.clinicName})"
                        } ?: "Select Doctor",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Referred By Doctor") },
                        trailingIcon = {
                            IconButton(onClick = { showDoctorPickerDialog = true }) {
                                Icon(Icons.Default.Search, contentDescription = "Search doctors")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showDoctorPickerDialog = true }
                    )
                    OutlinedButton(
                        onClick = { showAddDoctorDialog = true },
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Doctor")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showDoctorPickerDialog = true }) {
                        Text("Search Doctor")
                    }
                    doctors.firstOrNull { it.selfDirect }?.let { selfDoc ->
                        TextButton(onClick = {
                            selectedDoctor = selfDoc
                            syncedDoctorIdForMode = selfDoc.id
                            commissionAutoSync = true
                        }) {
                            Text("Self / Direct")
                        }
                    }
                }
            }

            // 3. Test Selection & Pricing
            FormSectionCard(title = "3. Test Selection, Pricing & Commission (₹ INR)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showTestPickerDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("select_tests_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Select Tests (${selectedTests.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showCustomTestDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Custom Test",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (selectedTests.isEmpty()) {
                    Text(
                        text = "No tests selected yet. Tap 'Select Tests' to pick from master catalog or add a custom test.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedTests.forEachIndexed { index, test ->
                            val amountText = selectedAmountTexts[test.name]
                                ?: formatEditableAmount(test.mrpRate)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = test.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = amountText,
                                        onValueChange = { raw ->
                                            val filtered = filterDecimalInput(raw)
                                            selectedAmountTexts[test.name] = filtered
                                            val parsed = (filtered.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                            selectedTests[index] = test.copy(mrpRate = parsed)
                                        },
                                        prefix = { Text("₹") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .width(104.dp)
                                            .testTag("selected_test_amount_${index}")
                                    )
                                    IconButton(
                                        onClick = {
                                            selectedTests.removeAt(index)
                                            selectedAmountTexts.remove(test.name)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove ${test.name}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Test Price", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = FormatUtils.formatInr(totalTestPrice),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Discount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = {
                            paidAutoSync = false
                            paidText = it.filter { c -> c.isDigit() || c == '.' }
                        },
                        label = { Text("Paid Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                val showPercentModeToggle = selectedDoctor != null &&
                    !selectedDoctor!!.selfDirect &&
                    selectedDoctor!!.commissionType != CommissionType.FIXED &&
                    selectedDoctor!!.commissionValue > 0.0
                if (showPercentModeToggle) {
                    val commPctLabel = if (selectedDoctor!!.commissionValue % 1.0 == 0.0) {
                        "${selectedDoctor!!.commissionValue.toInt()}%"
                    } else {
                        "${selectedDoctor!!.commissionValue}%"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Commission Formula ($commPctLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = commissionModeForSample == CommissionType.PERCENTAGE,
                                onClick = {
                                    commissionModeForSample = CommissionType.PERCENTAGE
                                    commissionAutoSync = true
                                },
                                label = { Text("Direct $commPctLabel (Total)") },
                                modifier = Modifier.testTag("comm_mode_direct")
                            )
                            FilterChip(
                                selected = commissionModeForSample == CommissionType.AFTER_B2B_PERCENTAGE,
                                onClick = {
                                    commissionModeForSample = CommissionType.AFTER_B2B_PERCENTAGE
                                    commissionAutoSync = true
                                },
                                label = { Text("After B2B Minus ($commPctLabel)") },
                                modifier = Modifier.testTag("comm_mode_after_b2b")
                            )
                        }
                        if (commissionModeForSample == CommissionType.AFTER_B2B_PERCENTAGE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = b2bCostText,
                                    onValueChange = { raw ->
                                        b2bAutoSync = false
                                        b2bCostText = filterDecimalInput(raw)
                                        commissionAutoSync = true
                                    },
                                    label = { Text("B2B Cost Deducted (₹)") },
                                    prefix = { Text("₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("sample_b2b_cost_input")
                                )
                                if (!b2bAutoSync) {
                                    TextButton(onClick = {
                                        b2bAutoSync = true
                                        commissionAutoSync = true
                                    }) {
                                        Text("Auto B2B")
                                    }
                                }
                            }
                            val marginBase = (netPayable - totalB2bCost).coerceAtLeast(0.0)
                            Text(
                                text = "Margin Base: ${FormatUtils.formatInr(netPayable)} − B2B ${FormatUtils.formatInr(totalB2bCost)} = ${FormatUtils.formatInr(marginBase)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = doctorCommissionText,
                        onValueChange = {
                            commissionAutoSync = false
                            doctorCommissionText = filterDecimalInput(it)
                        },
                        label = { Text("Doctor Commission (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sample_commission_input")
                    )
                    if (!commissionAutoSync) {
                        TextButton(onClick = { commissionAutoSync = true }) {
                            Text("Auto Calc")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            paidAutoSync = true
                            paidText = netPayable.toInt().toString()
                        }) {
                            Text("Full Paid")
                        }
                        TextButton(onClick = {
                            paidAutoSync = false
                            paidText = "0"
                            paymentMode = PaymentMode.DUE
                        }) {
                            Text("Mark Full Due")
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Net Payable: ${FormatUtils.formatInr(netPayable)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Balance Due: ${FormatUtils.formatInr(balanceDue)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = if (balanceDue > 0) CrimsonAlert else EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = {
                                paymentMode = mode
                                if (mode == PaymentMode.DUE) {
                                    paidAutoSync = false
                                    paidText = "0"
                                }
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            // 4. Lab / Company Forwarding Details
            FormSectionCard(title = "4. Lab / Company Forwarding Details") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExposedDropdownMenuBox(
                        expanded = labDropdownExpanded,
                        onExpandedChange = { labDropdownExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedLab?.name ?: "In-House Lab",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Sent To Lab / Company") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = labDropdownExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = labDropdownExpanded,
                            onDismissRequest = { labDropdownExpanded = false }
                        ) {
                            partnerLabs.forEach { lab ->
                                DropdownMenuItem(
                                    text = { Text(lab.name) },
                                    onClick = {
                                        selectedLab = lab
                                        labDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showAddLabDialog = true },
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Lab")
                    }
                }

                Text("Sample Type Tags", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SampleType.entries.forEach { st ->
                        val isSelected = selectedSampleTypes.contains(st.label)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) selectedSampleTypes.remove(st.label)
                                else selectedSampleTypes.add(st.label)
                            },
                            label = { Text(st.label) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }

                Text("Sample Dispatch Status", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DispatchStatus.entries.forEach { status ->
                        FilterChip(
                            selected = dispatchStatus == status,
                            onClick = { dispatchStatus = status },
                            label = { Text(status.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks / Clinical Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { validateAndSave(openReceipt = false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_sample_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Sample")
                }
                Button(
                    onClick = { validateAndSave(openReceipt = true) },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("save_and_print_sample_button")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Print Slip")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDoctorPickerDialog) {
        SearchableDoctorDialog(
            doctors = doctors,
            selectedDoctor = selectedDoctor,
            onDismiss = { showDoctorPickerDialog = false },
            onSelect = {
                selectedDoctor = it
                syncedDoctorIdForMode = it.id
                if (it.commissionType != CommissionType.FIXED) {
                    commissionModeForSample = it.commissionType
                }
                commissionAutoSync = true
                showDoctorPickerDialog = false
            },
            onAddNew = {
                showDoctorPickerDialog = false
                showAddDoctorDialog = true
            }
        )
    }

    if (showAddDoctorDialog) {
        QuickDoctorDialog(
            onDismiss = { showAddDoctorDialog = false },
            onSave = { doc ->
                onAddDoctor(doc) { saved ->
                    selectedDoctor = saved
                    syncedDoctorIdForMode = saved.id
                    if (saved.commissionType != CommissionType.FIXED) {
                        commissionModeForSample = saved.commissionType
                    }
                    commissionAutoSync = true
                }
                showAddDoctorDialog = false
            }
        )
    }

    if (showAddLabDialog) {
        QuickPartnerLabDialog(
            onDismiss = { showAddLabDialog = false },
            onSave = { lab ->
                onAddPartnerLab(lab) { saved ->
                    selectedLab = saved
                }
                showAddLabDialog = false
            }
        )
    }

    if (showTestPickerDialog) {
        MultiTestPickerDialog(
            catalog = testCatalog,
            initiallySelected = selectedTests.toList(),
            onDismiss = { showTestPickerDialog = false },
            onConfirm = { picked, autoSampleTypes ->
                selectedTests.clear()
                selectedTests.addAll(picked)
                selectedAmountTexts.clear()
                picked.forEach { t ->
                    selectedAmountTexts[t.name] = formatEditableAmount(t.mrpRate)
                }
                autoSampleTypes.forEach { st ->
                    if (!selectedSampleTypes.contains(st)) {
                        selectedSampleTypes.add(st)
                    }
                }
                showTestPickerDialog = false
            }
        )
    }

    if (showCustomTestDialog) {
        QuickTestDialog(
            showSaveToCatalogOption = true,
            onDismiss = { showCustomTestDialog = false },
            onSave = { item, saveToCatalog ->
                if (saveToCatalog) {
                    onAddCatalogTest(item) { newId ->
                        val ordered = OrderedTest(
                            testId = newId,
                            name = item.name,
                            mrpRate = item.mrpRate,
                            b2bCost = item.b2bCost
                        )
                        selectedTests.add(ordered)
                        selectedAmountTexts[ordered.name] = formatEditableAmount(ordered.mrpRate)
                    }
                } else {
                    val ordered = OrderedTest(
                        testId = "",
                        name = item.name,
                        mrpRate = item.mrpRate,
                        b2bCost = item.b2bCost
                    )
                    selectedTests.add(ordered)
                    selectedAmountTexts[ordered.name] = formatEditableAmount(ordered.mrpRate)
                }
                if (!selectedSampleTypes.contains(item.defaultSampleType)) {
                    selectedSampleTypes.add(item.defaultSampleType)
                }
                showCustomTestDialog = false
            }
        )
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun SearchableDoctorDialog(
    doctors: List<DoctorItem>,
    selectedDoctor: DoctorItem?,
    onDismiss: () -> Unit,
    onSelect: (DoctorItem) -> Unit,
    onAddNew: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(doctors, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) doctors else doctors.filter {
            it.name.lowercase().contains(q) ||
                it.clinicName.lowercase().contains(q) ||
                it.specialty.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Referring Doctor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search doctor or clinic...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filtered.forEach { doc ->
                        val isSelected = selectedDoctor?.id == doc.id && selectedDoctor.name == doc.name
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(doc) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!doc.selfDirect && doc.commissionValue > 0) {
                                        val rateText = when (doc.commissionType) {
                                            CommissionType.PERCENTAGE -> {
                                                val v = if (doc.commissionValue % 1.0 == 0.0) "${doc.commissionValue.toInt()}%" else "${doc.commissionValue}%"
                                                "$v Direct"
                                            }
                                            CommissionType.AFTER_B2B_PERCENTAGE -> {
                                                val v = if (doc.commissionValue % 1.0 == 0.0) "${doc.commissionValue.toInt()}%" else "${doc.commissionValue}%"
                                                "$v (-B2B)"
                                            }
                                            CommissionType.FIXED -> FormatUtils.formatInr(doc.commissionValue)
                                        }
                                        Text(
                                            text = rateText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = IndigoInfo,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = "${doc.clinicName} • ${doc.specialty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAddNew) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add New Doctor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun formatEditableAmount(amount: Double): String {
    return if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
}

private fun filterDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (c in raw) {
        if (c.isDigit()) {
            sb.append(c)
        } else if (c == '.' && !hasDot) {
            hasDot = true
            sb.append(c)
        }
    }
    return sb.toString()
}

@Composable
private fun MultiTestPickerDialog(
    catalog: List<TestCatalogItem>,
    initiallySelected: List<OrderedTest>,
    onDismiss: () -> Unit,
    onConfirm: (selected: List<OrderedTest>, sampleTypes: Set<String>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val pickedMap = remember {
        mutableStateMapOf<String, OrderedTest>().apply {
            initiallySelected.forEach { put(it.name, it) }
        }
    }
    val amountTexts = remember {
        mutableStateMapOf<String, String>().apply {
            initiallySelected.forEach { put(it.name, formatEditableAmount(it.mrpRate)) }
        }
    }

    val filtered = remember(catalog, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) catalog else catalog.filter {
            it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    val selectedTotal = pickedMap.values.sumOf { it.mrpRate }

    fun toggleItem(item: TestCatalogItem, select: Boolean) {
        if (select) {
            pickedMap[item.name] = OrderedTest(
                testId = item.id,
                name = item.name,
                mrpRate = item.mrpRate,
                b2bCost = item.b2bCost
            )
            amountTexts[item.name] = formatEditableAmount(item.mrpRate)
        } else {
            pickedMap.remove(item.name)
            amountTexts.remove(item.name)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Select Diagnostic Tests")
                Text(
                    text = "${pickedMap.size} selected • Total ${FormatUtils.formatInr(selectedTotal)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search CBC, LFT, Thyroid...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier
                        .height(330.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filtered.forEach { item ->
                        val selectedOrder = pickedMap[item.name]
                        val isChecked = selectedOrder != null
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { toggleItem(item, !isChecked) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked -> toggleItem(item, checked) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${item.category} • ${item.defaultSampleType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.formatInr(selectedOrder?.mrpRate ?: item.mrpRate),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (isChecked && selectedOrder != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Manual Amount (₹):",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (selectedOrder.mrpRate != item.mrpRate) {
                                                TextButton(
                                                    onClick = {
                                                        pickedMap[item.name] = selectedOrder.copy(mrpRate = item.mrpRate)
                                                        amountTexts[item.name] = formatEditableAmount(item.mrpRate)
                                                    }
                                                ) {
                                                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            OutlinedTextField(
                                                value = amountTexts[item.name] ?: formatEditableAmount(selectedOrder.mrpRate),
                                                onValueChange = { raw ->
                                                    val filteredAmount = filterDecimalInput(raw)
                                                    amountTexts[item.name] = filteredAmount
                                                    val parsed = (filteredAmount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                                    pickedMap[item.name] = selectedOrder.copy(mrpRate = parsed)
                                                },
                                                prefix = { Text("₹") },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .width(112.dp)
                                                    .testTag("picker_amount_${item.name}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val chosen = pickedMap.values.toList()
                val autoTypes = catalog
                    .filter { pickedMap.containsKey(it.name) }
                    .map { it.defaultSampleType }
                    .toSet()
                onConfirm(chosen, autoTypes)
            }) {
                Text("Done (${pickedMap.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
