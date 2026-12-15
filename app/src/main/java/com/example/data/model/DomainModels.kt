package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Gender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");

    companion object {
        fun fromLabel(value: String): Gender =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: MALE
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    CARD("Card"),
    DUE("Due");

    companion object {
        fun fromLabel(value: String): PaymentMode =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: CASH
    }
}

enum class SampleType(val label: String) {
    EDTA_BLOOD("EDTA Blood"),
    SERUM("Serum"),
    URINE("Urine"),
    FLUORIDE("Fluoride"),
    SWAB("Swab");

    companion object {
        fun fromLabel(value: String): SampleType? =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) }
    }
}

enum class DispatchStatus(val label: String) {
    RECEIVED("Received at Center"),
    DISPATCHED("Dispatched to Lab"),
    REPORT_RECEIVED("Report Received from Lab");

    companion object {
        fun fromLabel(value: String): DispatchStatus =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: RECEIVED
    }
}

enum class ReportStatus(val label: String) {
    UNDELIVERED("Undelivered"),
    DELIVERED("Delivered");

    companion object {
        fun fromLabel(value: String): ReportStatus =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: UNDELIVERED
    }
}

enum class CommissionType(val label: String) {
    PERCENTAGE("Direct % (Total)"),
    AFTER_B2B_PERCENTAGE("After B2B Minus (%)"),
    FIXED("Fixed (₹/Case)");

    companion object {
        fun fromName(value: String): CommissionType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PERCENTAGE
    }
}

enum class CommissionStatus(val label: String) {
    UNPAID("Pending"),
    PAID("Paid");

    companion object {
        fun fromName(value: String): CommissionStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNPAID
    }
}

enum class TrackingFilter(val label: String) {
    ALL("All"),
    UNDELIVERED("Undelivered Reports"),
    DELIVERED("Delivered Reports"),
    PENDING_DISPATCH("Pending Lab Dispatch"),
    PAYMENT_DUE("Payment Due")
}

enum class StatementPeriodFilter(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    TODAY("Today"),
    ALL_TIME("All Time")
}

enum class StatementCommissionFilter(val label: String) {
    ALL("All Cases"),
    UNPAID("Pending"),
    PAID("Paid")
}

