package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MpesaTransaction
import com.example.data.model.TransactionStatus
import com.example.ui.BingwaViewModel
import com.example.ui.components.NetworkBadge
import com.example.ui.components.SimulatedBadge
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DashboardScreen(
    viewModel: BingwaViewModel,
    onNavigateToSimulation: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToOffers: () -> Unit,
    onNavigateToQuickDial: () -> Unit,
    onSelectTransaction: (MpesaTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val pendingQueue by viewModel.pendingQueue.collectAsStateWithLifecycle()

    val recentTransactions = remember(transactions) {
        transactions.take(6)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        // Mode & Automation Status Banner
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (dashboardState.isAutomationEnabled)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (dashboardState.isAutomationEnabled) StatusSuccess else StatusPaused
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (dashboardState.isAutomationEnabled) "AUTOMATION ACTIVE" else "AUTOMATION PAUSED",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dashboardState.isAutomationEnabled)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (dashboardState.isAutomationEnabled)
                                    "Listening for M-Pesa SMS and automatically distributing bundles."
                                else
                                    "Automated USSD delivery is paused. Incoming payments will queue as paused.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Switch(
                            checked = dashboardState.isAutomationEnabled,
                            onCheckedChange = { viewModel.toggleAutomation(it) },
                            modifier = Modifier.testTag("automation_toggle_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    )

                    // Simulation vs Live Mode Selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (dashboardState.isSimulationMode) Icons.Default.Science else Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (dashboardState.isSimulationMode) GoldenAccentDark else EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (dashboardState.isSimulationMode) "SIMULATION MODE (Safe Testing)" else "LIVE MODE (Real USSD)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dashboardState.isSimulationMode) GoldenAccentDark else EmeraldPrimary
                            )
                        }
                        Button(
                            onClick = { viewModel.toggleSimulationMode(!dashboardState.isSimulationMode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (dashboardState.isSimulationMode) GoldenAccent else EmeraldPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("toggle_mode_button")
                        ) {
                            Text(
                                text = if (dashboardState.isSimulationMode) "Switch to Live" else "Switch to Test",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Hardware Dual-SIM Configuration Status
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Sms, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            val readingLabel = when (dashboardState.mpesaReadingSim) {
                                "SIM_1" -> "SIM 1 Only"
                                "SIM_2" -> "SIM 2 Only"
                                else -> "Both SIMs (1 & 2)"
                            }
                            Text("M-Pesa SMS Reader", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(readingLabel, fontSize = 11.sp, color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    VerticalDivider(modifier = Modifier.height(30.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(GoldenAccentDark.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Dialpad, contentDescription = null, tint = GoldenAccentDark, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            val execLabel = when (dashboardState.ussdExecutionSim) {
                                "SIM_2" -> "SIM 2 Slot"
                                "BOTH" -> "Both / Either SIM"
                                else -> "SIM 1 Slot"
                            }
                            Text("USSD Dial Execution", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(execLabel, fontSize = 11.sp, color = GoldenAccentDark, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Metrics & Collections Grid
        item {
            Text(
                text = "Today's Merchant Overview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "M-Pesa Collections",
                    value = "Ksh ${String.format(Locale.US, "%,.0f", dashboardState.todayCollections)}",
                    subtitle = "${dashboardState.todayTransactions} payments today",
                    icon = Icons.Default.Payments,
                    iconTint = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Bundles Delivered",
                    value = "${dashboardState.totalBundlesDelivered}",
                    subtitle = "${dashboardState.todaySuccessful} successful",
                    icon = Icons.Default.OfflineBolt,
                    iconTint = GoldenAccentDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Failed / Attention",
                    value = "${dashboardState.todayFailed}",
                    subtitle = "${dashboardState.activePending} in active queue",
                    icon = Icons.Default.Warning,
                    iconTint = if (dashboardState.todayFailed > 0) StatusFailed else StatusSuccess,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Est. Commission",
                    value = "Ksh ${String.format(Locale.US, "%,.0f", dashboardState.estimatedCommission)}",
                    subtitle = "Profit earned today",
                    icon = Icons.Default.TrendingUp,
                    iconTint = EmeraldPrimaryDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Attention Alert (if pending or requiring manual review)
        if (pendingQueue.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = GoldenAccentDark)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pendingQueue.size} Transactions in Queue",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF78350F)
                            )
                            Text(
                                text = "Tap to review pending transactions or assign bundle offers.",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E)
                            )
                        }
                        TextButton(onClick = onNavigateToTransactions) {
                            Text("Review", fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                        }
                    }
                }
            }
        }

        // Quick Actions
        item {
            Text(
                text = "Quick Merchant Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateToSimulation,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_simulate")
                ) {
                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Lab", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onNavigateToQuickDial,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_dial")
                ) {
                    Icon(Icons.Default.Dialpad, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Quick Dial", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onNavigateToOffers,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_offers")
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Offer", fontSize = 12.sp)
                }
            }
        }

        // Latest Transactions Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onNavigateToTransactions,
                    modifier = Modifier.testTag("view_all_transactions_button")
                ) {
                    Text("View All (${transactions.size})", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Transactions Yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "When customers pay via M-Pesa Till or PayBill, transactions will appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Button(
                            onClick = onNavigateToSimulation,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simulate First Payment", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(recentTransactions, key = { it.id }) { tx ->
                TransactionCardItem(
                    transaction = tx,
                    onClick = { onSelectTransaction(tx) }
                )
            }
        }
    }
}

@Composable
fun TransactionCardItem(
    transaction: MpesaTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateStr = remember(transaction.timestamp) {
        val sdf = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault())
        sdf.format(Date(transaction.timestamp))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                StatusBadge(status = transaction.status)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = if (transaction.customerName.isNotBlank())
                            "${transaction.customerName} • ${transaction.customerPhone}"
                        else
                            transaction.customerPhone,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = transaction.matchedOfferName ?: "Package Ksh ${transaction.amount.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Ksh ${transaction.amount.toInt()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dateStr,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = transaction.selectedSim,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
