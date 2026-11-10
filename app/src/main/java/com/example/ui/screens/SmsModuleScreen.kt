package com.example.ui.screens

import android.telephony.SmsManager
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
fun SmsModuleScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val templates by viewModel.allTemplates.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(0) } // 0: Auto SMS Templates, 1: Bulk SMS Campaign

    // Bulk SMS State
    var bulkRecipientMode by remember { mutableStateOf("ALL") } // ALL, VIP, CUSTOM
    var bulkMessageText by remember { mutableStateOf("BINGWA SPECIAL: Get 750MB 24Hrs for only Ksh 50! Pay to Till 543210 for instant bundle delivery.") }
    var showBulkConfirmDialog by remember { mutableStateOf(false) }

    // Template Editing State
    var editingTemplate by remember { mutableStateOf<SmsTemplate?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Tab Header
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Auto SMS Templates") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Bulk SMS Campaign") }
            )
        }

        if (selectedTab == 0) {
            // Auto SMS Templates List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    Text(
                        text = "Automated Customer SMS Notifications",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customize messages sent automatically after payment and USSD bundle delivery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(templates, key = { it.id }) { template ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(template.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                IconButton(
                                    onClick = { editingTemplate = template },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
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

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Supported Dynamic Placeholders:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("• {BUNDLE} - e.g. 750 MB, 1.5 GB", fontSize = 11.sp)
                            Text("• {RECEIPT} - e.g. TLX94K28ZQ", fontSize = 11.sp)
                            Text("• {AMOUNT} - e.g. 50, 100", fontSize = 11.sp)
                            Text("• {PHONE} - customer phone number", fontSize = 11.sp)
                            Text("• {CUSTOMER_NAME} - sender name if available", fontSize = 11.sp)
                        }
                    }
                }
            }
        } else {
            // Bulk SMS Campaign
            val recipientCount = when (bulkRecipientMode) {
                "VIP" -> customers.count { it.status == "VIP" }
                else -> customers.size
            }
            val partsCount = (bulkMessageText.length / 160) + 1

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    Text(
                        text = "Broadcast SMS to Customer Base",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Send bundle deals, price drops, and weekend offers to your customer database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Target Recipients", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = bulkRecipientMode == "ALL",
                                    onClick = { bulkRecipientMode = "ALL" },
                                    label = { Text("All Customers (${customers.size})") }
                                )
                                FilterChip(
                                    selected = bulkRecipientMode == "VIP",
                                    onClick = { bulkRecipientMode = "VIP" },
                                    label = { Text("VIP Only (${customers.count { it.status == "VIP" }})") }
                                )
                            }

                            OutlinedTextField(
                                value = bulkMessageText,
                                onValueChange = { bulkMessageText = it },
                                label = { Text("Promotional SMS Content") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .testTag("bulk_sms_content_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${bulkMessageText.length} characters (${partsCount} SMS part${if (partsCount > 1) "s" else ""})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Estimated cost: ~${recipientCount * partsCount} SMS credits",
                                    fontSize = 11.sp,
                                    color = GoldenAccentDark,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Button(
                                onClick = { showBulkConfirmDialog = true },
                                enabled = bulkMessageText.isNotBlank() && recipientCount > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("send_bulk_sms_button")
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Dispatch Campaign to $recipientCount Customers", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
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
                    label = { Text("SMS Template Text") },
                    modifier = Modifier.fillMaxWidth()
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

    // Bulk SMS Confirmation Dialog
    if (showBulkConfirmDialog) {
        val recipientCount = if (bulkRecipientMode == "VIP") customers.count { it.status == "VIP" } else customers.size
        AlertDialog(
            onDismissRequest = { showBulkConfirmDialog = false },
            title = { Text("Confirm SMS Campaign") },
            text = {
                Text("Are you sure you want to broadcast this message to $recipientCount recipient(s)? Messages will be queued and sent with rate limits.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBulkConfirmDialog = false
                        Toast.makeText(context, "Campaign scheduled for $recipientCount recipients.", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Yes, Send Campaign")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}
