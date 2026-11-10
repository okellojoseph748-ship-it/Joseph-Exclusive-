package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*

@Composable
fun AgentProfileScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()

    var businessName by remember { mutableStateOf("BINGWA CHAPCHAP ENTERPRISES") }
    var ownerName by remember { mutableStateOf("Joseph Okello") }
    var contactPhone by remember { mutableStateOf("0712345678") }
    var supportHotline by remember { mutableStateOf("0722000000") }
    var tillNumber by remember { mutableStateOf("543210") }
    var paybillNumber by remember { mutableStateOf("400200") }
    var paybillAccount by remember { mutableStateOf("DATA") }
    var location by remember { mutableStateOf("Nairobi CBD, Kenya") }

    LaunchedEffect(settings) {
        settings.find { it.key == "AGENT_BUSINESS_NAME" }?.let { businessName = it.value }
        settings.find { it.key == "AGENT_OWNER_NAME" }?.let { ownerName = it.value }
        settings.find { it.key == "AGENT_PHONE" }?.let { contactPhone = it.value }
        settings.find { it.key == "AGENT_SUPPORT_HOTLINE" }?.let { supportHotline = it.value }
        settings.find { it.key == "AGENT_TILL_NUMBER" }?.let { tillNumber = it.value }
        settings.find { it.key == "AGENT_PAYBILL_NUMBER" }?.let { paybillNumber = it.value }
        settings.find { it.key == "AGENT_PAYBILL_ACCOUNT" }?.let { paybillAccount = it.value }
        settings.find { it.key == "AGENT_LOCATION" }?.let { location = it.value }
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
                text = "Agent Profile & Business Details",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Manage your merchant brand, M-Pesa Till & PayBill numbers, and customer contact information.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Live Merchant Identity Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = businessName,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Proprietor: $ownerName • $location",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.25f))

                    // Quick Payment Channels
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "BUY GOODS TILL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tillNumber,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(tillNumber))
                                        Toast.makeText(context, "Copied Till: $tillNumber", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(24.dp).padding(start = 4.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "PAYBILL & ACC",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$paybillNumber ($paybillAccount)",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(paybillNumber))
                                        Toast.makeText(context, "Copied PayBill: $paybillNumber", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(24.dp).padding(start = 4.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable Business Details Form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Business Information", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Registered Business / Shop Name") },
                        leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("agent_business_name_input")
                    )

                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Owner / Agent Full Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("agent_owner_name_input")
                    )

                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Official Business Mobile Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        placeholder = { Text("07XXXXXXXX") },
                        modifier = Modifier.fillMaxWidth().testTag("agent_phone_input")
                    )

                    OutlinedTextField(
                        value = supportHotline,
                        onValueChange = { supportHotline = it },
                        label = { Text("Customer Support Helpline") },
                        leadingIcon = { Icon(Icons.Default.SupportAgent, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("agent_support_input")
                    )

                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Shop Location / County") },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("agent_location_input")
                    )
                }
            }
        }

        // M-Pesa Payment Routing Channels
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Payment Receiving Channels", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = "These numbers are automatically sent by the SMS Engage Bot when customers ask for offers or payment details.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = tillNumber,
                        onValueChange = { tillNumber = it },
                        label = { Text("Buy Goods Till Number") },
                        leadingIcon = { Icon(Icons.Default.Payment, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("agent_till_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = paybillNumber,
                            onValueChange = { paybillNumber = it },
                            label = { Text("PayBill Number") },
                            leadingIcon = { Icon(Icons.Default.Receipt, contentDescription = null) },
                            modifier = Modifier.weight(1f).testTag("agent_paybill_input")
                        )

                        OutlinedTextField(
                            value = paybillAccount,
                            onValueChange = { paybillAccount = it },
                            label = { Text("Account Ref") },
                            modifier = Modifier.weight(0.7f).testTag("agent_paybill_acc_input")
                        )
                    }
                }
            }
        }

        // Save Button
        item {
            Button(
                onClick = {
                    viewModel.updateSetting("AGENT_BUSINESS_NAME", businessName)
                    viewModel.updateSetting("AGENT_OWNER_NAME", ownerName)
                    viewModel.updateSetting("AGENT_PHONE", contactPhone)
                    viewModel.updateSetting("AGENT_SUPPORT_HOTLINE", supportHotline)
                    viewModel.updateSetting("AGENT_TILL_NUMBER", tillNumber)
                    viewModel.updateSetting("AGENT_PAYBILL_NUMBER", paybillNumber)
                    viewModel.updateSetting("AGENT_PAYBILL_ACCOUNT", paybillAccount)
                    viewModel.updateSetting("AGENT_LOCATION", location)

                    // Also sync Till & Paybill numbers to the main M-Pesa listening list
                    viewModel.updateSetting("TILL_NUMBERS", tillNumber)
                    viewModel.updateSetting("PAYBILL_NUMBERS", paybillNumber)

                    Toast.makeText(context, "Agent Profile saved successfully!", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_agent_profile_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Profile & Sync Payment Channels", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
