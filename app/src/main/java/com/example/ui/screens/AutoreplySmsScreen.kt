package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SmsTemplate
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoreplySmsScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val templates by viewModel.allTemplates.collectAsStateWithLifecycle()
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()

    var autoSmsEnabled by remember { mutableStateOf(true) }
    var editingTemplate by remember { mutableStateOf<SmsTemplate?>(null) }
    var testSmsDialog by remember { mutableStateOf(false) }
    var testRecipientPhone by remember { mutableStateOf("0712345678") }
    var testMessagePreview by remember { mutableStateOf("") }

    LaunchedEffect(settings) {
        settings.find { it.key == "AUTOREPLY_SMS_ENABLED" }?.let {
            autoSmsEnabled = it.value.toBooleanStrictOrNull() ?: true
        }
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
                text = "Autoreply SMS Configuration",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Configure instant automated SMS notifications sent to customers upon payment and bundle delivery.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Master Autoreply Switch Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (autoSmsEnabled) EmeraldPrimary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (autoSmsEnabled) "Autoreply SMS Active" else "Autoreply SMS Paused",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (autoSmsEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (autoSmsEnabled)
                                "Customers automatically receive confirmation receipts via SMS."
                            else "No SMS notifications will be dispatched automatically.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSmsEnabled,
                        onCheckedChange = {
                            autoSmsEnabled = it
                            viewModel.updateSetting("AUTOREPLY_SMS_ENABLED", it.toString())
                            viewModel.updateSetting("AUTO_SMS_CONFIRMATION", it.toString())
                        },
                        modifier = Modifier.testTag("autoreply_master_switch")
                    )
                }
            }
        }

        // Notification Templates List
        item {
            Text("Automated SMS Triggers & Templates", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(templates, key = { it.id }) { template ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when (template.type) {
                                    "SUCCESSFUL_DELIVERY" -> Icons.Default.CheckCircle
                                    "FAILED_TRANSACTION" -> Icons.Default.Warning
                                    "PENDING_MANUAL" -> Icons.Default.HourglassTop
                                    else -> Icons.Default.Campaign
                                },
                                contentDescription = null,
                                tint = if (template.type == "SUCCESSFUL_DELIVERY") StatusSuccess else GoldenAccentDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(template.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    testMessagePreview = template.templateText
                                        .replace("{BUNDLE}", "750 MB")
                                        .replace("{RECEIPT}", "TLX94K28ZQ")
                                        .replace("{AMOUNT}", "50")
                                        .replace("{PHONE}", "0712345678")
                                        .replace("{CUSTOMER_NAME}", "Customer")
                                    testSmsDialog = true
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = "Test", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { editingTemplate = template },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = template.templateText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Placeholders Reference
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Dynamic Placeholders Reference:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("• {BUNDLE} - e.g. 750 MB, 1.5 GB", fontSize = 11.sp)
                    Text("• {RECEIPT} - e.g. TLX94K28ZQ", fontSize = 11.sp)
                    Text("• {AMOUNT} - e.g. 50, 100", fontSize = 11.sp)
                    Text("• {PHONE} - customer phone number", fontSize = 11.sp)
                    Text("• {CUSTOMER_NAME} - sender name from M-Pesa", fontSize = 11.sp)
                    Text("• {TILL} - configured Buy Goods Till number", fontSize = 11.sp)
                }
            }
        }
    }

    // Template Edit Dialog
    if (editingTemplate != null) {
        val tmpl = editingTemplate!!
        var textVal by remember { mutableStateOf(tmpl.templateText) }

        AlertDialog(
            onDismissRequest = { editingTemplate = null },
            title = { Text("Edit ${tmpl.title}") },
            text = {
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { textVal = it },
                    label = { Text("Template Content") },
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveTemplate(tmpl.copy(templateText = textVal))
                        editingTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Save Template")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTemplate = null }) { Text("Cancel") }
            }
        )
    }

    // Test SMS Dialog
    if (testSmsDialog) {
        AlertDialog(
            onDismissRequest = { testSmsDialog = false },
            title = { Text("Send Test SMS Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = testRecipientPhone,
                        onValueChange = { testRecipientPhone = it },
                        label = { Text("Recipient Phone Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Simulated Message Body:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(testMessagePreview, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        testSmsDialog = false
                        Toast.makeText(context, "Test SMS simulated to $testRecipientPhone", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Send Test")
                }
            },
            dismissButton = {
                TextButton(onClick = { testSmsDialog = false }) { Text("Cancel") }
            }
        )
    }
}
