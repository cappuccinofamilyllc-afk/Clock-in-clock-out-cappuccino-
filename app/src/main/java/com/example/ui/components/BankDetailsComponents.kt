package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccountType
import com.example.data.model.BankDetails
import com.example.data.model.PayoutMethod
import com.example.data.payroll.PayrollCalculator
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakAmberContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageGreen

@Composable
fun EmployeePayoutBankCard(
    bankDetails: BankDetails?,
    onOpenBankEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configured = bankDetails?.isConfigured == true

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        color = if (configured) SageContainer else BreakAmberContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = if (configured) SageGreen else BreakAmber
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Weekly Payout Bank Info",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (configured) {
                                bankDetails?.maskedSummaryLabel.orEmpty()
                            } else {
                                "Submit direct deposit info for Mon–Fri payouts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (configured) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (bankDetails?.verifiedByAdmin == true) SageContainer else BreakAmberContainer
                    ) {
                        Text(
                            text = if (bankDetails?.verifiedByAdmin == true) "Verified" else "Sent to Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bankDetails?.verifiedByAdmin == true) SageGreen else BreakAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (configured && bankDetails != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Method: ${bankDetails.payoutMethodEnum.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (bankDetails.payoutMethodEnum == PayoutMethod.DIRECT_DEPOSIT) {
                            Text(
                                text = "Account Holder: ${bankDetails.accountHolderName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Routing: •••••${bankDetails.routingNumber.takeLast(4)} • Account: ${bankDetails.maskedAccountDisplay}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else if (bankDetails.payoutMethodEnum == PayoutMethod.ZELLE) {
                            Text(
                                text = "Zelle Contact: ${bankDetails.zelleContact}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onOpenBankEditor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("employee_edit_bank_info_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = if (configured) Icons.Rounded.Edit else Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (configured) "Update Bank Payout Info" else "Add Bank Info for Weekly Payouts")
            }
        }
    }
}

