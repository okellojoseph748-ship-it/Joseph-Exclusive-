package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ReversalRecord
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReversalsScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reversals by viewModel.allReversals.collectAsStateWithLifecycle()
    val totalReversedAmount by viewModel.totalReversedAmount.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, REVERSED, DISPUTED, SETTLED
    var showManualDialog by remember { mutableStateOf(false) }
    var showSimulateDialog by remember { mutableStateOf(false) }

    val filteredList = remember(reversals, selectedFilter) {
        if (selectedFilter == "ALL") reversals
        else reversals.filter { it.status == selectedFilter }
    }

    val deliveredLossCount = remember(reversals) {
        reversals.count { it.bundleDelivered }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        item {
            Text(
                text = "M-Pesa Payment Reversals",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Track reversed payments, monitor bundle delivery loss alerts, and manage customer disputes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total Reversed Volume", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Ksh ${totalReversedAmount.toInt()}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                color = StatusFailed
                            )
                        }

                        Surface(
                            color = if (deliveredLossCount > 0) StatusFailed.copy(alpha = 0.15f) else StatusSuccess.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    if (deliveredLossCount > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (deliveredLossCount > 0) StatusFailed else StatusSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$deliveredLossCount Delivered Loss",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (deliveredLossCount > 0) StatusFailed else StatusSuccess
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showSimulateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).testTag("simulate_reversal_button")
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simulate Reversal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showManualDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).testTag("record_manual_reversal_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Record Reversal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Filters
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "REVERSED", "DISPUTED", "SETTLED").forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        // Reversals List
        if (filteredList.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(24.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No M-Pesa Reversals Recorded", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("All received payments remain settled with no reversals reported.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { item ->
                val timeStr = remember(item.reversalTime) {
                    val sdf = SimpleDateFormat("dd/MM/yy h:mm a", Locale.getDefault())
                    sdf.format(Date(item.reversalTime))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.mpesaReceipt, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (item.isSimulated) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(color = GoldenAccentLight, shape = CircleShape) {
                                        Text("TEST", color = GoldenAccentDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text(
                                "Ksh ${item.amount.toInt()}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = StatusFailed
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.customerPhone} (${item.customerName.ifBlank { "Customer" }})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(timeStr, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Text(
                            text = "Reason: ${item.reason}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.bundleDelivered) {
                                Surface(color = StatusFailed.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        "⚠️ Loss Alert: Bundle Already Sent",
                                        color = StatusFailed,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Surface(color = StatusSuccess.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        "Safe: Bundle Was Not Sent",
                                        color = StatusSuccess,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            // Dispute / Settle Action
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (item.status != "SETTLED") {
                                    TextButton(
                                        onClick = {
                                            viewModel.updateReversal(item.copy(status = "SETTLED"))
                                            Toast.makeText(context, "Marked as Settled", Toast.LENGTH_SHORT).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Mark Settled", fontSize = 11.sp)
                                    }
                                }
                                if (item.status != "DISPUTED") {
                                    TextButton(
                                        onClick = {
                                            viewModel.updateReversal(item.copy(status = "DISPUTED"))
                                            Toast.makeText(context, "Marked as Disputed with Safaricom", Toast.LENGTH_SHORT).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Dispute", fontSize = 11.sp, color = StatusFailed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Manual Reversal Dialog
    if (showManualDialog) {
        var receipt by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("07") }
        var amount by remember { mutableStateOf("50") }
        var reason by remember { mutableStateOf("Customer reversed payment via Safaricom") }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Record Manual Reversal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = receipt,
                        onValueChange = { receipt = it.uppercase() },
                        label = { Text("M-Pesa Receipt Code") },
                        placeholder = { Text("TLX94K28ZQ") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Customer Phone Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Reversed Amount (Ksh)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reversal Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedAmt = amount.toDoubleOrNull() ?: 0.0
                        if (receipt.isNotBlank() && parsedAmt > 0) {
                            viewModel.recordReversal(
                                ReversalRecord(
                                    mpesaReceipt = receipt,
                                    customerPhone = phone,
                                    amount = parsedAmt,
                                    reason = reason,
                                    status = "REVERSED",
                                    bundleDelivered = true,
                                    pointsDeducted = (parsedAmt / 10).toInt()
                                )
                            )
                            showManualDialog = false
                            Toast.makeText(context, "Reversal recorded for $receipt", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Save Reversal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Simulate Reversal Dialog
    if (showSimulateDialog) {
        AlertDialog(
            onDismissRequest = { showSimulateDialog = false },
            title = { Text("Simulate M-Pesa Reversal") },
            text = {
                Text("This will simulate an official Safaricom reversal SMS for a recent transaction: \"Reversal of transaction TLX94K28ZQ completed. Ksh 50.00 debited...\" and test system dispute handling and loyalty points deduction.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.simulateIncomingReversal(
                            receipt = "TLX" + (1000..9999).random() + "REV",
                            amount = 50.0,
                            phone = "0712345678",
                            reason = "Simulated customer M-Pesa reversal claim"
                        )
                        showSimulateDialog = false
                        Toast.makeText(context, "Simulated reversal SMS processed!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent)
                ) {
                    Text("Simulate Reversal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSimulateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
