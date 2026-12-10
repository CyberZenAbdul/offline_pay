package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSetupPrefs
import com.example.domain.UpiUriParser
import com.example.ui.components.CopyableValueChip
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusFailedBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.viewmodel.UssdSessionUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UssdPaymentScreen(
    payeeAddress: String,
    payeeName: String,
    initialAmountInr: String?,
    initialNote: String?,
    isAmountLocked: Boolean,
    prefs: UserSetupPrefs,
    ussdState: UssdSessionUiState,
    activeTransaction: TransactionEntity?,
    onStartUssd: (amount: String, note: String?, preferDialer: Boolean) -> Unit,
    onStepSelected: (Int) -> Unit,
    onScanSmsInbox: () -> Unit,
    onMarkManualResult: (Long, Boolean) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    var amountInput by remember(initialAmountInr) { mutableStateOf(initialAmountInr.orEmpty()) }
    var noteInput by remember(initialNote) { mutableStateOf(initialNote.orEmpty()) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val txStatus = activeTransaction?.status
    val isConfirmed = txStatus == PaymentStatus.CONFIRMED.name
    val isFailed = txStatus == PaymentStatus.FAILED.name

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("*99# USSD Payment", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Payee Summary Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "UPI QR Verified",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (activeTransaction != null) {
                                    PaymentStatusBadge(status = activeTransaction.status)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = payeeName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = payeeAddress,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.SimCard,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${prefs.selectedBankName} • ${prefs.selectedSimLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Amount & Note Input (before or during USSD)
                if (!ussdState.sessionStarted) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (isAmountLocked) "Fixed QR Amount" else "Enter Amount (₹)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = {
                                        if (!isAmountLocked) {
                                            amountInput = it
                                            amountError = null
                                        }
                                    },
                                    readOnly = isAmountLocked,
                                    prefix = {
                                        Text(
                                            "₹ ",
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    placeholder = { Text("0.00") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = amountError != null,
                                    supportingText = amountError?.let { err -> { Text(err) } },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ussd_amount_input")
                                )

                                if (!isAmountLocked) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("50", "100", "200", "500").forEach { preset ->
                                            FilterChip(
                                                selected = amountInput == preset,
                                                onClick = {
                                                    amountInput = preset
                                                    amountError = null
                                                },
                                                label = { Text("₹$preset") }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { noteInput = it },
                                    label = { Text("Note (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Launch *99# CTAs
                    item {
                        Button(
                            onClick = {
                                val normalized = UpiUriParser.normalizeAmount(amountInput)
                                if (normalized == null) {
                                    amountError = "Enter an amount between ₹1 and ₹1,00,000"
                                } else {
                                    onStartUssd(normalized, noteInput.takeIf { it.isNotBlank() }, false)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("launch_ussd_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.Dialpad, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Start *99# USSD Payment",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val normalized = UpiUriParser.normalizeAmount(amountInput)
                                if (normalized == null) {
                                    amountError = "Enter an amount between ₹1 and ₹1,00,000"
                                } else {
                                    onStartUssd(normalized, noteInput.takeIf { it.isNotBlank() }, true)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("Open Phone Dialer (*99#) Directly")
                        }
                    }
                }

                // Live USSD Status + Guided Assistant + SMS Confirmation Tracking
                if (ussdState.sessionStarted || ussdState.isLaunching) {
                    val activeAmount = UpiUriParser.normalizeAmount(amountInput) ?: amountInput

                    // Live Status Banner
                    item {
                        val (bannerBg, bannerFg, headline) = when {
                            isConfirmed -> Triple(StatusConfirmedBg, StatusConfirmed, "Payment Confirmed via Bank SMS!")
                            isFailed -> Triple(StatusFailedBg, StatusFailed, "Payment Failed")
                            ussdState.isLaunching -> Triple(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.primary,
                                "Dialing *99# USSD..."
                            )
                            else -> Triple(
                                StatusPendingBg,
                                StatusPending,
                                "USSD Active • Listening for Bank SMS"
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = bannerBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    when {
                                        ussdState.isLaunching -> CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.5.dp,
                                            color = bannerFg
                                        )
                                        isConfirmed -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = bannerFg)
                                        isFailed -> Icon(Icons.Filled.Error, contentDescription = null, tint = bannerFg)
                                        else -> Icon(Icons.Filled.Sms, contentDescription = null, tint = bannerFg)
                                    }
                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = bannerFg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                val detailMsg = ussdState.carrierResponse
                                    ?: ussdState.errorMessage
                                    ?: ussdState.infoMessage
                                if (!detailMsg.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = detailMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (isConfirmed && activeTransaction != null) {
                                    activeTransaction.utrNumber?.let { utr ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "UTR / Ref: $utr",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMonoFamily
                                            ),
                                            color = StatusConfirmed
                                        )
                                    }
                                    activeTransaction.smsBody?.let { sms ->
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = sms,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Copyable Quick-Paste Chips + Step-by-Step *99# Guide
                    if (!isConfirmed && !isFailed) {
                        item {
                            Text(
                                text = "Quick Copy for *99# Prompts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CopyableValueChip(
                                    label = "UPI ID",
                                    value = payeeAddress,
                                    modifier = Modifier.weight(1.4f)
                                )
                                CopyableValueChip(
                                    label = "Amount",
                                    value = activeAmount,
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                        }

                        item {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "*99# Interactive Menu Steps",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val steps = listOf(
                                        "1" to "Reply 1 for Send Money",
                                        "2" to "Reply 3 for UPI ID (VPA)",
                                        "3" to "Paste UPI ID: $payeeAddress",
                                        "4" to "Enter Amount: $activeAmount",
                                        "5" to "Enter Remark & your UPI PIN to authorize"
                                    )
                                    steps.forEachIndexed { idx, (num, text) ->
                                        val selected = ussdState.currentGuidedStep == idx
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.small)
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                )
                                                .clickable { onStepSelected(idx) }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = num,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onStartUssd(activeAmount, noteInput.takeIf { it.isNotBlank() }, true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Redial *99#")
                                }
                                OutlinedButton(
                                    onClick = onScanSmsInbox,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Check SMS")
                                }
                            }

                            if (activeTransaction != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onMarkManualResult(activeTransaction.id, true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("I Paid Successfully")
                                    }
                                    OutlinedButton(
                                        onClick = { onMarkManualResult(activeTransaction.id, false) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusFailed)
                                    ) {
                                        Text("Failed")
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Button(
                                onClick = onDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Back to Home", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
