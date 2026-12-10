package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionEntity
import com.example.ui.components.TransactionDetailBottomSheet
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    CONFIRMED("Confirmed"),
    PENDING("Awaiting SMS"),
    FAILED("Failed")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    transactions: List<TransactionEntity>,
    onScanSmsInbox: () -> Unit,
    onReopenCallGuide: (Long) -> Unit,
    onMarkConfirmed: (Long) -> Unit,
    onMarkFailed: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onBack: () -> Unit
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var selectedTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val filtered = remember(transactions, filter, query) {
        transactions.filter { tx ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.CONFIRMED -> tx.status == PaymentStatus.CONFIRMED.name
                HistoryFilter.PENDING -> tx.status == PaymentStatus.PENDING_SMS.name ||
                    tx.status == PaymentStatus.IN_PROGRESS.name
                HistoryFilter.FAILED -> tx.status == PaymentStatus.FAILED.name
            }
            val matchesQuery = query.isBlank() ||
                tx.payeeName.contains(query, ignoreCase = true) ||
                tx.payeeAddress.contains(query, ignoreCase = true) ||
                (tx.utrNumber?.contains(query, ignoreCase = true) == true) ||
                tx.amountInr.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val totalConfirmed = remember(transactions) {
        transactions
            .filter { it.status == PaymentStatus.CONFIRMED.name }
            .sumOf { it.amountInr.toDoubleOrNull() ?: 0.0 }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Offline Transactions", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = onScanSmsInbox) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scan SMS")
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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Strip
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total Confirmed Offline",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "₹${String.format(Locale.getDefault(), "%.2f", totalConfirmed)}",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "${transactions.size} total",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Search & Filters
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search name, UPI ID, amount, or UTR") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HistoryFilter.entries.forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_history),
                                contentDescription = "No transactions yet",
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(MaterialTheme.shapes.large),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "No matching offline payments",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "All *99# USSD and 123Pay payments plus bank SMS confirmations are saved locally on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionRowCard(
                            transaction = tx,
                            onClick = { selectedTx = tx }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    selectedTx?.let { tx ->
        TransactionDetailBottomSheet(
            transaction = tx,
            onDismiss = { selectedTx = null },
            onMarkConfirmed = { id ->
                onMarkConfirmed(id)
                selectedTx = null
            },
            onMarkFailed = { id ->
                onMarkFailed(id)
                selectedTx = null
            },
            onReopenGuide = { id ->
                selectedTx = null
                onReopenCallGuide(id)
            },
            onScanSms = onScanSmsInbox,
            onDelete = { id ->
                onDeleteTransaction(id)
                selectedTx = null
            }
        )
    }
}
