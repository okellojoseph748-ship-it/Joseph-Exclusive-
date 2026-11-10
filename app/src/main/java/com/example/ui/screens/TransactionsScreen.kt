package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BundleOffer
import com.example.data.model.MpesaTransaction
import com.example.data.model.TransactionStatus
import com.example.ui.BingwaViewModel
import com.example.ui.components.SimulatedBadge
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: BingwaViewModel,
    selectedTransactionForDetail: MpesaTransaction? = null,
    onClearSelectedTransaction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val offers by viewModel.allOffers.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<TransactionStatus?>(null) }
    var showOnlySimulated by remember { mutableStateOf<Boolean?>(null) }

    var activeDetailTx by remember { mutableStateOf(selectedTransactionForDetail) }
    var showAssignDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTransactionForDetail) {
        if (selectedTransactionForDetail != null) {
            activeDetailTx = selectedTransactionForDetail
        }
    }

    val filteredTransactions = remember(allTransactions, searchQuery, selectedStatusFilter, showOnlySimulated) {
        allTransactions.filter { tx ->
            val matchesQuery = searchQuery.isBlank() ||
                    tx.mpesaReceipt.contains(searchQuery, ignoreCase = true) ||
                    tx.customerPhone.contains(searchQuery, ignoreCase = true) ||
                    tx.customerName.contains(searchQuery, ignoreCase = true)
            val matchesStatus = selectedStatusFilter == null || tx.status == selectedStatusFilter
            val matchesSim = showOnlySimulated == null || tx.isSimulated == showOnlySimulated
            matchesQuery && matchesStatus && matchesSim
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by receipt (TLX...), phone or name") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .testTag("transactions_search_input")
        )

        // Status Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedStatusFilter == null,
                    onClick = { selectedStatusFilter = null },
                    label = { Text("All (${allTransactions.size})") },
                    shape = RoundedCornerShape(8.dp)
                )
            }
            items(TransactionStatus.values()) { status ->
                val count = allTransactions.count { it.status == status }
                FilterChip(
                    selected = selectedStatusFilter == status,
                    onClick = {
                        selectedStatusFilter = if (selectedStatusFilter == status) null else status
                    },
                    label = { Text("${status.name} ($count)") },
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        // Transactions Count Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${filteredTransactions.size} Records Found",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = showOnlySimulated == true,
                    onClick = { showOnlySimulated = if (showOnlySimulated == true) null else true },
                    label = { Text("Simulated Only", fontSize = 11.sp) },
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        // Transactions List
        if (filteredTransactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.FilterListOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No matching transactions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Try adjusting your search query or status filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(filteredTransactions, key = { it.id }) { tx ->
                    TransactionListItem(
                        transaction = tx,
                        onClick = { activeDetailTx = tx }
                    )
                }
            }
        }
    }

    // Transaction Details Sheet
    if (activeDetailTx != null) {
        val tx = activeDetailTx!!
        val dateStr = remember(tx.timestamp) {
            val sdf = SimpleDateFormat("EEE, dd MMM yyyy, h:mm:ss a", Locale.getDefault())
            sdf.format(Date(tx.timestamp))
        }

        ModalBottomSheet(
            onDismissRequest = {
                activeDetailTx = null
                onClearSelectedTransaction()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = tx.mpesaReceipt,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Internal ID: #${tx.id} • $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(status = tx.status)
                }

                if (tx.isSimulated) {
                    SimulatedBadge()
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Customer and Amount Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Customer Phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tx.customerPhone, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        if (tx.customerName.isNotBlank()) {
                            Text(tx.customerName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Amount Received", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Ksh ${tx.amount.toInt()}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = EmeraldPrimary)
                        Text(tx.paymentChannel.name.replace("_", " "), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Package & SIM Info
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Delivery Route Details", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Package: ${tx.matchedOfferName ?: "Manual Assignment Required"}", fontSize = 13.sp)
                        Text("USSD Route: ${tx.ussdExecuted.ifBlank { "Not executed yet" }}", fontSize = 12.sp)
                        Text("Selected Carrier SIM: ${tx.selectedSim}", fontSize = 12.sp)
                        Text("Retries: ${tx.retryCount}/${tx.maxRetries}", fontSize = 12.sp)
                        if (tx.carrierResponse != null) {
                            Text("Carrier Response: ${tx.carrierResponse}", fontWeight = FontWeight.Medium, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                // Raw SMS Card
                if (tx.rawSmsBody.isNotBlank()) {
                    Text("Original M-Pesa SMS Notification", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tx.rawSmsBody,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tx.status != TransactionStatus.SUCCESSFUL) {
                        Button(
                            onClick = {
                                viewModel.retryTransaction(tx)
                                activeDetailTx = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Delivery")
                        }
                    }

                    if (tx.status == TransactionStatus.REQUIRES_ATTENTION || tx.matchedOfferId == null) {
                        Button(
                            onClick = { showAssignDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Assign Bundle")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.markTransactionRefunded(tx)
                            activeDetailTx = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Refund")
                    }
                }
            }
        }
    }

    // Manual Offer Assign Dialog
    if (showAssignDialog && activeDetailTx != null) {
        val tx = activeDetailTx!!
        AlertDialog(
            onDismissRequest = { showAssignDialog = false },
            title = { Text("Assign Bundle Offer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select which bundle to deliver for Ksh ${tx.amount.toInt()} received from ${tx.customerPhone}:", fontSize = 13.sp)
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(offers.filter { it.amount == tx.amount || offers.isNotEmpty() }) { offer ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        viewModel.manuallyAssignOffer(tx, offer)
                                        showAssignDialog = false
                                        activeDetailTx = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(offer.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${offer.network} • ${offer.validity}", fontSize = 11.sp)
                                    }
                                    Text("Ksh ${offer.amount.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAssignDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun TransactionListItem(
    transaction: MpesaTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateStr = remember(transaction.timestamp) {
        val sdf = SimpleDateFormat("dd/MM h:mm a", Locale.getDefault())
        sdf.format(Date(transaction.timestamp))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.mpesaReceipt,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (transaction.isSimulated) {
                        SimulatedBadge()
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${transaction.customerPhone} ${if (transaction.customerName.isNotBlank()) "(${transaction.customerName})" else ""}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = transaction.matchedOfferName ?: "Package for Ksh ${transaction.amount.toInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$dateStr • ${transaction.paymentChannel.name.replace("_", " ")}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Ksh ${transaction.amount.toInt()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                StatusBadge(status = transaction.status)
            }
        }
    }
}
