package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*

@Composable
fun UssdSettingsScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()

    var inputDelayMs by remember { mutableStateOf("1000") }
    var timeoutSeconds by remember { mutableStateOf("15") }
    var retryAction by remember { mutableStateOf("EXPONENTIAL_BACKOFF") }
    var maxConsecutiveFailures by remember { mutableStateOf("3") }
    var mpesaReadingSim by remember { mutableStateOf("BOTH") }      // SIM_1, SIM_2, BOTH
    var ussdExecutionSim by remember { mutableStateOf("SIM_1") }    // SIM_1, SIM_2, BOTH
    var testSimSlot by remember { mutableStateOf(0) }               // 0: SIM 1, 1: SIM 2

    // Test dial state
    var testCode by remember { mutableStateOf("*544#") }
    val isDialing by viewModel.isDialing.collectAsStateWithLifecycle()
    val dialResponse by viewModel.quickDialResponse.collectAsStateWithLifecycle()

    LaunchedEffect(settings) {
        settings.find { it.key == "USSD_INPUT_DELAY_MS" }?.let { inputDelayMs = it.value }
        settings.find { it.key == "USSD_TIMEOUT_SECONDS" }?.let { timeoutSeconds = it.value }
        settings.find { it.key == "USSD_RETRY_ACTION" }?.let { retryAction = it.value }
        settings.find { it.key == "USSD_MAX_CONSECUTIVE_ATTEMPTS" }?.let { maxConsecutiveFailures = it.value }
        settings.find { it.key == "MPESA_SMS_READING_SIM" }?.let { mpesaReadingSim = it.value }
        settings.find { it.key == "USSD_EXECUTION_SIM" }?.let { ussdExecutionSim = it.value }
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
                text = "USSD Telephony & Timing Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tune step input delays, session timeouts, dual-SIM routing, and Accessibility navigation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Accessibility Service Status
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary.copy(alpha = 0.1f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("BINGWA Accessibility Helper", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(
                            text = "Enables automated reading and submission of carrier multi-step dialogs (*456#, *180#).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Open Settings > Accessibility", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Configure", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Timing & Latency Configuration
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Session Timing & Delays", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    // Input Delay
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Interactive Step Input Delay: ${inputDelayMs}ms", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Pause duration between sending consecutive menu keystrokes to ensure carrier registers each response.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("500", "800", "1000", "1500", "2000").forEach { delay ->
                                FilterChip(
                                    selected = inputDelayMs == delay,
                                    onClick = {
                                        inputDelayMs = delay
                                        viewModel.updateSetting("USSD_INPUT_DELAY_MS", delay)
                                    },
                                    label = { Text("${delay}ms") }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // USSD Timeout
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("USSD Session Timeout: ${timeoutSeconds}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Maximum duration to wait for carrier response before aborting session.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("10", "15", "25", "35").forEach { sec ->
                                FilterChip(
                                    selected = timeoutSeconds == sec,
                                    onClick = {
                                        timeoutSeconds = sec
                                        viewModel.updateSetting("USSD_TIMEOUT_SECONDS", sec)
                                    },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Retry Action on Timeout
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Action on USSD Timeout / Network Failure", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "EXPONENTIAL_BACKOFF" to "Backoff Retry",
                                "IMMEDIATE_RETRY" to "Immediate",
                                "ALERT_AGENT" to "Alert Agent"
                            ).forEach { (actionKey, label) ->
                                FilterChip(
                                    selected = retryAction == actionKey,
                                    onClick = {
                                        retryAction = actionKey
                                        viewModel.updateSetting("USSD_RETRY_ACTION", actionKey)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Safety Pause Limit
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Auto-Pause Safety Threshold", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Temporarily halt automation after consecutive failures to protect merchant SIM from carrier throttling.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("2", "3", "5").forEach { limit ->
                                FilterChip(
                                    selected = maxConsecutiveFailures == limit,
                                    onClick = {
                                        maxConsecutiveFailures = limit
                                        viewModel.updateSetting("USSD_MAX_CONSECUTIVE_ATTEMPTS", limit)
                                    },
                                    label = { Text("$limit Failures") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hardware Dual-SIM Slot Configuration (Independent of Safaricom/Airtel)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SimCard, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Hardware Dual-SIM Slot Configuration", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Text(
                        text = "Assign hardware SIM slots for SMS detection and USSD execution. This is strictly based on physical SIM card slots (SIM 1 / SIM 2), independent of telecom operator.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. M-Pesa SMS Reading SIM
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("M-Pesa SMS Reading SIM:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = "Which SIM slot receives incoming M-Pesa payment and reversal notification SMS messages.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mpesaReadingSim == "SIM_1",
                                onClick = {
                                    mpesaReadingSim = "SIM_1"
                                    viewModel.updateSetting("MPESA_SMS_READING_SIM", "SIM_1")
                                },
                                label = { Text("SIM 1 Only") }
                            )
                            FilterChip(
                                selected = mpesaReadingSim == "SIM_2",
                                onClick = {
                                    mpesaReadingSim = "SIM_2"
                                    viewModel.updateSetting("MPESA_SMS_READING_SIM", "SIM_2")
                                },
                                label = { Text("SIM 2 Only") }
                            )
                            FilterChip(
                                selected = mpesaReadingSim == "BOTH",
                                onClick = {
                                    mpesaReadingSim = "BOTH"
                                    viewModel.updateSetting("MPESA_SMS_READING_SIM", "BOTH")
                                },
                                label = { Text("Both SIMs") }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // 2. USSD Execution SIM
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("USSD Execution SIM:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = "Which physical SIM card executes outgoing bundle purchase USSD routes (*544#, *180#, *456#).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = ussdExecutionSim == "SIM_1",
                                onClick = {
                                    ussdExecutionSim = "SIM_1"
                                    viewModel.updateSetting("USSD_EXECUTION_SIM", "SIM_1")
                                },
                                label = { Text("SIM 1 (Slot 0)") }
                            )
                            FilterChip(
                                selected = ussdExecutionSim == "SIM_2",
                                onClick = {
                                    ussdExecutionSim = "SIM_2"
                                    viewModel.updateSetting("USSD_EXECUTION_SIM", "SIM_2")
                                },
                                label = { Text("SIM 2 (Slot 1)") }
                            )
                            FilterChip(
                                selected = ussdExecutionSim == "BOTH",
                                onClick = {
                                    ussdExecutionSim = "BOTH"
                                    viewModel.updateSetting("USSD_EXECUTION_SIM", "BOTH")
                                },
                                label = { Text("Both / Either SIM") }
                            )
                        }
                    }
                }
            }
        }

        // Live USSD Test Terminal
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Interactive USSD Timing Test", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Test execute a carrier code to verify input delay, timeout latency, and SIM slot response.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dial Using:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = testSimSlot == 0,
                                onClick = { testSimSlot = 0 },
                                label = { Text("SIM 1") }
                            )
                            FilterChip(
                                selected = testSimSlot == 1,
                                onClick = { testSimSlot = 1 },
                                label = { Text("SIM 2") }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = testCode,
                            onValueChange = { testCode = it },
                            label = { Text("Test USSD Code") },
                            modifier = Modifier.weight(1f).testTag("ussd_test_code_input")
                        )
                        Button(
                            onClick = {
                                viewModel.executeQuickDial(testCode, testSimSlot, isSimulated = true)
                            },
                            enabled = !isDialing && testCode.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(56.dp).testTag("ussd_test_dial_button")
                        ) {
                            if (isDialing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.PhoneForwarded, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Test Dial")
                            }
                        }
                    }

                    if (dialResponse != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dialResponse!!,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
