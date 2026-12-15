package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionType
import com.example.data.model.DispatchStatus
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorPaymentRecord
import com.example.data.model.Gender
import com.example.data.model.OrderedTest
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.data.model.TestCatalogItem
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.FormatUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.random.Random

enum class CsvExportScope(val label: String) {
    TODAY("Today's Records"),
    THIS_MONTH("This Month"),
    ALL("All Records")
}

class FirestoreLabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
        appContext = context.applicationContext
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun bootstrapUserAndCenter(userId: String): Result<String> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user bootstrap." }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                val activeCenterId = userSnap.getString("activeCenterId")?.takeIf { it.isNotBlank() } ?: uid
                // Ensure center document exists if user was owner
                val centerSnap = db.collection("centers").document(activeCenterId).get().await()
                if (centerSnap.exists()) {
                    return Result.success(activeCenterId)
                }
            }

            // Create new workspace for this user
            val joinCode = generateInviteCode()
            val centerRef = db.collection("centers").document(uid)
            val inviteRef = db.collection("center_invites").document(joinCode)
            val currentUser = auth.currentUser

            val batch = db.batch()
            batch.set(
                centerRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "joinCode" to joinCode,
                    "centerName" to "LabTrack Diagnostic Center",
                    "centerAddress" to "Main Road, Medical Chowk",
                    "centerPhone" to "+91 98765 43210",
                    "defaultDeliveryWindow" to "Same Day 6:00 PM",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "joinCode" to joinCode,
                    "centerId" to uid,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val userPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "activeCenterId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            currentUser?.email?.takeIf { it.isNotBlank() }?.let { userPayload["email"] = it }
            currentUser?.displayName?.takeIf { it.isNotBlank() }?.let { userPayload["displayName"] = it }
            batch.set(userRef, userPayload)
            batch.commit().await()

            seedDefaultMastersIfEmpty(uid, listOf(uid))
            Result.success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeActiveCenterId(userId: String): Flow<String> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.getString("activeCenterId")?.takeIf { it.isNotBlank() } ?: userId
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCenterSettings(centerId: String): Flow<CenterSettings> = flow {
        val path = "centers/$centerId"
        emitAll(
            db.collection("centers").document(centerId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        CenterSettings(id = centerId)
                    } else {
                        snap.toCenterSettings()
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTests(centerId: String, uid: String): Flow<List<TestCatalogItem>> = flow {
        val path = "centers/$centerId/tests"
        emitAll(
            db.collection("centers").document(centerId).collection("tests")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toTestCatalogItem() }
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    handleFlowCatch(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeDoctors(centerId: String, uid: String): Flow<List<DoctorItem>> = flow {
        val path = "centers/$centerId/doctors"
        emitAll(
            db.collection("centers").document(centerId).collection("doctors")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toDoctorItem() }
                        .sortedWith(compareByDescending<DoctorItem> { it.selfDirect }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    handleFlowCatch(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observePartnerLabs(centerId: String, uid: String): Flow<List<PartnerLabItem>> = flow {
        val path = "centers/$centerId/partner_labs"
        emitAll(
            db.collection("centers").document(centerId).collection("partner_labs")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toPartnerLabItem() }
                        .sortedWith(compareByDescending<PartnerLabItem> { it.inHouse }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    handleFlowCatch(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeSamples(centerId: String, uid: String): Flow<List<SampleRecord>> = flow {
        val path = "centers/$centerId/samples"
        emitAll(
            db.collection("centers").document(centerId).collection("samples")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toSampleRecord() }
                        .sortedByDescending { it.collectedAtMillis }
                }
                .catch { error ->
                    handleFlowCatch(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeDoctorPayments(centerId: String, uid: String): Flow<List<DoctorPaymentRecord>> = flow {
        val path = "centers/$centerId/doctor_payments"
        emitAll(
            db.collection("centers").document(centerId).collection("doctor_payments")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toDoctorPaymentRecord() }
                        .sortedByDescending { it.paidAtMillis }
                }
                .catch { error ->
                    handleFlowCatch(error, OperationType.LIST, path, uid)
                }
        )
    }

    suspend fun joinCenterByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character Center Sync Code."))
        }
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("center_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Sync code '$code' not found."))
            }
            val targetCenterId = inviteSnap.getString("centerId")
                ?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Invalid invite record."))

            // Append uid to center memberUids (rules validate joinCode immutability & size <= 10)
            db.collection("centers").document(targetCenterId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Switch user's activeCenterId
            db.collection("users").document(uid).update(
                mapOf(
                    "activeCenterId" to targetCenterId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(targetCenterId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "center_invites/$code")
            Result.failure(e)
        }
    }

    suspend fun switchBackToOwnCenter(): Result<String> {
        return try {
            val uid = requireUserId()
            val ownCenterRef = db.collection("centers").document(uid)
            val snap = ownCenterRef.get().await()
            if (!snap.exists()) {
                val joinCode = generateInviteCode()
                ownCenterRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "joinCode" to joinCode,
                        "centerName" to "LabTrack Diagnostic Center",
                        "centerAddress" to "Main Road, Medical Chowk",
                        "centerPhone" to "+91 98765 43210",
                        "defaultDeliveryWindow" to "Same Day 6:00 PM",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                db.collection("center_invites").document(joinCode).set(
                    mapOf(
                        "joinCode" to joinCode,
                        "centerId" to uid,
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                seedDefaultMastersIfEmpty(uid, listOf(uid))
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "activeCenterId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    /**
     * Propagates updated center memberUids onto existing center subcollection docs so newly joined
     * mobile phones automatically receive all existing samples, doctors, tests, and partner labs.
     */
    suspend fun syncMemberUidsAcrossCenter(centerId: String, memberUids: List<String>) {
        if (centerId.isBlank() || memberUids.isEmpty()) return
        try {
            val uid = requireUserId()
            if (!memberUids.contains(uid)) return

            val subcollections = listOf("tests", "doctors", "doctor_payments", "partner_labs", "samples")
            for (sub in subcollections) {
                val docs = db.collection("centers").document(centerId).collection(sub)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val batch = db.batch()
                var updatesCount = 0
                docs.documents.forEach { doc ->
                    val existingMembers = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    if (!existingMembers.containsAll(memberUids) || existingMembers.size != memberUids.size) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to memberUids,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        updatesCount++
                    }
                }
                if (updatesCount > 0) {
                    batch.commit().await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "centers/$centerId")
        }
    }

    fun generateNextSampleIdFromList(existingSamples: List<SampleRecord>): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val prefix = "SMP-$year-"
        val maxSeq = existingSamples.mapNotNull { s ->
            if (s.sampleId.startsWith(prefix)) {
                s.sampleId.removePrefix(prefix).toIntOrNull()
            } else null
        }.maxOrNull() ?: 0
        return "$prefix${(maxSeq + 1).toString().padStart(3, '0')}"
    }

    suspend fun saveSample(
        centerId: String,
        memberUids: List<String>,
        record: SampleRecord
    ): Result<String> {
        var path = "centers/$centerId/samples"
        return try {
            val uid = requireUserId()
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val collection = db.collection("centers").document(centerId).collection("samples")

            val testMaps = record.selectedTests.map { t ->
                mapOf(
                    "testId" to t.testId,
                    "name" to t.name,
                    "mrpRate" to t.mrpRate,
                    "b2bCost" to t.b2bCost
                )
            }

            if (record.id.isBlank()) {
                val docRef = collection.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "centerId" to centerId,
                    "memberUids" to members,
                    "sampleId" to record.sampleId.take(60),
                    "collectedAtMillis" to record.collectedAtMillis,
                    "patientName" to record.patientName.take(120),
                    "age" to record.age.coerceIn(1, 150),
                    "gender" to record.gender.label,
                    "mobile" to record.mobile.take(20),
                    "address" to record.address.take(200),
                    "doctorId" to record.doctorId.take(128),
                    "doctorName" to record.doctorName.take(120),
                    "doctorCommission" to record.doctorCommission,
                    "commissionStatus" to record.commissionStatus.name,
                    "commissionPaidAtMillis" to record.commissionPaidAtMillis,
                    "partnerLabId" to record.partnerLabId.take(128),
                    "partnerLabName" to record.partnerLabName.take(120),
                    "sampleTypes" to record.sampleTypes.take(10),
                    "dispatchStatus" to record.dispatchStatus.label,
                    "selectedTests" to testMaps,
                    "totalPrice" to record.totalPrice,
                    "discount" to record.discount,
                    "netPayable" to record.netPayable,
                    "paidAmount" to record.paidAmount,
                    "balanceDue" to record.balanceDue,
                    "paymentMode" to record.paymentMode.label,
                    "reportStatus" to record.reportStatus.label,
                    "reportDeliveredAtMillis" to record.reportDeliveredAtMillis,
                    "notes" to record.notes.take(500),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = collection.document(record.id)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "sampleId" to record.sampleId.take(60),
                    "collectedAtMillis" to record.collectedAtMillis,
                    "patientName" to record.patientName.take(120),
                    "age" to record.age.coerceIn(1, 150),
                    "gender" to record.gender.label,
                    "mobile" to record.mobile.take(20),
                    "address" to record.address.take(200),
                    "doctorId" to record.doctorId.take(128),
                    "doctorName" to record.doctorName.take(120),
                    "doctorCommission" to record.doctorCommission,
                    "commissionStatus" to record.commissionStatus.name,
                    "partnerLabId" to record.partnerLabId.take(128),
                    "partnerLabName" to record.partnerLabName.take(120),
                    "sampleTypes" to record.sampleTypes.take(10),
                    "dispatchStatus" to record.dispatchStatus.label,
                    "selectedTests" to testMaps,
                    "totalPrice" to record.totalPrice,
                    "discount" to record.discount,
                    "netPayable" to record.netPayable,
                    "paidAmount" to record.paidAmount,
                    "balanceDue" to record.balanceDue,
                    "paymentMode" to record.paymentMode.label,
                    "reportStatus" to record.reportStatus.label,
                    "notes" to record.notes.take(500),
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (record.reportDeliveredAtMillis != null) {
                    updates["reportDeliveredAtMillis"] = record.reportDeliveredAtMillis
                }
                if (record.commissionPaidAtMillis != null) {
                    updates["commissionPaidAtMillis"] = record.commissionPaidAtMillis
                }
                docRef.update(updates).await()
                Result.success(record.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSample(centerId: String, docId: String): Result<Unit> {
        val path = "centers/$centerId/samples/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank())
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReportDelivery(centerId: String, sample: SampleRecord): Result<Unit> {
        val path = "centers/$centerId/samples/${sample.id}"
        return try {
            requireUserId()
            val isNowDelivered = sample.reportStatus == ReportStatus.UNDELIVERED
            val updates = mutableMapOf<String, Any>(
                "reportStatus" to if (isNowDelivered) ReportStatus.DELIVERED.label else ReportStatus.UNDELIVERED.label,
                "dispatchStatus" to if (isNowDelivered) DispatchStatus.REPORT_RECEIVED.label else sample.dispatchStatus.label,
                "reportDeliveredAtMillis" to if (isNowDelivered) System.currentTimeMillis() else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDispatchStatus(centerId: String, sample: SampleRecord, status: DispatchStatus): Result<Unit> {
        val path = "centers/$centerId/samples/${sample.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "dispatchStatus" to status.label,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSampleId(centerId: String, sample: SampleRecord, newSampleId: String): Result<String> {
        val path = "centers/$centerId/samples/${sample.id}"
        return try {
            requireUserId()
            val cleaned = newSampleId.trim().take(60)
            require(cleaned.isNotBlank()) { "Sample ID cannot be blank." }
            db.document(path).update(
                mapOf(
                    "sampleId" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun collectBalanceDue(centerId: String, sample: SampleRecord, mode: PaymentMode): Result<Unit> {
        val path = "centers/$centerId/samples/${sample.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "paidAmount" to sample.netPayable,
                    "balanceDue" to 0.0,
                    "paymentMode" to mode.label,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSampleCommissionStatus(centerId: String, sample: SampleRecord): Result<Unit> {
        val path = "centers/$centerId/samples/${sample.id}"
        return try {
            requireUserId()
            val markPaid = sample.commissionStatus == CommissionStatus.UNPAID
            val updates = mapOf<String, Any>(
                "commissionStatus" to if (markPaid) CommissionStatus.PAID.name else CommissionStatus.UNPAID.name,
                "commissionPaidAtMillis" to if (markPaid) System.currentTimeMillis() else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun settleDoctorCommissions(centerId: String, samples: List<SampleRecord>): Result<Int> {
        val path = "centers/$centerId/samples"
        return try {
            requireUserId()
            val unpaid = samples.filter {
                it.doctorCommission > 0.0 && it.commissionStatus == CommissionStatus.UNPAID
            }
            if (unpaid.isEmpty()) return Result.success(0)

            val paidAt = System.currentTimeMillis()
            val batch = db.batch()
            unpaid.forEach { sample ->
                val ref = db.collection("centers").document(centerId)
                    .collection("samples").document(sample.id)
                batch.update(
                    ref,
                    mapOf(
                        "commissionStatus" to CommissionStatus.PAID.name,
                        "commissionPaidAtMillis" to paidAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(unpaid.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addDoctorPayment(
        centerId: String,
        memberUids: List<String>,
        doctor: DoctorItem,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String,
        paidAtMillis: Long = System.currentTimeMillis()
    ): Result<String> {
        var path = "centers/$centerId/doctor_payments"
        return try {
            val uid = requireUserId()
            require(amount > 0.0 && amount <= 1_000_000.0) { "Amount must be between ₹1 and ₹10,00,000." }
            val safeMode = when (paymentMode) {
                PaymentMode.CASH, PaymentMode.UPI, PaymentMode.CARD -> paymentMode
                PaymentMode.DUE -> PaymentMode.CASH
            }
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val ref = db.collection("centers").document(centerId)
                .collection("doctor_payments").document()
            path = ref.path
            ref.set(
                mapOf(
                    "centerId" to centerId,
                    "memberUids" to members,
                    "doctorId" to doctor.id.take(128),
                    "doctorName" to doctor.name.take(120).ifBlank { "Doctor" },
                    "amount" to amount,
                    "paymentMode" to safeMode.label,
                    "paidAtMillis" to paidAtMillis.coerceAtLeast(1L),
                    "notes" to notes.trim().take(300),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDoctorPayment(centerId: String, paymentId: String): Result<Unit> {
        val path = "centers/$centerId/doctor_payments/$paymentId"
        return try {
            requireUserId()
            require(paymentId.isNotBlank())
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTest(centerId: String, memberUids: List<String>, test: TestCatalogItem): Result<String> {
        var path = "centers/$centerId/tests"
        return try {
            val uid = requireUserId()
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val col = db.collection("centers").document(centerId).collection("tests")
            if (test.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "centerId" to centerId,
                        "memberUids" to members,
                        "name" to test.name.take(120),
                        "category" to test.category.take(80),
                        "mrpRate" to test.mrpRate,
                        "b2bCost" to test.b2bCost,
                        "defaultSampleType" to test.defaultSampleType.take(50),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            } else {
                val ref = col.document(test.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to test.name.take(120),
                        "category" to test.category.take(80),
                        "mrpRate" to test.mrpRate,
                        "b2bCost" to test.b2bCost,
                        "defaultSampleType" to test.defaultSampleType.take(50),
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(test.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTest(centerId: String, testId: String): Result<Unit> {
        val path = "centers/$centerId/tests/$testId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDoctor(centerId: String, memberUids: List<String>, doctor: DoctorItem): Result<DoctorItem> {
        var path = "centers/$centerId/doctors"
        return try {
            val uid = requireUserId()
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val col = db.collection("centers").document(centerId).collection("doctors")
            if (doctor.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "centerId" to centerId,
                        "memberUids" to members,
                        "name" to doctor.name.take(120),
                        "clinicName" to doctor.clinicName.take(150),
                        "specialty" to doctor.specialty.take(120),
                        "phone" to doctor.phone.take(20),
                        "selfDirect" to doctor.selfDirect,
                        "commissionType" to doctor.commissionType.name,
                        "commissionValue" to doctor.commissionValue,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(doctor.copy(id = ref.id, centerId = centerId, memberUids = members))
            } else {
                val ref = col.document(doctor.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to doctor.name.take(120),
                        "clinicName" to doctor.clinicName.take(150),
                        "specialty" to doctor.specialty.take(120),
                        "phone" to doctor.phone.take(20),
                        "commissionType" to doctor.commissionType.name,
                        "commissionValue" to doctor.commissionValue,
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(doctor)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDoctor(centerId: String, doctorId: String): Result<Unit> {
        val path = "centers/$centerId/doctors/$doctorId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePartnerLab(centerId: String, memberUids: List<String>, lab: PartnerLabItem): Result<PartnerLabItem> {
        var path = "centers/$centerId/partner_labs"
        return try {
            val uid = requireUserId()
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val col = db.collection("centers").document(centerId).collection("partner_labs")
            if (lab.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "centerId" to centerId,
                        "memberUids" to members,
                        "name" to lab.name.take(120),
                        "contactPerson" to lab.contactPerson.take(120),
                        "phone" to lab.phone.take(20),
                        "inHouse" to lab.inHouse,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(lab.copy(id = ref.id, centerId = centerId, memberUids = members))
            } else {
                val ref = col.document(lab.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to lab.name.take(120),
                        "contactPerson" to lab.contactPerson.take(120),
                        "phone" to lab.phone.take(20),
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(lab)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePartnerLab(centerId: String, labId: String): Result<Unit> {
        val path = "centers/$centerId/partner_labs/$labId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCenterSettings(centerId: String, settings: CenterSettings): Result<Unit> {
        val path = "centers/$centerId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "centerName" to settings.centerName.take(120),
                    "centerAddress" to settings.centerAddress.take(250),
                    "centerPhone" to settings.centerPhone.take(30),
                    "defaultDeliveryWindow" to settings.defaultDeliveryWindow.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun buildCsv(samples: List<SampleRecord>, scope: CsvExportScope): String {
        val now = System.currentTimeMillis()
        val filtered = when (scope) {
            CsvExportScope.TODAY -> samples.filter { FormatUtils.isSameDay(it.collectedAtMillis, now) }
            CsvExportScope.THIS_MONTH -> samples.filter { FormatUtils.isSameMonth(it.collectedAtMillis, now) }
            CsvExportScope.ALL -> samples
        }
        val sb = StringBuilder()
        sb.appendLine(
            "Sample ID,Collection Date,Patient Name,Age,Gender,Mobile,Address,Referred Doctor," +
                "Doctor Commission (INR),Commission Status,Partner Lab,Sample Types,Dispatch Status," +
                "Tests Ordered,Total MRP (INR),Discount (INR),Net Payable (INR),Paid (INR)," +
                "Balance Due (INR),Payment Mode,Report Status,Delivered At"
        )
        filtered.forEach { sample ->
            val testsStr = sample.selectedTests.joinToString(" | ") { "${it.name} (₹${it.mrpRate.toInt()})" }
            val typesStr = sample.sampleTypes.joinToString(" | ")
            val deliveredStr = sample.reportDeliveredAtMillis?.let { FormatUtils.formatDateTime(it) } ?: ""
            sb.appendLine(
                listOf(
                    sample.sampleId,
                    FormatUtils.formatDateTime(sample.collectedAtMillis),
                    sample.patientName,
                    sample.age.toString(),
                    sample.gender.label,
                    sample.mobile,
                    sample.address,
                    sample.doctorName,
                    sample.doctorCommission.toString(),
                    sample.commissionStatus.label,
                    sample.partnerLabName,
                    typesStr,
                    sample.dispatchStatus.label,
                    testsStr,
                    sample.totalPrice.toString(),
                    sample.discount.toString(),
                    sample.netPayable.toString(),
                    sample.paidAmount.toString(),
                    sample.balanceDue.toString(),
                    sample.paymentMode.label,
                    sample.reportStatus.label,
                    deliveredStr
                ).joinToString(",") { FormatUtils.escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    fun buildBackupJson(
        center: CenterSettings,
        tests: List<TestCatalogItem>,
        doctors: List<DoctorItem>,
        labs: List<PartnerLabItem>,
        samples: List<SampleRecord>
    ): String {
        val root = JSONObject()
        root.put("app", "LabTrack Pro")
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("centerSettings", JSONObject().apply {
            put("centerName", center.centerName)
            put("centerAddress", center.centerAddress)
            put("centerPhone", center.centerPhone)
            put("defaultDeliveryWindow", center.defaultDeliveryWindow)
        })

        val testsArr = JSONArray()
        tests.forEach { t ->
            testsArr.put(JSONObject().apply {
                put("name", t.name)
                put("category", t.category)
                put("mrpRate", t.mrpRate)
                put("b2bCost", t.b2bCost)
                put("defaultSampleType", t.defaultSampleType)
            })
        }
        root.put("tests", testsArr)

        val doctorsArr = JSONArray()
        doctors.forEach { d ->
            doctorsArr.put(JSONObject().apply {
                put("name", d.name)
                put("clinicName", d.clinicName)
                put("specialty", d.specialty)
                put("phone", d.phone)
                put("selfDirect", d.selfDirect)
                put("commissionType", d.commissionType.name)
                put("commissionValue", d.commissionValue)
            })
        }
        root.put("doctors", doctorsArr)

        val labsArr = JSONArray()
        labs.forEach { l ->
            labsArr.put(JSONObject().apply {
                put("name", l.name)
                put("contactPerson", l.contactPerson)
                put("phone", l.phone)
                put("inHouse", l.inHouse)
            })
        }
        root.put("partnerLabs", labsArr)

        val samplesArr = JSONArray()
        samples.forEach { s ->
            samplesArr.put(JSONObject().apply {
                put("sampleId", s.sampleId)
                put("collectedAtMillis", s.collectedAtMillis)
                put("patientName", s.patientName)
                put("age", s.age)
                put("gender", s.gender.label)
                put("mobile", s.mobile)
                put("address", s.address)
                put("doctorId", s.doctorId)
                put("doctorName", s.doctorName)
                put("doctorCommission", s.doctorCommission)
                put("commissionStatus", s.commissionStatus.name)
                if (s.commissionPaidAtMillis != null) put("commissionPaidAtMillis", s.commissionPaidAtMillis)
                put("partnerLabId", s.partnerLabId)
                put("partnerLabName", s.partnerLabName)
                put("sampleTypes", JSONArray(s.sampleTypes))
                put("dispatchStatus", s.dispatchStatus.label)
                val orderedArr = JSONArray()
                s.selectedTests.forEach { ot ->
                    orderedArr.put(JSONObject().apply {
                        put("testId", ot.testId)
                        put("name", ot.name)
                        put("mrpRate", ot.mrpRate)
                        put("b2bCost", ot.b2bCost)
                    })
                }
                put("selectedTests", orderedArr)
                put("totalPrice", s.totalPrice)
                put("discount", s.discount)
                put("netPayable", s.netPayable)
                put("paidAmount", s.paidAmount)
                put("balanceDue", s.balanceDue)
                put("paymentMode", s.paymentMode.label)
                put("reportStatus", s.reportStatus.label)
                if (s.reportDeliveredAtMillis != null) put("reportDeliveredAtMillis", s.reportDeliveredAtMillis)
                put("notes", s.notes)
            })
        }
        root.put("samples", samplesArr)
        return root.toString(2)
    }

    suspend fun importBackupJson(
        centerId: String,
        memberUids: List<String>,
        jsonString: String
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            val members = if (memberUids.contains(uid)) memberUids else (memberUids + uid).distinct()
            val root = JSONObject(jsonString)
            require(root.has("samples")) { "Invalid LabTrack backup file." }

            val samplesArr = root.optJSONArray("samples") ?: JSONArray()
            var imported = 0
            for (i in 0 until samplesArr.length()) {
                val o = samplesArr.getJSONObject(i)
                val typesArr = o.optJSONArray("sampleTypes") ?: JSONArray()
                val types = (0 until typesArr.length()).map { typesArr.getString(it) }
                val testsArr = o.optJSONArray("selectedTests") ?: JSONArray()
                val orderedTests = (0 until testsArr.length()).map { idx ->
                    val ot = testsArr.getJSONObject(idx)
                    OrderedTest(
                        testId = ot.optString("testId", ""),
                        name = ot.optString("name", "Test"),
                        mrpRate = ot.optDouble("mrpRate", 0.0),
                        b2bCost = ot.optDouble("b2bCost", 0.0)
                    )
                }.ifEmpty { listOf(OrderedTest(name = "General Test", mrpRate = o.optDouble("totalPrice", 0.0))) }

                val record = SampleRecord(
                    sampleId = o.getString("sampleId"),
                    collectedAtMillis = o.optLong("collectedAtMillis", System.currentTimeMillis()),
                    patientName = o.getString("patientName"),
                    age = o.optInt("age", 30).coerceIn(1, 150),
                    gender = Gender.fromLabel(o.optString("gender", Gender.MALE.label)),
                    mobile = o.optString("mobile", ""),
                    address = o.optString("address", ""),
                    doctorId = o.optString("doctorId", ""),
                    doctorName = o.optString("doctorName", "Self / Direct"),
                    doctorCommission = o.optDouble("doctorCommission", 0.0),
                    commissionStatus = CommissionStatus.fromName(o.optString("commissionStatus", "UNPAID")),
                    commissionPaidAtMillis = if (o.has("commissionPaidAtMillis") && !o.isNull("commissionPaidAtMillis")) {
                        o.getLong("commissionPaidAtMillis")
                    } else null,
                    partnerLabId = o.optString("partnerLabId", ""),
                    partnerLabName = o.optString("partnerLabName", "In-House Lab"),
                    sampleTypes = types,
                    dispatchStatus = DispatchStatus.fromLabel(o.optString("dispatchStatus", DispatchStatus.RECEIVED.label)),
                    selectedTests = orderedTests,
                    totalPrice = o.optDouble("totalPrice", 0.0),
                    discount = o.optDouble("discount", 0.0),
                    netPayable = o.optDouble("netPayable", 0.0),
                    paidAmount = o.optDouble("paidAmount", 0.0),
                    balanceDue = o.optDouble("balanceDue", 0.0),
                    paymentMode = PaymentMode.fromLabel(o.optString("paymentMode", PaymentMode.CASH.label)),
                    reportStatus = ReportStatus.fromLabel(o.optString("reportStatus", ReportStatus.UNDELIVERED.label)),
                    reportDeliveredAtMillis = if (o.has("reportDeliveredAtMillis") && !o.isNull("reportDeliveredAtMillis")) {
                        o.getLong("reportDeliveredAtMillis")
                    } else null,
                    notes = o.optString("notes", "")
                )
                saveSample(centerId, members, record).getOrThrow()
                imported++
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "centers/$centerId/samples")
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultMastersIfEmpty(centerId: String, memberUids: List<String>) {
        val batch = db.batch()
        val testsCol = db.collection("centers").document(centerId).collection("tests")
        defaultTests().forEach { t ->
            batch.set(
                testsCol.document(),
                mapOf(
                    "centerId" to centerId,
                    "memberUids" to memberUids,
                    "name" to t.name,
                    "category" to t.category,
                    "mrpRate" to t.mrpRate,
                    "b2bCost" to t.b2bCost,
                    "defaultSampleType" to t.defaultSampleType,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        val doctorsCol = db.collection("centers").document(centerId).collection("doctors")
        batch.set(
            doctorsCol.document(),
            mapOf(
                "centerId" to centerId,
                "memberUids" to memberUids,
                "name" to "Self / Direct",
                "clinicName" to "Walk-in Patient",
                "specialty" to "Direct Visit",
                "phone" to "",
                "selfDirect" to true,
                "commissionType" to CommissionType.PERCENTAGE.name,
                "commissionValue" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val labsCol = db.collection("centers").document(centerId).collection("partner_labs")
        defaultPartnerLabs().forEach { l ->
            batch.set(
                labsCol.document(),
                mapOf(
                    "centerId" to centerId,
                    "memberUids" to memberUids,
                    "name" to l.name,
                    "contactPerson" to l.contactPerson,
                    "phone" to l.phone,
                    "inHouse" to l.inHouse,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    /**
     * One-time idempotent sync that adds the Serum Collection Center Rate List tests and partner labs
     * and removes legacy overlapping/duplicate entries without overwriting user-customized items later.
     */
    suspend fun syncRateListCatalogIfNeeded(centerId: String) {
        if (centerId.isBlank()) return
        val prefs = appContext?.getSharedPreferences("labtrack_prefs", Context.MODE_PRIVATE)
        val prefKey = "pdf_ratelist_v2_dedup_$centerId"
        if (prefs?.getBoolean(prefKey, false) == true) return

        try {
            val uid = requireUserId()
            val centerSnap = db.collection("centers").document(centerId).get().await()
            if (!centerSnap.exists()) return
            val centerMembers = (centerSnap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(uid)
            if (!centerMembers.contains(uid)) return

            val testsCol = db.collection("centers").document(centerId).collection("tests")
            val existingTestSnaps = testsCol
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
            val existingTestItems = existingTestSnaps.mapNotNull { it.toTestCatalogItem() }

            // 1. Delete any duplicate / legacy overlapping test docs first
            val duplicateTestIds = findDuplicateTestIdsToRemove(existingTestItems)
            if (duplicateTestIds.isNotEmpty()) {
                duplicateTestIds.chunked(400).forEach { chunk ->
                    val delBatch = db.batch()
                    chunk.forEach { docId -> delBatch.delete(testsCol.document(docId)) }
                    delBatch.commit().await()
                }
            }

            val duplicateTestIdSet = duplicateTestIds.toSet()
            val remainingTestsByName = existingTestSnaps
                .filterNot { duplicateTestIdSet.contains(it.id) }
                .mapNotNull { doc ->
                    val item = doc.toTestCatalogItem() ?: return@mapNotNull null
                    normalizeCatalogKey(item.name) to doc
                }
                .toMap()

            // 2. Ensure all 37 PDF rate-list tests exist using deterministic doc IDs (multi-phone safe)
            val batch = db.batch()
            var writeCount = 0

            defaultTests().forEach { target ->
                val key = normalizeCatalogKey(target.name)
                val existingDoc = remainingTestsByName[key]
                if (existingDoc == null) {
                    val deterministicDoc = testsCol.document("ratelist_$key")
                    batch.set(
                        deterministicDoc,
                        mapOf(
                            "centerId" to centerId,
                            "memberUids" to centerMembers,
                            "name" to target.name,
                            "category" to target.category,
                            "mrpRate" to target.mrpRate,
                            "b2bCost" to target.b2bCost,
                            "defaultSampleType" to target.defaultSampleType,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    writeCount++
                } else {
                    val existingRate = (existingDoc.get("mrpRate") as? Number)?.toDouble() ?: -1.0
                    if (existingRate != target.mrpRate) {
                        batch.update(
                            existingDoc.reference,
                            mapOf(
                                "mrpRate" to target.mrpRate,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        writeCount++
                    }
                }
            }

            // 3. Deduplicate partner labs & ensure PDF rate-list partner labs exist
            val labsCol = db.collection("centers").document(centerId).collection("partner_labs")
            val existingLabSnaps = labsCol
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
            val existingLabItems = existingLabSnaps.mapNotNull { it.toPartnerLabItem() }
            val duplicateLabIds = findDuplicateLabIdsToRemove(existingLabItems)
            if (duplicateLabIds.isNotEmpty()) {
                duplicateLabIds.chunked(400).forEach { chunk ->
                    val delBatch = db.batch()
                    chunk.forEach { docId -> delBatch.delete(labsCol.document(docId)) }
                    delBatch.commit().await()
                }
            }

            val duplicateLabIdSet = duplicateLabIds.toSet()
            val remainingLabKeys = existingLabItems
                .filterNot { duplicateLabIdSet.contains(it.id) }
                .map { canonicalLabKey(it.name) }
                .toSet()

            defaultPartnerLabs().forEach { lab ->
                val canonicalKey = canonicalLabKey(lab.name)
                if (!remainingLabKeys.contains(canonicalKey)) {
                    batch.set(
                        labsCol.document("ratelist_lab_$canonicalKey"),
                        mapOf(
                            "centerId" to centerId,
                            "memberUids" to centerMembers,
                            "name" to lab.name,
                            "contactPerson" to lab.contactPerson,
                            "phone" to lab.phone,
                            "inHouse" to lab.inHouse,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    writeCount++
                }
            }

            if (writeCount > 0) {
                batch.commit().await()
            }
            prefs?.edit()?.putBoolean(prefKey, true)?.apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "centers/$centerId/tests")
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private suspend fun handleFlowCatch(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = unwrapFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    private fun DocumentSnapshot.toCenterSettings(): CenterSettings {
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return CenterSettings(
            id = id,
            ownerId = getString("ownerId") ?: "",
            memberUids = members,
            joinCode = getString("joinCode") ?: "",
            centerName = getString("centerName") ?: "LabTrack Diagnostic Center",
            centerAddress = getString("centerAddress") ?: "",
            centerPhone = getString("centerPhone") ?: "",
            defaultDeliveryWindow = getString("defaultDeliveryWindow") ?: "Same Day 6:00 PM",
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toTestCatalogItem(): TestCatalogItem? {
        val name = getString("name") ?: return null
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return TestCatalogItem(
            id = id,
            centerId = getString("centerId") ?: "",
            memberUids = members,
            name = name,
            category = getString("category") ?: "General",
            mrpRate = (get("mrpRate") as? Number)?.toDouble() ?: 0.0,
            b2bCost = (get("b2bCost") as? Number)?.toDouble() ?: 0.0,
            defaultSampleType = getString("defaultSampleType") ?: "Serum",
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toDoctorItem(): DoctorItem? {
        val name = getString("name") ?: return null
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return DoctorItem(
            id = id,
            centerId = getString("centerId") ?: "",
            memberUids = members,
            name = name,
            clinicName = getString("clinicName") ?: "",
            specialty = getString("specialty") ?: "",
            phone = getString("phone") ?: "",
            selfDirect = getBoolean("selfDirect") ?: false,
            commissionType = CommissionType.fromName(getString("commissionType") ?: "PERCENTAGE"),
            commissionValue = (get("commissionValue") as? Number)?.toDouble() ?: 0.0,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toPartnerLabItem(): PartnerLabItem? {
        val name = getString("name") ?: return null
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return PartnerLabItem(
            id = id,
            centerId = getString("centerId") ?: "",
            memberUids = members,
            name = name,
            contactPerson = getString("contactPerson") ?: "",
            phone = getString("phone") ?: "",
            inHouse = getBoolean("inHouse") ?: false,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toSampleRecord(): SampleRecord? {
        val sampleId = getString("sampleId") ?: return null
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val types = (get("sampleTypes") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val rawTests = (get("selectedTests") as? List<*>)?.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            OrderedTest(
                testId = map["testId"] as? String ?: "",
                name = map["name"] as? String ?: "",
                mrpRate = (map["mrpRate"] as? Number)?.toDouble() ?: 0.0,
                b2bCost = (map["b2bCost"] as? Number)?.toDouble() ?: 0.0
            )
        } ?: emptyList()

        return SampleRecord(
            id = id,
            centerId = getString("centerId") ?: "",
            memberUids = members,
            sampleId = sampleId,
            collectedAtMillis = (get("collectedAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
            patientName = getString("patientName") ?: "",
            age = (get("age") as? Number)?.toInt() ?: 0,
            gender = Gender.fromLabel(getString("gender") ?: "Male"),
            mobile = getString("mobile") ?: "",
            address = getString("address") ?: "",
            doctorId = getString("doctorId") ?: "",
            doctorName = getString("doctorName") ?: "Self / Direct",
            doctorCommission = (get("doctorCommission") as? Number)?.toDouble() ?: 0.0,
            commissionStatus = CommissionStatus.fromName(getString("commissionStatus") ?: "UNPAID"),
            commissionPaidAtMillis = (get("commissionPaidAtMillis") as? Number)?.toLong(),
            partnerLabId = getString("partnerLabId") ?: "",
            partnerLabName = getString("partnerLabName") ?: "In-House Lab",
            sampleTypes = types,
            dispatchStatus = DispatchStatus.fromLabel(getString("dispatchStatus") ?: "Received at Center"),
            selectedTests = rawTests,
            totalPrice = (get("totalPrice") as? Number)?.toDouble() ?: 0.0,
            discount = (get("discount") as? Number)?.toDouble() ?: 0.0,
            netPayable = (get("netPayable") as? Number)?.toDouble() ?: 0.0,
            paidAmount = (get("paidAmount") as? Number)?.toDouble() ?: 0.0,
            balanceDue = (get("balanceDue") as? Number)?.toDouble() ?: 0.0,
            paymentMode = PaymentMode.fromLabel(getString("paymentMode") ?: "Cash"),
            reportStatus = ReportStatus.fromLabel(getString("reportStatus") ?: "Undelivered"),
            reportDeliveredAtMillis = (get("reportDeliveredAtMillis") as? Number)?.toLong(),
            notes = getString("notes") ?: "",
            createdByUid = getString("createdByUid") ?: "",
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toDoctorPaymentRecord(): DoctorPaymentRecord? {
        val amount = (get("amount") as? Number)?.toDouble() ?: return null
        if (amount <= 0.0) return null
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return DoctorPaymentRecord(
            id = id,
            centerId = getString("centerId") ?: "",
            memberUids = members,
            doctorId = getString("doctorId") ?: "",
            doctorName = getString("doctorName") ?: "",
            amount = amount,
            paymentMode = PaymentMode.fromLabel(getString("paymentMode") ?: PaymentMode.CASH.label),
            paidAtMillis = (get("paidAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
            notes = getString("notes") ?: "",
            createdByUid = getString("createdByUid") ?: "",
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun defaultTests(): List<TestCatalogItem> = rateListCatalog()

    private fun defaultPartnerLabs(): List<PartnerLabItem> = rateListPartnerLabs()

    companion object {
        private val legacyTestAliasToCanonicalKey: Map<String, String> = mapOf(
            "cbccompletebloodcount" to "cbc",
            "completebloodcountcbc" to "cbc",
            "completebloodcount" to "cbc",
            "bloodsugarfastingfbs" to "bloodsugarfpp",
            "fastingbloodsugarfbs" to "bloodsugarfpp",
            "fbs" to "bloodsugarfpp",
            "bloodsugarppppbs" to "bloodsugarfpp",
            "postprandialbloodsugarppbs" to "bloodsugarfpp",
            "ppbs" to "bloodsugarfpp",
            "bloodsugarrandom" to "bsr",
            "bloodsugarrandomrbs" to "bsr",
            "randombloodsugarrbs" to "bsr",
            "rbs" to "bsr",
            "csofurine" to "csculturesensitivity",
            "urinecs" to "csculturesensitivity",
            "urineculturesensitivity" to "csculturesensitivity",
            "culturesensitivityofurine" to "csculturesensitivity",
            "liverfunctiontestlft" to "lftliverfunctiontest",
            "kidneyfunctiontestkft" to "kftkidneyfunctiontest",
            "thyroidprofilet3t4tsh" to "t3t4tsh",
            "thyroidprofile" to "t3t4tsh",
            "urineroutinemicroscopy" to "reofurine",
            "urineroutineandmicroscopy" to "reofurine",
            "urinere" to "reofurine",
            "urineroutine" to "reofurine",
            "denguens1igm" to "dengue",
            "denguens1" to "dengue",
            "dengueantigen" to "dengue",
            "typhidottyphoid" to "typhoid",
            "typhidotigm" to "typhoid",
            "typhidot" to "typhoid",
            "malariaantigenmp" to "mpkitmalaria",
            "mpmalaria" to "mpkitmalaria",
            "malariaparasitemp" to "mpkitmalaria",
            "vdrl" to "vdrlrpr",
            "widal" to "widaltest",
            "creactiveproteincrp" to "crp",
            "crpcreactiveprotein" to "crp",
            "erythrocytesedimentationrateesr" to "esr",
            "esrerythrocytesedimentationrate" to "esr",
            "glycosylatedhemoglobinhba1c" to "hba1c",
            "hba1cglycosylatedhemoglobin" to "hba1c",
            "abobloodgrouping" to "abobloodgroup",
            "bloodgroupabo" to "abobloodgroup",
            "serumcholesterol" to "cholesterol",
            "totalcholesterol" to "cholesterol",
            "serumelectrolytes" to "electrolytes",
            "serumuricacid" to "uricacid",
            "creatinineserum" to "serumcreatinine",
            "creatinine" to "serumcreatinine",
            "rheumatoidfactorra" to "rafactor",
            "rafactorrheumatoidfactor" to "rafactor",
            "rheumatoidfactor" to "rafactor",
            "sgotast" to "sgot",
            "sgptalt" to "sgpt",
            "serumcalcium" to "calcium",
            "uricacidserum" to "uricacid",
            "lipidprofilecomplete" to "lipidprofile"
        )

        fun normalizeCatalogKey(name: String): String {
            return name.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        }

        fun canonicalLabKey(name: String): String {
            val k = normalizeCatalogKey(name)
            return when {
                k.contains("thyrocare") -> "thyrocaretechnologieslimited"
                k.contains("lalpath") -> "drlalpathlabs"
                k.contains("serumanalysis") -> "serumanalysiscentrepvtltd"
                k.contains("apollodiagnostics") || k == "apollo" -> "apollodiagnostics"
                k == "inhouselab" -> "inhouselab"
                else -> k
            }
        }

        fun findDuplicateTestIdsToRemove(tests: List<TestCatalogItem>): List<String> {
            if (tests.isEmpty()) return emptyList()
            val rateListByKey = rateListCatalog().associateBy { normalizeCatalogKey(it.name) }
            val presentNormalizedKeys = tests.map { normalizeCatalogKey(it.name) }.toSet()

            val toDelete = linkedSetOf<String>()

            // 1. Remove legacy starter aliases whenever the canonical PDF Rate List test exists
            tests.forEach { item ->
                if (item.id.isBlank()) return@forEach
                val norm = normalizeCatalogKey(item.name)
                val canonical = legacyTestAliasToCanonicalKey[norm]
                if (canonical != null && presentNormalizedKeys.contains(canonical)) {
                    toDelete.add(item.id)
                }
            }

            // 2. Remove exact/normalized duplicates (keep the best single entry per normalized key)
            tests.filter { it.id.isNotBlank() && !toDelete.contains(it.id) }
                .groupBy { normalizeCatalogKey(it.name) }
                .forEach { (normKey, group) ->
                    if (group.size > 1) {
                        val expected = rateListByKey[normKey]
                        val keeper = group.maxByOrNull { item ->
                            var score = 0
                            if (expected != null && item.name == expected.name) score += 4
                            if (expected != null && item.mrpRate == expected.mrpRate) score += 2
                            if (item.id.startsWith("ratelist_")) score += 1
                            score
                        } ?: group.first()
                        group.forEach { item ->
                            if (item.id != keeper.id) {
                                toDelete.add(item.id)
                            }
                        }
                    }
                }

            return toDelete.toList()
        }

        fun findDuplicateLabIdsToRemove(labs: List<PartnerLabItem>): List<String> {
            if (labs.isEmpty()) return emptyList()
            val rateListNames = rateListPartnerLabs().associateBy { canonicalLabKey(it.name) }
            val toDelete = linkedSetOf<String>()

            labs.filter { it.id.isNotBlank() }
                .groupBy { canonicalLabKey(it.name) }
                .forEach { (key, group) ->
                    if (group.size > 1) {
                        val expected = rateListNames[key]
                        val keeper = group.maxByOrNull { lab ->
                            var score = 0
                            if (lab.inHouse) score += 10
                            if (expected != null && lab.name == expected.name) score += 4
                            if (lab.id.startsWith("ratelist_lab_")) score += 1
                            score
                        } ?: group.first()
                        group.forEach { lab ->
                            // Respect firestore.rules: never attempt to delete inHouse == true labs
                            if (lab.id != keeper.id && !lab.inHouse) {
                                toDelete.add(lab.id)
                            }
                        }
                    }
                }

            return toDelete.toList()
        }

        fun rateListCatalog(): List<TestCatalogItem> = listOf(
            TestCatalogItem(name = "CBC", category = "Hematology", mrpRate = 300.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "BS(R)", category = "Biochemistry", mrpRate = 50.0, b2bCost = 0.0, defaultSampleType = "Fluoride"),
            TestCatalogItem(name = "ABO (Blood Group)", category = "Hematology", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "SGPT", category = "Biochemistry", mrpRate = 150.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "SGOT", category = "Biochemistry", mrpRate = 150.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "ESR", category = "Hematology", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "HIV", category = "Serology", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "HCV", category = "Serology", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "HBsAg", category = "Serology", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "VDRL (RPR)", category = "Serology", mrpRate = 150.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "ASO Titer", category = "Serology", mrpRate = 250.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "RA Factor", category = "Serology", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "T3, T4, TSH", category = "Endocrinology", mrpRate = 600.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "LFT (Liver Function Test)", category = "Biochemistry", mrpRate = 650.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "KFT (Kidney Function Test)", category = "Biochemistry", mrpRate = 700.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Lipid Profile", category = "Biochemistry", mrpRate = 600.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "MP kit (Malaria)", category = "Microbiology", mrpRate = 250.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "Typhoid", category = "Serology", mrpRate = 450.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Dengue", category = "Serology", mrpRate = 900.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Widal Test", category = "Serology", mrpRate = 250.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "CRP", category = "Serology", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Serum Creatinine", category = "Biochemistry", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Blood Urea", category = "Biochemistry", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Uric Acid", category = "Biochemistry", mrpRate = 250.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Cholesterol", category = "Biochemistry", mrpRate = 200.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "C/S (Culture & Sensitivity)", category = "Microbiology", mrpRate = 250.0, b2bCost = 0.0, defaultSampleType = "Urine"),
            TestCatalogItem(name = "HbA1c", category = "Biochemistry", mrpRate = 600.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "Electrolytes", category = "Biochemistry", mrpRate = 700.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Total Bilirubin", category = "Biochemistry", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Direct Bilirubin", category = "Biochemistry", mrpRate = 75.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Indirect Bilirubin", category = "Biochemistry", mrpRate = 75.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "Calcium", category = "Biochemistry", mrpRate = 300.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "TSH", category = "Endocrinology", mrpRate = 300.0, b2bCost = 0.0, defaultSampleType = "Serum"),
            TestCatalogItem(name = "MF Test", category = "Microbiology", mrpRate = 900.0, b2bCost = 0.0, defaultSampleType = "EDTA Blood"),
            TestCatalogItem(name = "Blood Sugar (F) (PP)", category = "Biochemistry", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "Fluoride"),
            TestCatalogItem(name = "R/E of Urine", category = "Clinical Pathology", mrpRate = 100.0, b2bCost = 0.0, defaultSampleType = "Urine"),
            TestCatalogItem(name = "Vitamin D & B12", category = "Endocrinology", mrpRate = 2400.0, b2bCost = 0.0, defaultSampleType = "Serum")
        )

        fun rateListPartnerLabs(): List<PartnerLabItem> = listOf(
            PartnerLabItem(name = "In-House Lab", contactPerson = "Center Technician", inHouse = true),
            PartnerLabItem(name = "Serum Analysis Centre Pvt. Ltd.", contactPerson = "Processing Desk"),
            PartnerLabItem(name = "Apollo Diagnostics", contactPerson = "Partner Desk"),
            PartnerLabItem(name = "Pathkind Labs", contactPerson = "Partner Desk"),
            PartnerLabItem(name = "Thyrocare Technologies Limited", contactPerson = "Regional Hub"),
            PartnerLabItem(name = "HYPATHO LAB", contactPerson = "Partner Desk"),
            PartnerLabItem(name = "Dr. Lal Path Labs", contactPerson = "Collection Desk"),
            PartnerLabItem(name = "Redcliffe Labs", contactPerson = "Partner Desk"),
            PartnerLabItem(name = "Neuberg Diagnostics", contactPerson = "Partner Desk"),
            PartnerLabItem(name = "Healthplus Diagnostic", contactPerson = "Partner Desk")
        )
    }
}
