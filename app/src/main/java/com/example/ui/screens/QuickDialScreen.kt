package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BundleOffer
import com.example.engine.sms.MpesaSmsParser
import com.example.engine.ussd.UssdExecutionEngine
import com.example.ui.BingwaViewModel
import com.example.ui.components.NetworkBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickDialScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val isDialing by viewModel.isDialing.collectAsStateWithLifecycle()
    val quickDialResponse by viewModel.quickDialResponse.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val offers by viewModel.allOffers.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()

    // 1. Select Offer Field
    var selectedOffer by remember { mutableStateOf<BundleOffer?>(null) }
    var offerDropdownExpanded by remember { mutableStateOf(false) }
    var customUssdMode by remember { mutableStateOf(false) }
    var customUssdCode by remember { mutableStateOf("*544#") }

    // 2. Enter Customer Number Field
    var customerNumber by remember { mutableStateOf("0712345678") }

    val settings by viewModel.allSettings.collectAsStateWithLifecycle()

    // 3. Target Hardware SIM
    var selectedSim by remember { mutableStateOf(0) } // 0 = SIM 1, 1 = SIM 2

    // Set initial offer and respect merchant's configured USSD execution SIM
    LaunchedEffect(offers, settings) {
        if (selectedOffer == null && offers.isNotEmpty()) {
            selectedOffer = offers.firstOrNull { it.isActive } ?: offers.first()
        }
        val configuredSim = settings.find { it.key == "USSD_EXECUTION_SIM" }?.value ?: "SIM_1"
        selectedSim = if (configuredSim == "SIM_2") 1 else 0
    }

    // Compute resolved USSD code
    val resolvedUssdCode = remember(selectedOffer, customerNumber, customUssdMode, customUssdCode) {
        if (customUssdMode || selectedOffer == null) {
            customUssdCode
        } else {
            UssdExecutionEngine.buildUssdCode(selectedOffer!!, customerNumber)
        }
    }

    val normalizedCustomerPhone = remember(customerNumber) {
        MpesaSmsParser.normalizePhoneNumber(customerNumber)
    }

    val detectedNetwork = remember(normalizedCustomerPhone) {
        MpesaSmsParser.detectNetwork(normalizedCustomerPhone)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Quick USSD Dial",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Select a configured bundle offer and enter customer phone number to execute instant USSD delivery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Primary Form Card: [Select Offer] and [Enter Customer Number]
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    // FIELD 1: SELECT OFFER
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "1. Select Bundle Offer",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        ExposedDropdownMenuBox(
                            expanded = offerDropdownExpanded,
                            onExpandedChange = { offerDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = if (customUssdMode) "Custom USSD Code" else selectedOffer?.let { "${it.name} • Ksh ${it.amount.toInt()}" } ?: "Select an offer...",
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = offerDropdownExpanded) },
                                leadingIcon = {
                                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = EmeraldPrimary)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("select_offer_dropdown")
                            )

                            ExposedDropdownMenu(
                                expanded = offerDropdownExpanded,
                                onDismissRequest = { offerDropdownExpanded = false }
                            ) {
                                // List of active configured bundle offers
                                offers.filter { it.isActive }.forEach { offer ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(offer.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text("${offer.bundleQuantity} • ${offer.validity} (${offer.network})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text("Ksh ${offer.amount.toInt()}", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                            }
                                        },
                                        onClick = {
                                            selectedOffer = offer
                                            customUssdMode = false
                                            offerDropdownExpanded = false
                                        }
                                    )
                                }

                                HorizontalDivider()

                                // Option for custom code
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Dialpad, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Enter Custom USSD Code", fontWeight = FontWeight.SemiBold)
                                        }
                                    },
                                    onClick = {
                                        customUssdMode = true
                                        offerDropdownExpanded = false
                                    }
                                )
                            }
                        }

                        // Selected offer info banner
                        if (!customUssdMode && selectedOffer != null) {
                            val off = selectedOffer!!
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Selected: ${off.name}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = if (off.ussdType == "ADVANCED") Color(0xFFEDE9FE) else Color(0xFFE0F2FE),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = if (off.ussdType == "ADVANCED") "ADVANCED" else "SIMPLE",
                                                    color = if (off.ussdType == "ADVANCED") Color(0xFF5B21B6) else Color(0xFF0369A1),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text("Template: ${off.ussdRoute} (Replaces 'pn' with customer phone)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (off.ussdType == "ADVANCED" && off.ussdSteps.isNotBlank()) {
                                            Text("Learned Steps: ${off.ussdSteps}", fontSize = 10.sp, color = StatusSuccess, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    NetworkBadge(network = off.network)
                                }
                            }
                        } else if (customUssdMode) {
                            OutlinedTextField(
                                value = customUssdCode,
                                onValueChange = { customUssdCode = it },
                                label = { Text("Custom USSD Code") },
                                placeholder = { Text("*544#") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // FIELD 2: ENTER CUSTOMER NUMBER
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "2. Enter Customer Number",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        OutlinedTextField(
                            value = customerNumber,
                            onValueChange = { customerNumber = it },
                            label = { Text("Customer Phone Number") },
                            placeholder = { Text("e.g. 0712345678 or 01XXXXXXXX") },
                            leadingIcon = {
                                Icon(Icons.Default.PhoneIphone, contentDescription = null, tint = EmeraldPrimary)
                            },
                            trailingIcon = {
                                if (customerNumber.isNotEmpty()) {
                                    IconButton(onClick = { customerNumber = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                            },
                            supportingText = {
                                Text("Format: $normalizedCustomerPhone ($detectedNetwork)")
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enter_customer_number_input")
                        )

                        // Quick-Pick from saved customers
                        if (customers.isNotEmpty()) {
                            Text(
                                text = "Quick Select Recent Customer:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(customers.take(6)) { cust ->
                                    SuggestionChip(
                                        onClick = { customerNumber = cust.phone },
                                        label = {
                                            Text(
                                                text = if (cust.name.isNotBlank()) "${cust.name.take(10)} (${cust.phone.takeLast(4)})" else cust.phone,
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // FIELD 3: SIM SELECTION
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Target Delivery Hardware SIM Slot", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = selectedSim == 0,
                                onClick = { selectedSim = 0 },
                                leadingIcon = { Icon(Icons.Default.SimCard, contentDescription = null, tint = EmeraldPrimary) },
                                label = { Text("SIM 1 (Slot 0)") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = selectedSim == 1,
                                onClick = { selectedSim = 1 },
                                leadingIcon = { Icon(Icons.Default.SimCard, contentDescription = null, tint = GoldenAccentDark) },
                                label = { Text("SIM 2 (Slot 1)") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Resolved USSD Preview
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Resolved USSD Command:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = resolvedUssdCode,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = EmeraldPrimary
                                )
                            }
                            Text(
                                text = if (selectedSim == 0) "via SIM 1" else "via SIM 2",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Execute Button
                    Button(
                        onClick = {
                            viewModel.executeQuickDial(
                                code = resolvedUssdCode,
                                simIndex = selectedSim,
                                isSimulated = dashboardState.isSimulationMode
                            )
                        },
                        enabled = !isDialing && customerNumber.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedSim == 1) AirtelRed else EmeraldPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("execute_quick_dial_button")
                    ) {
                        if (isDialing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Executing USSD Delivery...")
                        } else {
                            Icon(Icons.Default.PhoneForwarded, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (dashboardState.isSimulationMode) "Execute Simulated USSD Delivery" else "Dial Live USSD Delivery",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Carrier Response Console
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Carrier Response Console",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        if (quickDialResponse != null) {
                            IconButton(
                                onClick = {
                                    viewModel.executeQuickDial(resolvedUssdCode, selectedSim, dashboardState.isSimulationMode)
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = quickDialResponse ?: "No active USSD response. Select an offer, enter customer phone number, and tap Execute to view operator confirmation dialog.",
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp),
                            color = if (quickDialResponse != null) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
