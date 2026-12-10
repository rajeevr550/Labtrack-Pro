package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CenterSettings
import com.example.data.model.DashboardMetrics
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.data.model.TrackingFilter
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusPill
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
import com.example.util.FormatUtils

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    centerSettings: CenterSettings,
    recentSamples: List<SampleRecord>,
    onNewSampleClick: () -> Unit,
    onNavigateToTracking: (TrackingFilter) -> Unit,
    onNavigateToDoctorCommissions: () -> Unit,
    onToggleReportDelivery: (SampleRecord) -> Unit,
    onOpenReceipt: (SampleRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        val columns = if (maxWidth >= 900.dp) 3 else 2

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Card(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isWide) 190.dp else 216.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_diagnostic_header_1796898687166),
                            contentDescription = "Diagnostic center header background",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xE807474C),
                                            Color(0xCC0B646A),
                                            Color(0x990D767D)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = Color.White.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "TODAY • ${FormatUtils.formatDateOnly(System.currentTimeMillis())}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFCCFBF1),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (centerSettings.joinCode.isNotBlank()) {
                                            Surface(
                                                color = Color(0xFF0F9D58).copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.CloudDone,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "SYNC: ${centerSettings.joinCode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = centerSettings.centerName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${centerSettings.centerAddress} • ${centerSettings.memberUids.size.coerceAtLeast(1)} active device(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE2E8F0),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onNewSampleClick,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = ClinicalTeal
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dashboard_new_sample_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "+ New Sample Entry",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onNavigateToTracking(TrackingFilter.UNDELIVERED) },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Pending Reports")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Operations Summary",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = { onNavigateToTracking(TrackingFilter.ALL) }) {
                        Text("All Records")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item {
                val cards = listOf(
                    KpiData(
                        title = "Samples Received Today",
                        value = metrics.totalSamplesToday.toString(),
                        subtitle = "Registered today",
                        icon = Icons.Default.Science,
                        accent = ClinicalTeal,
                        accentBg = ClinicalTealContainer,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.ALL) }
                    ),
                    KpiData(
                        title = "Sent to Labs (Pending)",
                        value = metrics.sentToLabsPending.toString(),
                        subtitle = "Awaiting lab report",
                        icon = Icons.Default.LocalShipping,
                        accent = IndigoInfo,
                        accentBg = IndigoInfoBg,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.PENDING_DISPATCH) }
                    ),
                    KpiData(
                        title = "Reports Ready / Undelivered",
                        value = metrics.reportsReadyUndelivered.toString(),
                        subtitle = "Tap to dispatch/deliver",
                        icon = Icons.Default.PendingActions,
                        accent = AmberWarning,
                        accentBg = AmberWarningBg,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.UNDELIVERED) }
                    ),
                    KpiData(
                        title = "Reports Delivered Today",
                        value = metrics.reportsDeliveredToday.toString(),
                        subtitle = "Completed today",
                        icon = Icons.Default.CheckCircle,
                        accent = EmeraldSuccess,
                        accentBg = EmeraldSuccessBg,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.DELIVERED) }
                    ),
                    KpiData(
                        title = "Collection Revenue Today",
                        value = FormatUtils.formatInrRounded(metrics.collectionRevenueToday),
                        subtitle = "Cash / UPI / Card paid",
                        icon = Icons.Default.AccountBalanceWallet,
                        accent = EmeraldSuccess,
                        accentBg = EmeraldSuccessBg,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.ALL) }
                    ),
                    KpiData(
                        title = "Pending Patient Dues",
                        value = FormatUtils.formatInrRounded(metrics.pendingDuesTotal),
                        subtitle = "Total unpaid balance",
                        icon = Icons.Default.WarningAmber,
                        accent = CrimsonAlert,
                        accentBg = CrimsonAlertBg,
                        useMono = true,
                        onClick = { onNavigateToTracking(TrackingFilter.PAYMENT_DUE) }
                    )
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    cards.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { item ->
                                KpiMetricCard(
                                    title = item.title,
                                    value = item.value,
                                    subtitle = item.subtitle,
                                    icon = item.icon,
                                    accentColor = item.accent,
                                    accentBg = item.accentBg,
                                    useMonoValue = item.useMono,
                                    onClick = item.onClick,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Doctor Commission Payout Banner Card
                    KpiMetricCard(
                        title = "Pending Doctor Commission Payable",
                        value = FormatUtils.formatInrRounded(metrics.pendingDoctorCommission),
                        subtitle = "Tap to view doctor-wise referrals & settle payouts",
                        icon = Icons.Default.MedicalServices,
                        accentColor = IndigoInfo,
                        accentBg = IndigoInfoBg,
                        useMonoValue = true,
                        onClick = onNavigateToDoctorCommissions,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Samples",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (recentSamples.isNotEmpty()) {
                        Text(
                            text = "${recentSamples.size} synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (recentSamples.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ClinicalTealContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Biotech,
                                    contentDescription = null,
                                    tint = ClinicalTeal,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "No Samples Registered Yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Register walk-in or referred patients, assign partner labs, track doctor commissions, and sync live across 3+ phones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onNewSampleClick,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Register First Sample")
                            }
                        }
                    }
                }
            } else {
                items(recentSamples.take(6), key = { it.id }) { sample ->
                    CompactDashboardSampleRow(
                        sample = sample,
                        onToggleDelivery = { onToggleReportDelivery(sample) },
                        onOpenReceipt = { onOpenReceipt(sample) },
                        onRowClick = { onNavigateToTracking(TrackingFilter.ALL) },
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

private data class KpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val accentBg: Color,
    val useMono: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun CompactDashboardSampleRow(
    sample: SampleRecord,
    onToggleDelivery: () -> Unit,
    onOpenReceipt: () -> Unit,
    onRowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onRowClick),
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = sample.sampleId,
                        style = MaterialTheme.typography.labelSmall,
                        color = ClinicalTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${FormatUtils.formatTimeOnly(sample.collectedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${sample.patientName} (${sample.age}y / ${sample.gender.label})",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${sample.selectedTests.joinToString(", ") { it.name }} • ${sample.partnerLabName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (sample.reportStatus == ReportStatus.DELIVERED) {
                    StatusPill(
                        text = "Delivered",
                        containerColor = EmeraldSuccessBg,
                        contentColor = EmeraldSuccess,
                        onClick = onToggleDelivery
                    )
                } else {
                    StatusPill(
                        text = "Undelivered",
                        containerColor = AmberWarningBg,
                        contentColor = AmberWarning,
                        onClick = onToggleDelivery
                    )
                }
                IconButton(onClick = onOpenReceipt) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "Print Receipt",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
