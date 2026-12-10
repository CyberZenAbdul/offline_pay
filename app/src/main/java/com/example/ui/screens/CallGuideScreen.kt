package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSetupPrefs
import com.example.platform.LiveCallState
import com.example.ui.components.CopyableValueChip
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusFailedBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.viewmodel.CallGuideUiState
import java.util.Locale

private data class IvrGuideStep(
    val title: String,
    val instruction: String,
    val promptValue: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallGuideScreen(
    transaction: TransactionEntity?,
    prefs: UserSetupPrefs,
    callGuideState: CallGuideUiState,
    onStartObservingCall: () -> Unit,
    onStopObservingCall: () -> Unit,
    onToggleStep: (Int) -> Unit,
    onRedial: (TransactionEntity) -> Unit,
    onScanSmsInbox: () -> Unit,
    onMarkManualResult: (Long, Boolean) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(transaction?.id) {
        onStartObservingCall()
    }

    DisposableEffect(Unit) {
        onDispose {
            // Keep notification active while pending, stop listener when leaving screen
        }
    }

    val isConfirmed = transaction?.status == PaymentStatus.CONFIRMED.name
    val isFailed = transaction?.status == PaymentStatus.FAILED.name

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("UPI 123Pay Call Guide", fontWeight = FontWeight.Bold) },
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
        if (transaction == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading payment guide...")
            }
            return@Scaffold
        }

        val targetDigits = transaction.payeePhone ?: transaction.payeeAddress
        val elapsedFormatted = String.format(
            Locale.getDefault(),
            "%02d:%02d",
            callGuideState.elapsedSeconds / 60,
            callGuideState.elapsedSeconds % 60
        )

        val steps = listOf(
            IvrGuideStep(
                title = "Select Language",
                instruction = "Press 1 or say ${prefs.preferredLanguage} when IVR greets you",
                promptValue = prefs.preferredLanguage
            ),
            IvrGuideStep(
                title = "Choose Money Transfer",
                instruction = "Press 1 (or say \"Money Transfer\") in the main menu",
                promptValue = "Press 1"
            ),
            IvrGuideStep(
                title = "Enter Recipient Details",
                instruction = "Speak or key in the recipient mobile number / UPI ID",
                promptValue = targetDigits
            ),
            IvrGuideStep(
                title = "Confirm Amount",
                instruction = "Enter or speak the exact rupee amount to pay",
                promptValue = "₹${transaction.amountInr}"
            ),
            IvrGuideStep(
                title = "Enter UPI PIN",
                instruction = "Key in your 4 or 6-digit UPI PIN to authorize payment",
                promptValue = "UPI PIN"
            )
        )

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
                // Live Call & SMS Status Banner
                item {
                    val (bg, fg, label, icon) = when {
                        isConfirmed -> Quad4(StatusConfirmedBg, StatusConfirmed, "Payment Confirmed via Bank SMS!", Icons.Filled.CheckCircle)
                        isFailed -> Quad4(StatusFailedBg, StatusFailed, "Payment Failed", Icons.Filled.Error)
                        callGuideState.liveCallState == LiveCallState.ACTIVE_CALL -> Quad4(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary,
                            "123Pay Call Active • $elapsedFormatted",
                            Icons.Filled.PhoneInTalk
                        )
                        callGuideState.liveCallState == LiveCallState.ENDED -> Quad4(
                            StatusPendingBg,
                            StatusPending,
                            "Call Ended • Listening for Bank Confirmation SMS...",
                            Icons.Filled.Sms
                        )
                        else -> Quad4(
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.secondary,
                            "123Pay Call Ready • Dialed ${transaction.ivrOrUssdTarget}",
                            Icons.Filled.Call
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = bg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_status_banner")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(icon, contentDescription = null, tint = fg)
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = fg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                PaymentStatusBadge(status = transaction.status)
                            }

                            if (!isConfirmed && !isFailed) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Put your call on speakerphone and return here to read numbers & check off each step.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else if (isConfirmed) {
                                transaction.utrNumber?.let { utr ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "UTR / Ref: $utr",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = StatusConfirmed
                                    )
                                }
                                transaction.smsBody?.let { body ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // High-Contrast Reference Card (Always visible while call is happening)
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "KEEP HANDY DURING CALL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = transaction.payeeName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${transaction.bankName} • ${transaction.simLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "₹${transaction.amountInr}",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CopyableValueChip(
                                    label = "Recipient",
                                    value = targetDigits,
                                    modifier = Modifier.weight(1.3f)
                                )
                                CopyableValueChip(
                                    label = "123Pay Line",
                                    value = transaction.ivrOrUssdTarget,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Interactive Step-by-Step IVR Checklist
                if (!isConfirmed && !isFailed) {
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
                                    text = "Live 123Pay Voice Guide (Tap steps as you go)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                steps.forEachIndexed { index, step ->
                                    val completed = callGuideState.completedSteps.contains(index)
                                    val isCurrent = callGuideState.activeStepIndex == index && !completed

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { onToggleStep(index) }
                                            .testTag("call_guide_step_$index"),
                                        shape = MaterialTheme.shapes.small,
                                        color = when {
                                            completed -> StatusConfirmedBg.copy(alpha = 0.65f)
                                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                        border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            completed -> StatusConfirmed
                                                            isCurrent -> MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.outline
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (completed) {
                                                    Icon(
                                                        Icons.Filled.Check,
                                                        contentDescription = "Done",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${index + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = step.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.surface
                                                    ) {
                                                        Text(
                                                            text = step.promptValue,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFamily = JetBrainsMonoFamily,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = step.instruction,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Call & SMS Reconciliation Actions
                    item {
                        if (!callGuideState.smsScanNotice.isNullOrBlank()) {
                            Text(
                                text = callGuideState.smsScanNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onRedial(transaction) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Redial 123Pay")
                            }
                            OutlinedButton(
                                onClick = onScanSmsInbox,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("call_guide_scan_sms_button")
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check Bank SMS")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onMarkManualResult(transaction.id, true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Payment Succeeded")
                            }
                            OutlinedButton(
                                onClick = { onMarkManualResult(transaction.id, false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusFailed)
                            ) {
                                Text("Failed")
                            }
                        }
                    }
                } else {
                    item {
                        Button(
                            onClick = {
                                onStopObservingCall()
                                onDone()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("Done • Return Home", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

private data class Quad4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
