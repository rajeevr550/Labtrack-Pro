package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionStatus
import com.example.data.model.DispatchStatus
import com.example.data.model.PaymentMode
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.data.model.TrackingFilter
import com.example.ui.components.ChangeSampleIdDialog
import com.example.ui.components.CollectDueDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.openWhatsAppNotification
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.ClinicalTeal
import com.example.ui.theme.ClinicalTealContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonAlertBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessBg
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoInfoBg
import com.example.ui.theme.JetBrainsMono
import com.example.util.FormatUtils

@Composable
fun TrackingScreen(
    allSamples: List<SampleRecord>,
    filteredSamples: List<SampleRecord>,
    searchQuery: String,
    selectedFilter: TrackingFilter,
    centerSettings: CenterSettings,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (TrackingFilter) -> Unit,
    onToggleReportDelivery: (SampleRecord) -> Unit,
    onUpdateDispatchStatus: (SampleRecord, DispatchStatus) -> Unit,
    onCollectBalanceDue: (SampleRecord, PaymentMode) -> Unit,
    onToggleCommissionPaid: (SampleRecord) -> Unit,
    onOpenReceipt: (SampleRecord) -> Unit,
    onEditSample: (SampleRecord) -> Unit,
    onChangeSampleId: (SampleRecord, String) -> Unit = { _, _ -> },
    onDeleteSample: (SampleRecord) -> Unit,
    onNewSampleClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sampleForDueCollection by remember { mutableStateOf<SampleRecord?>(null) }
    var sampleForDeleteConfirm by remember { mutableStateOf<SampleRecord?>(null) }
    var sampleForIdChange by remember { mutableStateOf<SampleRecord?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search & Filter Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search patient, mobile, sample ID, doctor, lab...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracking_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TrackingFilter.entries) { filter ->
                        val count = when (filter) {
                            TrackingFilter.ALL -> allSamples.size
                            TrackingFilter.UNDELIVERED -> allSamples.count { it.reportStatus == ReportStatus.UNDELIVERED }
                            TrackingFilter.DELIVERED -> allSamples.count { it.reportStatus == ReportStatus.DELIVERED }
                            TrackingFilter.PENDING_DISPATCH -> allSamples.count { it.dispatchStatus != DispatchStatus.REPORT_RECEIVED }
                            TrackingFilter.PAYMENT_DUE -> allSamples.count { it.balanceDue > 0.0 }
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text("${filter.label} ($count)") },
                            modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredSamples.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (allSamples.isEmpty()) "No sample records yet" else "No matching records",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (allSamples.isEmpty()) "Tap '+ New Sample Entry' to register your first patient sample."
                        else "Try clearing the search query or switching filter tabs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (allSamples.isEmpty()) {
                        Button(onClick = onNewSampleClick, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ New Sample Entry")
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (maxWidth >= 820.dp) 2 else 1
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItems(filteredSamples, key = { it.id }) { sample ->
                        SampleTrackingCard(
                            sample = sample,
                            onToggleDelivery = { onToggleReportDelivery(sample) },
                            onDispatchStatusSelected = { status -> onUpdateDispatchStatus(sample, status) },
                            onCollectDue = { sampleForDueCollection = sample },
                            onToggleCommissionPaid = { onToggleCommissionPaid(sample) },
                            onWhatsAppClick = {
                                openWhatsAppNotification(context, sample, centerSettings, onShowMessage)
                            },
                            onPrintReceipt = { onOpenReceipt(sample) },
                            onEdit = { onEditSample(sample) },
                            onChangeSampleId = { sampleForIdChange = sample },
                            onDelete = { sampleForDeleteConfirm = sample }
                        )
                    }
                }
            }
        }
    }

    sampleForDueCollection?.let { target ->
        CollectDueDialog(
            sample = target,
            onDismiss = { sampleForDueCollection = null },
            onConfirmCollect = { mode ->
                onCollectBalanceDue(target, mode)
                sampleForDueCollection = null
            }
        )
    }

    sampleForDeleteConfirm?.let { target ->
        AlertDialog(
            onDismissRequest = { sampleForDeleteConfirm = null },
            title = { Text("Delete Sample Record?") },
            text = { Text("Remove ${target.sampleId} (${target.patientName}) permanently? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSample(target)
                        sampleForDeleteConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { sampleForDeleteConfirm = null }) { Text("Cancel") }
            }
        )
    }

    sampleForIdChange?.let { target ->
        ChangeSampleIdDialog(
            sample = target,
            onDismiss = { sampleForIdChange = null },
            onConfirmChange = { newId ->
                onChangeSampleId(target, newId)
                sampleForIdChange = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SampleTrackingCard(
    sample: SampleRecord,
    onToggleDelivery: () -> Unit,
    onDispatchStatusSelected: (DispatchStatus) -> Unit,
    onCollectDue: () -> Unit,
    onToggleCommissionPaid: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onPrintReceipt: () -> Unit,
    onEdit: () -> Unit,
    onChangeSampleId: () -> Unit,
    onDelete: () -> Unit
) {
    var dispatchMenuOpen by remember { mutableStateOf(false) }
    var overflowMenuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Sample ID + Date + Payment Badge + Overflow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onChangeSampleId,
                            color = ClinicalTealContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier.testTag("change_sample_id_pill_${sample.sampleId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = sample.sampleId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ClinicalTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Change Sample ID",
                                    tint = ClinicalTeal,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                        Text(
                            text = FormatUtils.formatDateTime(sample.collectedAtMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sample.balanceDue > 0.0) {
                        StatusPill(
                            text = "Due ${FormatUtils.formatInr(sample.balanceDue)}",
                            containerColor = CrimsonAlertBg,
                            contentColor = CrimsonAlert,
                            leadingIcon = Icons.Default.Payments,
                            onClick = onCollectDue
                        )
                    } else {
                        StatusPill(
                            text = "Paid ${FormatUtils.formatInr(sample.netPayable)}",
                            containerColor = EmeraldSuccessBg,
                            contentColor = EmeraldSuccess
                        )
                    }

                    Box {
                        IconButton(onClick = { overflowMenuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = overflowMenuOpen,
                            onDismissRequest = { overflowMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Sample") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    overflowMenuOpen = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Sample ID") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    overflowMenuOpen = false
                                    onChangeSampleId()
                                }
                            )
                            if (sample.balanceDue > 0.0) {
                                DropdownMenuItem(
                                    text = { Text("Collect Balance Due") },
                                    leadingIcon = { Icon(Icons.Default.Payments, contentDescription = null) },
                                    onClick = {
                                        overflowMenuOpen = false
                                        onCollectDue()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete Record", color = CrimsonAlert) },
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = CrimsonAlert) },
                                onClick = {
                                    overflowMenuOpen = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            // Patient Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${sample.patientName} (${sample.age}y / ${sample.gender.label})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val contactText = listOfNotNull(
                        sample.mobile.takeIf { it.isNotBlank() },
                        sample.address.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (contactText.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (sample.mobile.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = contactText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Doctor & Partner Lab Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.LocalHospital,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text("Ref. Doctor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = sample.doctorName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dispatchMenuOpen = true },
                        color = IndigoInfoBg.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = sample.partnerLabName,
                                style = MaterialTheme.typography.bodySmall,
                                color = IndigoInfo,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sample.dispatchStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoInfo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = dispatchMenuOpen,
                        onDismissRequest = { dispatchMenuOpen = false }
                    ) {
                        DispatchStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.label) },
                                onClick = {
                                    dispatchMenuOpen = false
                                    onDispatchStatusSelected(st)
                                }
                            )
                        }
                    }
                }
            }

            // Doctor Commission Pill (tap to mark Paid / Pending)
            if (sample.doctorCommission > 0.0) {
                val commPaid = sample.commissionStatus == CommissionStatus.PAID
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Doctor Commission",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(
                        text = "Comm ${FormatUtils.formatInr(sample.doctorCommission)} • ${sample.commissionStatus.label}",
                        containerColor = if (commPaid) EmeraldSuccessBg else AmberWarningBg,
                        contentColor = if (commPaid) EmeraldSuccess else AmberWarning,
                        onClick = onToggleCommissionPaid
                    )
                }
            }

            // Tests & Sample Types
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sample.selectedTests.forEach { test ->
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "${test.name} • ${FormatUtils.formatInr(test.mrpRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                sample.sampleTypes.forEach { typeTag ->
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = typeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom Actions: One-Click Report Delivery Toggle, WhatsApp, Print Receipt
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // One-Click Delivery Toggle
                val isDelivered = sample.reportStatus == ReportStatus.DELIVERED
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = onToggleDelivery,
                        shape = MaterialTheme.shapes.small,
                        color = if (isDelivered) EmeraldSuccessBg else CrimsonAlertBg,
                        border = BorderStroke(
                            1.dp,
                            if (isDelivered) EmeraldSuccess.copy(alpha = 0.5f) else CrimsonAlert.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("toggle_delivery_${sample.sampleId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isDelivered) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (isDelivered) EmeraldSuccess else CrimsonAlert,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isDelivered) "Delivered" else "Undelivered",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isDelivered) EmeraldSuccess else CrimsonAlert,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isDelivered && sample.reportDeliveredAtMillis != null) {
                        Text(
                            text = "Logged: ${FormatUtils.formatDateTime(sample.reportDeliveredAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onWhatsAppClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldSuccess),
                        modifier = Modifier.height(40.dp).testTag("whatsapp_${sample.sampleId}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "Send WhatsApp notification",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = onPrintReceipt,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp).testTag("print_${sample.sampleId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "Print Receipt",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Receipt", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
