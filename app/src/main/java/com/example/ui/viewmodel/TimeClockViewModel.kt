package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.TimeClockRepository
import com.example.data.model.ApprovalNotification
import com.example.data.model.BankAccountType
import com.example.data.model.BankDetails
import com.example.data.model.EmployeeProfile
import com.example.data.model.PayoutMethod
import com.example.data.model.PickupCategory
import com.example.data.model.PickupMessage
import com.example.data.model.RosterMember
import com.example.data.model.TimeEntry
import com.example.data.payroll.PayrollCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class TimeClockViewModel(
    private val repository: TimeClockRepository,
    val currentUserId: String,
    val isManuelAdmin: Boolean,
    initialSelectedRosterKey: String? = null
) : ViewModel() {

    private val _selectedWeekStart = MutableStateFlow(
        PayrollCalculator.computeWeekStartDate(System.currentTimeMillis())
    )
    val selectedWeekStart: StateFlow<String> = _selectedWeekStart.asStateFlow()

    private val _lastClockedOutEntry = MutableStateFlow<TimeEntry?>(null)
    val lastClockedOutEntry: StateFlow<TimeEntry?> = _lastClockedOutEntry.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val profileState: StateFlow<UiState<EmployeeProfile?>> =
        repository.observeEmployeeProfile(currentUserId)
            .toUiStateFlow("Failed to load employee profile")

    val myEntriesState: StateFlow<UiState<List<TimeEntry>>> =
        repository.observeMyTimeEntries(currentUserId)
            .toUiStateFlow("Failed to load your time entries")

    val notificationsState: StateFlow<UiState<List<ApprovalNotification>>> =
        repository.observeNotifications(currentUserId)
            .toUiStateFlow("Failed to load notifications")

    val pickupMessagesState: StateFlow<UiState<List<PickupMessage>>> =
        if (isManuelAdmin) {
            repository.observeAllPickupMessagesForAdmin(currentUserId)
                .toUiStateFlow("Failed to load pick-up & drop-off chat")
        } else {
            repository.observeMyPickupMessages(currentUserId)
                .toUiStateFlow("Failed to load pick-up & drop-off chat")
        }

    val adminRosterState: StateFlow<UiState<List<RosterMember>>> =
        if (isManuelAdmin) {
            repository.observeTeamRosterForAdmin(currentUserId)
                .toUiStateFlow("Failed to load Cappuccino Family LLC roster")
        } else {
            flowOf<UiState<List<RosterMember>>>(UiState.Success(emptyList())).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        }

    val adminEntriesState: StateFlow<UiState<List<TimeEntry>>> =
        if (isManuelAdmin) {
            repository.observeAllTimeEntriesForAdmin(currentUserId)
                .toUiStateFlow("Failed to load team timesheets")
        } else {
            flowOf<UiState<List<TimeEntry>>>(UiState.Success(emptyList())).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        }

    val myBankDetailsState: StateFlow<UiState<BankDetails?>> =
        repository.observeMyBankDetails(currentUserId)
            .toUiStateFlow("Failed to load your payout bank details")

    val adminBankDetailsState: StateFlow<UiState<List<BankDetails>>> =
        if (isManuelAdmin) {
            repository.observeAllBankDetailsForAdmin(currentUserId)
                .toUiStateFlow("Failed to load team payout bank details")
        } else {
            flowOf<UiState<List<BankDetails>>>(UiState.Success(emptyList())).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        }

    init {
        initializeSessionProfile(initialSelectedRosterKey)
    }

    fun initializeSessionProfile(selectedRosterKey: String? = null) {
        viewModelScope.launch {
            _isBootstrapping.value = true
            val result = repository.ensureSessionProfile(selectedRosterKey)
            result.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Unable to initialize employee profile."
            }
            _isBootstrapping.value = false
        }
    }

    fun selectPreviousWeek() {
        _selectedWeekStart.value = PayrollCalculator.shiftWeekStart(_selectedWeekStart.value, -1)
    }

    fun selectNextWeek() {
        _selectedWeekStart.value = PayrollCalculator.shiftWeekStart(_selectedWeekStart.value, 1)
    }

    fun selectCurrentWeek() {
        _selectedWeekStart.value = PayrollCalculator.computeWeekStartDate(System.currentTimeMillis())
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun selectShiftForChart(entry: TimeEntry) {
        _lastClockedOutEntry.value = entry
    }

    fun clockIn(profile: EmployeeProfile) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.clockIn(profile)
                .onSuccess {
                    _lastClockedOutEntry.value = null
                    _statusBanner.value = "Clocked in at ${PayrollCalculator.formatClockTime(it.clockInMillis)}"
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to clock in."
                }
            _isMutating.value = false
        }
    }

    fun startOneHourBreak(entry: TimeEntry) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.startOneHourBreak(entry)
                .onSuccess {
                    _statusBanner.value = "1-Hour break started. Timer is counting down."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to start break."
                }
            _isMutating.value = false
        }
    }

    fun endOneHourBreak(entry: TimeEntry) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.endOneHourBreak(entry)
                .onSuccess {
                    _statusBanner.value = "Break ended. Welcome back on the clock."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to end break."
                }
            _isMutating.value = false
        }
    }

    fun clockOut(
        entry: TimeEntry,
        profile: EmployeeProfile,
        deductStandardOneHourBreak: Boolean = false
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.clockOut(entry, profile, deductStandardOneHourBreak)
                .onSuccess { completed ->
                    _lastClockedOutEntry.value = completed
                    _statusBanner.value = "Clocked out! Net take-home: ${PayrollCalculator.formatCurrency(completed.netTakeHomePay)}"
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to clock out."
                }
            _isMutating.value = false
        }
    }

    fun updateOwnProfileAndPhone(fullName: String, phoneNumber: String, rosterKey: String) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.updateOwnProfileAndPhone(fullName, phoneNumber, rosterKey)
                .onSuccess {
                    _statusBanner.value = "Saved profile & phone number for $fullName"
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not update profile."
                }
            _isMutating.value = false
        }
    }

    fun toggleAutoExport(enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAutoExport(enabled)
                .onSuccess {
                    _statusBanner.value = if (enabled) {
                        "Automated Mon–Fri weekly pay stub export enabled"
                    } else {
                        "Automated weekly pay stub export paused"
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Unable to update setting."
                }
        }
    }

    // --- EMPLOYEE & ADMIN BANK PAYOUT DETAILS ---

    fun saveOwnBankDetails(
        profile: EmployeeProfile,
        payoutMethod: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountType: BankAccountType,
        routingNumber: String,
        accountNumber: String,
        zelleContact: String
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.saveOwnBankDetails(
                profile = profile,
                payoutMethod = payoutMethod,
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountType = accountType,
                routingNumber = routingNumber,
                accountNumber = accountNumber,
                zelleContact = zelleContact
            ).onSuccess {
                _statusBanner.value = "Bank payout info saved & sent securely to Manuel Cappuccino (Admin)"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Unable to save bank payout info."
            }
            _isMutating.value = false
        }
    }

    fun saveEmployeeBankDetailsAsAdmin(
        targetUserId: String,
        rosterKey: String,
        employeeName: String,
        employeeEmail: String,
        payoutMethod: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountType: BankAccountType,
        routingNumber: String,
        accountNumber: String,
        zelleContact: String,
        verifiedByAdmin: Boolean
    ) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.saveEmployeeBankDetailsAsAdmin(
                targetUserId = targetUserId,
                rosterKey = rosterKey,
                employeeName = employeeName,
                employeeEmail = employeeEmail,
                payoutMethod = payoutMethod,
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountType = accountType,
                routingNumber = routingNumber,
                accountNumber = accountNumber,
                zelleContact = zelleContact,
                verifiedByAdmin = verifiedByAdmin
            ).onSuccess {
                _statusBanner.value = "Saved weekly payout bank details for $employeeName"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to save bank details."
            }
            _isMutating.value = false
        }
    }

    fun setBankDetailsVerifiedAsAdmin(bankDetails: BankDetails, verified: Boolean) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.setBankDetailsVerifiedAsAdmin(bankDetails, verified)
                .onSuccess {
                    _statusBanner.value = if (verified) {
                        "Verified ${bankDetails.employeeName}'s bank details for Mon–Fri payouts"
                    } else {
                        "Marked ${bankDetails.employeeName}'s bank details as unverified"
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update verification status."
                }
            _isMutating.value = false
        }
    }

    // --- MANUEL CAPPUCCINO EXCLUSIVE ADMIN ACTIONS ---

    fun addRosterMember(
        employeeName: String,
        assignedEmail: String,
        phoneNumber: String,
        roleTitle: String,
        hourlyRate: Double,
        federalTaxRate: Double,
        stateTaxRate: Double,
        ficaTaxRate: Double
    ) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.addRosterMember(
                employeeName = employeeName,
                assignedEmail = assignedEmail,
                phoneNumber = phoneNumber,
                roleTitle = roleTitle,
                hourlyRate = hourlyRate,
                federalTaxRate = federalTaxRate,
                stateTaxRate = stateTaxRate,
                ficaTaxRate = ficaTaxRate
            ).onSuccess { created ->
                _statusBanner.value = "Added ${created.employeeName} to Cappuccino Family LLC roster"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to add employee."
            }
            _isMutating.value = false
        }
    }

    fun deleteRosterMember(member: RosterMember) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteRosterMember(member)
                .onSuccess {
                    _statusBanner.value = "Removed ${member.employeeName} from roster"
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to remove employee."
                }
            _isMutating.value = false
        }
    }

    fun updateRosterMember(
        member: RosterMember,
        employeeName: String,
        assignedEmail: String,
        phoneNumber: String,
        roleTitle: String,
        hourlyRate: Double,
        federalTaxRate: Double,
        stateTaxRate: Double,
        ficaTaxRate: Double
    ) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.updateRosterMember(
                member = member,
                employeeName = employeeName,
                assignedEmail = assignedEmail,
                phoneNumber = phoneNumber,
                roleTitle = roleTitle,
                hourlyRate = hourlyRate,
                federalTaxRate = federalTaxRate,
                stateTaxRate = stateTaxRate,
                ficaTaxRate = ficaTaxRate
            ).onSuccess {
                _statusBanner.value = "Updated $employeeName's contact, Gmail & pay settings"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to update employee."
            }
            _isMutating.value = false
        }
    }

    fun logShiftAsAdmin(
        member: RosterMember,
        clockInMillis: Long,
        breakMinutes: Long,
        clockOutMillis: Long,
        adminName: String,
        autoApprove: Boolean
    ) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.logShiftAsAdmin(
                member = member,
                clockInMillis = clockInMillis,
                breakMinutes = breakMinutes,
                clockOutMillis = clockOutMillis,
                adminName = adminName,
                autoApprove = autoApprove
            ).onSuccess { entry ->
                _statusBanner.value = "Logged ${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} for ${member.employeeName}"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to record shift."
            }
            _isMutating.value = false
        }
    }

    fun reviewTimesheet(entry: TimeEntry, approved: Boolean, adminName: String, notes: String) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.reviewTimesheet(entry, approved, adminName, notes)
                .onSuccess {
                    _statusBanner.value = if (approved) {
                        "Approved ${entry.employeeName}'s ${entry.workDate} shift & sent secure alert"
                    } else {
                        "Flagged ${entry.employeeName}'s shift for review & notified employee"
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to review timesheet."
                }
            _isMutating.value = false
        }
    }

    // --- PICK-UP & DROP-OFF CHAT ACTIONS ---

    fun sendPickupMessage(
        threadUserId: String,
        employeeName: String,
        senderName: String,
        senderPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.sendPickupMessage(
                threadUserId = threadUserId,
                employeeName = employeeName,
                senderName = senderName,
                senderPhone = senderPhone,
                category = category,
                locationNote = locationNote,
                body = body
            ).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Unable to send pick-up message."
            }
            _isMutating.value = false
        }
    }

    fun broadcastPickupMessageToTeam(
        roster: List<RosterMember>,
        adminName: String,
        adminPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ) {
        if (!isManuelAdmin) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.broadcastPickupMessageToTeam(
                roster = roster,
                adminName = adminName,
                adminPhone = adminPhone,
                category = category,
                locationNote = locationNote,
                body = body
            ).onSuccess { count ->
                _statusBanner.value = "Broadcast pick-up/drop-off update to $count team threads"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to broadcast message."
            }
            _isMutating.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<ApprovalNotification>) {
        viewModelScope.launch {
            repository.markAllNotificationsRead(currentUserId, notifications)
                .onSuccess { _statusBanner.value = "All approval notifications marked read" }
        }
    }

    fun recordPayStubExported(weekRange: String, netPay: Double) {
        viewModelScope.launch {
            repository.createPayStubReadyNotification(currentUserId, weekRange, netPay)
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "TimeClockVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
