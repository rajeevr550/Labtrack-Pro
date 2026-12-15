package com.example

import com.example.data.model.CenterSettings
import com.example.data.model.CommissionBalanceCalculator
import com.example.data.model.CommissionCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorPaymentRecord
import com.example.data.model.OrderedTest
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.SampleRecord
import com.example.data.model.StatementCommissionFilter
import com.example.data.model.TestCatalogItem
import com.example.data.repository.FirestoreLabRepository
import com.example.util.AppUpdateChecker
import com.example.util.FormatUtils
import com.example.util.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun parseGitHubReleaseUpdate_returnsUpdateAvailable_whenRemoteVersionIsHigher() {
    val sampleJson = """
      {
        "html_url": "https://github.com/rajeevr550/Labtrack-Pro/releases/tag/latest-apk",
        "published_at": "2026-12-15T10:30:00Z",
        "body": "versionCode=108\nversionName=1.8\ncommit=abc123",
        "assets": [
          {
            "name": "LabTrack-Pro.apk",
            "browser_download_url": "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk"
          }
        ]
      }
    """.trimIndent()

    val result = AppUpdateChecker.parseGitHubReleaseUpdate(
      jsonBody = sampleJson,
      currentVersionCode = 107
    )
    assertTrue(result is UpdateCheckResult.UpdateAvailable)
    val info = (result as UpdateCheckResult.UpdateAvailable).info
    assertEquals(108, info.versionCode)
    assertEquals("1.8", info.versionName)
    assertEquals(
      "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk",
      info.downloadUrl
    )
    assertEquals("2026-12-15", info.publishedAt)
  }

  @Test
  fun parseGitHubReleaseUpdate_returnsUpToDate_whenVersionIsEqualOrOlder() {
    val sampleJson = """{"body": "versionCode=108\nversionName=1.8"}"""

    assertEquals(
      UpdateCheckResult.UpToDate(remoteVersionCode = 108, remoteVersionName = "1.8"),
      AppUpdateChecker.parseGitHubReleaseUpdate(sampleJson, currentVersionCode = 108)
    )
    assertEquals(
      UpdateCheckResult.UpToDate(remoteVersionCode = 108, remoteVersionName = "1.8"),
      AppUpdateChecker.parseGitHubReleaseUpdate(sampleJson, currentVersionCode = 109)
    )
  }

  @Test
  fun parseGitHubReleaseUpdate_parsesVersionJsonAsset() {
    val versionJson = """
      {
        "versionCode": 120,
        "versionName": "1.20",
        "publishedAt": "2026-12-15",
        "downloadUrl": "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk",
        "releasePageUrl": "https://github.com/rajeevr550/Labtrack-Pro/releases/tag/latest-apk"
      }
    """.trimIndent()

    val result = AppUpdateChecker.parseGitHubReleaseUpdate(versionJson, currentVersionCode = 116)
    assertTrue(result is UpdateCheckResult.UpdateAvailable)
    val info = (result as UpdateCheckResult.UpdateAvailable).info
    assertEquals(120, info.versionCode)
    assertEquals("1.20", info.versionName)
    assertEquals("2026-12-15", info.publishedAt)
    assertEquals(
      "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk",
      info.downloadUrl
    )
  }

  @Test
  fun parseGitHubReleaseUpdate_returnsUpToDate_whenMetadataMissing() {
    val legacyJson = """{"name": "LabTrack Pro Debug APK", "body": ""}"""
    assertEquals(
      UpdateCheckResult.UpToDate(),
      AppUpdateChecker.parseGitHubReleaseUpdate(legacyJson, currentVersionCode = 6)
    )
  }

  @Test
  fun findDuplicateTestIdsToRemove_removesLegacyOverlapsAndExactDuplicates() {
    val items = listOf(
      TestCatalogItem(id = "pdf_1", name = "CBC", mrpRate = 300.0),
      TestCatalogItem(id = "old_1", name = "CBC (Complete Blood Count)", mrpRate = 300.0),
      TestCatalogItem(id = "pdf_2", name = "Blood Sugar (F) (PP)", mrpRate = 100.0),
      TestCatalogItem(id = "old_2", name = "Blood Sugar Fasting (FBS)", mrpRate = 50.0, b2bCost = 20.0),
      TestCatalogItem(id = "old_3", name = "Blood Sugar PP (PPBS)", mrpRate = 50.0),
      TestCatalogItem(id = "dup_1", name = "SGOT", mrpRate = 100.0),
      TestCatalogItem(id = "ratelist_sgot", name = "SGOT", mrpRate = 150.0),
      TestCatalogItem(id = "custom_1", name = "Custom Special Panel", mrpRate = 999.0)
    )

    val toDelete = FirestoreLabRepository.findDuplicateTestIdsToRemove(items).toSet()
    assertEquals(setOf("old_1", "old_2", "old_3", "dup_1"), toDelete)
  }

  @Test
  fun findDuplicateLabIdsToRemove_keepsInHouseAndOfficialRateListLabs() {
    val labs = listOf(
      PartnerLabItem(id = "inhouse_1", name = "In-House Lab", inHouse = true),
      PartnerLabItem(id = "dup_inhouse", name = "In-House Lab", inHouse = false),
      PartnerLabItem(id = "old_lal", name = "Dr. Lal PathLabs", inHouse = false),
      PartnerLabItem(id = "ratelist_lab_drlalpathlabs", name = "Dr. Lal Path Labs", inHouse = false),
      PartnerLabItem(id = "ratelist_lab_thyrocare", name = "Thyrocare Technologies Limited", inHouse = false)
    )

    val toDelete = FirestoreLabRepository.findDuplicateLabIdsToRemove(labs).toSet()
    assertEquals(setOf("dup_inhouse", "old_lal"), toDelete)
  }

  @Test
  fun buildReceiptHtml_hidesIndividualTestPricesWhenRequested_andOmitsExpectedReport() {
    val sample = SampleRecord(
      sampleId = "SMP-2026-010",
      patientName = "Sudhir Mandal",
      age = 65,
      selectedTests = listOf(
        OrderedTest(name = "CBC", mrpRate = 300.0),
        OrderedTest(name = "SGPT", mrpRate = 150.0)
      ),
      totalPrice = 450.0,
      netPayable = 450.0,
      paidAmount = 450.0,
      balanceDue = 0.0
    )
    val center = CenterSettings(
      centerName = "Serum Collection Center",
      defaultDeliveryWindow = "Same Day 6:00 PM"
    )

    val htmlHidden = FormatUtils.buildReceiptHtml(sample, center, hideTestPrices = true)
    assertFalse(htmlHidden.contains("₹300"))
    assertFalse(htmlHidden.contains("₹150"))
    assertTrue(htmlHidden.contains("₹450"))
    assertFalse(htmlHidden.contains("Expected Report"))
    assertFalse(htmlHidden.contains("Same Day 6:00 PM"))

    val htmlShown = FormatUtils.buildReceiptHtml(sample, center, hideTestPrices = false)
    assertTrue(htmlShown.contains("₹300"))
    assertTrue(htmlShown.contains("₹150"))
    assertTrue(htmlShown.contains("₹450"))
    assertFalse(htmlShown.contains("Expected Report"))
  }

  @Test
  fun commissionBalanceCalculator_handlesManualPartialAndNoCommissionDoctorPayouts() {
    val docDilip = DoctorItem(
      id = "doc_dilip",
      name = "Dr Dilip Kumar",
      commissionType = CommissionType.PERCENTAGE,
      commissionValue = 50.0
    )
    val docManish = DoctorItem(
      id = "doc_manish",
      name = "Dr Manish Kumar",
      commissionType = CommissionType.PERCENTAGE,
      commissionValue = 0.0
    )

    val samples = listOf(
      SampleRecord(
        id = "s1",
        sampleId = "SMP-2026-001",
        doctorId = "doc_dilip",
        doctorName = "Dr Dilip Kumar",
        netPayable = 1200.0,
        doctorCommission = 600.0,
        commissionStatus = CommissionStatus.UNPAID
      ),
      SampleRecord(
        id = "s2",
        sampleId = "SMP-2026-002",
        doctorId = "doc_dilip",
        doctorName = "Dr Dilip Kumar",
        netPayable = 400.0,
        doctorCommission = 200.0,
        commissionStatus = CommissionStatus.UNPAID
      )
    )
    val payments = listOf(
      DoctorPaymentRecord(
        id = "p1",
        doctorId = "doc_dilip",
        doctorName = "Dr Dilip Kumar",
        amount = 250.0,
        paymentMode = PaymentMode.UPI,
        notes = "Advance"
      ),
      DoctorPaymentRecord(
        id = "p2",
        doctorId = "doc_manish",
        doctorName = "Dr Manish Kumar",
        amount = 500.0,
        paymentMode = PaymentMode.CASH,
        notes = "Manual payout"
      )
    )

    val dilipBreakdown = CommissionBalanceCalculator.computeDoctorBreakdown(docDilip, samples, payments)
    assertEquals(800.0, dilipBreakdown.totalCommissionEarned, 0.001)
    assertEquals(250.0, dilipBreakdown.commissionPaid, 0.001)
    assertEquals(550.0, dilipBreakdown.commissionPending, 0.001)

    val manishBreakdown = CommissionBalanceCalculator.computeDoctorBreakdown(docManish, samples, payments)
    assertEquals(0.0, manishBreakdown.totalCommissionEarned, 0.001)
    assertEquals(500.0, manishBreakdown.commissionPaid, 0.001)
    assertEquals(0.0, manishBreakdown.commissionPending, 0.001)

    val totalPending = CommissionBalanceCalculator.computeTotalPendingAcrossDoctors(
      doctors = listOf(docDilip, docManish),
      allSamples = samples,
      allPayments = payments
    )
    assertEquals(550.0, totalPending, 0.001)

    val (_, pendingUnpaidFilter) = CommissionBalanceCalculator.computeStatementTotals(
      filteredSamples = samples,
      filteredPayments = listOf(payments[0]),
      statusFilter = StatementCommissionFilter.UNPAID
    )
    assertEquals(550.0, pendingUnpaidFilter, 0.001)

    val html = FormatUtils.buildDoctorStatementHtml(
      doctor = docDilip,
      center = CenterSettings(centerName = "Serum Collection Center"),
      samples = samples,
      periodLabel = "December 2026",
      statusFilterLabel = "All Cases",
      manualPayments = listOf(payments[0]),
      statusFilter = StatementCommissionFilter.ALL
    )
    assertTrue(html.contains("Manual Payments Recorded"))
    assertTrue(html.contains("₹250"))
    assertTrue(html.contains("Advance"))
    assertTrue(html.contains("Due: ₹550"))
  }

  @Test
  fun commissionCalculator_supportsDirectPercentAndAfterB2bMinusModes() {
    val directDoc = DoctorItem(
      id = "doc_1",
      name = "Dr Direct",
      commissionType = CommissionType.PERCENTAGE,
      commissionValue = 50.0
    )
    val b2bMinusDoc = DoctorItem(
      id = "doc_2",
      name = "Dr B2B",
      commissionType = CommissionType.AFTER_B2B_PERCENTAGE,
      commissionValue = 50.0
    )

    // Direct 50% on ₹1000
    assertEquals(
      500.0,
      CommissionCalculator.calculate(directDoc, netPayable = 1000.0, totalB2bCost = 300.0),
      0.001
    )

    // After B2B Minus 50%: (1000 - 300) * 50% = 350
    assertEquals(
      350.0,
      CommissionCalculator.calculate(b2bMinusDoc, netPayable = 1000.0, totalB2bCost = 300.0),
      0.001
    )

    // Per-sample override from Direct % to After B2B Minus %
    assertEquals(
      350.0,
      CommissionCalculator.calculate(
        doctor = directDoc,
        netPayable = 1000.0,
        totalB2bCost = 300.0,
        overrideCommissionType = CommissionType.AFTER_B2B_PERCENTAGE
      ),
      0.001
    )

    // Clamps to 0 when B2B cost meets or exceeds net payable
    assertEquals(
      0.0,
      CommissionCalculator.calculate(b2bMinusDoc, netPayable = 250.0, totalB2bCost = 300.0),
      0.001
    )
  }
}
