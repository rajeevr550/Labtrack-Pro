package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionType
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorReferralSummary
import com.example.data.model.LabForwardSummary
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.TestCatalogItem
import com.example.data.repository.CsvExportScope
import com.example.ui.components.ManualDoctorPaymentDialog
import com.example.ui.components.QuickDoctorDialog
import com.example.ui.components.QuickPartnerLabDialog
import com.example.ui.components.QuickTestDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.ClinicalTeal
import com.example.ui.theme.ClinicalTealContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessBg
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoInfoBg
import com.example.ui.theme.JetBrainsMono
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.util.FormatUtils
import com.example.util.UpdateCheckResult
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MastersSettingsScreen(
    tests: List<TestCatalogItem>,
    doctorSummaries: List<DoctorReferralSummary>,
    labSummaries: List<LabForwardSummary>,
    centerSettings: CenterSettings,
    currentUserId: String,
    currentUserEmail: String,
    detectedUpdate: AppUpdateInfo? = null,
    onOpenUpdateDialog: (AppUpdateInfo) -> Unit = {},
    initialTab: Int = 0,
    onConsumeInitialTab: () -> Unit = {},
    onSaveTest: (TestCatalogItem) -> Unit,
    onDeleteTest: (TestCatalogItem) -> Unit,
    onSaveDoctor: (DoctorItem) -> Unit,
    onDeleteDoctor: (DoctorItem) -> Unit,
    onSettleDoctorCommission: (DoctorItem) -> Unit,
    onManualPayDoctor: (DoctorItem, Double, PaymentMode, String) -> Unit,
    onOpenDoctorStatement: (DoctorItem) -> Unit,
    onSaveLab: (PartnerLabItem) -> Unit,
    onDeleteLab: (PartnerLabItem) -> Unit,
    onSaveCenterSettings: (CenterSettings) -> Unit,
    onJoinCenterByCode: (String, (Boolean) -> Unit) -> Unit,
    onSwitchToOwnCenter: () -> Unit,
    onSignOut: () -> Unit,
    onGenerateCsv: (CsvExportScope) -> String,
    onGenerateBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    LaunchedEffect(initialTab) {
        if (initialTab in 0..3) {
            selectedTab = initialTab
            onConsumeInitialTab()
        }
    }
    val tabs = listOf("Tests", "Doctors", "Labs", "Sync & Reports")

    var editingTest by remember { mutableStateOf<TestCatalogItem?>(null) }
    var showAddTestDialog by remember { mutableStateOf(false) }

    var editingDoctor by remember { mutableStateOf<DoctorItem?>(null) }
    var showAddDoctorDialog by remember { mutableStateOf(false) }

    var editingLab by remember { mutableStateOf<PartnerLabItem?>(null) }
    var showAddLabDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("masters_tab_$index")
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> TestsMasterTab(
                    tests = tests,
                    onAddClick = { showAddTestDialog = true },
                    onEditClick = { editingTest = it },
                    onDeleteClick = onDeleteTest
                )
                1 -> DoctorsMasterTab(
                    summaries = doctorSummaries,
                    onAddClick = { showAddDoctorDialog = true },
                    onEditClick = { editingDoctor = it },
                    onDeleteClick = onDeleteDoctor,
                    onSettleCommission = onSettleDoctorCommission,
                    onManualPayDoctor = onManualPayDoctor,
                    onOpenStatement = onOpenDoctorStatement
                )
                2 -> LabsMasterTab(
                    summaries = labSummaries,
                    onAddClick = { showAddLabDialog = true },
                    onEditClick = { editingLab = it },
                    onDeleteClick = onDeleteLab
                )
                3 -> ReportsBackupTab(
                    centerSettings = centerSettings,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    detectedUpdate = detectedUpdate,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                    onSaveCenterSettings = onSaveCenterSettings,
                    onJoinCenterByCode = onJoinCenterByCode,
                    onSwitchToOwnCenter = onSwitchToOwnCenter,
                    onSignOut = onSignOut,
                    onGenerateCsv = onGenerateCsv,
                    onGenerateBackupJson = onGenerateBackupJson,
                    onRestoreBackupJson = onRestoreBackupJson,
                    onShowMessage = onShowMessage
                )
            }
        }
    }

    if (showAddTestDialog || editingTest != null) {
        QuickTestDialog(
            initialTest = editingTest,
            showSaveToCatalogOption = false,
            onDismiss = {
                showAddTestDialog = false
                editingTest = null
            },
            onSave = { item, _ ->
                onSaveTest(item)
                showAddTestDialog = false
                editingTest = null
            }
        )
    }

    if (showAddDoctorDialog || editingDoctor != null) {
        QuickDoctorDialog(
            initialDoctor = editingDoctor,
            onDismiss = {
                showAddDoctorDialog = false
                editingDoctor = null
            },
            onSave = { doc ->
                onSaveDoctor(doc)
                showAddDoctorDialog = false
                editingDoctor = null
            }
        )
    }

    if (showAddLabDialog || editingLab != null) {
        QuickPartnerLabDialog(
            initialLab = editingLab,
            onDismiss = {
                showAddLabDialog = false
                editingLab = null
            },
            onSave = { lab ->
                onSaveLab(lab)
                showAddLabDialog = false
                editingLab = null
            }
        )
    }
}

