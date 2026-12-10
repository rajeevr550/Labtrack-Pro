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
}
