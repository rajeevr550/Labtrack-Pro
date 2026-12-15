package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CenterSettings
import com.example.data.model.CommissionBalanceCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.DashboardMetrics
import com.example.data.model.DispatchStatus
import com.example.data.model.DoctorItem
import com.example.data.model.DoctorPaymentRecord
import com.example.data.model.DoctorReferralSummary
import com.example.data.model.LabForwardSummary
import com.example.data.model.PartnerLabItem
import com.example.data.model.PaymentMode
import com.example.data.model.ReportStatus
import com.example.data.model.SampleRecord
import com.example.data.model.TestCatalogItem
import com.example.data.model.TrackingFilter
import com.example.data.repository.CsvExportScope
import com.example.data.repository.FirestoreLabRepository
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SyncState {
    data object Loading : SyncState
    data class Ready(val centerId: String) : SyncState
    data class Error(val message: String) : SyncState
}

@OptIn(ExperimentalCoroutinesApi::class)
class LabViewModel(
    private val repository: FirestoreLabRepository,
    val currentUserId: String
) : ViewModel() {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Loading)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _activeCenterId = MutableStateFlow("")
    val activeCenterId: StateFlow<String> = _activeCenterId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(TrackingFilter.ALL)
    val selectedFilter: StateFlow<TrackingFilter> = _selectedFilter.asStateFlow()

    private val _selectedSampleForReceipt = MutableStateFlow<SampleRecord?>(null)
    val selectedSampleForReceipt: StateFlow<SampleRecord?> = _selectedSampleForReceipt.asStateFlow()

    private val _selectedDoctorForStatement = MutableStateFlow<DoctorItem?>(null)
    val selectedDoctorForStatement: StateFlow<DoctorItem?> = _selectedDoctorForStatement.asStateFlow()

    private val _editingSample = MutableStateFlow<SampleRecord?>(null)
    val editingSample: StateFlow<SampleRecord?> = _editingSample.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>()
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    val centerSettings: StateFlow<CenterSettings> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observeCenterSettings(centerId)
        }
        .catch { error ->
            handleStreamError(error, "center settings")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CenterSettings())

    val tests: StateFlow<List<TestCatalogItem>> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observeTests(centerId, currentUserId)
        }
        .catch { error ->
            handleStreamError(error, "test catalog")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val doctors: StateFlow<List<DoctorItem>> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observeDoctors(centerId, currentUserId)
        }
        .catch { error ->
            handleStreamError(error, "doctors")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val partnerLabs: StateFlow<List<PartnerLabItem>> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observePartnerLabs(centerId, currentUserId)
        }
        .catch { error ->
            handleStreamError(error, "partner labs")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val samples: StateFlow<List<SampleRecord>> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observeSamples(centerId, currentUserId)
        }
        .catch { error ->
            handleStreamError(error, "samples")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val doctorPayments: StateFlow<List<DoctorPaymentRecord>> = _activeCenterId
        .filter { it.isNotBlank() }
        .flatMapLatest { centerId ->
            repository.observeDoctorPayments(centerId, currentUserId)
        }
        .catch { error ->
            handleStreamError(error, "doctor payments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val suggestedSampleId: StateFlow<String> = samples
        .map { repository.generateNextSampleIdFromList(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "SMP-2026-001")

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        doctors,
        samples,
        doctorPayments
    ) { docs, list, payments ->
        val now = System.currentTimeMillis()
        val todaySamples = list.filter { FormatUtils.isSameDay(it.collectedAtMillis, now) }
        val sentPending = list.count {
            it.dispatchStatus != DispatchStatus.REPORT_RECEIVED && it.reportStatus == ReportStatus.UNDELIVERED
        }
        val readyUndelivered = list.count {
            it.reportStatus == ReportStatus.UNDELIVERED &&
                (it.dispatchStatus == DispatchStatus.REPORT_RECEIVED ||
                    it.partnerLabName.contains("In-House", ignoreCase = true))
        }
        val deliveredToday = list.count { sample ->
            sample.reportStatus == ReportStatus.DELIVERED &&
                FormatUtils.isSameDay(sample.reportDeliveredAtMillis ?: sample.collectedAtMillis, now)
        }
        val revenueToday = todaySamples.sumOf { it.paidAmount }
        val pendingDues = list.sumOf { it.balanceDue }
        val pendingCommission = CommissionBalanceCalculator.computeTotalPendingAcrossDoctors(
            doctors = docs,
            allSamples = list,
            allPayments = payments
        )

        DashboardMetrics(
            totalSamplesToday = todaySamples.size,
            sentToLabsPending = sentPending,
            reportsReadyUndelivered = readyUndelivered,
            reportsDeliveredToday = deliveredToday,
            collectionRevenueToday = revenueToday,
            pendingDuesTotal = pendingDues,
            pendingDoctorCommission = pendingCommission
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DashboardMetrics())

    val filteredSamples: StateFlow<List<SampleRecord>> = combine(
        samples,
        _searchQuery,
        _selectedFilter
    ) { list, query, filter ->
        val trimmed = query.trim().lowercase()
        list.filter { sample ->
            val matchesFilter = when (filter) {
                TrackingFilter.ALL -> true
                TrackingFilter.UNDELIVERED -> sample.reportStatus == ReportStatus.UNDELIVERED
                TrackingFilter.DELIVERED -> sample.reportStatus == ReportStatus.DELIVERED
                TrackingFilter.PENDING_DISPATCH -> sample.dispatchStatus != DispatchStatus.REPORT_RECEIVED
                TrackingFilter.PAYMENT_DUE -> sample.balanceDue > 0.0
            }
            val matchesQuery = trimmed.isEmpty() ||
                sample.patientName.lowercase().contains(trimmed) ||
                sample.mobile.lowercase().contains(trimmed) ||
                sample.sampleId.lowercase().contains(trimmed) ||
                sample.doctorName.lowercase().contains(trimmed) ||
                sample.partnerLabName.lowercase().contains(trimmed) ||
                sample.selectedTests.any { it.name.lowercase().contains(trimmed) }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val doctorReferralSummaries: StateFlow<List<DoctorReferralSummary>> = combine(
        doctors,
        samples,
        doctorPayments
    ) { docs, sampleList, paymentList ->
        docs.map { doc ->
            val breakdown = CommissionBalanceCalculator.computeDoctorBreakdown(
                doctor = doc,
                allSamples = sampleList,
                allPayments = paymentList
            )
            DoctorReferralSummary(
                doctor = doc,
                referralCount = breakdown.referralCount,
                totalRevenue = breakdown.totalRevenue,
                totalCommissionEarned = breakdown.totalCommissionEarned,
                commissionPaid = breakdown.commissionPaid,
                commissionPending = breakdown.commissionPending,
                manualPaidTotal = breakdown.manualPaid
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val labForwardSummaries: StateFlow<List<LabForwardSummary>> = combine(
        partnerLabs,
        samples
    ) { labs, sampleList ->
        labs.map { lab ->
            val sent = sampleList.filter { it.partnerLabId == lab.id || it.partnerLabName == lab.name }
            val b2b = sent.sumOf { s -> s.selectedTests.sumOf { it.b2bCost } }
            LabForwardSummary(
                lab = lab,
                sampleCount = sent.size,
                totalB2bCost = b2b
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    init {
        viewModelScope.launch {
            if (currentUserId.isBlank()) {
                _syncState.value = SyncState.Error("Authentication required.")
                return@launch
            }
            val result = repository.bootstrapUserAndCenter(currentUserId)
            result.fold(
                onSuccess = { initialCenterId ->
                    _activeCenterId.value = initialCenterId
                    _syncState.value = SyncState.Ready(initialCenterId)
                    observeActiveCenterChanges()
                    observeMemberListPropagation()
                    launch {
                        repository.syncRateListCatalogIfNeeded(initialCenterId)
                    }
                },
                onFailure = { err ->
                    _syncState.value = SyncState.Error(err.localizedMessage ?: "Failed to initialize sync workspace.")
                }
            )
        }
    }

    private fun observeActiveCenterChanges() {
        viewModelScope.launch {
            repository.observeActiveCenterId(currentUserId)
                .catch { error -> handleStreamError(error, "active workspace") }
                .collect { centerId ->
                    if (centerId.isNotBlank() && centerId != _activeCenterId.value) {
                        _activeCenterId.value = centerId
                        _syncState.value = SyncState.Ready(centerId)
                    }
                }
        }
    }

    private fun observeMemberListPropagation() {
        viewModelScope.launch {
            centerSettings.collect { center ->
                if (center.id.isNotBlank() && center.memberUids.size > 1) {
                    repository.syncMemberUidsAcrossCenter(center.id, center.memberUids)
                }
            }
        }
    }

    private fun handleStreamError(error: Throwable, label: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        _streamError.value = rootError.message ?: "Failed to sync $label"
    }

    private fun currentMemberList(): List<String> {
        val list = centerSettings.value.memberUids
        return if (list.contains(currentUserId)) list else (list + currentUserId).distinct()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedFilter(filter: TrackingFilter) {
        _selectedFilter.value = filter
    }

    fun openReceipt(sample: SampleRecord) {
        _selectedSampleForReceipt.value = sample
    }

    fun closeReceipt() {
        _selectedSampleForReceipt.value = null
    }

    fun openDoctorStatement(doctor: DoctorItem) {
        _selectedDoctorForStatement.value = doctor
    }

    fun closeDoctorStatement() {
        _selectedDoctorForStatement.value = null
    }

    fun startNewSample() {
        _editingSample.value = null
    }

    fun startEditSample(sample: SampleRecord) {
        _editingSample.value = sample
    }

    fun joinCenterByCode(code: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.joinCenterByCode(code).fold(
                onSuccess = { newCenterId ->
                    _activeCenterId.value = newCenterId
                    _syncState.value = SyncState.Ready(newCenterId)
                    _uiMessages.emit("Connected to Center Sync Workspace! Syncing data...")
                    onComplete(true)
                },
                onFailure = { err ->
                    _uiMessages.emit(err.message ?: "Failed to join center.")
                    onComplete(false)
                }
            )
        }
    }

    fun switchToOwnCenter() {
        viewModelScope.launch {
            repository.switchBackToOwnCenter().fold(
                onSuccess = { ownId ->
                    _activeCenterId.value = ownId
                    _syncState.value = SyncState.Ready(ownId)
                    _uiMessages.emit("Switched to your primary Center Workspace.")
                },
                onFailure = { err ->
                    _uiMessages.emit(err.message ?: "Failed to switch workspace.")
                }
            )
        }
    }

    fun saveSample(record: SampleRecord, openReceiptAfterSave: Boolean = false, onSaved: () -> Unit = {}) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.saveSample(centerId, currentMemberList(), record).fold(
                onSuccess = { savedDocId ->
                    val savedRecord = record.copy(id = savedDocId, centerId = centerId)
                    _editingSample.value = null
                    if (openReceiptAfterSave) {
                        _selectedSampleForReceipt.value = savedRecord
                    }
                    _uiMessages.emit("Sample ${savedRecord.sampleId} synced.")
                    onSaved()
                },
                onFailure = { err ->
                    _uiMessages.emit("Save failed: ${err.localizedMessage ?: "Permission or network error"}")
                }
            )
        }
    }

    fun deleteSample(sample: SampleRecord) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.deleteSample(centerId, sample.id).fold(
                onSuccess = { _uiMessages.emit("Deleted sample ${sample.sampleId}.") },
                onFailure = { err -> _uiMessages.emit("Delete failed: ${err.localizedMessage}") }
            )
        }
    }

    fun toggleReportDelivery(sample: SampleRecord) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.toggleReportDelivery(centerId, sample).fold(
                onSuccess = {
                    val newState = if (sample.reportStatus == ReportStatus.UNDELIVERED) "Delivered" else "Undelivered"
                    _uiMessages.emit("${sample.sampleId} marked as $newState.")
                },
                onFailure = { err -> _uiMessages.emit("Update failed: ${err.localizedMessage}") }
            )
        }
    }

    fun updateDispatchStatus(sample: SampleRecord, status: DispatchStatus) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.updateDispatchStatus(centerId, sample, status).fold(
                onSuccess = { _uiMessages.emit("${sample.sampleId} status: ${status.label}.") },
                onFailure = { err -> _uiMessages.emit("Update failed: ${err.localizedMessage}") }
            )
        }
    }

    fun updateSampleId(sample: SampleRecord, newSampleId: String) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.updateSampleId(centerId, sample, newSampleId).fold(
                onSuccess = { updatedId ->
                    _uiMessages.emit("Sample ID updated to $updatedId.")
                },
                onFailure = { err ->
                    _uiMessages.emit("Failed to update Sample ID: ${err.localizedMessage}")
                }
            )
        }
    }

    fun collectBalanceDue(sample: SampleRecord, mode: PaymentMode) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.collectBalanceDue(centerId, sample, mode).fold(
                onSuccess = {
                    _uiMessages.emit("Collected ${FormatUtils.formatInr(sample.balanceDue)} for ${sample.sampleId}.")
                },
                onFailure = { err -> _uiMessages.emit("Payment update failed: ${err.localizedMessage}") }
            )
        }
    }

    fun toggleSampleCommissionPaid(sample: SampleRecord) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.toggleSampleCommissionStatus(centerId, sample).fold(
                onSuccess = {
                    val label = if (sample.commissionStatus == CommissionStatus.UNPAID) "Paid" else "Pending"
                    _uiMessages.emit("Commission for ${sample.sampleId} marked $label.")
                },
                onFailure = { err -> _uiMessages.emit("Commission update failed: ${err.localizedMessage}") }
            )
        }
    }

    fun settleDoctorCommission(
        doctor: DoctorItem,
        targetSamples: List<SampleRecord>? = null,
        targetPendingAmount: Double? = null
    ) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            val docManualPaid = doctorPayments.value
                .filter { it.doctorId == doctor.id || (it.doctorId.isBlank() && it.doctorName == doctor.name) }
                .sumOf { it.amount }
            if (docManualPaid > 0.0) {
                val remaining = targetPendingAmount ?: CommissionBalanceCalculator.computeDoctorBreakdown(
                    doctor = doctor,
                    allSamples = samples.value,
                    allPayments = doctorPayments.value
                ).commissionPending
                if (remaining <= 0.0) {
                    _uiMessages.emit("No pending balance left for ${doctor.name}.")
                    return@launch
                }
                repository.addDoctorPayment(
                    centerId = centerId,
                    memberUids = currentMemberList(),
                    doctor = doctor,
                    amount = remaining,
                    paymentMode = PaymentMode.CASH,
                    notes = "Remaining balance settlement"
                ).fold(
                    onSuccess = {
                        _uiMessages.emit("Settled ${FormatUtils.formatInr(remaining)} for ${doctor.name}.")
                    },
                    onFailure = { err -> _uiMessages.emit("Settlement failed: ${err.localizedMessage}") }
                )
            } else {
                val doctorSamples = targetSamples ?: samples.value.filter {
                    it.doctorId == doctor.id || it.doctorName == doctor.name
                }
                repository.settleDoctorCommissions(centerId, doctorSamples).fold(
                    onSuccess = { count ->
                        _uiMessages.emit("Settled commission for $count case(s) of ${doctor.name}.")
                    },
                    onFailure = { err -> _uiMessages.emit("Settlement failed: ${err.localizedMessage}") }
                )
            }
        }
    }

    fun recordManualDoctorPayment(
        doctor: DoctorItem,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String
    ) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        if (amount <= 0.0) {
            emitMessage("Enter valid payment amount greater than ₹0.")
            return
        }
        viewModelScope.launch {
            repository.addDoctorPayment(
                centerId = centerId,
                memberUids = currentMemberList(),
                doctor = doctor,
                amount = amount,
                paymentMode = paymentMode,
                notes = notes
            ).fold(
                onSuccess = {
                    _uiMessages.emit("Recorded ${FormatUtils.formatInr(amount)} payment for ${doctor.name}.")
                },
                onFailure = { err ->
                    _uiMessages.emit("Payment failed: ${err.localizedMessage}")
                }
            )
        }
    }

    fun deleteDoctorPayment(payment: DoctorPaymentRecord) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.deleteDoctorPayment(centerId, payment.id).fold(
                onSuccess = {
                    _uiMessages.emit("Removed ${FormatUtils.formatInr(payment.amount)} payment entry.")
                },
                onFailure = { err ->
                    _uiMessages.emit("Delete failed: ${err.localizedMessage}")
                }
            )
        }
    }

    fun saveTest(test: TestCatalogItem, onDone: (String) -> Unit = {}) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.saveTest(centerId, currentMemberList(), test).fold(
                onSuccess = { id ->
                    _uiMessages.emit("Saved test: ${test.name}.")
                    onDone(id)
                },
                onFailure = { err -> _uiMessages.emit("Failed to save test: ${err.localizedMessage}") }
            )
        }
    }

    fun deleteTest(test: TestCatalogItem) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.deleteTest(centerId, test.id).fold(
                onSuccess = { _uiMessages.emit("Removed test: ${test.name}.") },
                onFailure = { err -> _uiMessages.emit("Failed to delete test: ${err.localizedMessage}") }
            )
        }
    }

    fun saveDoctor(doctor: DoctorItem, onDone: (DoctorItem) -> Unit = {}) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.saveDoctor(centerId, currentMemberList(), doctor).fold(
                onSuccess = { saved ->
                    _uiMessages.emit("Saved doctor: ${saved.name}.")
                    onDone(saved)
                },
                onFailure = { err -> _uiMessages.emit("Failed to save doctor: ${err.localizedMessage}") }
            )
        }
    }

    fun deleteDoctor(doctor: DoctorItem) {
        if (doctor.selfDirect) return
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.deleteDoctor(centerId, doctor.id).fold(
                onSuccess = { _uiMessages.emit("Removed doctor: ${doctor.name}.") },
                onFailure = { err -> _uiMessages.emit("Failed to delete doctor: ${err.localizedMessage}") }
            )
        }
    }

    fun savePartnerLab(lab: PartnerLabItem, onDone: (PartnerLabItem) -> Unit = {}) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.savePartnerLab(centerId, currentMemberList(), lab).fold(
                onSuccess = { saved ->
                    _uiMessages.emit("Saved lab: ${saved.name}.")
                    onDone(saved)
                },
                onFailure = { err -> _uiMessages.emit("Failed to save lab: ${err.localizedMessage}") }
            )
        }
    }

    fun deletePartnerLab(lab: PartnerLabItem) {
        if (lab.inHouse) return
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.deletePartnerLab(centerId, lab.id).fold(
                onSuccess = { _uiMessages.emit("Removed lab: ${lab.name}.") },
                onFailure = { err -> _uiMessages.emit("Failed to delete lab: ${err.localizedMessage}") }
            )
        }
    }

    fun saveCenterSettings(settings: CenterSettings) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.saveCenterSettings(centerId, settings).fold(
                onSuccess = { _uiMessages.emit("Center profile synced across devices.") },
                onFailure = { err -> _uiMessages.emit("Failed to update center: ${err.localizedMessage}") }
            )
        }
    }

    fun generateCsvContent(scope: CsvExportScope): String {
        return repository.buildCsv(samples.value, scope)
    }

    fun generateBackupJson(): String {
        return repository.buildBackupJson(
            center = centerSettings.value,
            tests = tests.value,
            doctors = doctors.value,
            labs = partnerLabs.value,
            samples = samples.value
        )
    }

    fun restoreFromBackupJson(json: String) {
        val centerId = _activeCenterId.value
        if (centerId.isBlank()) return
        viewModelScope.launch {
            repository.importBackupJson(centerId, currentMemberList(), json).fold(
                onSuccess = { count ->
                    _uiMessages.emit("Imported $count sample(s) into cloud workspace.")
                },
                onFailure = { err ->
                    _uiMessages.emit("Restore failed: ${err.message ?: "Invalid JSON file"}")
                }
            )
        }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch {
            _uiMessages.emit(msg)
        }
    }

    private companion object {
        const val TAG = "LabViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
