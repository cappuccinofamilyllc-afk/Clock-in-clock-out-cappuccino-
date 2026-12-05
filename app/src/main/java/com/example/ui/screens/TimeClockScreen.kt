package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.ShiftStatus
import com.example.data.model.TimeEntry
import com.example.data.payroll.PayrollCalculator
import com.example.ui.components.BankDetailsEditorDialog
import com.example.ui.components.BreakCountdownRing
import com.example.ui.components.GrossNetTakeHomeChartCard
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakAmberContainer
import com.example.ui.theme.CremaGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.EspressoMedium
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageGreen
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaRed
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import kotlin.math.max

@Composable
fun TimeClockScreen(
    profileState: UiState<EmployeeProfile?>,
    entriesState: UiState<List<TimeEntry>>,
    bankDetailsState: UiState<BankDetails?>,
    lastClockedOutEntry: TimeEntry?,
    isOnline: Boolean,
    isMutating: Boolean,
    onClockIn: (EmployeeProfile) -> Unit,
    onStartBreak: (TimeEntry) -> Unit,
    onEndBreak: (TimeEntry) -> Unit,
    onClockOut: (TimeEntry, EmployeeProfile, Boolean) -> Unit,
    onUpdateProfileAndPhone: (String, String, String) -> Unit,
    onSaveOwnBankDetails: (EmployeeProfile, PayoutMethod, String, String, BankAccountType, String, String, String) -> Unit,
    onSelectShiftChart: (TimeEntry) -> Unit,
    onSignOut: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showBankDialog by remember { mutableStateOf(false) }
    var showClockOutConfirmDialog by remember { mutableStateOf(false) }
    var applyFullHourBreakOnClockOut by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val entries = (entriesState as? UiState.Success)?.data.orEmpty()
    val bankDetails = (bankDetailsState as? UiState.Success)?.data
    val activeEntry = remember(entries) {
        entries.firstOrNull { it.shiftStatusEnum != ShiftStatus.CLOCKED_OUT }
    }
    val completedEntries = remember(entries) {
        entries.filter { it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT }
    }
    val chartEntry = lastClockedOutEntry ?: completedEntries.firstOrNull()

    val todayStr = remember(nowMillis / 60_000L) { PayrollCalculator.computeWorkDate(nowMillis) }
    val todayWorkedMinutes = remember(completedEntries, todayStr) {
        completedEntries.filter { it.workDate == todayStr }.sumOf { it.workedMinutes }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Employee Identity Header + Phone Number + Offline Resilience Pill
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${CappuccinoRosterDefaults.COMPANY_NAME} • ${CappuccinoRosterDefaults.NEXUS_BRAND_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = profile?.fullName?.ifBlank { "Team Member" } ?: "Loading…",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (profile != null) {
                                Text(
                                    text = "${profile.email} • ${PayrollCalculator.formatCurrency(profile.hourlyRate)}/hr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showProfileDialog = true },
                                modifier = Modifier.testTag("edit_profile_phone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = "Edit employee profile and phone number",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Sign out of Gmail account",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Phone Number Chip + Offline Persistence Status Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable { showProfileDialog = true }
                                .testTag("employee_phone_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = profile?.phoneNumber?.ifBlank { "Add phone number" } ?: "Add phone number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isOnline) SageContainer else BreakAmberContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (isOnline) SageGreen else BreakAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isOnline) "Cloud Synced" else "Offline Cache • Auto-Syncing",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) SageGreen else BreakAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Direct Deposit / Bank Info Quick Pill (Mon–Fri Payouts)
                    val bankConfigured = bankDetails?.isConfigured == true
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (bankConfigured) SageContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .clickable { showBankDialog = true }
                            .testTag("employee_bank_quick_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = if (bankConfigured) SageGreen else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (bankConfigured) {
                                    "Payout: ${bankDetails?.maskedSummaryLabel} • Mon–Fri Cycle"
                                } else {
                                    "Add Bank Info for Weekly Mon–Fri Payouts"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bankConfigured) SageGreen else MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Live Espresso Time Clock Hero Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(EspressoDark, EspressoMedium)
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val status = activeEntry?.shiftStatusEnum ?: ShiftStatus.CLOCKED_OUT
                            val (statusLabel, badgeBg, badgeFg) = when (status) {
                                ShiftStatus.CLOCKED_IN -> Triple("CLOCKED IN", SageContainer, SageGreen)
                                ShiftStatus.ON_BREAK -> Triple("ON 1-HR BREAK", BreakAmberContainer, BreakAmber)
                                ShiftStatus.CLOCKED_OUT -> Triple("OFF DUTY", Color(0xFF4B372B), Color(0xFFF3E2D1))
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = badgeBg
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(badgeFg, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = PayrollCalculator.formatLiveDigitalClock(nowMillis),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                color = Color.White
                            )
                            Text(
                                text = PayrollCalculator.formatFriendlyDate(nowMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE3CDB9)
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            if (activeEntry != null && activeEntry.shiftStatusEnum == ShiftStatus.ON_BREAK) {
                                val elapsedBreakMillis = max(0L, nowMillis - activeEntry.breakStartMillis)
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        BreakCountdownRing(
                                            elapsedBreakMillis = elapsedBreakMillis,
                                            scheduledMinutes = CappuccinoRosterDefaults.SCHEDULED_BREAK_MINUTES
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Break started at ${PayrollCalculator.formatClockTime(activeEntry.breakStartMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            } else if (activeEntry != null) {
                                val rawElapsed = max(0L, nowMillis - activeEntry.clockInMillis)
                                val breakMillis = activeEntry.breakDurationMinutes * 60_000L
                                val netElapsed = max(0L, rawElapsed - breakMillis)
                                val liveWorkedMins = netElapsed / 60_000L
                                val livePay = if (profile != null) {
                                    PayrollCalculator.calculatePayBreakdown(
                                        workedMinutes = liveWorkedMins,
                                        hourlyRate = profile.hourlyRate,
                                        federalTaxRate = profile.federalTaxRate,
                                        stateTaxRate = profile.stateTaxRate,
                                        ficaTaxRate = profile.ficaTaxRate
                                    )
                                } else null

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    LiveStatColumn(
                                        label = "SHIFT ELAPSED",
                                        value = PayrollCalculator.formatLiveElapsed(netElapsed)
                                    )
                                    LiveStatColumn(
                                        label = "1-HR BREAK",
                                        value = "${activeEntry.breakDurationMinutes}m"
                                    )
                                    LiveStatColumn(
                                        label = "EST. TAKE-HOME",
                                        value = PayrollCalculator.formatCurrency(livePay?.netTakeHomePay ?: 0.0)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            // Primary Time Clock Controls
                            if (profile == null) {
                                CircularProgressIndicator(
                                    color = CremaGold,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else if (activeEntry == null) {
                                Button(
                                    onClick = { onClockIn(profile) },
                                    enabled = !isMutating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("clock_in_button"),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SageGreen,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Clock In Now",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (activeEntry.shiftStatusEnum == ShiftStatus.CLOCKED_IN) {
                                        FilledTonalButton(
                                            onClick = { onStartBreak(activeEntry) },
                                            enabled = !isMutating,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .testTag("start_break_button"),
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = BreakAmber,
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("1-Hr Break", maxLines = 1)
                                        }
                                    } else {
                                        Button(
                                            onClick = { onEndBreak(activeEntry) },
                                            enabled = !isMutating,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .testTag("end_break_button"),
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SageGreen,
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Resume Shift", maxLines = 1)
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            applyFullHourBreakOnClockOut = false
                                            showClockOutConfirmDialog = true
                                        },
                                        enabled = !isMutating,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("clock_out_button"),
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TerracottaRed,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Clock Out", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Today's Quick Summary
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryStatTile(
                        title = "Today's Hours",
                        value = PayrollCalculator.formatHoursMinutes(todayWorkedMinutes),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        title = "Completed Shifts",
                        value = "${completedEntries.size}",
                        accent = SageGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Gross, Net & Take-Home Pay Chart (Displayed Automatically After Each Clock Out)
            item {
                AnimatedVisibility(
                    visible = chartEntry != null,
                    enter = fadeIn() + expandVertically()
                ) {
                    chartEntry?.let { entry ->
                        GrossNetTakeHomeChartCard(
                            title = if (lastClockedOutEntry?.id == entry.id) {
                                "Clock-Out Pay Breakdown"
                            } else {
                                "Latest Shift Pay Chart"
                            },
                            subtitle = "${PayrollCalculator.formatShortDayFromWorkDate(entry.workDate)} • ${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} worked (${entry.breakDurationMinutes}m break)",
                            grossPay = entry.grossPay,
                            federalTax = entry.federalTax,
                            stateTax = entry.stateTax,
                            ficaTax = entry.ficaTax,
                            totalTaxes = entry.totalTaxes,
                            netTakeHomePay = entry.netTakeHomePay,
                            modifier = Modifier.testTag("post_clock_out_pay_chart")
                        )
                    }
                }
            }

            // Recent Shifts List
            item {
                Text(
                    text = "Recent Daily Punches",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (entriesState is UiState.Error) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = entriesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else if (completedEntries.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Ready for your first shift",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap Clock In above to track your daily hours, 1-hour break, and instant Gross/Net pay chart — works online or offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(completedEntries.take(8), key = { it.id }) { entry ->
                    ShiftHistoryRowCard(
                        entry = entry,
                        isSelected = chartEntry?.id == entry.id,
                        onClick = { onSelectShiftChart(entry) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Confirm Clock-Out Dialog
    if (showClockOutConfirmDialog && activeEntry != null && profile != null) {
        AlertDialog(
            onDismissRequest = { showClockOutConfirmDialog = false },
            title = { Text("Clock Out & Calculate Pay") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Clocking out submits your shift to Cappuccino Family LLC payroll for approval and generates your Gross, Net & Take-Home pay chart.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (activeEntry.breakDurationMinutes == 0L && activeEntry.shiftStatusEnum != ShiftStatus.ON_BREAK) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { applyFullHourBreakOnClockOut = !applyFullHourBreakOnClockOut }
                        ) {
                            Checkbox(
                                checked = applyFullHourBreakOnClockOut,
                                onCheckedChange = { applyFullHourBreakOnClockOut = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Deduct standard 1-hour unpaid break",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClockOutConfirmDialog = false
                        onClockOut(activeEntry, profile, applyFullHourBreakOnClockOut)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaRed),
                    modifier = Modifier.testTag("confirm_clock_out_button")
                ) {
                    Text("Clock Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClockOutConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Employee Profile & Phone Number Dialog
    if (showProfileDialog && profile != null) {
        var nameInput by remember(profile.id, profile.fullName) { mutableStateOf(profile.fullName) }
        var phoneInput by remember(profile.id, profile.phoneNumber) { mutableStateOf(profile.phoneNumber) }
        var selectedKey by remember(profile.id, profile.rosterKey) { mutableStateOf(profile.rosterKey) }

        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Employee Profile & Phone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(100) },
                        label = { Text("Employee Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it.take(30) },
                        label = { Text("Phone Number (Pick-Up / Drop-Off)") },
                        placeholder = { Text("(555) 123-4567") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                    )
                    Text(
                        text = "Quick-select team roster slot:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CappuccinoRosterDefaults.members.forEach { seed ->
                        val isCurrent = selectedKey == seed.slotKey
                        OutlinedButton(
                            onClick = {
                                selectedKey = seed.slotKey
                                nameInput = seed.employeeName
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(seed.employeeName)
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = SageGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showProfileDialog = false
                        onUpdateProfileAndPhone(nameInput, phoneInput, selectedKey)
                    },
                    modifier = Modifier.testTag("save_profile_phone_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBankDialog && profile != null) {
        BankDetailsEditorDialog(
            title = "Weekly Payout Bank Info",
            defaultAccountHolder = profile.fullName,
            existing = bankDetails,
            isAdminMode = false,
            onDismiss = { showBankDialog = false },
            onSave = { method, holder, bank, acctType, routing, account, zelle, _ ->
                showBankDialog = false
                onSaveOwnBankDetails(profile, method, holder, bank, acctType, routing, account, zelle)
            }
        )
    }
}

@Composable
private fun LiveStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD9C0AC)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = Color.White
        )
    }
}

@Composable
private fun SummaryStatTile(
    title: String,
    value: String,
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
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accent
            )
        }
    }
}

@Composable
fun ShiftHistoryRowCard(
    entry: TimeEntry,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val (badgeBg, badgeFg, badgeText) = when (entry.approvalStatusEnum) {
        ApprovalStatus.APPROVED -> Triple(SageContainer, SageGreen, "Approved")
        ApprovalStatus.PENDING -> Triple(BreakAmberContainer, BreakAmber, "Pending")
        ApprovalStatus.REJECTED -> Triple(TerracottaContainer, TerracottaRed, "Review")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = PayrollCalculator.formatShortDayFromWorkDate(entry.workDate),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(shape = RoundedCornerShape(10.dp), color = badgeBg) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${PayrollCalculator.formatClockTime(entry.clockInMillis)} – ${PayrollCalculator.formatClockTime(entry.clockOutMillis)} • Break ${entry.breakDurationMinutes}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = PayrollCalculator.formatCurrency(entry.netTakeHomePay),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = SageGreen
                )
                Text(
                    text = "${PayrollCalculator.formatHoursMinutes(entry.workedMinutes)} • Gross ${PayrollCalculator.formatCurrency(entry.grossPay)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
