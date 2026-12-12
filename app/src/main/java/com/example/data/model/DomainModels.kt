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
    PERCENTAGE("Percentage (%)"),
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
    val commissionPending: Double
)

data class LabForwardSummary(
    val lab: PartnerLabItem,
    val sampleCount: Int,
    val totalB2bCost: Double
)

object CommissionCalculator {
    fun calculate(doctor: DoctorItem?, netPayable: Double): Double {
        if (doctor == null || doctor.selfDirect || doctor.commissionValue <= 0.0) return 0.0
        return when (doctor.commissionType) {
            CommissionType.PERCENTAGE -> {
                val raw = (netPayable * doctor.commissionValue) / 100.0
                kotlin.math.round(raw * 100.0) / 100.0
            }
            CommissionType.FIXED -> doctor.commissionValue
        }
    }
}