@Composable
fun AdminPayoutBankCard(
    employeeName: String,
    employeeEmail: String,
    weeklyNetPayout: Double,
    bankDetails: BankDetails?,
    isMutating: Boolean,
    onEditBankDetails: () -> Unit,
    onToggleVerified: (BankDetails, Boolean) -> Unit,
    onCopyBankDetails: (BankDetails, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var revealNumbers by remember(bankDetails?.id) { mutableStateOf(false) }
    val configured = bankDetails?.isConfigured == true

    Card(
        modifier = modifier.fillMaxWidth(),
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
                        text = employeeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = employeeEmail.ifBlank { "Gmail pending link" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PayrollCalculator.formatCurrency(weeklyNetPayout),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = SageGreen
                    )
                    Text(
                        text = "Mon–Fri Net Payout",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (configured && bankDetails != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bankDetails.payoutMethodEnum.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (bankDetails.verifiedByAdmin) SageContainer else BreakAmberContainer,
                                modifier = Modifier
                                    .clickable(enabled = !isMutating) {
                                        onToggleVerified(bankDetails, !bankDetails.verifiedByAdmin)
                                    }
                                    .testTag("verify_bank_${bankDetails.rosterKey.ifBlank { bankDetails.userId }}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (bankDetails.verifiedByAdmin) SageGreen else BreakAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (bankDetails.verifiedByAdmin) "Verified" else "Tap to Verify",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (bankDetails.verifiedByAdmin) SageGreen else BreakAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (bankDetails.accountHolderName.isNotBlank()) {
                            Text(
                                text = "Name on Account: ${bankDetails.accountHolderName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        when (bankDetails.payoutMethodEnum) {
                            PayoutMethod.DIRECT_DEPOSIT -> {
                                Text(
                                    text = "${bankDetails.bankName} • ${bankDetails.accountTypeEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Routing: ${if (revealNumbers) bankDetails.routingNumber else "•••••${bankDetails.routingNumber.takeLast(4)}"}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Account: ${if (revealNumbers) bankDetails.accountNumber else bankDetails.maskedAccountDisplay}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(
                                        onClick = { revealNumbers = !revealNumbers },
                                        modifier = Modifier.testTag("toggle_reveal_bank_${bankDetails.rosterKey.ifBlank { bankDetails.userId }}")
                                    ) {
                                        Icon(
                                            imageVector = if (revealNumbers) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (revealNumbers) "Hide account numbers" else "Reveal account numbers",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            PayoutMethod.ZELLE -> {
                                Text(
                                    text = "Zelle Contact: ${bankDetails.zelleContact}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            PayoutMethod.CHECK -> {
                                Text(
                                    text = "Payable To: ${bankDetails.accountHolderName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = BreakAmberContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No bank details submitted yet. Employee can submit from their Clock/Pay Stubs screen, or tap Add Bank Info below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BreakAmber,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditBankDetails,
                    enabled = !isMutating,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (configured) "Edit Bank" else "Add Bank Info", maxLines = 1)
                }

                if (configured && bankDetails != null) {
                    FilledTonalButton(
                        onClick = { onCopyBankDetails(bankDetails, weeklyNetPayout) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Payout", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun BankDetailsEditorDialog(
    title: String,
    defaultAccountHolder: String,
    existing: BankDetails?,
    isAdminMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        payoutMethod: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountType: BankAccountType,
        routingNumber: String,
        accountNumber: String,
        zelleContact: String,
        verifiedByAdmin: Boolean
    ) -> Unit
) {
    var payoutMethod by remember(existing) {
        mutableStateOf(existing?.payoutMethodEnum ?: PayoutMethod.DIRECT_DEPOSIT)
    }
    var accountHolder by remember(existing, defaultAccountHolder) {
        mutableStateOf(existing?.accountHolderName?.ifBlank { defaultAccountHolder } ?: defaultAccountHolder)
    }
    var bankName by remember(existing) { mutableStateOf(existing?.bankName.orEmpty()) }
    var accountType by remember(existing) {
        mutableStateOf(existing?.accountTypeEnum ?: BankAccountType.CHECKING)
    }
    var routingNumber by remember(existing) { mutableStateOf(existing?.routingNumber.orEmpty()) }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var confirmAccountNumber by remember(existing) { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var zelleContact by remember(existing) { mutableStateOf(existing?.zelleContact.orEmpty()) }
    var showAccountNumber by remember { mutableStateOf(false) }
    var verifiedByAdmin by remember(existing, isAdminMode) {
        mutableStateOf(existing?.verifiedByAdmin ?: isAdminMode)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Private & protected: visible only to the employee and Manuel Cappuccino (Admin) for weekly Mon–Fri payouts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Payout Method Chips
                Text(
                    text = "Payout Method",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PayoutMethod.entries.forEach { method ->
                        FilterChip(
                            selected = payoutMethod == method,
                            onClick = {
                                payoutMethod = method
                                validationError = null
                            },
                            label = {
                                Text(
                                    text = when (method) {
                                        PayoutMethod.DIRECT_DEPOSIT -> "Direct Dep."
                                        PayoutMethod.ZELLE -> "Zelle"
                                        PayoutMethod.CHECK -> "Check"
                                    },
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = accountHolder,
                    onValueChange = { accountHolder = it.take(100) },
                    label = { Text("Account Holder / Payee Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bank_holder_name_input")
                )

                if (payoutMethod == PayoutMethod.DIRECT_DEPOSIT) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it.take(100) },
                        label = { Text("Bank Name *") },
                        placeholder = { Text("e.g. Chase, Bank of America, Wells Fargo") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BankAccountType.entries.forEach { type ->
                            FilterChip(
                                selected = accountType == type,
                                onClick = { accountType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = routingNumber,
                        onValueChange = { input ->
                            routingNumber = input.filter { it.isDigit() }.take(9)
                            validationError = null
                        },
                        label = { Text("9-Digit Routing Number *") },
                        supportingText = { Text("${routingNumber.length}/9 digits") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_routing_input")
                    )

                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { input ->
                            accountNumber = input.filter { it.isDigit() }.take(17)
                            validationError = null
                        },
                        label = { Text("Bank Account Number *") },
                        visualTransformation = if (showAccountNumber) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showAccountNumber = !showAccountNumber }) {
                                Icon(
                                    imageVector = if (showAccountNumber) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showAccountNumber) "Hide account number" else "Show account number"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_account_input")
                    )

                    OutlinedTextField(
                        value = confirmAccountNumber,
                        onValueChange = { input ->
                            confirmAccountNumber = input.filter { it.isDigit() }.take(17)
                            validationError = null
                        },
                        label = { Text("Confirm Account Number *") },
                        visualTransformation = if (showAccountNumber) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_confirm_account_input")
                    )
                }

                if (payoutMethod == PayoutMethod.ZELLE) {
                    OutlinedTextField(
                        value = zelleContact,
                        onValueChange = {
                            zelleContact = it.take(120)
                            validationError = null
                        },
                        label = { Text("Zelle Email or Phone Number *") },
                        placeholder = { Text("name@gmail.com or (555) 123-4567") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_zelle_input")
                    )
                }

                if (isAdminMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { verifiedByAdmin = !verifiedByAdmin }
                    ) {
                        Checkbox(
                            checked = verifiedByAdmin,
                            onCheckedChange = { verifiedByAdmin = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Verified by Manuel Cappuccino for weekly payout import",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = when (payoutMethod) {
                        PayoutMethod.DIRECT_DEPOSIT -> when {
                            accountHolder.trim().isEmpty() -> "Enter the account holder's full name."
                            bankName.trim().isEmpty() -> "Enter the bank name."
                            routingNumber.length != 9 -> "Routing number must be exactly 9 digits."
                            accountNumber.length !in 4..17 -> "Account number must be 4–17 digits."
                            accountNumber != confirmAccountNumber -> "Account numbers do not match."
                            else -> null
                        }
                        PayoutMethod.ZELLE -> when {
                            zelleContact.trim().isEmpty() -> "Enter a Zelle email or phone number."
                            else -> null
                        }
                        PayoutMethod.CHECK -> when {
                            accountHolder.trim().isEmpty() -> "Enter the payee name for paper checks."
                            else -> null
                        }
                    }
                    if (err != null) {
                        validationError = err
                    } else {
                        onSave(
                            payoutMethod,
                            accountHolder.trim(),
                            bankName.trim(),
                            accountType,
                            routingNumber,
                            accountNumber,
                            zelleContact.trim(),
                            if (isAdminMode) verifiedByAdmin else false
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SageGreen, contentColor = Color.White),
                modifier = Modifier.testTag("save_bank_details_button")
            ) {
                Text("Save Bank Info")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
