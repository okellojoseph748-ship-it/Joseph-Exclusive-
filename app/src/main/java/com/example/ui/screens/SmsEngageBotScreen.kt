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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BingwaViewModel
import com.example.ui.theme.*

@Composable
fun SmsEngageBotScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.allSettings.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()

    var botEnabled by remember { mutableStateOf(true) }
    var botKeywords by remember { mutableStateOf("OFFERS, PRICE, DEALS, BINGWA, BUNDLES, TILL, MENU") }
    var unmatchedReplyTemplate by remember {
        mutableStateOf("Dear customer, payment of Ksh {AMOUNT} (Ref {RECEIPT}) received. No direct bundle matched this amount. Text OFFERS to view our menu or call {AGENT_PHONE}.")
    }
    var offersReplyTemplate by remember {
        mutableStateOf("BINGWA CHAPCHAP OFFERS:\n- Ksh 20: 250MB 24Hrs\n- Ksh 50: 750MB 24Hrs\n- Ksh 100: 1.5GB 7Days\nPay to Till: {TILL} or PayBill: {PAYBILL} Acc: {ACCOUNT} for instant delivery! Points: {POINTS}")
    }
    var pointsPer10Ksh by remember { mutableStateOf("1") }

    // Simulator State
    var simulatedCustomerQuery by remember { mutableStateOf("What are your offers?") }
    var simulatedCustomerPhone by remember { mutableStateOf("0712345678") }
    var simulatedBotReply by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings) {
        settings.find { it.key == "ENGAGE_BOT_ENABLED" }?.let { botEnabled = it.value.toBooleanStrictOrNull() ?: true }
        settings.find { it.key == "ENGAGE_BOT_KEYWORDS" }?.let { botKeywords = it.value }
        settings.find { it.key == "ENGAGE_BOT_UNMATCHED_REPLY" }?.let { unmatchedReplyTemplate = it.value }
        settings.find { it.key == "ENGAGE_BOT_OFFERS_REPLY" }?.let { offersReplyTemplate = it.value }
        settings.find { it.key == "LOYALTY_POINTS_PER_KSH_10" }?.let { pointsPer10Ksh = it.value }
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
                text = "SMS Engage Bot & Loyalty Points",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Automated conversational bot for unmatched payment notices, inbound keywords (OFFERS, TILL), and loyalty points.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Master Switch
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (botEnabled) EmeraldPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SmartToy, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (botEnabled) "SMS Engage Bot ACTIVE" else "SMS Engage Bot PAUSED",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (botEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (botEnabled)
                                "Auto-replies to inbound inquiries with offers, Till number & customer points."
                            else "Inbound keyword replies disabled.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = botEnabled,
                        onCheckedChange = {
                            botEnabled = it
                            viewModel.updateSetting("ENGAGE_BOT_ENABLED", it.toString())
                        },
                        modifier = Modifier.testTag("engage_bot_master_switch")
                    )
                }
            }
        }

        // Inbound Keywords Configuration
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Inbound Inquiry Keywords", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = "When a customer sends an SMS containing any of these keywords, the bot dispatches your active offers, Till number, and their points balance.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = botKeywords,
                        onValueChange = {
                            botKeywords = it
                            viewModel.updateSetting("ENGAGE_BOT_KEYWORDS", it)
                        },
                        label = { Text("Trigger Keywords (comma separated)") },
                        modifier = Modifier.fillMaxWidth().testTag("bot_keywords_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OFFERS", "TILL", "PRICE", "DEALS", "MENU").forEach { kw ->
                            SuggestionChip(
                                onClick = {
                                    if (!botKeywords.contains(kw, ignoreCase = true)) {
                                        val updated = if (botKeywords.isBlank()) kw else "$botKeywords, $kw"
                                        botKeywords = updated
                                        viewModel.updateSetting("ENGAGE_BOT_KEYWORDS", updated)
                                    }
                                },
                                label = { Text("+$kw") }
                            )
                        }
                    }
                }
            }
        }

        // Inbound Offers & Till Reply Template
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Inbound Inquiry Response Template", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Sent when customers text 'OFFERS' or 'TILL'. Placeholders {TILL}, {PAYBILL}, {ACCOUNT}, and {POINTS} are dynamically replaced.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedTextField(
                        value = offersReplyTemplate,
                        onValueChange = {
                            offersReplyTemplate = it
                            viewModel.updateSetting("ENGAGE_BOT_OFFERS_REPLY", it)
                        },
                        label = { Text("Bot Offers Reply SMS") },
                        modifier = Modifier.fillMaxWidth().height(140.dp).testTag("bot_offers_template_input")
                    )
                }
            }
        }

        // Unmatched Payment Reply Template
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unmatched Payment Alert Template", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Sent immediately when a customer pays an amount (e.g. Ksh 43) that does not match any active bundle.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedTextField(
                        value = unmatchedReplyTemplate,
                        onValueChange = {
                            unmatchedReplyTemplate = it
                            viewModel.updateSetting("ENGAGE_BOT_UNMATCHED_REPLY", it)
                        },
                        label = { Text("Unmatched Payment Alert SMS") },
                        modifier = Modifier.fillMaxWidth().height(120.dp).testTag("bot_unmatched_template_input")
                    )
                }
            }
        }

        // Customer Loyalty Points System
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Customer Loyalty Points Rules", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Earning Rate", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Points awarded per Ksh 10 spent on bundles", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("1", "2", "5").forEach { rate ->
                                FilterChip(
                                    selected = pointsPer10Ksh == rate,
                                    onClick = {
                                        pointsPer10Ksh = rate
                                        viewModel.updateSetting("LOYALTY_POINTS_PER_KSH_10", rate)
                                    },
                                    label = { Text("$rate pt/10/= ") }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    Text("Customer Points Overview (${customers.size} customers registered):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    val topPointHolders = customers.sortedByDescending { it.loyaltyPoints }.take(4)
                    if (topPointHolders.isEmpty()) {
                        Text("No customer points registered yet. Points accumulate with each purchase.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        topPointHolders.forEach { c ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${c.name.ifBlank { "Customer" }} (${c.phone})", fontSize = 12.sp)
                                Surface(color = GoldenAccentLight, shape = RoundedCornerShape(4.dp)) {
                                    Text("${c.loyaltyPoints} Points", color = GoldenAccentDark, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Live Bot Simulator
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Interactive SMS Bot Simulator", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Simulate sending an inbound customer SMS to test how the Engage Bot replies in real time.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedTextField(
                        value = simulatedCustomerPhone,
                        onValueChange = { simulatedCustomerPhone = it },
                        label = { Text("Customer Mobile Number") },
                        modifier = Modifier.fillMaxWidth().testTag("bot_sim_phone_input")
                    )

                    OutlinedTextField(
                        value = simulatedCustomerQuery,
                        onValueChange = { simulatedCustomerQuery = it },
                        label = { Text("Customer SMS Message") },
                        placeholder = { Text("e.g. OFFERS or What is your Till?") },
                        modifier = Modifier.fillMaxWidth().testTag("bot_sim_message_input")
                    )

                    Button(
                        onClick = {
                            viewModel.simulateCustomerBotInquiry(
                                query = simulatedCustomerQuery,
                                phone = simulatedCustomerPhone
                            ) { reply ->
                                simulatedBotReply = reply
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("test_bot_inquiry_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simulate Inbound Inquiry", fontWeight = FontWeight.Bold)
                    }

                    if (simulatedBotReply != null) {
                        Text("Bot Auto-Reply Output:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EmeraldPrimary)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = simulatedBotReply!!,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
