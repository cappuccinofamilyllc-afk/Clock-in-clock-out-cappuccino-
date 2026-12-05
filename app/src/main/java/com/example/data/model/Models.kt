package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ShiftStatus {
    CLOCKED_IN,
    ON_BREAK,
    CLOCKED_OUT;

    companion object {
        fun fromRaw(raw: String): ShiftStatus =
            entries.firstOrNull { it.name == raw } ?: CLOCKED_OUT
    }
}

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class NotificationType {
    TIMESHEET_SUBMITTED,
    TIMESHEET_APPROVED,
    TIMESHEET_REJECTED,
    PAY_STUB_READY;

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.name == raw } ?: TIMESHEET_SUBMITTED
    }
}

enum class PickupCategory(val label: String) {
    PICK_UP("Pick-Up"),
    DROP_OFF("Drop-Off"),
    ON_THE_WAY("On My Way"),
    ARRIVED("Arrived"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String): PickupCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class PayoutMethod(val label: String) {
    DIRECT_DEPOSIT("Direct Deposit (ACH)"),
    ZELLE("Zelle Transfer"),
    CHECK("Paper Check");

    companion object {
        fun fromRaw(raw: String): PayoutMethod =
            entries.firstOrNull { it.name == raw } ?: DIRECT_DEPOSIT
    }
}

enum class BankAccountType(val label: String) {
    CHECKING("Checking"),
    SAVINGS("Savings");

