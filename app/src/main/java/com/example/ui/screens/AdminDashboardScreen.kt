package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankAccountType
import com.example.data.model.BankDetails
import com.example.data.model.CappuccinoRosterDefaults
import com.example.data.model.EmployeeProfile
import com.example.data.model.PayoutMethod
import com.example.data.model.RosterMember
import com.example.data.model.ShiftStatus
import com.example.data.model.TimeEntry
import com.example.data.payroll.AdminBankPayoutRow
import com.example.data.payroll.PayStubExporter
import com.example.data.payroll.PayrollCalculator
import com.example.ui.components.AdminPayoutBankCard
import com.example.ui.components.BankDetailsEditorDialog
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakAmberContainer
import com.example.ui.theme.CremaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageGreen
import com.example.ui.theme.TerracottaRed
import com.example.ui.viewmodel.UiState
import java.util.Calendar

private data class AdminBankEditTarget(
    val targetUserId: String,
    val rosterKey: String,
    val employeeName: String,
    val employeeEmail: String,
    val existing: BankDetails?
)

@Composable
fun AdminDashboardScreen(
    adminProfile: EmployeeProfile?,
    rosterState: UiState<List<RosterMember>>,
    allEntriesState: UiState<List<TimeEntry>>,
    bankDetailsState: UiState<List<BankDetails>>,
    selectedWeekStart: String,
    isMutating: Boolean,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onAddRosterMember: (String, String, String, String, Double, Double, Double, Double) -> Unit,
    onDeleteRosterMember: (RosterMember) -> Unit,
    onUpdateRosterMember: (RosterMember, String, String, String, String, Double, Double, Double, Double) -> Unit,
    onSaveEmployeeBankDetails: (String, String, String, String, PayoutMethod, String, String, BankAccountType, String, String, String, Boolean) -> Unit,
    onToggleBankVerified: (BankDetails, Boolean) -> Unit,
    onLogShiftAsAdmin: (RosterMember, Long, Long, Long, String, Boolean) -> Unit,
    onReviewTimesheet: (TimeEntry, Boolean, String, String) -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val roster = (rosterState as? UiState.Success)?.data.orEmpty()
    val allEntries = (allEntriesState as? UiState.Success)?.data.orEmpty()
    val allBankDetails = (bankDetailsState as? UiState.Success)?.data.orEmpty()

    val weekEntries = remember(allEntries, selectedWeekStart) {
        allEntries.filter { it.weekStartDate == selectedWeekStart && it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT }
    }
    val pendingEntries = remember(allEntries) {
        allEntries.filter {
            it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT &&
                it.approvalStatusEnum == ApprovalStatus.PENDING
        }
    }
    val todayStr = remember { PayrollCalculator.computeWorkDate(System.currentTimeMillis()) }

    val teamWeeklyMinutes = weekEntries.sumOf { it.workedMinutes }
    val teamWeeklyGross = PayrollCalculator.roundCurrency(weekEntries.sumOf { it.grossPay })
    val teamWeeklyNet = PayrollCalculator.roundCurrency(weekEntries.sumOf { it.netTakeHomePay })
    val activeNowCount = allEntries.count { it.shiftStatusEnum != ShiftStatus.CLOCKED_OUT }

    fun findBankForMember(member: RosterMember): BankDetails? {
        return allBankDetails.firstOrNull {
            (member.linkedUid.isNotBlank() && it.userId == member.linkedUid) ||
                (it.rosterKey.isNotBlank() && it.rosterKey == member.slotKey) ||
                it.userId == "roster_${member.slotKey}" ||
                (member.assignedEmail.isNotBlank() && it.employeeEmail.equals(member.assignedEmail, ignoreCase = true))
        }
    }

    val matchedBankIds = remember(roster, allBankDetails) {
        roster.mapNotNull { member -> findBankForMember(member)?.id }.toSet()
    }
    val extraSubmittedBanks = remember(allBankDetails, matchedBankIds) {
        allBankDetails.filter { it.id !in matchedBankIds }
    }
    val configuredBankCount = remember(roster, allBankDetails, extraSubmittedBanks) {
        roster.count { findBankForMember(it)?.isConfigured == true } +
            extraSubmittedBanks.count { it.isConfigured }
    }

    var showAddEmployeeDialog by remember { mutableStateOf(false) }
    var editingRosterMember by remember { mutableStateOf<RosterMember?>(null) }
    var editingBankTarget by remember { mutableStateOf<AdminBankEditTarget?>(null) }
    var loggingShiftMember by remember { mutableStateOf<RosterMember?>(null) }
    var reviewingEntry by remember { mutableStateOf<Pair<TimeEntry, Boolean>?>(null) }

    val adminDisplayName = adminProfile?.fullName?.ifBlank { "Manuel Cappuccino" } ?: "Manuel Cappuccino"

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Admin Header + Exclusive Manuel Cappuccino Lock Badge + Batch CSV Export
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ADMINISTRATIVE DASHBOARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = CappuccinoRosterDefaults.COMPANY_NAME,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                val stubs = roster.map { member ->
                                    val memberEntries = allEntries.filter { entry ->
                                        entry.rosterKey == member.slotKey ||
                                            (member.linkedUid.isNotBlank() && entry.userId == member.linkedUid)
                                    }
                                    PayrollCalculator.buildWeeklyPayStub(
                                        employeeName = member.employeeName,
                                        employeeEmail = member.assignedEmail,
                                        rosterKey = member.slotKey,
                                        hourlyRate = member.hourlyRate,
                                        weekStartDate = selectedWeekStart,
                                        entries = memberEntries
                                    )
                                }
                                PayStubExporter.exportTeamWeeklyPayrollCsv(context, selectedWeekStart, stubs)
                                    .onSuccess { file ->
                                        PayStubExporter.shareExportedFile(
                                            context = context,
                                            file = file,
                                            mimeType = "text/csv",
                                            subject = "Cappuccino Family LLC Weekly Payroll ($selectedWeekStart)"
                                        )
                                        onExportFeedback("Exported weekly payroll CSV for all ${stubs.size} employees")
                                    }
                                    .onFailure {
                                        onExportFeedback("Failed to export team payroll: ${it.localizedMessage}")
                                    }
                            },
                            modifier = Modifier.testTag("admin_export_all_csv_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Payroll CSV")
                        }
                    }

                    // Exclusive Owner Lock Notice
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Sole Owner Access: Locked exclusively to Manuel Cappuccino (${CappuccinoRosterDefaults.MANUEL_ADMIN_EMAIL})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Week Selector
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPreviousWeek) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous week")
                        }
                        Text(
                            text = PayrollCalculator.formatWeekRange(selectedWeekStart),
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = onNextWeek) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next week")
                        }
                    }
                }
            }

            // Team Payroll KPI Tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminKpiCard(
                            label = "Weekly Team Hours",
                            value = PayrollCalculator.formatDecimalHours(teamWeeklyMinutes),
                            sub = "$activeNowCount on clock right now",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Pending Approvals",
                            value = "${pendingEntries.size}",
                            sub = if (pendingEntries.isEmpty()) "All caught up" else "Needs review",
                            accent = if (pendingEntries.isEmpty()) SageGreen else BreakAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminKpiCard(
                            label = "Team Gross Payroll",
                            value = PayrollCalculator.formatCurrency(teamWeeklyGross),
                            sub = "Mon–Fri pay cycle",
                            accent = CremaGold,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Team Net Payout",
                            value = PayrollCalculator.formatCurrency(teamWeeklyNet),
                            sub = "After Fed/State/FICA",
                            accent = SageGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Timesheet Approval Queue
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Timesheet Approval Queue",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (pendingEntries.isEmpty()) SageContainer else BreakAmberContainer
                    ) {
                        Text(
                            text = "${pendingEntries.size} Pending",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pendingEntries.isEmpty()) SageGreen else BreakAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (pendingEntries.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = SageGreen
                            )
                            Text(
                                text = "All submitted shifts are approved. New employee clock-outs appear here instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(pendingEntries, key = { it.id }) { entry ->
                    PendingApprovalCard(
                        entry = entry,
                        enabled = !isMutating,
                        onApprove = { reviewingEntry = entry to true },
                        onReject = { reviewingEntry = entry to false }
                    )
                }
            }

            // Cappuccino Family LLC Team Roster Header + Add Employee Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Team Roster (${roster.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Daily hours, Gmail links & phone numbers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddEmployeeDialog = true },
                        enabled = !isMutating,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("add_employee_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SageGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Employee")
                    }
                }
            }

            items(roster, key = { it.slotKey }) { member ->
                val memberEntries = allEntries.filter { entry ->
                    entry.rosterKey == member.slotKey ||
                        (member.linkedUid.isNotBlank() && entry.userId == member.linkedUid)
                }
                val memberActive = memberEntries.firstOrNull { it.shiftStatusEnum != ShiftStatus.CLOCKED_OUT }
                val todayMins = memberEntries
                    .filter { it.workDate == todayStr && it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT }
                    .sumOf { it.workedMinutes }
                val memberBank = findBankForMember(member)
                val memberStub = PayrollCalculator.buildWeeklyPayStub(
                    employeeName = member.employeeName,
                    employeeEmail = member.assignedEmail,
                    rosterKey = member.slotKey,
                    hourlyRate = member.hourlyRate,
                    weekStartDate = selectedWeekStart,
                    entries = memberEntries,
                    payoutSummaryLabel = if (memberBank?.isConfigured == true) memberBank.maskedSummaryLabel else ""
                )

                EmployeeAdminCard(
                    member = member,
                    activeShift = memberActive,
                    todayMinutes = todayMins,
                    weeklyMinutes = memberStub.totalWorkedMinutes,
                    weeklyGross = memberStub.totalGrossPay,
                    weeklyNet = memberStub.totalNetTakeHomePay,
                    onCallPhone = { phone ->
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                        context.startActivity(dialIntent)
                    },
                    onEdit = { editingRosterMember = member },
                    onLogShift = { loggingShiftMember = member },
                    onExportPdf = {
                        PayStubExporter.exportWeeklyPayStubPdf(context, memberStub)
                            .onSuccess { file ->
                                PayStubExporter.shareExportedFile(
                                    context = context,
                                    file = file,
                                    mimeType = "application/pdf",
                                    subject = "${member.employeeName} Weekly Pay Stub (${memberStub.weekRangeLabel})"
                                )
                                onExportFeedback("Generated PDF pay stub for ${member.employeeName}")
                            }
                            .onFailure {
                                onExportFeedback("Failed to generate PDF: ${it.localizedMessage}")
                            }
                    }
                )
            }

            // Weekly Payout Bank Details Section (Admin-Only Direct Deposit / Bank Import)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Weekly Payout Bank Info",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "Mon–Fri bank details for direct payout import ($configuredBankCount on file)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val rosterRows = roster.map { member ->
                                val memberEntries = allEntries.filter { entry ->
                                    entry.rosterKey == member.slotKey ||
                                        (member.linkedUid.isNotBlank() && entry.userId == member.linkedUid)
                                }
                                val memberBank = findBankForMember(member)
                                val stub = PayrollCalculator.buildWeeklyPayStub(
                                    employeeName = member.employeeName,
                                    employeeEmail = member.assignedEmail,
                                    rosterKey = member.slotKey,
                                    hourlyRate = member.hourlyRate,
                                    weekStartDate = selectedWeekStart,
                                    entries = memberEntries,
                                    payoutSummaryLabel = memberBank?.maskedSummaryLabel.orEmpty()
                                )
                                AdminBankPayoutRow(stub = stub, bankDetails = memberBank)
                            }
                            val extraRows = extraSubmittedBanks.map { extraBank ->
                                val extraEntries = allEntries.filter { it.userId == extraBank.userId }
                                val stub = PayrollCalculator.buildWeeklyPayStub(
                                    employeeName = extraBank.employeeName,
                                    employeeEmail = extraBank.employeeEmail,
                                    rosterKey = extraBank.rosterKey,
                                    hourlyRate = extraEntries.firstOrNull()?.hourlyRate ?: 22.0,
                                    weekStartDate = selectedWeekStart,
                                    entries = extraEntries,
                                    payoutSummaryLabel = extraBank.maskedSummaryLabel
                                )
                                AdminBankPayoutRow(stub = stub, bankDetails = extraBank)
                            }
                            val allRows = rosterRows + extraRows
                            PayStubExporter.exportAdminBankPayoutImportCsv(context, selectedWeekStart, allRows)
                                .onSuccess { file ->
                                    PayStubExporter.shareExportedFile(
                                        context = context,
                                        file = file,
                                        mimeType = "text/csv",
                                        subject = "Cappuccino Family LLC Bank Payout Import (${PayrollCalculator.formatWeekRange(selectedWeekStart)})"
                                    )
                                    onExportFeedback("Exported Mon–Fri Bank Payout Import CSV (${allRows.size} team rows)")
                                }
                                .onFailure {
                                    onExportFeedback("Failed to export bank payout CSV: ${it.localizedMessage}")
                                }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_export_bank_payout_csv_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Bank Payout Import CSV (Mon–Fri)")
                    }
                }
            }

            items(roster, key = { "bank_${it.slotKey}" }) { member ->
                val memberEntries = allEntries.filter { entry ->
                    entry.rosterKey == member.slotKey ||
                        (member.linkedUid.isNotBlank() && entry.userId == member.linkedUid)
                }
                val memberBank = findBankForMember(member)
                val memberStub = PayrollCalculator.buildWeeklyPayStub(
                    employeeName = member.employeeName,
                    employeeEmail = member.assignedEmail,
                    rosterKey = member.slotKey,
                    hourlyRate = member.hourlyRate,
                    weekStartDate = selectedWeekStart,
                    entries = memberEntries
                )

                AdminPayoutBankCard(
                    employeeName = member.employeeName,
                    employeeEmail = member.assignedEmail,
                    weeklyNetPayout = memberStub.totalNetTakeHomePay,
                    bankDetails = memberBank,
                    isMutating = isMutating,
                    onEditBankDetails = {
                        editingBankTarget = AdminBankEditTarget(
                            targetUserId = memberBank?.userId?.ifBlank { null }
                                ?: member.linkedUid.ifBlank { "roster_${member.slotKey}" },
                            rosterKey = member.slotKey,
                            employeeName = member.employeeName,
                            employeeEmail = member.assignedEmail,
                            existing = memberBank
                        )
                    },
                    onToggleVerified = onToggleBankVerified,
                    onCopyBankDetails = { bank, netAmount ->
                        copyBankPayoutToClipboard(context, bank, netAmount, selectedWeekStart)
                        onExportFeedback("Copied ${bank.employeeName}'s bank payout info to clipboard")
                    }
                )
            }

            if (extraSubmittedBanks.isNotEmpty()) {
                items(extraSubmittedBanks, key = { "extra_bank_${it.id}" }) { extraBank ->
                    val extraEntries = allEntries.filter { it.userId == extraBank.userId }
                    val stub = PayrollCalculator.buildWeeklyPayStub(
                        employeeName = extraBank.employeeName,
                        employeeEmail = extraBank.employeeEmail,
                        rosterKey = extraBank.rosterKey,
                        hourlyRate = extraEntries.firstOrNull()?.hourlyRate ?: 22.0,
                        weekStartDate = selectedWeekStart,
                        entries = extraEntries
                    )
                    AdminPayoutBankCard(
                        employeeName = extraBank.employeeName,
                        employeeEmail = extraBank.employeeEmail,
                        weeklyNetPayout = stub.totalNetTakeHomePay,
                        bankDetails = extraBank,
                        isMutating = isMutating,
                        onEditBankDetails = {
                            editingBankTarget = AdminBankEditTarget(
                                targetUserId = extraBank.userId,
                                rosterKey = extraBank.rosterKey,
                                employeeName = extraBank.employeeName,
                                employeeEmail = extraBank.employeeEmail,
                                existing = extraBank
                            )
                        },
                        onToggleVerified = onToggleBankVerified,
                        onCopyBankDetails = { bank, netAmount ->
                            copyBankPayoutToClipboard(context, bank, netAmount, selectedWeekStart)
                            onExportFeedback("Copied ${bank.employeeName}'s bank payout info to clipboard")
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Add New Employee Dialog (Grow Cappuccino Family LLC Roster Over Time)
    if (showAddEmployeeDialog) {
        AddEmployeeDialog(
            onDismiss = { showAddEmployeeDialog = false },
            onAdd = { name, email, phone, role, rate, fed, state, fica ->
                showAddEmployeeDialog = false
                onAddRosterMember(name, email, phone, role, rate, fed, state, fica)
            }
        )
    }

    // Edit Employee Gmail, Phone & Hourly Rate Dialog
    editingRosterMember?.let { member ->
        EditRosterDialog(
            member = member,
            onDismiss = { editingRosterMember = null },
            onSave = { name, email, phone, role, rate, fed, state, fica ->
                editingRosterMember = null
                onUpdateRosterMember(member, name, email, phone, role, rate, fed, state, fica)
            },
            onDelete = if (member.slotKey != "manuel_cappuccino") {
                {
                    editingRosterMember = null
                    onDeleteRosterMember(member)
                }
            } else null
        )
    }

    // Admin Edit / Add Employee Bank Details Dialog
    editingBankTarget?.let { target ->
        BankDetailsEditorDialog(
            title = "Bank Payout • ${target.employeeName}",
            defaultAccountHolder = target.employeeName,
            existing = target.existing,
            isAdminMode = true,
            onDismiss = { editingBankTarget = null },
            onSave = { method, holder, bank, acctType, routing, account, zelle, verified ->
                editingBankTarget = null
                onSaveEmployeeBankDetails(
                    target.targetUserId,
                    target.rosterKey,
                    target.employeeName,
                    target.employeeEmail,
                    method,
                    holder,
                    bank,
                    acctType,
                    routing,
                    account,
                    zelle,
                    verified
                )
            }
        )
    }

    // Log Shift For Employee Dialog
    loggingShiftMember?.let { member ->
        AdminLogShiftDialog(
            member = member,
            onDismiss = { loggingShiftMember = null },
            onSave = { clockInMillis, breakMins, clockOutMillis, autoApprove ->
                loggingShiftMember = null
                onLogShiftAsAdmin(member, clockInMillis, breakMins, clockOutMillis, adminDisplayName, autoApprove)
            }
        )
    }

    // Approve / Reject Confirmation Dialog with Secure Notification Note
    reviewingEntry?.let { (entry, isApproving) ->
        var noteText by remember(entry.id, isApproving) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewingEntry = null },
            title = {
                Text(if (isApproving) "Approve Timesheet" else "Request Timesheet Review")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${entry.employeeName} • ${entry.workDate}\nWorked: ${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} (Break ${entry.breakDurationMinutes}m)\nGross: ${PayrollCalculator.formatCurrency(entry.grossPay)} → Net: ${PayrollCalculator.formatCurrency(entry.netTakeHomePay)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(300) },
                        label = { Text(if (isApproving) "Optional approval note" else "Reason for review") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 3
                    )
                    Text(
                        text = "A secure notification will be sent to ${entry.employeeName}'s account immediately.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        reviewingEntry = null
                        onReviewTimesheet(entry, isApproving, adminDisplayName, noteText)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isApproving) SageGreen else TerracottaRed
                    ),
                    modifier = Modifier.testTag("confirm_review_timesheet_button")
                ) {
                    Text(if (isApproving) "Approve & Notify" else "Flag & Notify")
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewingEntry = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun copyBankPayoutToClipboard(
    context: Context,
    bank: BankDetails,
    netAmount: Double,
    weekStartDate: String
) {
    val weekLabel = PayrollCalculator.formatWeekRange(weekStartDate)
    val summary = buildString {
        appendLine("Cappuccino Family LLC Weekly Payout ($weekLabel)")
        appendLine("Employee: ${bank.employeeName}")
        appendLine("Net Payout: ${PayrollCalculator.formatCurrency(netAmount)}")
        appendLine("Method: ${bank.payoutMethodEnum.label}")
        if (bank.accountHolderName.isNotBlank()) {
            appendLine("Account Holder: ${bank.accountHolderName}")
        }
        when (bank.payoutMethodEnum) {
            PayoutMethod.DIRECT_DEPOSIT -> {
                appendLine("Bank: ${bank.bankName} (${bank.accountTypeEnum.label})")
                appendLine("Routing #: ${bank.routingNumber}")
                appendLine("Account #: ${bank.accountNumber}")
            }
            PayoutMethod.ZELLE -> {
                appendLine("Zelle: ${bank.zelleContact}")
            }
            PayoutMethod.CHECK -> {
                appendLine("Payable To: ${bank.accountHolderName}")
            }
        }
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Weekly Bank Payout", summary.trim()))
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = accent
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PendingApprovalCard(
    entry: TimeEntry,
    enabled: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.employeeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${PayrollCalculator.formatShortDayFromWorkDate(entry.workDate)} • ${PayrollCalculator.formatClockTime(entry.clockInMillis)} – ${PayrollCalculator.formatClockTime(entry.clockOutMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PayrollCalculator.formatCurrency(entry.netTakeHomePay),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = SageGreen
                    )
                    Text(
                        text = "${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} (${entry.breakDurationMinutes}m brk)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onApprove,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("approve_shift_${entry.id}"),
                    colors = ButtonDefaults.buttonColors(containerColor = SageGreen)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve")
                }
                OutlinedButton(
                    onClick = onReject,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reject_shift_${entry.id}")
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        tint = TerracottaRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Review", color = TerracottaRed)
                }
            }
        }
    }
}

@Composable
private fun EmployeeAdminCard(
    member: RosterMember,
    activeShift: TimeEntry?,
    todayMinutes: Long,
    weeklyMinutes: Long,
    weeklyGross: Double,
    weeklyNet: Double,
    onCallPhone: (String) -> Unit,
    onEdit: () -> Unit,
    onLogShift: () -> Unit,
    onExportPdf: () -> Unit
) {
    val (statusLabel, statusBg, statusFg) = when (activeShift?.shiftStatusEnum) {
        ShiftStatus.CLOCKED_IN -> Triple("Clocked In", SageContainer, SageGreen)
        ShiftStatus.ON_BREAK -> Triple("1-Hr Break", BreakAmberContainer, BreakAmber)
        else -> Triple("Off Shift", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = member.employeeName.firstOrNull()?.uppercase() ?: "E",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = member.employeeName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${member.roleTitle} • ${PayrollCalculator.formatCurrency(member.hourlyRate)}/hr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = statusBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Linked Gmail Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MailOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = member.assignedEmail.ifBlank { "No Gmail linked yet — tap Edit" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (member.assignedEmail.isBlank()) BreakAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Employee Phone Number Row with 1-Tap Dial
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        tint = SageGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = member.phoneNumber.ifBlank { "No phone number — tap Edit to add" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (member.phoneNumber.isBlank()) BreakAmber else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (member.phoneNumber.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SageContainer,
                        modifier = Modifier.clickable { onCallPhone(member.phoneNumber) }
                    ) {
                        Text(
                            text = "Call",
                            style = MaterialTheme.typography.labelSmall,
                            color = SageGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Individual Daily & Weekly Hours Strip
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricMini("Today", PayrollCalculator.formatHoursMinutes(todayMinutes))
                    MetricMini("Week Hrs", PayrollCalculator.formatDecimalHours(weeklyMinutes))
                    MetricMini("Gross", PayrollCalculator.formatCurrency(weeklyGross))
                    MetricMini("Take-Home", PayrollCalculator.formatCurrency(weeklyNet), SageGreen)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("edit_employee_${member.slotKey}"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onLogShift,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("log_shift_${member.slotKey}"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log Shift", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .weight(0.85f)
                        .height(44.dp)
                        .testTag("pdf_stub_${member.slotKey}"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stub", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MetricMini(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = valueColor
        )
    }
}

@Composable
private fun AddEmployeeDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Double, Double, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Team Member") }
    var rateStr by remember { mutableStateOf("22.00") }
    var fedPct by remember { mutableStateOf("12") }
    var statePct by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Employee") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "New employees receive standard Employee access only. Admin privileges stay locked exclusively to Manuel Cappuccino.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_employee_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160) },
                    label = { Text("Employee Gmail Address") },
                    placeholder = { Text("name@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_employee_email_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("Phone Number") },
                    placeholder = { Text("(555) 123-4567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_employee_phone_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it.take(80) },
                    label = { Text("Position / Role Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateStr,
                    onValueChange = { rateStr = it },
                    label = { Text("Hourly Rate ($ USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fedPct,
                        onValueChange = { fedPct = it },
                        label = { Text("Fed Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = statePct,
                        onValueChange = { statePct = it },
                        label = { Text("State Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateStr.toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: 22.0
                    val fed = (fedPct.toDoubleOrNull()?.div(100.0) ?: 0.12).coerceIn(0.0, 0.5)
                    val st = (statePct.toDoubleOrNull()?.div(100.0) ?: 0.05).coerceIn(0.0, 0.25)
                    onAdd(name, email, phone, role, rate, fed, st, 0.0765)
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SageGreen),
                modifier = Modifier.testTag("confirm_add_employee_button")
            ) {
                Text("Add to Team")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditRosterDialog(
    member: RosterMember,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, Double, Double, Double) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember(member.id) { mutableStateOf(member.employeeName) }
    var email by remember(member.id) { mutableStateOf(member.assignedEmail) }
    var phone by remember(member.id) { mutableStateOf(member.phoneNumber) }
    var role by remember(member.id) { mutableStateOf(member.roleTitle) }
    var rateStr by remember(member.id) { mutableStateOf(member.hourlyRate.toString()) }
    var fedPct by remember(member.id) { mutableStateOf((member.federalTaxRate * 100.0).toString()) }
    var statePct by remember(member.id) { mutableStateOf((member.stateTaxRate * 100.0).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Employee Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Employee Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160) },
                    label = { Text("Connected Gmail Address") },
                    placeholder = { Text("employee@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("Phone Number") },
                    placeholder = { Text("(555) 123-4567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_employee_phone_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it.take(80) },
                    label = { Text("Role / Position") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateStr,
                    onValueChange = { rateStr = it },
                    label = { Text("Hourly Rate ($ USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fedPct,
                        onValueChange = { fedPct = it },
                        label = { Text("Fed Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = statePct,
                        onValueChange = { statePct = it },
                        label = { Text("State Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = TerracottaRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove Employee from Roster")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateStr.toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: member.hourlyRate
                    val fed = (fedPct.toDoubleOrNull()?.div(100.0) ?: member.federalTaxRate).coerceIn(0.0, 0.5)
                    val st = (statePct.toDoubleOrNull()?.div(100.0) ?: member.stateTaxRate).coerceIn(0.0, 0.25)
                    onSave(name, email, phone, role, rate, fed, st, member.ficaTaxRate)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AdminLogShiftDialog(
    member: RosterMember,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Long, Boolean) -> Unit
) {
    var startHourStr by remember { mutableStateOf("9") }
    var endHourStr by remember { mutableStateOf("18") }
    var breakMinsStr by remember { mutableStateOf("60") }
    var autoApprove by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Daily Shift • ${member.employeeName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Record today's shift hours (24-hr clock, e.g. 9 to 18 with 60 min break = 8h worked).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHourStr,
                        onValueChange = { startHourStr = it },
                        label = { Text("Clock In Hr (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHourStr,
                        onValueChange = { endHourStr = it },
                        label = { Text("Clock Out Hr (1-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = breakMinsStr,
                    onValueChange = { breakMinsStr = it },
                    label = { Text("Break Duration (minutes, default 60)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autoApprove, onCheckedChange = { autoApprove = it })
                    Text("Approve timesheet & notify immediately", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startH = (startHourStr.toIntOrNull() ?: 9).coerceIn(0, 22)
                    val endH = (endHourStr.toIntOrNull() ?: 18).coerceIn(startH + 1, 23)
                    val brk = (breakMinsStr.toLongOrNull() ?: 60L).coerceIn(0L, 240L)

                    val startCal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, startH)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val endCal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, endH)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSave(startCal.timeInMillis, brk, endCal.timeInMillis, autoApprove)
                }
            ) {
                Text("Save Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