@Composable
private fun TestsMasterTab(
    tests: List<TestCatalogItem>,
    onAddClick: () -> Unit,
    onEditClick: (TestCatalogItem) -> Unit,
    onDeleteClick: (TestCatalogItem) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(tests, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) tests else tests.filter {
            it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search test catalog...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onAddClick,
                    modifier = Modifier.height(54.dp).testTag("add_master_test_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Test")
                }
            }
        }

        items(filtered, key = { it.id }) { test ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = null,
                            tint = ClinicalTeal,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = test.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${test.category} • Specimen: ${test.defaultSampleType}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "MRP: ${FormatUtils.formatInr(test.mrpRate)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = ClinicalTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "B2B: ${FormatUtils.formatInr(test.b2bCost)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row {
                        IconButton(onClick = { onEditClick(test) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit test")
                        }
                        IconButton(onClick = { onDeleteClick(test) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete test", tint = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoctorsMasterTab(
    summaries: List<DoctorReferralSummary>,
    onAddClick: () -> Unit,
    onEditClick: (DoctorItem) -> Unit,
    onDeleteClick: (DoctorItem) -> Unit,
    onSettleCommission: (DoctorItem) -> Unit,
    onManualPayDoctor: (DoctorItem, Double, PaymentMode, String) -> Unit,
    onOpenStatement: (DoctorItem) -> Unit
) {
    var settleTarget by remember { mutableStateOf<DoctorReferralSummary?>(null) }
    var manualPayTarget by remember { mutableStateOf<DoctorReferralSummary?>(null) }

    val totalPendingAll = remember(summaries) { summaries.sumOf { it.commissionPending } }
    val totalPaidAll = remember(summaries) { summaries.sumOf { it.commissionPaid } }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Referring Doctors & Commission", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Commission rates, referral counts & pending payouts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onAddClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Doctor")
                }
            }
        }

        if (totalPendingAll > 0.0 || totalPaidAll > 0.0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = IndigoInfoBg.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, IndigoInfo.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Pending Commission Payable", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = FormatUtils.formatInr(totalPendingAll),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                color = if (totalPendingAll > 0) AmberWarning else EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Paid Out", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = FormatUtils.formatInr(totalPaidAll),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        items(summaries, key = { it.doctor.id }) { summary ->
            val doc = summary.doctor
            val rateLabel = when {
                doc.selfDirect || doc.commissionValue <= 0.0 -> "No Commission"
                doc.commissionType == CommissionType.PERCENTAGE -> "${doc.commissionValue.toInt()}% Direct"
                doc.commissionType == CommissionType.AFTER_B2B_PERCENTAGE -> "${doc.commissionValue.toInt()}% (-B2B)"
                else -> "${FormatUtils.formatInr(doc.commissionValue)}/case"
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalHospital,
                                contentDescription = null,
                                tint = ClinicalTeal
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(doc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${doc.clinicName} • ${doc.specialty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!doc.selfDirect) {
                            Row {
                                IconButton(onClick = { onEditClick(doc) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit doctor")
                                }
                                IconButton(onClick = { onDeleteClick(doc) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete doctor", tint = CrimsonAlert)
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = rateLabel,
                            containerColor = IndigoInfoBg,
                            contentColor = IndigoInfo
                        )
                        StatusPill(
                            text = "${summary.referralCount} Referrals",
                            containerColor = ClinicalTealContainer,
                            contentColor = ClinicalTeal
                        )
                        StatusPill(
                            text = "Rev ${FormatUtils.formatInr(summary.totalRevenue)}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (summary.totalCommissionEarned > 0.0 || summary.commissionPaid > 0.0) {
                            StatusPill(
                                text = "Paid ${FormatUtils.formatInr(summary.commissionPaid)}",
                                containerColor = EmeraldSuccessBg,
                                contentColor = EmeraldSuccess
                            )
                        }
                        if (summary.totalCommissionEarned > 0.0) {
                            StatusPill(
                                text = "Pending ${FormatUtils.formatInr(summary.commissionPending)}",
                                containerColor = if (summary.commissionPending > 0.0) AmberWarningBg else EmeraldSuccessBg,
                                contentColor = if (summary.commissionPending > 0.0) AmberWarning else EmeraldSuccess
                            )
                        }
                    }

                    if (summary.referralCount > 0 || !doc.selfDirect) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenStatement(doc) },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("doctor_statement_${doc.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Statement")
                            }
                            if (!doc.selfDirect) {
                                OutlinedButton(
                                    onClick = { manualPayTarget = summary },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ClinicalTeal),
                                    border = BorderStroke(1.dp, ClinicalTeal.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("manual_pay_doc_${doc.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Payments,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Manual Pay")
                                }
                            }
                            if (summary.commissionPending > 0.0) {
                                Button(
                                    onClick = { settleTarget = summary },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("settle_comm_${doc.id}")
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Settle (${FormatUtils.formatInr(summary.commissionPending)})")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    settleTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text("Settle Doctor Commission?") },
            text = {
                Text(
                    "Mark remaining pending balance (${FormatUtils.formatInr(target.commissionPending)}) " +
                        "for ${target.doctor.name} as PAID?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSettleCommission(target.doctor)
                        settleTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) {
                    Text("Mark Paid")
                }
            },
            dismissButton = {
                TextButton(onClick = { settleTarget = null }) { Text("Cancel") }
            }
        )
    }

    manualPayTarget?.let { target ->
        ManualDoctorPaymentDialog(
            doctor = target.doctor,
            pendingAmount = target.commissionPending,
            paidSoFar = target.commissionPaid,
            onDismiss = { manualPayTarget = null },
            onConfirmPay = { amount, mode, notes ->
                onManualPayDoctor(target.doctor, amount, mode, notes)
                manualPayTarget = null
            }
        )
    }
}

@Composable
private fun LabsMasterTab(
    summaries: List<LabForwardSummary>,
    onAddClick: () -> Unit,
    onEditClick: (PartnerLabItem) -> Unit,
    onDeleteClick: (PartnerLabItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Partner Labs & Companies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "View samples forwarded & B2B cost per lab",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onAddClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Lab")
                }
            }
        }

        items(summaries, key = { it.lab.id }) { summary ->
            val lab = summary.lab
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Business,
                            contentDescription = null,
                            tint = IndigoInfo
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(lab.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (lab.contactPerson.isNotBlank() || lab.phone.isNotBlank()) {
                                Text(
                                    text = listOf(lab.contactPerson, lab.phone).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(
                                    text = "${summary.sampleCount} Samples",
                                    containerColor = IndigoInfoBg,
                                    contentColor = IndigoInfo
                                )
                                StatusPill(
                                    text = "B2B ${FormatUtils.formatInr(summary.totalB2bCost)}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (!lab.inHouse) {
                        Row {
                            IconButton(onClick = { onEditClick(lab) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit lab")
                            }
                            IconButton(onClick = { onDeleteClick(lab) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete lab", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsBackupTab(
    centerSettings: CenterSettings,
    currentUserId: String,
    currentUserEmail: String,
    detectedUpdate: AppUpdateInfo?,
    onOpenUpdateDialog: (AppUpdateInfo) -> Unit,
    onSaveCenterSettings: (CenterSettings) -> Unit,
    onJoinCenterByCode: (String, (Boolean) -> Unit) -> Unit,
    onSwitchToOwnCenter: () -> Unit,
    onSignOut: () -> Unit,
    onGenerateCsv: (CsvExportScope) -> String,
    onGenerateBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var csvScope by remember { mutableStateOf(CsvExportScope.TODAY) }
    var joinCodeInput by remember { mutableStateOf("") }
    var isJoiningCenter by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }

    var centerName by remember(centerSettings) { mutableStateOf(centerSettings.centerName) }
    var centerAddress by remember(centerSettings) { mutableStateOf(centerSettings.centerAddress) }
    var centerPhone by remember(centerSettings) { mutableStateOf(centerSettings.centerPhone) }
    var deliveryWindow by remember(centerSettings) { mutableStateOf(centerSettings.defaultDeliveryWindow) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = onGenerateCsv(csvScope)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    onShowMessage("CSV report saved successfully.")
                } catch (e: Exception) {
                    onShowMessage("Failed to save CSV: ${e.message}")
                }
            }
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onGenerateBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    onShowMessage("JSON backup saved successfully.")
                } catch (e: Exception) {
                    onShowMessage("Backup failed: ${e.message}")
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: ""
                    if (content.isNotBlank()) {
                        onRestoreBackupJson(content)
                    } else {
                        onShowMessage("Selected file is empty.")
                    }
                } catch (e: Exception) {
                    onShowMessage("Unable to read backup file: ${e.message}")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 920.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 3-Mobile Real-Time Cloud Sync Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ClinicalTeal.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = ClinicalTeal
                            )
                            Text(
                                text = "3-Mobile Real-Time Sync",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(
                            text = "${centerSettings.memberUids.size.coerceAtLeast(1)} Device(s)",
                            containerColor = EmeraldSuccessBg,
                            contentColor = EmeraldSuccess,
                            leadingIcon = Icons.Default.CheckCircle
                        )
                    }

                    Text(
                        text = "Same Google account par 3 mobiles login karein — ya neeche diye Sync Code ko doosre phone me enter karke staff accounts connect karein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (currentUserEmail.isNotBlank()) {
                        Text(
                            text = "Signed in: $currentUserEmail",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (centerSettings.joinCode.isNotBlank()) {
                        Surface(
                            color = ClinicalTealContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "CENTER SYNC CODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ClinicalTeal
                                    )
                                    Text(
                                        text = centerSettings.joinCode,
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                        color = ClinicalTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("LabTrack Sync Code", centerSettings.joinCode))
                                            onShowMessage("Sync code ${centerSettings.joinCode} copied!")
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Sync Code", tint = ClinicalTeal)
                                    }
                                    IconButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Join our LabTrack Pro center (${centerSettings.centerName}) on your phone! " +
                                                        "Sign in with Google, open Masters -> Sync & Reports, and enter Sync Code: ${centerSettings.joinCode}"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share Sync Code"))
                                        }
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share Sync Code", tint = ClinicalTeal)
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase().take(6) },
                            label = { Text("Enter 6-Char Sync Code") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_center_code_input")
                        )
                        Button(
                            onClick = {
                                isJoiningCenter = true
                                onJoinCenterByCode(joinCodeInput) { ok ->
                                    isJoiningCenter = false
                                    if (ok) joinCodeInput = ""
                                }
                            },
                            enabled = joinCodeInput.trim().length == 6 && !isJoiningCenter,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("join_center_button")
                        ) {
                            Text(if (isJoiningCenter) "Joining..." else "Join")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (centerSettings.id.isNotBlank() && centerSettings.id != currentUserId) {
                            TextButton(onClick = onSwitchToOwnCenter) {
                                Text("Switch to My Own Center")
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        // GitHub App Update Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (detectedUpdate != null) EmeraldSuccess.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = if (detectedUpdate != null) EmeraldSuccess else ClinicalTeal
                            )
                            Text(
                                text = "App Updates (GitHub)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(
                            text = if (detectedUpdate != null) "v${detectedUpdate.versionName} Ready"
                            else "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                            containerColor = if (detectedUpdate != null) EmeraldSuccessBg else ClinicalTealContainer,
                            contentColor = if (detectedUpdate != null) EmeraldSuccess else ClinicalTeal
                        )
                    }

                    var updateStatusNote by remember { mutableStateOf<String?>(null) }

                    Text(
                        text = if (detectedUpdate != null) {
                            "New update v${detectedUpdate.versionName} (Build ${detectedUpdate.versionCode}) is ready from your GitHub push. Download & install directly over this app."
                        } else {
                            "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Repo: ${BuildConfig.GITHUB_REPO}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    updateStatusNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!isCheckingUpdate) {
                                    isCheckingUpdate = true
                                    updateStatusNote = null
                                    scope.launch {
                                        val result = AppUpdateChecker.checkForUpdate()
                                        isCheckingUpdate = false
                                        when (result) {
                                            is UpdateCheckResult.UpdateAvailable -> {
                                                updateStatusNote = null
                                                onOpenUpdateDialog(result.info)
                                            }
                                            is UpdateCheckResult.UpToDate -> {
                                                val msg = if (result.remoteVersionCode != null && !result.remoteVersionName.isNullOrBlank()) {
                                                    "Already up to date! Installed v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}), GitHub latest: v${result.remoteVersionName} (#${result.remoteVersionCode})"
                                                } else {
                                                    "LabTrack Pro v${BuildConfig.VERSION_NAME} is already up to date!"
                                                }
                                                onShowMessage(msg)
                                            }
                                            is UpdateCheckResult.Error -> {
                                                updateStatusNote = result.message
                                                onShowMessage("Update check failed: ${result.message}")
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isCheckingUpdate,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_update_button")
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking...")
                            } else {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check Update")
                            }
                        }

                        if (detectedUpdate != null) {
                            Button(
                                onClick = {
                                    val opened = AppUpdateChecker.openApkDownloadInBrowser(
                                        context,
                                        detectedUpdate.downloadUrl
                                    )
                                    if (!opened) {
                                        AppUpdateChecker.openApkDownloadInBrowser(
                                            context,
                                            detectedUpdate.releasePageUrl
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_download_update_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download APK")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    AppUpdateChecker.openApkDownloadInBrowser(
                                        context,
                                        AppUpdateChecker.releasePageUrl()
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_releases_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Releases")
                            }
                        }
                    }
                }
            }
        }

        // Web Browser Companion (PC / Laptop / Any Browser)
        item {
            val webUrl = remember { AppUpdateChecker.webAppUrl() }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Web Browser App (PC / Laptop)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Open LabTrack Pro in Chrome on any computer or browser — live-synced with this exact center.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = webUrl,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = ClinicalTeal
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { AppUpdateChecker.openApkDownloadInBrowser(context, webUrl) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_web_app_button")
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Web App")
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("LabTrack Pro Web URL", webUrl))
                                onShowMessage("Web App link copied!")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_web_app_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Link")
                        }
                    }
                }
            }
        }

        // Export to Excel / CSV
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Export to Excel / CSV",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Download or share patient, doctor referral, lab forwarding, and payment records as an Excel-compatible CSV file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CsvExportScope.entries.forEach { option ->
                            FilterChip(
                                selected = csvScope == option,
                                onClick = { csvScope = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
                                saveCsvLauncher.launch("LabTrack_${csvScope.name.lowercase()}_$stamp.csv")
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val csv = onGenerateCsv(csvScope)
                                    shareExportFile(
                                        context = context,
                                        fileName = "LabTrack_${csvScope.name.lowercase()}.csv",
                                        mimeType = "text/csv",
                                        content = csv,
                                        onError = onShowMessage
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                    }
                }
            }
        }

        // JSON Backup & Restore
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cloud & JSON Backup",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Data syncs live to Cloud Firestore across connected phones. Export or restore a JSON archive anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                saveBackupLauncher.launch("LabTrack_Backup_$stamp.json")
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("backup_json_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_json_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }
                }
            }
        }

        // Center Profile Settings
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Diagnostic Center Profile (Receipt Header)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = centerName,
                        onValueChange = { centerName = it },
                        label = { Text("Center Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = centerAddress,
                        onValueChange = { centerAddress = it },
                        label = { Text("Center Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = centerPhone,
                        onValueChange = { centerPhone = it },
                        label = { Text("Center Contact Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deliveryWindow,
                        onValueChange = { deliveryWindow = it },
                        label = { Text("Expected Report Delivery Time") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Button(
                        onClick = {
                            onSaveCenterSettings(
                                CenterSettings(
                                    centerName = centerName.trim().ifBlank { "LabTrack Diagnostic Center" },
                                    centerAddress = centerAddress.trim(),
                                    centerPhone = centerPhone.trim(),
                                    defaultDeliveryWindow = deliveryWindow.trim().ifBlank { "Same Day 6:00 PM" }
                                )
                            )
                        },
                        modifier = Modifier.align(Alignment.End).height(48.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Center Profile")
                    }
                }
            }
        }
    }
}

private fun shareExportFile(
    context: Context,
    fileName: String,
    mimeType: String,
    content: String,
    onError: (String) -> Unit
) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Export"))
    } catch (e: Exception) {
        onError("Share failed: ${e.message}")
    }
}
