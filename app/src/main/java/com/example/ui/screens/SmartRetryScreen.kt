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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TransactionStatus
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SmartRetryScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()

    var smartRetryEnabled by remember { mutableStateOf(true) }
    var useBackoff by remember { mutableStateOf(true) }
    var maxRetries by remember { mutableStateOf(3) }
    var retryIntervalMinutes by remember { mutableStateOf(2) }

    LaunchedEffect(settings) {
        settings.find { it.key == "SMART_RETRY_ENABLED" }?.let { smartRetryEnabled = it.value.toBooleanStrictOrNull() ?: true }
        settings.find { it.key == "SMART_RETRY_BACKOFF" }?.let { useBackoff = it.value.toBooleanStrictOrNull() ?: true }
        settings.find { it.key == "SMART_RETRY_MAX" }?.let { maxRetries = it.value.toIntOrNull() ?: 3 }
        settings.find { it.key == "SMART_RETRY_INTERVAL" }?.let { retryIntervalMinutes = it.value.toIntOrNull() ?: 2 }
    }

    val failedTransactions = remember(allTransactions) {
        allTransactions.filter { it.status == TransactionStatus.FAILED || it.status == TransactionStatus.REQUIRES_ATTENTION }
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
                text = "Smart Retry Engine",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Automated exponential backoff recovery for transient carrier network and USSD timeout failures.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Engine Status & Stats
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (smartRetryEnabled) EmeraldPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (smartRetryEnabled) "Smart Retry Engine ACTIVE" else "Smart Retry PAUSED",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (smartRetryEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (smartRetryEnabled) "Auto-recovering failed bundle dispatches" else "Manual retry only",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = smartRetryEnabled,
                            onCheckedChange = {
                                smartRetryEnabled = it
                                viewModel.updateSetting("SMART_RETRY_ENABLED", it.toString())
                                viewModel.updateSetting("AUTO_RETRY_ENABLED", it.toString())
                            },
                            modifier = Modifier.testTag("smart_retry_master_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${failedTransactions.size}", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = StatusFailed)
                            Text("Queue Pending", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$maxRetries Max", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = GoldenAccentDark)
                            Text("Max Attempts", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${retryIntervalMinutes}m Base", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = EmeraldPrimary)
                            Text("Interval", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Retry Rules & Parameters
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Retry Strategy Parameters", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    // Exponential Backoff Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exponential Backoff", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Interval doubles after each failure (e.g. 2m -> 4m -> 8m) to avoid carrier spam.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = useBackoff,
                            onCheckedChange = {
                                useBackoff = it
                                viewModel.updateSetting("SMART_RETRY_BACKOFF", it.toString())
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Max Attempts Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Maximum Consecutive Attempts: $maxRetries", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3, 5).forEach { count ->
                                FilterChip(
                                    selected = maxRetries == count,
                                    onClick = {
                                        maxRetries = count
                                        viewModel.updateSetting("SMART_RETRY_MAX", count.toString())
                                        viewModel.updateSetting("MAX_RETRY_ATTEMPTS", count.toString())
                                    },
                                    label = { Text("$count Attempts") }
                                )
                            }
                        }
                    }

                    // Base Interval Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Base Initial Delay: $retryIntervalMinutes minutes", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 5, 10).forEach { mins ->
                                FilterChip(
                                    selected = retryIntervalMinutes == mins,
                                    onClick = {
                                        retryIntervalMinutes = mins
                                        viewModel.updateSetting("SMART_RETRY_INTERVAL", mins.toString())
                                        viewModel.updateSetting("RETRY_INTERVAL_MINUTES", mins.toString())
                                    },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Retry Queue Header & Action
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Failed Transactions Queue (${failedTransactions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (failedTransactions.isNotEmpty()) {
                    Button(
                        onClick = {
                            viewModel.retryAllEligibleTransactions()
                            Toast.makeText(context, "Executing retry for all queued transactions...", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("retry_all_queue_button")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry All Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (failedTransactions.isEmpty()) {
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
                            Text("All transactions delivered cleanly!", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("No pending or failed deliveries in retry queue.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            items(failedTransactions, key = { it.id }) { tx ->
                val timeStr = remember(tx.timestamp) {
                    val sdf = SimpleDateFormat("dd/MM h:mm a", Locale.getDefault())
                    sdf.format(Date(tx.timestamp))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tx.mpesaReceipt, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = StatusFailed.copy(alpha = 0.15f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "Ksh ${tx.amount.toInt()}",
                                        color = StatusFailed,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${tx.customerPhone} (${tx.customerName.ifBlank { "Customer" }}) • $timeStr",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (tx.statusMessage.isNotBlank()) {
                                Text(
                                    text = tx.statusMessage,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.retryTransaction(tx)
                                Toast.makeText(context, "Retrying ${tx.mpesaReceipt}...", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("retry_item_${tx.mpesaReceipt.lowercase()}")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
