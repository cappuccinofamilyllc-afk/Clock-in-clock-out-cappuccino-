package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccountType
import com.example.data.model.BankDetails
import com.example.data.model.EmployeeProfile
import com.example.data.model.PayoutMethod
import com.example.data.model.TimeEntry
import com.example.data.payroll.PayStubExporter
import com.example.data.payroll.PayrollCalculator
import com.example.ui.components.BankDetailsEditorDialog
import com.example.ui.components.EmployeePayoutBankCard
import com.example.ui.components.GrossNetTakeHomeChartCard
import com.example.ui.components.WeeklyDailyHoursBarChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SageGreen
import com.example.ui.viewmodel.UiState

@Composable
fun PayStubsScreen(
    profileState: UiState<EmployeeProfile?>,
    entriesState: UiState<List<TimeEntry>>,
    bankDetailsState: UiState<BankDetails?>,
    selectedWeekStart: String,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onToggleAutoExport: (Boolean) -> Unit,
    onSaveOwnBankDetails: (EmployeeProfile, PayoutMethod, String, String, BankAccountType, String, String, String) -> Unit,
    onExportFeedback: (String) -> Unit,
    onPayStubExportedNotification: (String, Double) -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val entries = (entriesState as? UiState.Success)?.data.orEmpty()
    val bankDetails = (bankDetailsState as? UiState.Success)?.data
    var showBankDialog by remember { mutableStateOf(false) }

    val weeklyStub = remember(profile, entries, selectedWeekStart, bankDetails) {
        PayrollCalculator.buildWeeklyPayStub(
            employeeName = profile?.fullName?.ifBlank { "Team Member" } ?: "Team Member",
            employeeEmail = profile?.email ?: "",
            rosterKey = profile?.rosterKey ?: "",
            hourlyRate = profile?.hourlyRate ?: 22.0,
            weekStartDate = selectedWeekStart,
            entries = entries,
            payoutSummaryLabel = if (bankDetails?.isConfigured == true) bankDetails.maskedSummaryLabel else ""
        )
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
            item {
                Column {
                    Text(
                        text = "Weekly Pay Stubs",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Monday – Friday pay cycle statements & weekly payout info",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Week Picker Strip
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPreviousWeek,
                            modifier = Modifier.testTag("previous_week_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous pay week"
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = weeklyStub.weekRangeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = onCurrentWeek,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Jump to Current Week", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(
                            onClick = onNextWeek,
                            modifier = Modifier.testTag("next_week_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next pay week"
                            )
                        }
                    }
                }
            }

            // Weekly Gross / Net / Take-Home Chart
            item {
                GrossNetTakeHomeChartCard(
                    title = "Weekly Earnings & Take-Home",
                    subtitle = "${PayrollCalculator.formatDecimalHours(weeklyStub.totalWorkedMinutes)} • ${weeklyStub.approvedCount}/${weeklyStub.entries.size} shifts approved",
                    grossPay = weeklyStub.totalGrossPay,
                    federalTax = weeklyStub.totalFederalTax,
                    stateTax = weeklyStub.totalStateTax,
                    ficaTax = weeklyStub.totalFicaTax,
                    totalTaxes = weeklyStub.totalTaxes,
                    netTakeHomePay = weeklyStub.totalNetTakeHomePay
                )
            }

            // Daily Mon-Fri Bar Chart
            item {
                WeeklyDailyHoursBarChart(
                    weekStartDate = selectedWeekStart,
                    entries = weeklyStub.entries
                )
            }

            // Employee Weekly Payout Bank Details Card (Sent Privately to Manuel Cappuccino)
            item {
                EmployeePayoutBankCard(
                    bankDetails = bankDetails,
                    onOpenBankEditor = { showBankDialog = true }
                )
            }

            // Automated Weekly Pay Stub Export Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Automated Weekly Pay Stub",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Auto-compiles every Friday (Mon–Fri cycle close)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = profile?.autoExportEnabled ?: true,
                                onCheckedChange = onToggleAutoExport,
                                modifier = Modifier.testTag("auto_export_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    PayStubExporter.exportWeeklyPayStubPdf(context, weeklyStub)
                                        .onSuccess { file ->
                                            PayStubExporter.shareExportedFile(
                                                context = context,
                                                file = file,
                                                mimeType = "application/pdf",
                                                subject = "Cappuccino Family LLC Pay Stub (${weeklyStub.weekRangeLabel})"
                                            )
                                            onPayStubExportedNotification(
                                                weeklyStub.weekRangeLabel,
                                                weeklyStub.totalNetTakeHomePay
                                            )
                                            onExportFeedback("PDF Pay Stub ready to share or save")
                                        }
                                        .onFailure {
                                            onExportFeedback("Unable to generate PDF pay stub: ${it.localizedMessage}")
                                        }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_pdf_paystub_button"),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF Stub", maxLines = 1)
                            }

                            FilledTonalButton(
                                onClick = {
                                    PayStubExporter.exportTeamWeeklyPayrollCsv(
                                        context = context,
                                        weekStartDate = selectedWeekStart,
                                        stubs = listOf(weeklyStub)
                                    ).onSuccess { file ->
                                        PayStubExporter.shareExportedFile(
                                            context = context,
                                            file = file,
                                            mimeType = "text/csv",
                                            subject = "Weekly Timesheet CSV (${weeklyStub.weekRangeLabel})"
                                        )
                                        onExportFeedback("CSV Payroll report ready to share")
                                    }.onFailure {
                                        onExportFeedback("Unable to export CSV: ${it.localizedMessage}")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_csv_paystub_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CSV Export", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Itemized Daily Shifts in Selected Week
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Itemized Shifts This Week",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${weeklyStub.entries.size} shift(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (weeklyStub.entries.isEmpty()) {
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
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No completed shifts for this week",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Clock out of a shift to see it itemized here and included in your PDF/CSV pay stub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(weeklyStub.entries, key = { it.id }) { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ShiftHistoryRowCard(
                            entry = entry,
                            isSelected = false,
                            onClick = {}
                        )
                        if (entry.adminNotes.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = SageGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Admin Note: ${entry.adminNotes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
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
