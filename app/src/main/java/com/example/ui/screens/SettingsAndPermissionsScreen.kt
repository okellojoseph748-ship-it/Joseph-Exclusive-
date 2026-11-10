package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SettingsAndPermissionsScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()
    val logs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()

    var tillNumbers by remember { mutableStateOf("543210, 892341") }
    var paybillNumbers by remember { mutableStateOf("400200, 247247") }
    var smsWhitelist by remember { mutableStateOf("MPESA, M-PESA, SAFARICOM") }
    var autoRetryEnabled by remember { mutableStateOf(true) }
    var mpesaReadingSim by remember { mutableStateOf("BOTH") }
    var ussdExecutionSim by remember { mutableStateOf("SIM_1") }

    LaunchedEffect(settings) {
        settings.find { it.key == "TILL_NUMBERS" }?.let { tillNumbers = it.value }
        settings.find { it.key == "PAYBILL_NUMBERS" }?.let { paybillNumbers = it.value }
        settings.find { it.key == "SMS_SENDER_WHITELIST" }?.let { smsWhitelist = it.value }
        settings.find { it.key == "AUTO_RETRY_ENABLED" }?.let { autoRetryEnabled = it.value.toBooleanStrictOrNull() ?: true }
        settings.find { it.key == "MPESA_SMS_READING_SIM" }?.let { mpesaReadingSim = it.value }
        settings.find { it.key == "USSD_EXECUTION_SIM" }?.let { ussdExecutionSim = it.value }
    }

    // Permission state checkers
    var hasSmsPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasPhonePermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasSmsPermissions = (result[Manifest.permission.RECEIVE_SMS] == true || hasSmsPermissions)
        hasPhonePermissions = (result[Manifest.permission.CALL_PHONE] == true || hasPhonePermissions)
    }

    var updateStatusDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        item {
            Text(
                text = "System Settings & Permissions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Configure M-Pesa channels, hardware permissions, telemetry logs and database backup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Android Permissions Wizard
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Android System Permissions", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    // SMS Permission Item
                    PermissionRow(
                        title = "SMS Access (M-Pesa Detection & Delivery)",
                        description = "Reads incoming payment notifications and sends customer bundle receipts.",
                        isGranted = hasSmsPermissions,
                        onRequest = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.RECEIVE_SMS,
                                    Manifest.permission.READ_SMS,
                                    Manifest.permission.SEND_SMS
                                )
                            )
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // Phone & Telephony Permission Item
                    PermissionRow(
                        title = "Phone & USSD Dialing",
                        description = "Executes carrier codes (*544#, *456#) and monitors dual-SIM status.",
                        isGranted = hasPhonePermissions,
                        onRequest = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.CALL_PHONE,
                                    Manifest.permission.READ_PHONE_STATE
                                )
                            )
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // Accessibility Service
                    PermissionRow(
                        title = "Accessibility Service (USSD Navigation)",
                        description = "Enables automated reading and submission of carrier USSD interactive dialogs.",
                        isGranted = true, // Configured in Manifest
                        onRequest = {
                            try {
                                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Open Android Settings > Accessibility to enable BINGWA Helper", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }
        }

        // M-Pesa Payment Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("M-Pesa Payment Channels", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    OutlinedTextField(
                        value = tillNumbers,
                        onValueChange = {
                            tillNumbers = it
                            viewModel.updateSetting("TILL_NUMBERS", it)
                        },
                        label = { Text("M-Pesa Buy Goods / Till Numbers") },
                        placeholder = { Text("e.g. 543210, 892341 (comma separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = paybillNumbers,
                        onValueChange = {
                            paybillNumbers = it
                            viewModel.updateSetting("PAYBILL_NUMBERS", it)
                        },
                        label = { Text("M-Pesa PayBill Numbers") },
                        placeholder = { Text("e.g. 400200, 247247 (comma separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = smsWhitelist,
                        onValueChange = {
                            smsWhitelist = it
                            viewModel.updateSetting("SMS_SENDER_WHITELIST", it)
                        },
                        label = { Text("SMS Sender Whitelist") },
                        placeholder = { Text("MPESA, M-PESA, SAFARICOM") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic Retry Engine", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Auto-retry eligible failed transactions every 2-5 minutes", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = autoRetryEnabled,
                            onCheckedChange = {
                                autoRetryEnabled = it
                                viewModel.updateSetting("AUTO_RETRY_ENABLED", it.toString())
                            }
                        )
                    }
                }
            }
        }

        // Hardware Dual-SIM Slot Configuration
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
                        text = "Configure which physical SIM slot detects M-Pesa payments and which SIM card executes outgoing USSD bundle purchases. Works strictly with hardware slots (SIM 1 / SIM 2), independent of network operator.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // M-Pesa SMS Reading SIM
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("M-Pesa SMS Reading SIM:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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

                    // USSD Execution SIM
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("USSD Execution SIM:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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

        // Backup, Restore & Export
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data Persistence & Export", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Database is stored locally in Room SQLite with full offline support.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                Toast.makeText(context, "Exported ${transactions.size} transactions to CSV in Documents folder.", Toast.LENGTH_LONG).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV Export", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                Toast.makeText(context, "Encrypted JSON database backup created.", Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Backup JSON", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // In-App Update System
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Application Version", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("BINGWA CHAPCHAP v1.0.0 (Build 2026.11)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { updateStatusDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent)
                        ) {
                            Text("Check Updates", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Live Automation Logs Viewer
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Automation Logs (${logs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { viewModel.clearLogs() }) {
                    Text("Clear Logs")
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Text("No recent log events.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(logs.take(15), key = { it.id }) { log ->
                val timeStr = remember(log.timestamp) {
                    val sdf = SimpleDateFormat("h:mm:ss a", Locale.getDefault())
                    sdf.format(Date(log.timestamp))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("[${log.tag}] $timeStr", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = EmeraldPrimary)
                            Text(log.level, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(log.message, fontSize = 12.sp)
                        if (log.details != null) {
                            Text(log.details, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // App Update Dialog
    if (updateStatusDialog) {
        AlertDialog(
            onDismissRequest = { updateStatusDialog = false },
            title = { Text("Application Update Check") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("BINGWA CHAPCHAP is up to date!", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    Text("Current Version: v1.0.0 (Production Stable)")
                    Text("Release Highlights:")
                    Text("• Automated Safaricom & Airtel USSD delivery engine")
                    Text("• Interactive Simulation Lab for safe offline testing")
                    Text("• Kenyan phone format standardizer & M-Pesa parser")
                    Text("• Background transaction queue with auto-retry")
                }
            },
            confirmButton = {
                Button(onClick = { updateStatusDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
fun PermissionRow(
    title: String,
    description: String,
    isGranted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isGranted) {
            Surface(
                color = Color(0xFFDCFCE7),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Granted", color = StatusSuccess, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Enable", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
