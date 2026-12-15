package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CenterSettings
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.ui.components.StatusPill
import com.example.ui.components.printReceiptWithAndroidPrint
import com.example.ui.components.shareReceiptText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessBg
import com.example.ui.theme.JetBrainsMono
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptPreviewDialog(
    sample: SampleRecord,
    center: CenterSettings,
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("labtrack_prefs", Context.MODE_PRIVATE)
    }
    var hideTestPrices by remember {
        mutableStateOf(prefs.getBoolean("receipt_hide_test_prices", false))
    }

    BackHandler(onBack = onDismiss)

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
                            Text("Patient Receipt / Slip", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = sample.sampleId,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close receipt")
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
                                .widthIn(max = 520.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    shareReceiptText(
                                        context = context,
                                        sample = sample,
                                        center = center,
                                        hideTestPrices = hideTestPrices
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_receipt_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Slip", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = {
                                    printReceiptWithAndroidPrint(
                                        context = context,
                                        sample = sample,
                                        center = center,
                                        onError = onError,
                                        hideTestPrices = hideTestPrices
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("print_receipt_pdf_button")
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
                Surface(
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (hideTestPrices) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Hide Individual Test Prices",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Total amounts will still stay visible",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = hideTestPrices,
                            onCheckedChange = { checked ->
                                hideTestPrices = checked
                                prefs.edit().putBoolean("receipt_hide_test_prices", checked).apply()
                            },
                            modifier = Modifier.testTag("toggle_hide_test_prices_switch")
                        )
                    }
                }

                // Authentic Thermal / A5 Paper Slip Card
                Surface(
                    modifier = Modifier
                        .padding(16.dp)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Center Header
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
                                    text = "DIAGNOSTIC RECEIPT / SAMPLE SLIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF042F2E),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFF0B646A), thickness = 1.5.dp)

                        // Barcode Strip + Sample ID
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "SAMPLE ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF64748B)
                                )
                                Text(
                                    text = sample.sampleId,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            SampleBarcodeGraphic(seed = sample.sampleId)
                        }

                        // Metadata Grid
                        ReceiptMetaRow("Collected", FormatUtils.formatDateTime(sample.collectedAtMillis))
                        ReceiptMetaRow(
                            "Patient",
                            "${sample.patientName} (${sample.age}y / ${sample.gender.label})"
                        )
                        if (sample.mobile.isNotBlank()) {
                            ReceiptMetaRow("Mobile", sample.mobile)
                        }
                        if (sample.address.isNotBlank()) {
                            ReceiptMetaRow("Address", sample.address)
                        }
                        ReceiptMetaRow("Referred By", sample.doctorName)
                        ReceiptMetaRow("Lab / Company", sample.partnerLabName)
                        ReceiptMetaRow(
                            "Specimen",
                            sample.sampleTypes.joinToString(", ").ifBlank { "Standard" }
                        )

                        HorizontalDivider(color = Color(0xFFE2E8F0))

                        Text(
                            text = "ORDERED INVESTIGATIONS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B),
                            fontWeight = FontWeight.Bold
                        )

                        // Tests Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Test Description",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold
                            )
                            if (!hideTestPrices) {
                                Text(
                                    "Amount",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        sample.selectedTests.forEach { test ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (hideTestPrices) "• ${test.name}" else test.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier.weight(1f)
                                )
                                if (!hideTestPrices) {
                                    Text(
                                        text = FormatUtils.formatInr(test.mrpRate),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        color = Color(0xFF0F172A)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color(0xFF0F172A), thickness = 1.dp)

                        // Totals
                        ReceiptAmountRow("Subtotal", FormatUtils.formatInr(sample.totalPrice), Color(0xFF334155))
                        if (sample.discount > 0.0) {
                            ReceiptAmountRow(
                                "Discount",
                                "- ${FormatUtils.formatInr(sample.discount)}",
                                Color(0xFF0F9D58)
                            )
                        }
                        ReceiptAmountRow(
                            "Net Payable",
                            FormatUtils.formatInr(sample.netPayable),
                            Color(0xFF0F172A),
                            bold = true
                        )
                        ReceiptAmountRow(
                            "Paid (${sample.paymentMode.label})",
                            FormatUtils.formatInr(sample.paidAmount),
                            EmeraldSuccess,
                            bold = true
                        )
                        ReceiptAmountRow(
                            "Balance Due",
                            FormatUtils.formatInr(sample.balanceDue),
                            if (sample.balanceDue > 0) CrimsonAlert else Color(0xFF0F172A),
                            bold = true
                        )

                        HorizontalDivider(color = Color(0xFFE2E8F0))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Report Status",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF64748B)
                            )
                            if (sample.reportStatus == ReportStatus.DELIVERED) {
                                StatusPill(
                                    text = "DELIVERED",
                                    containerColor = EmeraldSuccessBg,
                                    contentColor = EmeraldSuccess
                                )
                            } else {
                                StatusPill(
                                    text = "UNDELIVERED",
                                    containerColor = AmberWarningBg,
                                    contentColor = AmberWarning
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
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
private fun ReceiptAmountRow(
    label: String,
    amount: String,
    color: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            color = color,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun SampleBarcodeGraphic(seed: String) {
    Canvas(
        modifier = Modifier
            .width(112.dp)
            .height(30.dp)
    ) {
        val bars = 26
        val unitWidth = size.width / (bars * 1.5f)
        var x = 0f
        for (i in 0 until bars) {
            val code = seed.getOrNull(i % seed.length)?.code ?: 42
            val barW = if ((code + i) % 3 == 0) unitWidth * 1.6f else unitWidth * 0.85f
            if (x + barW <= size.width) {
                drawRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height)
                )
            }
            x += barW + unitWidth * 0.7f
        }
    }
}