@Keep
@IgnoreExtraProperties
data class OrderedTest(
    val testId: String = "",
    val name: String = "",
    val mrpRate: Double = 0.0,
    val b2bCost: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class SampleRecord(
    @DocumentId val id: String = "",
    val centerId: String = "",
    val memberUids: List<String> = emptyList(),
    val sampleId: String = "",
    val collectedAtMillis: Long = System.currentTimeMillis(),
    val patientName: String = "",
    val age: Int = 0,
    val gender: Gender = Gender.MALE,
    val mobile: String = "",
    val address: String = "",
    val doctorId: String = "",
    val doctorName: String = "",
    val doctorCommission: Double = 0.0,
    val commissionStatus: CommissionStatus = CommissionStatus.UNPAID,
    val commissionPaidAtMillis: Long? = null,
    val partnerLabId: String = "",
    val partnerLabName: String = "",
    val sampleTypes: List<String> = emptyList(),
    val dispatchStatus: DispatchStatus = DispatchStatus.RECEIVED,
    val selectedTests: List<OrderedTest> = emptyList(),
    val totalPrice: Double = 0.0,
    val discount: Double = 0.0,
    val netPayable: Double = 0.0,
    val paidAmount: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val reportStatus: ReportStatus = ReportStatus.UNDELIVERED,
    val reportDeliveredAtMillis: Long? = null,
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestCatalogItem(
    @DocumentId val id: String = "",
    val centerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val category: String = "",
    val mrpRate: Double = 0.0,
    val b2bCost: Double = 0.0,
    val defaultSampleType: String = "Serum",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoctorItem(
    @DocumentId val id: String = "",
    val centerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val clinicName: String = "",
    val specialty: String = "",
    val phone: String = "",
    val selfDirect: Boolean = false,
    val commissionType: CommissionType = CommissionType.PERCENTAGE,
    val commissionValue: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerLabItem(
    @DocumentId val id: String = "",
    val centerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val inHouse: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CenterSettings(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val joinCode: String = "",
    val centerName: String = "LabTrack Diagnostic Center",
    val centerAddress: String = "Main Road, Medical Chowk",
    val centerPhone: String = "+91 98765 43210",
    val defaultDeliveryWindow: String = "Same Day 6:00 PM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoctorPaymentRecord(
    @DocumentId val id: String = "",
    val centerId: String = "",
    val memberUids: List<String> = emptyList(),
    val doctorId: String = "",
    val doctorName: String = "",
    val amount: Double = 0.0,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DashboardMetrics(
    val totalSamplesToday: Int = 0,
    val sentToLabsPending: Int = 0,
    val reportsReadyUndelivered: Int = 0,
    val reportsDeliveredToday: Int = 0,
    val collectionRevenueToday: Double = 0.0,
    val pendingDuesTotal: Double = 0.0,
    val pendingDoctorCommission: Double = 0.0
)

data class DoctorReferralSummary(
    val doctor: DoctorItem,
    val referralCount: Int,
    val totalRevenue: Double,
    val totalCommissionEarned: Double,
    val commissionPaid: Double,
    val commissionPending: Double,
    val manualPaidTotal: Double = 0.0
)

data class DoctorCommissionBreakdown(
    val referralCount: Int,
    val totalRevenue: Double,
    val totalCommissionEarned: Double,
    val casePaid: Double,
    val caseUnpaid: Double,
    val manualPaid: Double,
    val commissionPaid: Double,
    val commissionPending: Double
)

data class LabForwardSummary(
    val lab: PartnerLabItem,
    val sampleCount: Int,
    val totalB2bCost: Double
)

object CommissionCalculator {
    fun calculate(
        doctor: DoctorItem?,
        netPayable: Double,
        totalB2bCost: Double = 0.0,
        overrideCommissionType: CommissionType? = null
    ): Double {
        if (doctor == null || doctor.selfDirect || doctor.commissionValue <= 0.0) return 0.0
        val effectiveType = overrideCommissionType ?: doctor.commissionType
        return when (effectiveType) {
            CommissionType.PERCENTAGE -> {
                val raw = (netPayable * doctor.commissionValue) / 100.0
                kotlin.math.round(raw * 100.0) / 100.0
            }
            CommissionType.AFTER_B2B_PERCENTAGE -> {
                val baseAmount = (netPayable - totalB2bCost.coerceAtLeast(0.0)).coerceAtLeast(0.0)
                val raw = (baseAmount * doctor.commissionValue) / 100.0
                kotlin.math.round(raw * 100.0) / 100.0
            }
            CommissionType.FIXED -> doctor.commissionValue
        }
    }
}

object CommissionBalanceCalculator {
    private fun roundCurrency(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0

    fun computeDoctorBreakdown(
        doctor: DoctorItem,
        allSamples: List<SampleRecord>,
        allPayments: List<DoctorPaymentRecord>
    ): DoctorCommissionBreakdown {
        val referred = allSamples.filter { it.doctorId == doctor.id || it.doctorName == doctor.name }
        val payments = allPayments.filter {
            it.doctorId == doctor.id || (it.doctorId.isBlank() && it.doctorName == doctor.name)
        }
        return computeFromFiltered(referred, payments)
    }

    fun computeFromFiltered(
        referredSamples: List<SampleRecord>,
        doctorPayments: List<DoctorPaymentRecord>
    ): DoctorCommissionBreakdown {
        val totalRevenue = roundCurrency(referredSamples.sumOf { it.netPayable })
        val totalComm = roundCurrency(referredSamples.sumOf { it.doctorCommission })
        val casePaid = roundCurrency(
            referredSamples.filter { it.commissionStatus == CommissionStatus.PAID }
                .sumOf { it.doctorCommission }
        )
        val caseUnpaid = roundCurrency(
            referredSamples.filter { it.commissionStatus == CommissionStatus.UNPAID }
                .sumOf { it.doctorCommission }
        )
        val manualPaid = roundCurrency(doctorPayments.sumOf { it.amount })
        val commissionPaid = roundCurrency(casePaid + manualPaid)
        val commissionPending = roundCurrency((caseUnpaid - manualPaid).coerceAtLeast(0.0))
        return DoctorCommissionBreakdown(
            referralCount = referredSamples.size,
            totalRevenue = totalRevenue,
            totalCommissionEarned = totalComm,
            casePaid = casePaid,
            caseUnpaid = caseUnpaid,
            manualPaid = manualPaid,
            commissionPaid = commissionPaid,
            commissionPending = commissionPending
        )
    }

    fun computeTotalPendingAcrossDoctors(
        doctors: List<DoctorItem>,
        allSamples: List<SampleRecord>,
        allPayments: List<DoctorPaymentRecord>
    ): Double {
        val doctorPending = doctors.sumOf { doc ->
            computeDoctorBreakdown(doc, allSamples, allPayments).commissionPending
        }
        val unmatchedPending = allSamples
            .filter { sample ->
                sample.commissionStatus == CommissionStatus.UNPAID &&
                    doctors.none { doc -> sample.doctorId == doc.id || sample.doctorName == doc.name }
            }
            .sumOf { it.doctorCommission }
        return roundCurrency(doctorPending + unmatchedPending)
    }

    fun computeStatementTotals(
        filteredSamples: List<SampleRecord>,
        filteredPayments: List<DoctorPaymentRecord>,
        statusFilter: StatementCommissionFilter
    ): Pair<Double, Double> {
        val casePaid = filteredSamples
            .filter { it.commissionStatus == CommissionStatus.PAID }
            .sumOf { it.doctorCommission }
        val caseUnpaid = filteredSamples
            .filter { it.commissionStatus == CommissionStatus.UNPAID }
            .sumOf { it.doctorCommission }
        val manualPaid = filteredPayments.sumOf { it.amount }
        return when (statusFilter) {
            StatementCommissionFilter.PAID -> roundCurrency(casePaid + manualPaid) to 0.0
            StatementCommissionFilter.UNPAID ->
                roundCurrency(manualPaid) to roundCurrency((caseUnpaid - manualPaid).coerceAtLeast(0.0))
            StatementCommissionFilter.ALL ->
                roundCurrency(casePaid + manualPaid) to roundCurrency((caseUnpaid - manualPaid).coerceAtLeast(0.0))
        }
    }
}
