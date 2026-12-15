package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionBalanceCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorPaymentRecord
import com.example.data.model.PaymentMode
import com.example.data.model.SampleRecord
import com.example.data.model.StatementCommissionFilter
import com.example.data.model.StatementPeriodFilter
import com.example.ui.components.ManualDoctorPaymentDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.openDoctorWhatsAppStatement
import com.example.ui.components.printDoctorStatementWithAndroidPrint
import com.example.ui.components.shareDoctorStatementText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.ClinicalTeal
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessBg
import com.example.ui.theme.JetBrainsMono
import com.example.util.FormatUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorStatementScreen(
    doctor: DoctorItem,
    center: CenterSettings,
    doctorSamples: List<SampleRecord>,
    doctorPayments: List<DoctorPaymentRecord> = emptyList(),
    onToggleCaseCommission: (SampleRecord) -> Unit,
    onSettlePendingCases: (List<SampleRecord>, Double) -> Unit,
    onRecordManualPayment: (Double, PaymentMode, String) -> Unit = { _, _, _ -> },
    onDeleteManualPayment: (DoctorPaymentRecord) -> Unit = {},
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current

    BackHandler(onBack = onDismiss)

    var periodFilter by remember { mutableStateOf(StatementPeriodFilter.THIS_MONTH) }
    var statusFilter by remember { mutableStateOf(StatementCommissionFilter.ALL) }
    var showSettleConfirm by remember { mutableStateOf(false) }
    var showManualPayDialog by remember { mutableStateOf(false) }
    var deletePaymentTarget by remember { mutableStateOf<DoctorPaymentRecord?>(null) }

    val now = remember { System.currentTimeMillis() }

    val periodLabel = remember(periodFilter, now) {
        when (periodFilter) {
            StatementPeriodFilter.THIS_MONTH -> FormatUtils.formatMonthYear(now)
            StatementPeriodFilter.LAST_MONTH -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.MONTH, -1)
                }
                FormatUtils.formatMonthYear(cal.timeInMillis)
            }
            StatementPeriodFilter.TODAY -> FormatUtils.formatDateOnly(now)
            StatementPeriodFilter.ALL_TIME -> "All Time"
        }
    }

    val filteredSamples = remember(doctorSamples, periodFilter, statusFilter, now) {
        doctorSamples.filter { sample ->
            val matchesPeriod = when (periodFilter) {
                StatementPeriodFilter.THIS_MONTH -> FormatUtils.isSameMonth(sample.collectedAtMillis, now)
                StatementPeriodFilter.LAST_MONTH -> FormatUtils.isLastMonth(sample.collectedAtMillis, now)
                StatementPeriodFilter.TODAY -> FormatUtils.isSameDay(sample.collectedAtMillis, now)
                StatementPeriodFilter.ALL_TIME -> true
            }
            val matchesStatus = when (statusFilter) {
                StatementCommissionFilter.ALL -> true
                StatementCommissionFilter.UNPAID -> sample.commissionStatus == CommissionStatus.UNPAID
                StatementCommissionFilter.PAID -> sample.commissionStatus == CommissionStatus.PAID
            }
            matchesPeriod && matchesStatus
        }.sortedByDescending { it.collectedAtMillis }
    }

    val filteredPayments = remember(doctorPayments, periodFilter, now) {
        doctorPayments.filter { payment ->
            when (periodFilter) {
                StatementPeriodFilter.THIS_MONTH -> FormatUtils.isSameMonth(payment.paidAtMillis, now)
                StatementPeriodFilter.LAST_MONTH -> FormatUtils.isLastMonth(payment.paidAtMillis, now)
                StatementPeriodFilter.TODAY -> FormatUtils.isSameDay(payment.paidAtMillis, now)
                StatementPeriodFilter.ALL_TIME -> true
            }
        }.sortedByDescending { it.paidAtMillis }
    }

    val totalBilling = remember(filteredSamples) { filteredSamples.sumOf { it.netPayable } }
    val totalCommission = remember(filteredSamples) { filteredSamples.sumOf { it.doctorCommission } }
    val pendingCases = remember(filteredSamples) {
        filteredSamples.filter { it.commissionStatus == CommissionStatus.UNPAID && it.doctorCommission > 0.0 }
    }
    val (paidCommission, pendingCommission) = remember(filteredSamples, filteredPayments, statusFilter) {
        CommissionBalanceCalculator.computeStatementTotals(
            filteredSamples = filteredSamples,
            filteredPayments = filteredPayments,
            statusFilter = statusFilter
        )
    }

    val hasWhatsAppPhone = remember(doctor.phone) {
        doctor.phone.filter { it.isDigit() }.length >= 10
    }

    val rateLabel = remember(doctor) {
        val pct = if (doctor.commissionValue % 1.0 == 0.0) {
            doctor.commissionValue.toInt().toString()
        } else {
            doctor.commissionValue.toString()
        }
        when {
            doctor.selfDirect || doctor.commissionValue <= 0.0 -> "No Commission"
            doctor.commissionType == CommissionType.PERCENTAGE -> "$pct% Direct (Net Bill)"
            doctor.commissionType == CommissionType.AFTER_B2B_PERCENTAGE -> "$pct% (After B2B Minus)"
            else -> "${FormatUtils.formatInr(doctor.commissionValue)} / case"
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Commission Statement",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = doctor.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close statement")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                shareDoctorStatementText(
                                    context = context,
                                    doctor = doctor,
                                    center = center,
                                    samples = filteredSamples,
                                    periodLabel = periodLabel,
                                    statusFilterLabel = statusFilter.label,
                                    manualPayments = filteredPayments,
                                    statusFilter = statusFilter
                                )
                            },
                            modifier = Modifier.testTag("share_statement_icon_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share statement text")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (hasWhatsAppPhone) {
                                        openDoctorWhatsAppStatement(
                                            context = context,
                                            doctor = doctor,
                                            center = center,
                                            samples = filteredSamples,
                                            periodLabel = periodLabel,
                                            statusFilterLabel = statusFilter.label,
                                            onError = onError,
                                            manualPayments = filteredPayments,
                                            statusFilter = statusFilter
                                        )
                                    } else {
                                        shareDoctorStatementText(
                                            context = context,
                                            doctor = doctor,
                                            center = center,
                                            samples = filteredSamples,
                                            periodLabel = periodLabel,
                                            statusFilterLabel = statusFilter.label,
                                            manualPayments = filteredPayments,
                                            statusFilter = statusFilter
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("whatsapp_statement_button")
                            ) {
                                Icon(
                                    imageVector = if (hasWhatsAppPhone) Icons.AutoMirrored.Filled.Chat else Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasWhatsAppPhone) "WhatsApp" else "Share Text",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Button(
                                onClick = {
                                    printDoctorStatementWithAndroidPrint(
                                        context = context,
                                        doctor = doctor,
                                        center = center,
                                        samples = filteredSamples,
                                        periodLabel = periodLabel,
                                        statusFilterLabel = statusFilter.label,
                                        onError = onError,
                                        manualPayments = filteredPayments,
                                        statusFilter = statusFilter
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("print_statement_pdf_button")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Print / Save PDF", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Filter Bar
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatementPeriodFilter.entries.forEach { period ->
                            FilterChip(
                                selected = periodFilter == period,
                                onClick = { periodFilter = period },
                                label = { Text(period.label) },
                                modifier = Modifier.testTag("statement_period_${period.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatementCommissionFilter.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st.label) },
                                modifier = Modifier.testTag("statement_status_${st.name.lowercase()}")
                            )
                        }
                    }
                }

                // Printable / Shareable Statement Sheet Card
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = center.centerName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFF0B646A),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${center.centerAddress} • Ph: ${center.centerPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF475569),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFCCFBF1)
                            ) {
                                Text(
                                    text = "DOCTOR COMMISSION STATEMENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF042F2E),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFF0B646A), thickness = 1.5.dp)

                        StatementMetaRow("Doctor", doctor.name)
                        if (doctor.clinicName.isNotBlank()) {
                            StatementMetaRow("Clinic", doctor.clinicName)
                        }
                        if (doctor.phone.isNotBlank()) {
                            StatementMetaRow("Mobile", doctor.phone)
                        }
                        StatementMetaRow("Commission Rate", rateLabel)
                        StatementMetaRow("Period", "$periodLabel (${statusFilter.label})")

                        // 2x2 Summary Box
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatementKpiCell(
                                        label = "Referred Cases",
                                        value = "${filteredSamples.size}",
                                        valueColor = Color(0xFF0F172A),
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatementKpiCell(
                                        label = "Net Billing",
                                        value = FormatUtils.formatInr(totalBilling),
                                        valueColor = Color(0xFF0F172A),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatementKpiCell(
                                        label = "Paid Comm.",
                                        value = FormatUtils.formatInr(paidCommission),
                                        valueColor = EmeraldSuccess,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatementKpiCell(
                                        label = "Pending Payable",
                                        value = FormatUtils.formatInr(pendingCommission),
                                        valueColor = if (pendingCommission > 0.0) AmberWarning else EmeraldSuccess,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CASE BREAKDOWN",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap badge to toggle Paid",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        if (filteredSamples.isEmpty()) {
                            Surface(
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No referral cases found for $periodLabel (${statusFilter.label}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            filteredSamples.forEachIndexed { idx, sample ->
                                val testsText = sample.selectedTests.joinToString(", ") { it.name }.ifBlank { "-" }
                                val isPaid = sample.commissionStatus == CommissionStatus.PAID
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${sample.patientName} (${sample.age}y/${sample.gender.label})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color(0xFF0F172A),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${sample.sampleId} • ${FormatUtils.formatDateOnly(sample.collectedAtMillis)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                color = Color(0xFF475569)
                                            )
                                            Text(
                                                text = testsText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF64748B),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = FormatUtils.formatInr(sample.doctorCommission),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                                color = Color(0xFF0F172A),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Bill ${FormatUtils.formatInr(sample.netPayable)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                color = Color(0xFF64748B)
                                            )
                                            StatusPill(
                                                text = if (isPaid) "PAID" else "PENDING",
                                                containerColor = if (isPaid) EmeraldSuccessBg else AmberWarningBg,
                                                contentColor = if (isPaid) EmeraldSuccess else AmberWarning,
                                                onClick = { onToggleCaseCommission(sample) }
                                            )
                                        }
                                    }
                                    if (idx < filteredSamples.lastIndex) {
                                        HorizontalDivider(color = Color(0xFFE2E8F0))
                                    }
                                }
                            }
                        }

                        if (filteredPayments.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                            Text(
                                text = "MANUAL PAYMENTS RECORDED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF0B646A),
                                fontWeight = FontWeight.Bold
                            )
                            filteredPayments.forEachIndexed { pIdx, payment ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${FormatUtils.formatDateOnly(payment.paidAtMillis)} • ${payment.paymentMode.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF0F172A),
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (payment.notes.isNotBlank()) {
                                            Text(
                                                text = payment.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = FormatUtils.formatInr(payment.amount),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = { deletePaymentTarget = payment },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove payment entry",
                                                tint = CrimsonAlert,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (pIdx < filteredPayments.lastIndex) {
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                }
                            }
                        }

                        HorizontalDivider(color = Color(0xFF0F172A), thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total Commission",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = FormatUtils.formatInr(totalCommission),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = Color(0xFF0B646A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Pending Balance Payable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF334155),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = FormatUtils.formatInr(pendingCommission),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                color = if (pendingCommission > 0.0) AmberWarning else EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (!doctor.selfDirect || pendingCommission > 0.0) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .widthIn(max = 560.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!doctor.selfDirect) {
                            OutlinedButton(
                                onClick = { showManualPayDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ClinicalTeal),
                                border = BorderStroke(1.dp, ClinicalTeal.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("statement_manual_pay_button")
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Manual Pay", maxLines = 1, softWrap = false)
                            }
                        }
                        if (pendingCommission > 0.0) {
                            Button(
                                onClick = { showSettleConfirm = true },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("statement_settle_pending_button")
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Settle (${FormatUtils.formatInr(pendingCommission)})",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showSettleConfirm) {
        AlertDialog(
            onDismissRequest = { showSettleConfirm = false },
            title = { Text("Settle Statement Commission?") },
            text = {
                Text(
                    "Settle pending balance (${FormatUtils.formatInr(pendingCommission)}) " +
                        "for ${doctor.name} ($periodLabel) as PAID?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSettlePendingCases(pendingCases, pendingCommission)
                        showSettleConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) {
                    Text("Mark Paid")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettleConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showManualPayDialog) {
        ManualDoctorPaymentDialog(
            doctor = doctor,
            pendingAmount = pendingCommission,
            paidSoFar = paidCommission,
            onDismiss = { showManualPayDialog = false },
            onConfirmPay = { amount, mode, notes ->
                onRecordManualPayment(amount, mode, notes)
                showManualPayDialog = false
            }
        )
    }

    deletePaymentTarget?.let { payment ->
        AlertDialog(
            onDismissRequest = { deletePaymentTarget = null },
            title = { Text("Delete Payment Entry?") },
            text = {
                Text(
                    "Remove ${FormatUtils.formatInr(payment.amount)} (${payment.paymentMode.label}) " +
                        "recorded on ${FormatUtils.formatDateOnly(payment.paidAtMillis)}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteManualPayment(payment)
                        deletePaymentTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePaymentTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatementMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF64748B)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun StatementKpiCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF64748B)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}
