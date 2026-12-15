package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DispatchStatus
import com.example.data.model.DoctorItem
import com.example.data.model.Gender
import com.example.data.model.OrderedTest
import com.example.data.model.PaymentMode
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `app name matches LabTrack Pro`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("LabTrack Pro", appName)
    }

    @Test
    fun `firestore custom database id is provisioned`() {
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.isNotBlank())
    }

    @Test
    fun `doctor commission calculator handles percentage fixed and self-direct`() {
        val pctDoc = DoctorItem(
            id = "doc_1",
            name = "Dr. Sharma",
            selfDirect = false,
            commissionType = CommissionType.PERCENTAGE,
            commissionValue = 20.0
        )
        assertEquals(200.0, CommissionCalculator.calculate(pctDoc, 1000.0), 0.01)

        val fixedDoc = DoctorItem(
            id = "doc_2",
            name = "Dr. Verma",
            selfDirect = false,
            commissionType = CommissionType.FIXED,
            commissionValue = 150.0
        )
        assertEquals(150.0, CommissionCalculator.calculate(fixedDoc, 1000.0), 0.01)

        val direct = DoctorItem(
            id = "doc_0",
            name = "Self / Direct",
            selfDirect = true,
            commissionType = CommissionType.PERCENTAGE,
            commissionValue = 20.0
        )
        assertEquals(0.0, CommissionCalculator.calculate(direct, 1000.0), 0.01)
    }

    @Test
    fun `whatsapp url includes patient name tests and 91 prefix`() {
        val sample = SampleRecord(
            sampleId = "SMP-2026-001",
            collectedAtMillis = 1700000000000L,
            patientName = "Suresh Yadav",
            age = 35,
            gender = Gender.MALE,
            mobile = "9876543210",
            address = "Rampur",
            doctorId = "doc_1",
            doctorName = "Dr. Mehta",
            doctorCommission = 130.0,
            commissionStatus = CommissionStatus.UNPAID,
            partnerLabId = "lab_2",
            partnerLabName = "Thyrocare",
            sampleTypes = listOf("Serum"),
            dispatchStatus = DispatchStatus.REPORT_RECEIVED,
            selectedTests = listOf(OrderedTest("t1", "LFT", 650.0, 240.0)),
            totalPrice = 650.0,
            discount = 0.0,
            netPayable = 650.0,
            paidAmount = 650.0,
            balanceDue = 0.0,
            paymentMode = PaymentMode.CASH,
            reportStatus = ReportStatus.UNDELIVERED
        )
        val url = FormatUtils.buildWhatsAppUrl(sample, CenterSettings())
        assertTrue(url.startsWith("https://wa.me/919876543210?text="))
        assertTrue(url.contains("Suresh"))
        assertTrue(url.contains("LFT"))
    }

    @Test
    fun `doctor commission statement formats paid pending summary and whatsapp url`() {
        val doctor = DoctorItem(
            id = "doc_1",
            name = "Dr. Rajesh Sharma",
            clinicName = "City Care",
            phone = "9876500001",
            commissionType = CommissionType.PERCENTAGE,
            commissionValue = 20.0
        )
        val center = CenterSettings(centerName = "Apex Diagnostics")
        val paidSample = SampleRecord(
            sampleId = "SMP-2026-010",
            patientName = "Amit Kumar",
            netPayable = 1000.0,
            doctorCommission = 200.0,
            commissionStatus = CommissionStatus.PAID,
            selectedTests = listOf(OrderedTest("t1", "CBC", 300.0, 120.0))
        )
        val unpaidSample = SampleRecord(
            sampleId = "SMP-2026-011",
            patientName = "Neha Devi",
            netPayable = 500.0,
            doctorCommission = 100.0,
            commissionStatus = CommissionStatus.UNPAID,
            selectedTests = listOf(OrderedTest("t2", "KFT", 500.0, 200.0))
        )

        val text = FormatUtils.buildDoctorStatementText(
            doctor = doctor,
            center = center,
            samples = listOf(paidSample, unpaidSample),
            periodLabel = "December 2026",
            statusFilterLabel = "All Cases"
        )
        assertTrue(text.contains("Dr. Rajesh Sharma"))
        assertTrue(text.contains("Total Cases: 2"))
        assertTrue(text.contains("Pending Payable: ₹100"))
        assertTrue(text.contains("SMP-2026-011"))

        val html = FormatUtils.buildDoctorStatementHtml(
            doctor = doctor,
            center = center,
            samples = listOf(paidSample, unpaidSample),
            periodLabel = "December 2026",
            statusFilterLabel = "All Cases"
        )
        assertTrue(html.contains("DOCTOR REFERRAL &amp; COMMISSION STATEMENT"))
        assertTrue(html.contains("Amit Kumar"))
        assertTrue(html.contains("Neha Devi"))

        val waUrl = FormatUtils.buildDoctorStatementWhatsAppUrl(
            doctor = doctor,
            center = center,
            samples = listOf(paidSample, unpaidSample),
            periodLabel = "December 2026",
            statusFilterLabel = "All Cases"
        )
        assertTrue(waUrl.startsWith("https://wa.me/919876500001?text="))
    }

    @Test
    fun `isLastMonth identifies previous calendar month accurately`() {
        val dec = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 12, 10, 0, 0)
        }.timeInMillis
        val nov = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 25, 10, 0, 0)
        }.timeInMillis
        val janPrev = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 5, 10, 0, 0)
        }.timeInMillis
        val decPrevYear = java.util.Calendar.getInstance().apply {
            set(2025, java.util.Calendar.DECEMBER, 20, 10, 0, 0)
        }.timeInMillis

        assertTrue(FormatUtils.isLastMonth(nov, dec))
        assertTrue(!FormatUtils.isLastMonth(dec, dec))
        assertTrue(FormatUtils.isLastMonth(decPrevYear, janPrev))
    }

    @Test
    fun `rate list catalog includes all 37 pdf tests and partner labs`() {
        val catalog = com.example.data.repository.FirestoreLabRepository.rateListCatalog()
        assertEquals(37, catalog.size)
        assertEquals(37, catalog.map { it.name.trim().lowercase() }.distinct().size)

        val ratesByName = catalog.associate { it.name to it.mrpRate }
        assertEquals(300.0, ratesByName["CBC"] ?: -1.0, 0.01)
        assertEquals(50.0, ratesByName["BS(R)"] ?: -1.0, 0.01)
        assertEquals(700.0, ratesByName["KFT (Kidney Function Test)"] ?: -1.0, 0.01)
        assertEquals(75.0, ratesByName["Direct Bilirubin"] ?: -1.0, 0.01)
        assertEquals(2400.0, ratesByName["Vitamin D & B12"] ?: -1.0, 0.01)

        val labs = com.example.data.repository.FirestoreLabRepository.rateListPartnerLabs()
        assertEquals(10, labs.size)
    }
}
