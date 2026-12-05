package com.example.data.firebase

import android.content.Context
import com.example.data.model.ApprovalNotification
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankAccountType
import com.example.data.model.BankDetails
import com.example.data.model.CappuccinoRosterDefaults
import com.example.data.model.EmployeeProfile
import com.example.data.model.NotificationType
import com.example.data.model.PayoutMethod
import com.example.data.model.PickupCategory
import com.example.data.model.PickupMessage
import com.example.data.model.RosterMember
import com.example.data.model.ShiftStatus
import com.example.data.model.TimeEntry
import com.example.data.payroll.PayrollCalculator
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.math.max

class TimeClockRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreProvider.getInstance(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * EXCLUSIVE ADMIN LOCK: Only Manuel Cappuccino (verified manutoa1@gmail.com) is ever Admin.
     */
    fun isManuelAdminUser(user: FirebaseUser? = auth.currentUser): Boolean {
        val email = user?.email?.lowercase(Locale.US) ?: return false
        return user.isEmailVerified && email == CappuccinoRosterDefaults.MANUEL_ADMIN_EMAIL
    }

    /**
     * Offline-safe write helper: Firestore persists every write into its unlimited on-device SQLite
     * queue immediately before attempting network sync. Bounding `.await()` prevents UI stalls when
     * offline while still surfacing immediate permission/validation errors when online.
     */
    private suspend fun <T> Task<T>.awaitOfflineSafe(timeoutMillis: Long = 3500L) {
        withTimeoutOrNull(timeoutMillis) {
            this@awaitOfflineSafe.await()
        }
    }

    // --- REALTIME OBSERVATION STREAMS (CACHE-FIRST + CLOUD SYNC) ---

    fun observeEmployeeProfile(userId: String): Flow<EmployeeProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "employees/$userId"
        emitAll(
            db.collection("employees").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            EmployeeProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeMyTimeEntries(userId: String): Flow<List<TimeEntry>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "time_entries"
        emitAll(
            db.collection("time_entries")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.clockInMillis }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAllTimeEntriesForAdmin(adminUserId: String): Flow<List<TimeEntry>> = flow {
        require(adminUserId.isNotBlank()) { "adminUserId must not be blank" }
        val path = "time_entries"
        emitAll(
            db.collection("time_entries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.clockInMillis }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, adminUserId)
                    throw error
                }
        )
    }

    fun observeTeamRosterForAdmin(adminUserId: String): Flow<List<RosterMember>> = flow {
        require(adminUserId.isNotBlank()) { "adminUserId must not be blank" }
        val path = "team_roster"
        emitAll(
            db.collection("team_roster")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RosterMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<RosterMember> { member ->
                            val idx = CappuccinoRosterDefaults.members.indexOfFirst { it.slotKey == member.slotKey }
                            if (idx >= 0) idx else Int.MAX_VALUE
                        }.thenBy { it.employeeName.lowercase(Locale.US) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, adminUserId)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<ApprovalNotification>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ApprovalNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyPickupMessages(userId: String): Flow<List<PickupMessage>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "pickup_messages"
        emitAll(
            db.collection("pickup_messages")
                .whereEqualTo("threadUserId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PickupMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sentAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAllPickupMessagesForAdmin(adminUserId: String): Flow<List<PickupMessage>> = flow {
        require(adminUserId.isNotBlank()) { "adminUserId must not be blank" }
        val path = "pickup_messages"
        emitAll(
            db.collection("pickup_messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PickupMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sentAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, adminUserId)
                    throw error
                }
        )
    }

    fun observeMyBankDetails(userId: String): Flow<BankDetails?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "bank_details/$userId"
        emitAll(
            db.collection("bank_details").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BankDetails::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeAllBankDetailsForAdmin(adminUserId: String): Flow<List<BankDetails>> = flow {
        require(adminUserId.isNotBlank()) { "adminUserId must not be blank" }
        val path = "bank_details"
        emitAll(
            db.collection("bank_details")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BankDetails::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.employeeName.lowercase(Locale.US) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, adminUserId)
                    throw error
                }
        )
    }

    // --- ONBOARDING, ROSTER SEEDING & PROFILE LINKING (OFFLINE-RESILIENT) ---

    suspend fun ensureSessionProfile(selectedRosterKey: String? = null): Result<EmployeeProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in with Google."))
        val uid = user.uid
        val email = (user.email ?: "employee@cappuccinofamily.com").trim().lowercase(Locale.US)
        val isManuel = isManuelAdminUser(user)
        val profilePath = "employees/$uid"

        return try {
            if (isManuel) {
                seedCappuccinoRosterIfNeeded(uid, email)
            }

            // Read profile with offline fallback from cache
            val existingDoc = withTimeoutOrNull(3500L) {
                db.collection("employees").document(uid).get().await()
            }
            if (existingDoc != null && existingDoc.exists()) {
                val profile = existingDoc.toObject(
                    EmployeeProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (profile != null) {
                    if (isManuel && profile.role != "admin") {
                        db.collection("employees").document(uid).update(
                            mapOf(
                                "role" to "admin",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitOfflineSafe()
                    }
                    return Result.success(profile)
                }
            }

            // Look up pre-assigned roster member by verified Gmail (bounded timeout for offline safety)
            val matchedRoster = try {
                if (user.isEmailVerified && email.isNotBlank()) {
                    val querySnap = withTimeoutOrNull(3000L) {
                        db.collection("team_roster")
                            .whereEqualTo("assignedEmail", email)
                            .get()
                            .await()
                    }
                    querySnap?.documents?.firstOrNull()?.toObject(RosterMember::class.java)
                } else null
            } catch (_: Exception) {
                null
            }

            val chosenSeed = when {
                matchedRoster != null -> null
                !selectedRosterKey.isNullOrBlank() -> CappuccinoRosterDefaults.findByKey(selectedRosterKey)
                isManuel -> CappuccinoRosterDefaults.findByKey("manuel_cappuccino")
                else -> null
            }

            val resolvedName = (
                matchedRoster?.employeeName
                    ?: chosenSeed?.employeeName
                    ?: user.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }
                ).take(100)

            val resolvedPhone = (matchedRoster?.phoneNumber ?: chosenSeed?.defaultPhone ?: "").take(30)
            val resolvedSlotKey = matchedRoster?.slotKey
                ?: chosenSeed?.slotKey
                ?: "custom_${uid.take(12)}"

            val hourlyRate = matchedRoster?.hourlyRate ?: chosenSeed?.hourlyRate ?: 22.0
            val federalRate = matchedRoster?.federalTaxRate ?: chosenSeed?.federalTaxRate ?: 0.12
            val stateRate = matchedRoster?.stateTaxRate ?: chosenSeed?.stateTaxRate ?: 0.05
            val ficaRate = matchedRoster?.ficaTaxRate ?: chosenSeed?.ficaTaxRate ?: 0.0765
            // Strictly lock admin role to Manuel Cappuccino ONLY
            val role = if (isManuel) "admin" else "employee"

            val payload = mapOf(
                "userId" to uid,
                "fullName" to resolvedName,
                "email" to email,
                "phoneNumber" to resolvedPhone,
                "rosterKey" to resolvedSlotKey,
                "role" to role,
                "hourlyRate" to hourlyRate,
                "federalTaxRate" to federalRate,
                "stateTaxRate" to stateRate,
                "ficaTaxRate" to ficaRate,
                "activeShiftId" to "",
                "autoExportEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("employees").document(uid).set(payload).awaitOfflineSafe()

            if (matchedRoster != null && matchedRoster.id.isNotBlank() && matchedRoster.linkedUid != uid) {
                try {
                    db.collection("team_roster").document(matchedRoster.id).update(
                        mapOf(
                            "linkedUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitOfflineSafe()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, "team_roster/${matchedRoster.id}")
                }
            }

            Result.success(
                EmployeeProfile(
                    id = uid,
                    userId = uid,
                    fullName = resolvedName,
                    email = email,
                    phoneNumber = resolvedPhone,
                    rosterKey = resolvedSlotKey,
                    role = role,
                    hourlyRate = hourlyRate,
                    federalTaxRate = federalRate,
                    stateTaxRate = stateRate,
                    ficaTaxRate = ficaRate
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private suspend fun seedCappuccinoRosterIfNeeded(adminUid: String, adminEmail: String) {
        try {
            for (seed in CappuccinoRosterDefaults.members) {
                val docRef = db.collection("team_roster").document(seed.slotKey)
                val snap = withTimeoutOrNull(2500L) { docRef.get().await() }
                if (snap != null && !snap.exists()) {
                    val isManuel = seed.slotKey == "manuel_cappuccino"
                    val payload = mapOf(
                        "slotKey" to seed.slotKey,
                        "employeeName" to seed.employeeName,
                        "assignedEmail" to if (isManuel) adminEmail else seed.defaultEmail,
                        "phoneNumber" to seed.defaultPhone,
                        "linkedUid" to if (isManuel) adminUid else "",
                        "roleTitle" to seed.roleTitle,
                        "hourlyRate" to seed.hourlyRate,
                        "federalTaxRate" to seed.federalTaxRate,
                        "stateTaxRate" to seed.stateTaxRate,
                        "ficaTaxRate" to seed.ficaTaxRate,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).awaitOfflineSafe()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "team_roster")
        }
    }

    suspend fun updateOwnProfileAndPhone(
        fullName: String,
        phoneNumber: String,
        rosterKey: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val trimmedName = fullName.trim()
        val trimmedPhone = phoneNumber.trim().take(30)
        if (trimmedName.isEmpty() || trimmedName.length > 100) {
            return Result.failure(IllegalArgumentException("Name must be 1–100 characters."))
        }
        val path = "employees/$uid"
        return try {
            db.collection("employees").document(uid).update(
                mapOf(
                    "fullName" to trimmedName,
                    "phoneNumber" to trimmedPhone,
                    "rosterKey" to rosterKey.take(64),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            // Also sync phone number to matching team_roster slot if linked
            val email = auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()
            if (rosterKey.isNotBlank() && email.isNotBlank()) {
                try {
                    val slotRef = db.collection("team_roster").document(rosterKey)
                    val snap = withTimeoutOrNull(2000L) { slotRef.get().await() }
                    val existingEmail = snap?.getString("assignedEmail").orEmpty()
                    if (snap != null && snap.exists() &&
                        (isManuelAdminUser() || existingEmail.equals(email, ignoreCase = true))
                    ) {
                        slotRef.update(
                            mapOf(
                                "linkedUid" to uid,
                                "phoneNumber" to trimmedPhone,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitOfflineSafe()
                    }
                } catch (_: Exception) {
                    // Non-fatal if roster slot isn't pre-assigned to this email yet
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAutoExport(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "employees/$uid"
        return try {
            db.collection("employees").document(uid).update(
                mapOf(
                    "autoExportEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TIME CLOCK ACTIONS (OFFLINE-RESILIENT QUEUE) ---

    suspend fun clockIn(profile: EmployeeProfile): Result<TimeEntry> {
        var docPath = "time_entries"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Signed-in user mismatch." }
            val nowMillis = System.currentTimeMillis()
            val workDate = PayrollCalculator.computeWorkDate(nowMillis)
            val weekStart = PayrollCalculator.computeWeekStartDate(nowMillis)

            val docRef = db.collection("time_entries").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "rosterKey" to profile.rosterKey.take(64),
                "employeeName" to profile.fullName.take(100),
                "employeeEmail" to profile.email.take(160),
                "workDate" to workDate,
                "weekStartDate" to weekStart,
                "status" to ShiftStatus.CLOCKED_IN.name,
                "approvalStatus" to ApprovalStatus.PENDING.name,
                "clockInMillis" to nowMillis,
                "breakStartMillis" to 0L,
                "breakEndMillis" to 0L,
                "breakDurationMinutes" to 0L,
                "clockOutMillis" to 0L,
                "workedMinutes" to 0L,
                "hourlyRate" to profile.hourlyRate.coerceIn(0.0, 500.0),
                "grossPay" to 0.0,
                "federalTax" to 0.0,
                "stateTax" to 0.0,
                "ficaTax" to 0.0,
                "totalTaxes" to 0.0,
                "netTakeHomePay" to 0.0,
                "adminNotes" to "",
                "approvedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitOfflineSafe()

            db.collection("employees").document(uid).update(
                mapOf(
                    "activeShiftId" to docRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            Result.success(
                TimeEntry(
                    id = docRef.id,
                    userId = uid,
                    rosterKey = profile.rosterKey,
                    employeeName = profile.fullName,
                    employeeEmail = profile.email,
                    workDate = workDate,
                    weekStartDate = weekStart,
                    status = ShiftStatus.CLOCKED_IN.name,
                    approvalStatus = ApprovalStatus.PENDING.name,
                    clockInMillis = nowMillis,
                    hourlyRate = profile.hourlyRate
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startOneHourBreak(entry: TimeEntry): Result<Unit> {
        val docPath = "time_entries/${entry.id}"
        return try {
            val uid = requireUserId()
            check(entry.userId == uid) { "Cannot start break on another employee's shift." }
            require(entry.id.isNotBlank()) { "Shift ID must not be blank" }
            val nowMillis = System.currentTimeMillis()
            db.collection("time_entries").document(entry.id).update(
                mapOf(
                    "status" to ShiftStatus.ON_BREAK.name,
                    "breakStartMillis" to nowMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun endOneHourBreak(entry: TimeEntry): Result<Unit> {
        val docPath = "time_entries/${entry.id}"
        return try {
            val uid = requireUserId()
            check(entry.userId == uid) { "Cannot end break on another employee's shift." }
            require(entry.id.isNotBlank()) { "Shift ID must not be blank" }
            val nowMillis = max(System.currentTimeMillis(), entry.breakStartMillis)
            val elapsedBreakMins = ((nowMillis - entry.breakStartMillis) / 60_000L).coerceIn(0L, 720L)
            val totalBreakMins = (entry.breakDurationMinutes + elapsedBreakMins).coerceIn(0L, 720L)
            db.collection("time_entries").document(entry.id).update(
                mapOf(
                    "status" to ShiftStatus.CLOCKED_IN.name,
                    "breakEndMillis" to nowMillis,
                    "breakDurationMinutes" to totalBreakMins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clockOut(
        entry: TimeEntry,
        profile: EmployeeProfile,
        applyFullScheduledBreakIfTaken: Boolean = false
    ): Result<TimeEntry> {
        val docPath = "time_entries/${entry.id}"
        return try {
            val uid = requireUserId()
            check(entry.userId == uid) { "Cannot clock out another employee's shift." }
            require(entry.id.isNotBlank()) { "Shift ID must not be blank" }

            val nowMillis = max(System.currentTimeMillis(), entry.clockInMillis)
            var finalBreakEnd = entry.breakEndMillis
            var totalBreakMins = entry.breakDurationMinutes

            if (entry.shiftStatusEnum == ShiftStatus.ON_BREAK && entry.breakStartMillis > 0L) {
                finalBreakEnd = max(nowMillis, entry.breakStartMillis)
                val openBreakMins = ((finalBreakEnd - entry.breakStartMillis) / 60_000L).coerceIn(0L, 720L)
                totalBreakMins = (totalBreakMins + openBreakMins).coerceIn(0L, 720L)
            }
            if (applyFullScheduledBreakIfTaken && totalBreakMins == 0L) {
                totalBreakMins = CappuccinoRosterDefaults.SCHEDULED_BREAK_MINUTES
            }

            val grossShiftMinutes = max(1L, (nowMillis - entry.clockInMillis) / 60_000L)
            val netWorkedMinutes = max(0L, grossShiftMinutes - totalBreakMins).coerceAtMost(1440L)

            val pay = PayrollCalculator.calculatePayBreakdown(
                workedMinutes = netWorkedMinutes,
                hourlyRate = profile.hourlyRate,
                federalTaxRate = profile.federalTaxRate,
                stateTaxRate = profile.stateTaxRate,
                ficaTaxRate = profile.ficaTaxRate
            )

            db.collection("time_entries").document(entry.id).update(
                mapOf(
                    "status" to ShiftStatus.CLOCKED_OUT.name,
                    "breakEndMillis" to finalBreakEnd,
                    "breakDurationMinutes" to totalBreakMins,
                    "clockOutMillis" to nowMillis,
                    "workedMinutes" to pay.workedMinutes,
                    "grossPay" to pay.grossPay,
                    "federalTax" to pay.federalTax,
                    "stateTax" to pay.stateTax,
                    "ficaTax" to pay.ficaTax,
                    "totalTaxes" to pay.totalTaxes,
                    "netTakeHomePay" to pay.netTakeHomePay,
                    "approvalStatus" to ApprovalStatus.PENDING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            db.collection("employees").document(uid).update(
                mapOf(
                    "activeShiftId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            val completed = entry.copy(
                status = ShiftStatus.CLOCKED_OUT.name,
                breakEndMillis = finalBreakEnd,
                breakDurationMinutes = totalBreakMins,
                clockOutMillis = nowMillis,
                workedMinutes = pay.workedMinutes,
                grossPay = pay.grossPay,
                federalTax = pay.federalTax,
                stateTax = pay.stateTax,
                ficaTax = pay.ficaTax,
                totalTaxes = pay.totalTaxes,
                netTakeHomePay = pay.netTakeHomePay,
                approvalStatus = ApprovalStatus.PENDING.name
            )

            createNotificationDocument(
                targetUserId = uid,
                timeEntryId = entry.id,
                title = "Timesheet Submitted for Approval",
                message = "Your ${entry.workDate} shift (${PayrollCalculator.formatHoursMinutes(pay.workedMinutes)}) was submitted to Cappuccino Family LLC. Est. Take-Home: ${PayrollCalculator.formatCurrency(pay.netTakeHomePay)}.",
                type = NotificationType.TIMESHEET_SUBMITTED,
                workDate = entry.workDate,
                netPay = pay.netTakeHomePay
            )

            Result.success(completed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- MANUEL CAPPUCCINO SOLE ADMIN ACTIONS: ADD / EDIT / REMOVE EMPLOYEES, LOG SHIFTS, APPROVE ---

    suspend fun addRosterMember(
        employeeName: String,
        assignedEmail: String,
        phoneNumber: String,
        roleTitle: String,
        hourlyRate: Double,
        federalTaxRate: Double,
        stateTaxRate: Double,
        ficaTaxRate: Double
    ): Result<RosterMember> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can add employees."))
        }
        val cleanName = employeeName.trim()
        val cleanEmail = assignedEmail.trim().lowercase(Locale.US)
        val cleanPhone = phoneNumber.trim().take(30)
        val cleanRole = roleTitle.trim().ifBlank { "Team Member" }
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Employee name must be 1–100 characters."))
        }
        if (hourlyRate < 0.0 || hourlyRate > 500.0) {
            return Result.failure(IllegalArgumentException("Hourly rate must be between $0 and $500."))
        }

        val slug = cleanName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .ifBlank { "member" }
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6)
        val slotKey = "emp_${slug}_$suffix"
        val docPath = "team_roster/$slotKey"

        return try {
            requireUserId()
            val payload = mapOf(
                "slotKey" to slotKey,
                "employeeName" to cleanName,
                "assignedEmail" to cleanEmail.take(160),
                "phoneNumber" to cleanPhone,
                "linkedUid" to "",
                "roleTitle" to cleanRole.take(80),
                "hourlyRate" to hourlyRate,
                "federalTaxRate" to federalTaxRate.coerceIn(0.0, 0.5),
                "stateTaxRate" to stateTaxRate.coerceIn(0.0, 0.25),
                "ficaTaxRate" to ficaTaxRate.coerceIn(0.0, 0.15),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("team_roster").document(slotKey).set(payload).awaitOfflineSafe()

            Result.success(
                RosterMember(
                    id = slotKey,
                    slotKey = slotKey,
                    employeeName = cleanName,
                    assignedEmail = cleanEmail,
                    phoneNumber = cleanPhone,
                    linkedUid = "",
                    roleTitle = cleanRole,
                    hourlyRate = hourlyRate,
                    federalTaxRate = federalTaxRate,
                    stateTaxRate = stateTaxRate,
                    ficaTaxRate = ficaTaxRate
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRosterMember(member: RosterMember): Result<Unit> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can remove employees."))
        }
        if (member.slotKey == "manuel_cappuccino") {
            return Result.failure(IllegalArgumentException("Manuel Cappuccino's owner slot cannot be removed."))
        }
        val docPath = "team_roster/${member.id}"
        return try {
            requireUserId()
            db.collection("team_roster").document(member.id).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRosterMember(
        member: RosterMember,
        employeeName: String,
        assignedEmail: String,
        phoneNumber: String,
        roleTitle: String,
        hourlyRate: Double,
        federalTaxRate: Double,
        stateTaxRate: Double,
        ficaTaxRate: Double
    ): Result<Unit> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can edit employees."))
        }
        val cleanName = employeeName.trim()
        val cleanEmail = assignedEmail.trim().lowercase(Locale.US)
        val cleanPhone = phoneNumber.trim().take(30)
        val cleanRole = roleTitle.trim().ifBlank { "Team Member" }
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Employee name must be 1–100 characters."))
        }
        if (hourlyRate < 0.0 || hourlyRate > 500.0) {
            return Result.failure(IllegalArgumentException("Hourly rate must be between $0 and $500."))
        }
        val docPath = "team_roster/${member.id}"
        return try {
            requireUserId()
            db.collection("team_roster").document(member.id).update(
                mapOf(
                    "employeeName" to cleanName,
                    "assignedEmail" to cleanEmail.take(160),
                    "phoneNumber" to cleanPhone,
                    "roleTitle" to cleanRole.take(80),
                    "hourlyRate" to hourlyRate,
                    "federalTaxRate" to federalTaxRate.coerceIn(0.0, 0.5),
                    "stateTaxRate" to stateTaxRate.coerceIn(0.0, 0.25),
                    "ficaTaxRate" to ficaTaxRate.coerceIn(0.0, 0.15),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            if (member.linkedUid.isNotBlank()) {
                try {
                    db.collection("employees").document(member.linkedUid).update(
                        mapOf(
                            "fullName" to cleanName,
                            "phoneNumber" to cleanPhone,
                            "hourlyRate" to hourlyRate,
                            "federalTaxRate" to federalTaxRate.coerceIn(0.0, 0.5),
                            "stateTaxRate" to stateTaxRate.coerceIn(0.0, 0.25),
                            "ficaTaxRate" to ficaTaxRate.coerceIn(0.0, 0.15),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitOfflineSafe()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, "employees/${member.linkedUid}")
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logShiftAsAdmin(
        member: RosterMember,
        clockInMillis: Long,
        breakMinutes: Long,
        clockOutMillis: Long,
        adminName: String,
        autoApprove: Boolean
    ): Result<TimeEntry> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can log shifts for team members."))
        }
        var docPath = "time_entries"
        return try {
            requireUserId()
            require(clockOutMillis > clockInMillis) { "Clock-out time must be after clock-in time." }
            val safeBreak = breakMinutes.coerceIn(0L, 720L)
            val totalSpanMinutes = (clockOutMillis - clockInMillis) / 60_000L
            val workedMinutes = max(0L, totalSpanMinutes - safeBreak).coerceAtMost(1440L)

            val pay = PayrollCalculator.calculatePayBreakdown(
                workedMinutes = workedMinutes,
                hourlyRate = member.hourlyRate,
                federalTaxRate = member.federalTaxRate,
                stateTaxRate = member.stateTaxRate,
                ficaTaxRate = member.ficaTaxRate
            )

            val workDate = PayrollCalculator.computeWorkDate(clockInMillis)
            val weekStart = PayrollCalculator.computeWeekStartDate(clockInMillis)
            val targetUserId = member.linkedUid.ifBlank { "roster_${member.slotKey}" }
            val approval = if (autoApprove) ApprovalStatus.APPROVED else ApprovalStatus.PENDING

            val docRef = db.collection("time_entries").document()
            docPath = docRef.path

            val breakStart = if (safeBreak > 0L) clockInMillis + (totalSpanMinutes / 2L) * 60_000L else 0L
            val breakEnd = if (safeBreak > 0L) breakStart + safeBreak * 60_000L else 0L

            val payload = mapOf(
                "userId" to targetUserId,
                "rosterKey" to member.slotKey.take(64),
                "employeeName" to member.employeeName.take(100),
                "employeeEmail" to member.assignedEmail.take(160),
                "workDate" to workDate,
                "weekStartDate" to weekStart,
                "status" to ShiftStatus.CLOCKED_OUT.name,
                "approvalStatus" to approval.name,
                "clockInMillis" to clockInMillis,
                "breakStartMillis" to breakStart,
                "breakEndMillis" to breakEnd,
                "breakDurationMinutes" to safeBreak,
                "clockOutMillis" to clockOutMillis,
                "workedMinutes" to pay.workedMinutes,
                "hourlyRate" to member.hourlyRate,
                "grossPay" to pay.grossPay,
                "federalTax" to pay.federalTax,
                "stateTax" to pay.stateTax,
                "ficaTax" to pay.ficaTax,
                "totalTaxes" to pay.totalTaxes,
                "netTakeHomePay" to pay.netTakeHomePay,
                "adminNotes" to if (autoApprove) "Logged & approved by $adminName" else "Logged by $adminName",
                "approvedBy" to if (autoApprove) adminName.take(100) else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitOfflineSafe()

            if (member.linkedUid.isNotBlank()) {
                createNotificationDocument(
                    targetUserId = member.linkedUid,
                    timeEntryId = docRef.id,
                    title = if (autoApprove) "Shift Logged & Approved" else "Shift Logged for Review",
                    message = "$adminName recorded your $workDate shift (${PayrollCalculator.formatHoursMinutes(pay.workedMinutes)}). Take-home: ${PayrollCalculator.formatCurrency(pay.netTakeHomePay)}.",
                    type = if (autoApprove) NotificationType.TIMESHEET_APPROVED else NotificationType.TIMESHEET_SUBMITTED,
                    workDate = workDate,
                    netPay = pay.netTakeHomePay
                )
            }

            Result.success(
                TimeEntry(
                    id = docRef.id,
                    userId = targetUserId,
                    rosterKey = member.slotKey,
                    employeeName = member.employeeName,
                    employeeEmail = member.assignedEmail,
                    workDate = workDate,
                    weekStartDate = weekStart,
                    status = ShiftStatus.CLOCKED_OUT.name,
                    approvalStatus = approval.name,
                    clockInMillis = clockInMillis,
                    breakStartMillis = breakStart,
                    breakEndMillis = breakEnd,
                    breakDurationMinutes = safeBreak,
                    clockOutMillis = clockOutMillis,
                    workedMinutes = pay.workedMinutes,
                    hourlyRate = member.hourlyRate,
                    grossPay = pay.grossPay,
                    federalTax = pay.federalTax,
                    stateTax = pay.stateTax,
                    ficaTax = pay.ficaTax,
                    totalTaxes = pay.totalTaxes,
                    netTakeHomePay = pay.netTakeHomePay,
                    approvedBy = if (autoApprove) adminName else ""
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewTimesheet(
        entry: TimeEntry,
        approved: Boolean,
        adminName: String,
        notes: String
    ): Result<Unit> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can approve timesheets."))
        }
        val docPath = "time_entries/${entry.id}"
        return try {
            requireUserId()
            require(entry.id.isNotBlank()) { "Time entry ID must not be blank" }
            val newStatus = if (approved) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED
            val cleanNotes = notes.trim().take(300)

            db.collection("time_entries").document(entry.id).update(
                mapOf(
                    "approvalStatus" to newStatus.name,
                    "adminNotes" to cleanNotes,
                    "approvedBy" to adminName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            if (entry.userId.isNotBlank() && !entry.userId.startsWith("roster_")) {
                val noteSuffix = if (cleanNotes.isNotBlank()) " Note: $cleanNotes" else ""
                createNotificationDocument(
                    targetUserId = entry.userId,
                    timeEntryId = entry.id,
                    title = if (approved) "Timesheet Approved" else "Timesheet Needs Review",
                    message = if (approved) {
                        "$adminName approved your ${entry.workDate} shift (${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} • Net ${PayrollCalculator.formatCurrency(entry.netTakeHomePay)}).$noteSuffix"
                    } else {
                        "$adminName requested a review on your ${entry.workDate} timesheet.$noteSuffix"
                    },
                    type = if (approved) NotificationType.TIMESHEET_APPROVED else NotificationType.TIMESHEET_REJECTED,
                    workDate = entry.workDate,
                    netPay = entry.netTakeHomePay
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- PICK-UP & DROP-OFF IN-APP CHAT (OFFLINE-QUEUED) ---

    suspend fun sendPickupMessage(
        threadUserId: String,
        employeeName: String,
        senderName: String,
        senderPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ): Result<Unit> {
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() || cleanBody.length > 600) {
            return Result.failure(IllegalArgumentException("Message must be 1–600 characters."))
        }
        var docPath = "pickup_messages"
        return try {
            val uid = requireUserId()
            val isManuel = isManuelAdminUser()
            val senderRole = if (isManuel) "admin" else "employee"
            val effectiveThreadUid = if (isManuel) threadUserId.ifBlank { uid } else uid

            val docRef = db.collection("pickup_messages").document()
            docPath = docRef.path

            val payload = mapOf(
                "threadUserId" to effectiveThreadUid.take(128),
                "employeeName" to employeeName.trim().ifBlank { senderName }.take(100),
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "Team Member" }.take(100),
                "senderRole" to senderRole,
                "senderPhone" to senderPhone.trim().take(30),
                "category" to category.name,
                "locationNote" to locationNote.trim().take(160),
                "body" to cleanBody,
                "sentAtMillis" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun broadcastPickupMessageToTeam(
        roster: List<RosterMember>,
        adminName: String,
        adminPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ): Result<Int> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can broadcast to all employees."))
        }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() || cleanBody.length > 600) {
            return Result.failure(IllegalArgumentException("Message must be 1–600 characters."))
        }
        return try {
            val uid = requireUserId()
            val targets = roster.map { member ->
                val threadId = member.linkedUid.ifBlank { "roster_${member.slotKey}" }
                threadId to member.employeeName
            }.distinctBy { it.first }
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            targets.forEach { (threadUid, empName) ->
                val docRef = db.collection("pickup_messages").document()
                batch.set(
                    docRef,
                    mapOf(
                        "threadUserId" to threadUid.take(128),
                        "employeeName" to empName.take(100),
                        "senderUid" to uid,
                        "senderName" to adminName.trim().ifBlank { "Manuel Cappuccino" }.take(100),
                        "senderRole" to "admin",
                        "senderPhone" to adminPhone.trim().take(30),
                        "category" to category.name,
                        "locationNote" to locationNote.trim().take(160),
                        "body" to cleanBody,
                        "sentAtMillis" to nowMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitOfflineSafe()
            Result.success(targets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "pickup_messages")
            Result.failure(e)
        }
    }

    // --- PRIVATE BANK PAYOUT DETAILS (OWNER + MANUEL CAPPUCCINO ONLY) ---

    suspend fun saveOwnBankDetails(
        profile: EmployeeProfile,
        payoutMethod: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountType: BankAccountType,
        routingNumber: String,
        accountNumber: String,
        zelleContact: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid != profile.userId) {
            return Result.failure(IllegalAccessException("Signed-in user mismatch."))
        }
        return writeValidatedBankDetails(
            docId = uid,
            rosterKey = profile.rosterKey,
            employeeName = profile.fullName.ifBlank { "Team Member" },
            employeeEmail = profile.email,
            payoutMethod = payoutMethod,
            accountHolderName = accountHolderName,
            bankName = bankName,
            accountType = accountType,
            routingNumber = routingNumber,
            accountNumber = accountNumber,
            zelleContact = zelleContact,
            verifiedByAdmin = isManuelAdminUser()
        )
    }

    suspend fun saveEmployeeBankDetailsAsAdmin(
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
    ): Result<Unit> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can edit employee payout bank details."))
        }
        val cleanDocId = targetUserId.trim().ifBlank { "roster_${rosterKey.trim()}" }
        return writeValidatedBankDetails(
            docId = cleanDocId,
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
        )
    }

    suspend fun setBankDetailsVerifiedAsAdmin(
        bankDetails: BankDetails,
        verified: Boolean
    ): Result<Unit> {
        if (!isManuelAdminUser()) {
            return Result.failure(IllegalAccessException("Only Manuel Cappuccino can verify employee bank details."))
        }
        val docId = bankDetails.id.ifBlank { bankDetails.userId }
        if (docId.isBlank()) {
            return Result.failure(IllegalArgumentException("Bank details record ID is missing."))
        }
        val path = "bank_details/$docId"
        return try {
            requireUserId()
            db.collection("bank_details").document(docId).update(
                mapOf(
                    "verifiedByAdmin" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeValidatedBankDetails(
        docId: String,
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
    ): Result<Unit> {
        val cleanHolder = accountHolderName.trim().take(100)
        val cleanBank = bankName.trim().take(100)
        val cleanZelle = zelleContact.trim().take(120)
        val digitsRouting = routingNumber.filter { it.isDigit() }
        val digitsAccount = accountNumber.filter { it.isDigit() }

        when (payoutMethod) {
            PayoutMethod.DIRECT_DEPOSIT -> {
                if (cleanHolder.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Please enter the full account holder name."))
                }
                if (cleanBank.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Please enter the bank name."))
                }
                if (digitsRouting.length != 9) {
                    return Result.failure(IllegalArgumentException("Routing number must be exactly 9 digits."))
                }
                if (digitsAccount.length !in 4..17) {
                    return Result.failure(IllegalArgumentException("Account number must be 4 to 17 digits."))
                }
            }
            PayoutMethod.ZELLE -> {
                if (cleanZelle.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Please enter your Zelle phone number or email."))
                }
            }
            PayoutMethod.CHECK -> {
                if (cleanHolder.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Please enter the legal payee name for checks."))
                }
            }
        }

        val effectiveRouting = if (payoutMethod == PayoutMethod.DIRECT_DEPOSIT) digitsRouting else ""
        val effectiveAccount = if (payoutMethod == PayoutMethod.DIRECT_DEPOSIT) digitsAccount else ""
        val effectiveLast4 = if (effectiveAccount.length >= 4) effectiveAccount.takeLast(4) else ""
        val effectiveBank = if (payoutMethod == PayoutMethod.DIRECT_DEPOSIT) cleanBank else ""
        val effectiveZelle = if (payoutMethod == PayoutMethod.ZELLE) cleanZelle else ""

        val path = "bank_details/$docId"
        return try {
            requireUserId()
            val docRef = db.collection("bank_details").document(docId)
            val existingSnap = withTimeoutOrNull(2500L) { docRef.get().await() }
            val commonFields = mapOf(
                "rosterKey" to rosterKey.trim().take(64),
                "employeeName" to employeeName.trim().ifBlank { "Team Member" }.take(100),
                "employeeEmail" to employeeEmail.trim().lowercase(Locale.US).take(160),
                "payoutMethod" to payoutMethod.name,
                "accountHolderName" to cleanHolder,
                "bankName" to effectiveBank,
                "accountType" to accountType.name,
                "routingNumber" to effectiveRouting,
                "accountNumber" to effectiveAccount,
                "accountLast4" to effectiveLast4,
                "zelleContact" to effectiveZelle,
                "verifiedByAdmin" to verifiedByAdmin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap != null && existingSnap.exists()) {
                docRef.update(commonFields).awaitOfflineSafe()
            } else {
                val createPayload = commonFields + mapOf(
                    "userId" to docId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).awaitOfflineSafe()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SECURE NOTIFICATIONS ---

    suspend fun createPayStubReadyNotification(
        userId: String,
        weekRange: String,
        netPay: Double
    ): Result<Unit> {
        return createNotificationDocument(
            targetUserId = userId,
            timeEntryId = "",
            title = "Weekly Pay Stub Exported",
            message = "Your Cappuccino Family LLC pay stub for $weekRange (Net ${PayrollCalculator.formatCurrency(netPay)}) is ready.",
            type = NotificationType.PAY_STUB_READY,
            workDate = weekRange.take(20),
            netPay = netPay
        )
    }

    private suspend fun createNotificationDocument(
        targetUserId: String,
        timeEntryId: String,
        title: String,
        message: String,
        type: NotificationType,
        workDate: String,
        netPay: Double
    ): Result<Unit> {
        var docPath = "users/$targetUserId/notifications"
        return try {
            requireUserId()
            val docRef = db.collection("users")
                .document(targetUserId)
                .collection("notifications")
                .document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to targetUserId,
                "timeEntryId" to timeEntryId.take(128),
                "title" to title.take(120),
                "message" to message.take(500),
                "type" to type.name,
                "readStatus" to false,
                "workDate" to workDate.take(20),
                "netPay" to netPay.coerceIn(0.0, 100000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val docPath = "users/$userId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(userId)
                .collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "readStatus" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(userId: String, notifications: List<ApprovalNotification>): Result<Unit> {
        val unread = notifications.filter { !it.readStatus && it.id.isNotBlank() }
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            val batch = db.batch()
            unread.forEach { n ->
                val ref = db.collection("users").document(userId)
                    .collection("notifications").document(n.id)
                batch.update(
                    ref,
                    mapOf(
                        "readStatus" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/notifications")
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfAuthenticated(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
