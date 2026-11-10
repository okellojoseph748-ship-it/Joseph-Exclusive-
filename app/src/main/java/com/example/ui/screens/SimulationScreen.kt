package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.engine.simulation.SimulationEngine
import com.example.ui.BingwaViewModel
import com.example.ui.components.SimulatedBadge
import com.example.ui.theme.*

@Composable
fun SimulationScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val isProcessing by viewModel.isProcessingPipeline.collectAsStateWithLifecycle()
    val pipelineProgress by viewModel.pipelineProgress.collectAsStateWithLifecycle()

    var customPhone by remember { mutableStateOf("0712345678") }
    var customName by remember { mutableStateOf("JOHN KAMAU") }
    var customAmount by remember { mutableStateOf("50") }
    var isPaybill by remember { mutableStateOf(false) }
    var accountRef by remember { mutableStateOf("DATA") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        // Banner Explaining Simulation Mode
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GoldenAccent.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(GoldenAccent.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = GoldenAccentDark)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Interactive Simulation Lab",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = GoldenAccentDark
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SimulatedBadge()
                        }
                        Text(
                            text = "Test the complete 9-step M-Pesa to USSD pipeline safely without spending real money or sending actual SMS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live Pipeline Visualizer Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Automation Pipeline Monitor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (isProcessing) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Processing...", fontSize = 11.sp, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = if (pipelineProgress != null) "Last Execution Finished" else "Idle - Ready to Test",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (pipelineProgress != null) {
                        val progress = pipelineProgress!!
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (progress.isFailed) Color(0xFFFEE2E2) else Color(0xFFDCFCE7)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (progress.isFailed) Icons.Default.Cancel else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (progress.isFailed) StatusFailed else StatusSuccess
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Step ${progress.step}/9: ${progress.stepTitle}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (progress.isFailed) StatusFailed else StatusSuccess
                                    )
                                    Text(
                                        text = progress.description,
                                        fontSize = 12.sp,
                                        color = if (progress.isFailed) Color(0xFF7F1D1D) else Color(0xFF14532D)
                                    )
                                }
                            }
                        }
                    } else {
                        // Empty state steps explanation
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("1. Payment Received (M-Pesa SMS format detection)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("2. Validation & Duplicate Receipt Check", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("3. Bundle Offer Matching", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("4. Customer Identification & Auto-Registration", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("5. Transaction Queue Created", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("6. USSD Delivery Route Executed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("7. Carrier Response Verified", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("8. Outcome Saved to Ledger", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("9. Confirmation SMS Dispatched to Customer", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Quick Test Presets
        item {
            Text(
                text = "One-Tap Test Presets",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.runPresetSimulation("SAF_50_TILL") },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("simulate_saf_50_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Safaricom Ksh 50", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("750MB 24Hrs Till", fontSize = 10.sp)
                        }
                    }

                    Button(
                        onClick = { viewModel.runPresetSimulation("SAF_100_PAYBILL") },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimaryDark),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("simulate_saf_100_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PayBill Ksh 100", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("1.5GB (Acc: DATA)", fontSize = 10.sp)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.runPresetSimulation("AIRTEL_50") },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("simulate_airtel_50_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Airtel Ksh 50", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("1GB 24Hrs (SIM 2)", fontSize = 10.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.runPresetSimulation("AMBIGUOUS_100") },
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("simulate_ambiguous_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Test Ambiguous", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Ksh 100 No Account", fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // Custom Payment Builder
        item {
            Text(
                text = "Custom M-Pesa Payment Generator",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = customPhone,
                        onValueChange = { customPhone = it },
                        label = { Text("Customer Phone") },
                        placeholder = { Text("e.g. 0712345678") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_sim_phone_input")
                    )

                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_sim_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customAmount,
                            onValueChange = { customAmount = it },
                            label = { Text("Amount (Ksh)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_sim_amount_input")
                        )

                        // Channel Toggle
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Channel", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(
                                    selected = !isPaybill,
                                    onClick = { isPaybill = false },
                                    label = { Text("Till", fontSize = 11.sp) }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                FilterChip(
                                    selected = isPaybill,
                                    onClick = { isPaybill = true },
                                    label = { Text("PayBill", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    if (isPaybill) {
                        OutlinedTextField(
                            value = accountRef,
                            onValueChange = { accountRef = it },
                            label = { Text("Account Reference") },
                            placeholder = { Text("e.g. DATA, BINGWA") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            val amt = customAmount.toDoubleOrNull() ?: 50.0
                            val mockPayment = if (isPaybill) {
                                SimulationEngine.createMockPaybillPayment(
                                    amount = amt,
                                    phone = customPhone,
                                    name = customName,
                                    accountReference = accountRef
                                )
                            } else {
                                SimulationEngine.createMockTillPayment(
                                    amount = amt,
                                    phone = customPhone,
                                    name = customName
                                )
                            }
                            viewModel.runSimulationPayment(mockPayment)
                        },
                        enabled = !isProcessing && customPhone.isNotBlank() && customAmount.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("execute_custom_simulation_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simulate Payment & Run Pipeline", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Clean Up Test Data
        item {
            OutlinedButton(
                onClick = { viewModel.clearSimulatedData() },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusFailed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_simulated_data_button")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear All Simulated Test Records", fontWeight = FontWeight.Bold)
            }
        }
    }
}
