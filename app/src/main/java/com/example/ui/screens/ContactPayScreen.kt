package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSetupPrefs
import com.example.domain.IndianBanks
import com.example.domain.UpiUriParser
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactPayScreen(
    prefs: UserSetupPrefs,
    recentTransactions: List<TransactionEntity>,
    onPlace123PayCall: (
        payeeName: String,
        payeeAddress: String,
        payeePhone: String?,
        amountInr: String,
        note: String?,
        ivrNumber: String
    ) -> Unit,
    onBack: () -> Unit
) {
    var inputMode by remember { mutableIntStateOf(0) } // 0 = Mobile Number, 1 = UPI ID
    var contactName by remember { mutableStateOf("") }
    var targetValue by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var selectedIvr by remember(prefs.preferredIvrNumber) { mutableStateOf(prefs.preferredIvrNumber) }

    var targetError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val recentContacts = remember(recentTransactions) {
        recentTransactions
            .distinctBy { it.payeePhone ?: it.payeeAddress }
            .take(5)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Pay Contact via 123Pay", fontWeight = FontWeight.Bold) },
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
                // Recent Payees Quick-Fill
                if (recentContacts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recent Payees",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentContacts.forEach { tx ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        contactName = tx.payeeName
                                        if (!tx.payeePhone.isNullOrBlank()) {
                                            inputMode = 0
                                            targetValue = tx.payeePhone
                                        } else {
                                            inputMode = 1
                                            targetValue = tx.payeeAddress
                                        }
                                        targetError = null
                                    },
                                    label = { Text(tx.payeeName) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }
                }

                // Recipient Details Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Recipient Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = inputMode == 0,
                                    onClick = {
                                        inputMode = 0
                                        targetError = null
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                                ) {
                                    Text("Mobile Number")
                                }
                                SegmentedButton(
                                    selected = inputMode == 1,
                                    onClick = {
                                        inputMode = 1
                                        targetError = null
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                                ) {
                                    Text("UPI ID (VPA)")
                                }
                            }

                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it },
                                label = { Text("Recipient Name (for your guide & history)") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_name_input")
                            )

                            OutlinedTextField(
                                value = targetValue,
                                onValueChange = {
                                    targetValue = it
                                    targetError = null
                                },
                                label = {
                                    Text(if (inputMode == 0) "10-digit Mobile Number" else "Recipient UPI ID (e.g. name@okaxis)")
                                },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (inputMode == 0) KeyboardType.Phone else KeyboardType.Email
                                ),
                                isError = targetError != null,
                                supportingText = targetError?.let { err -> { Text(err) } },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_target_input")
                            )

                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = {
                                    amountInput = it
                                    amountError = null
                                },
                                label = { Text("Amount (₹)") },
                                prefix = {
                                    Text(
                                        "₹ ",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = amountError != null,
                                supportingText = amountError?.let { err -> { Text(err) } },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_amount_input")
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("100", "250", "500", "1000").forEach { preset ->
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

                // 123Pay Voice Line Selector
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "NPCI UPI 123Pay IVR Number",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IndianBanks.ivrNumbers.forEach { ivr ->
                                val isSelected = selectedIvr == ivr.dialNumber
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { selectedIvr = ivr.dialNumber },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Call,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ivr.displayNumber,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Text(
                                                text = ivr.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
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
                                    text = "Calling via ${prefs.selectedSimLabel} (${prefs.selectedBankName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Launch 123Pay Call CTA
                item {
                    Button(
                        onClick = {
                            val normalizedAmount = UpiUriParser.normalizeAmount(amountInput)
                            if (normalizedAmount == null) {
                                amountError = "Enter an amount between ₹1 and ₹1,00,000"
                            }

                            var validPhone: String? = null
                            var validAddress: String? = null
                            if (inputMode == 0) {
                                validPhone = UpiUriParser.normalizeIndianMobile(targetValue)
                                if (validPhone == null) {
                                    targetError = "Enter a valid 10-digit Indian mobile number"
                                } else {
                                    validAddress = "$validPhone@upi"
                                }
                            } else {
                                if (!UpiUriParser.isValidVpa(targetValue)) {
                                    targetError = "Enter a valid UPI ID (e.g. name@bank)"
                                } else {
                                    validAddress = targetValue.trim()
                                }
                            }

                            if (normalizedAmount != null && validAddress != null) {
                                val resolvedName = contactName.trim().ifBlank {
                                    validPhone ?: validAddress
                                }
                                onPlace123PayCall(
                                    resolvedName,
                                    validAddress,
                                    validPhone,
                                    normalizedAmount,
                                    noteInput.takeIf { it.isNotBlank() },
                                    selectedIvr
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("place_123pay_call_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Place 123Pay Call & Show Guide",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