    companion object {
        fun fromRaw(raw: String): BankAccountType =
            entries.firstOrNull { it.name == raw } ?: CHECKING
    }
}

@Keep
@IgnoreExtraProperties
data class EmployeeProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val rosterKey: String = "",
    val role: String = "employee",
    val hourlyRate: Double = 22.0,
    val federalTaxRate: Double = 0.12,
    val stateTaxRate: Double = 0.05,
    val ficaTaxRate: Double = 0.0765,
    val activeShiftId: String = "",
    val autoExportEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isManuelAdminProfile: Boolean
        get() = role.equals("admin", ignoreCase = true) &&
            email.equals(CappuccinoRosterDefaults.MANUEL_ADMIN_EMAIL, ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class RosterMember(
    @DocumentId val id: String = "",
    val slotKey: String = "",
    val employeeName: String = "",
    val assignedEmail: String = "",
    val phoneNumber: String = "",
    val linkedUid: String = "",
    val roleTitle: String = "Team Member",
    val hourlyRate: Double = 22.0,
    val federalTaxRate: Double = 0.12,
    val stateTaxRate: Double = 0.05,
    val ficaTaxRate: Double = 0.0765,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rosterKey: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val workDate: String = "",
    val weekStartDate: String = "",
    val status: String = ShiftStatus.CLOCKED_IN.name,
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val clockInMillis: Long = 0L,
    val breakStartMillis: Long = 0L,
    val breakEndMillis: Long = 0L,
    val breakDurationMinutes: Long = 0L,
    val clockOutMillis: Long = 0L,
    val workedMinutes: Long = 0L,
    val hourlyRate: Double = 0.0,
    val grossPay: Double = 0.0,
    val federalTax: Double = 0.0,
    val stateTax: Double = 0.0,
    val ficaTax: Double = 0.0,
    val totalTaxes: Double = 0.0,
    val netTakeHomePay: Double = 0.0,
    val adminNotes: String = "",
    val approvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val shiftStatusEnum: ShiftStatus
        get() = ShiftStatus.fromRaw(status)

    val approvalStatusEnum: ApprovalStatus
        get() = ApprovalStatus.fromRaw(approvalStatus)
}

@Keep
@IgnoreExtraProperties
data class ApprovalNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val timeEntryId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = NotificationType.TIMESHEET_SUBMITTED.name,
    val readStatus: Boolean = false,
    val workDate: String = "",
    val netPay: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val notificationTypeEnum: NotificationType
        get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class PickupMessage(
    @DocumentId val id: String = "",
    val threadUserId: String = "",
    val employeeName: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "employee",
    val senderPhone: String = "",
    val category: String = PickupCategory.PICK_UP.name,
    val locationNote: String = "",
    val body: String = "",
    val sentAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: PickupCategory
        get() = PickupCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class BankDetails(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rosterKey: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val payoutMethod: String = PayoutMethod.DIRECT_DEPOSIT.name,
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountType: String = BankAccountType.CHECKING.name,
    val routingNumber: String = "",
    val accountNumber: String = "",
    val accountLast4: String = "",
    val zelleContact: String = "",
    val verifiedByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val payoutMethodEnum: PayoutMethod
        get() = PayoutMethod.fromRaw(payoutMethod)

    val accountTypeEnum: BankAccountType
        get() = BankAccountType.fromRaw(accountType)

    val maskedAccountDisplay: String
        get() = when {
            accountLast4.isNotBlank() -> "•••• $accountLast4"
            accountNumber.length >= 4 -> "•••• ${accountNumber.takeLast(4)}"
            else -> "Not set"
        }

    val isConfigured: Boolean
        get() = when (payoutMethodEnum) {
            PayoutMethod.DIRECT_DEPOSIT -> bankName.isNotBlank() && routingNumber.length == 9 && accountNumber.length >= 4
            PayoutMethod.ZELLE -> zelleContact.isNotBlank()
            PayoutMethod.CHECK -> accountHolderName.isNotBlank()
        }

    val maskedSummaryLabel: String
        get() = when (payoutMethodEnum) {
            PayoutMethod.DIRECT_DEPOSIT -> if (bankName.isNotBlank()) "$bankName (${accountTypeEnum.label} $maskedAccountDisplay)" else "Direct Deposit ($maskedAccountDisplay)"
            PayoutMethod.ZELLE -> "Zelle ($zelleContact)"
            PayoutMethod.CHECK -> "Paper Check (${accountHolderName.ifBlank { employeeName }})"
        }
}

data class PayBreakdown(
    val workedMinutes: Long,
    val regularMinutes: Long,
    val overtimeMinutes: Long,
    val grossPay: Double,
    val federalTax: Double,
    val stateTax: Double,
    val ficaTax: Double,
    val totalTaxes: Double,
    val netTakeHomePay: Double
)

data class WeeklyPayStub(
    val employeeName: String,
    val employeeEmail: String,
    val rosterKey: String,
    val weekStartDate: String,
    val weekRangeLabel: String,
    val hourlyRate: Double,
    val totalWorkedMinutes: Long,
    val totalBreakMinutes: Long,
    val totalGrossPay: Double,
    val totalFederalTax: Double,
    val totalStateTax: Double,
    val totalFicaTax: Double,
    val totalTaxes: Double,
    val totalNetTakeHomePay: Double,
    val approvedCount: Int,
    val pendingCount: Int,
    val entries: List<TimeEntry>,
    val payoutSummaryLabel: String = ""
)

data class RosterSeed(
    val slotKey: String,
    val employeeName: String,
    val defaultEmail: String,
    val defaultPhone: String = "",
    val roleTitle: String,
    val hourlyRate: Double,
    val federalTaxRate: Double = 0.12,
    val stateTaxRate: Double = 0.05,
    val ficaTaxRate: Double = 0.0765
)

object CappuccinoRosterDefaults {
    const val COMPANY_NAME = "Cappuccino Family LLC"
    const val NEXUS_BRAND_NAME = "Nexus Clock In App"
    const val MANUEL_ADMIN_EMAIL = "manutoa1@gmail.com"
    const val PAY_CYCLE_LABEL = "Monday – Friday"
    const val SCHEDULED_BREAK_MINUTES = 60L

    val members: List<RosterSeed> = listOf(
        RosterSeed(
            slotKey = "manuel_cappuccino",
            employeeName = "Manuel Cappuccino",
            defaultEmail = MANUEL_ADMIN_EMAIL,
            roleTitle = "Managing Owner (Sole Admin)",
            hourlyRate = 32.00,
            federalTaxRate = 0.14,
            stateTaxRate = 0.05,
            ficaTaxRate = 0.0765
        ),
        RosterSeed(
            slotKey = "derrick",
            employeeName = "Derrick",
            defaultEmail = "",
            roleTitle = "Operations Lead",
            hourlyRate = 24.00,
            federalTaxRate = 0.12,
            stateTaxRate = 0.05,
            ficaTaxRate = 0.0765
        ),
        RosterSeed(
            slotKey = "robert_blajos",
            employeeName = "Robert Blajos",
            defaultEmail = "",
            roleTitle = "Senior Specialist",
            hourlyRate = 25.00,
            federalTaxRate = 0.12,
            stateTaxRate = 0.05,
            ficaTaxRate = 0.0765
        ),
        RosterSeed(
            slotKey = "alamin",
            employeeName = "Alamin",
            defaultEmail = "",
            roleTitle = "Team Specialist",
            hourlyRate = 23.00,
            federalTaxRate = 0.12,
            stateTaxRate = 0.05,
            ficaTaxRate = 0.0765
        )
    )

    fun findByKey(slotKey: String): RosterSeed? =
        members.firstOrNull { it.slotKey == slotKey }
}
