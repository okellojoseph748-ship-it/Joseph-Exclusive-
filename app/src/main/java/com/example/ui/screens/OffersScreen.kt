package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BundleOffer
import com.example.engine.ussd.LearnedStep
import com.example.engine.ussd.UssdExecutionEngine
import com.example.ui.BingwaViewModel
import com.example.ui.components.NetworkBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffersScreen(
    viewModel: BingwaViewModel,
    modifier: Modifier = Modifier
) {
    val offers by viewModel.allOffers.collectAsStateWithLifecycle()

    var selectedNetworkTab by remember { mutableStateOf("ALL") }
    var editingOffer by remember { mutableStateOf<BundleOffer?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    // USSD Menu Learning Dialog State
    var offerForLearning by remember { mutableStateOf<BundleOffer?>(null) }

    val filteredOffers = remember(offers, selectedNetworkTab) {
        if (selectedNetworkTab == "ALL") offers
        else offers.filter { it.network.equals(selectedNetworkTab, ignoreCase = true) }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = EmeraldPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(bottom = 60.dp)
                    .testTag("add_offer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Bundle Offer")
            }
        },
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Bundle Offer Catalogue",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Categorized as Simple (direct MMI) or Advanced (menu learned). Placeholder 'pn' mandatory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Network Tabs
            PrimaryTabRow(
                selectedTabIndex = when (selectedNetworkTab) {
                    "SAFARICOM" -> 1
                    "AIRTEL" -> 2
                    else -> 0
                },
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Tab(
                    selected = selectedNetworkTab == "ALL",
                    onClick = { selectedNetworkTab = "ALL" },
                    text = { Text("All (${offers.size})") }
                )
                Tab(
                    selected = selectedNetworkTab == "SAFARICOM",
                    onClick = { selectedNetworkTab = "SAFARICOM" },
                    text = { Text("Safaricom (${offers.count { it.network == "SAFARICOM" }})") }
                )
                Tab(
                    selected = selectedNetworkTab == "AIRTEL",
                    onClick = { selectedNetworkTab = "AIRTEL" },
                    text = { Text("Airtel (${offers.count { it.network == "AIRTEL" }})") }
                )
            }

            if (filteredOffers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No bundle offers found", fontWeight = FontWeight.Bold)
                        Text("Tap + to configure your first telecom bundle.", fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filteredOffers, key = { it.id }) { offer ->
                        OfferCardItem(
                            offer = offer,
                            onToggleActive = { viewModel.toggleOfferActive(offer) },
                            onEdit = { editingOffer = offer },
                            onDelete = { viewModel.deleteOffer(offer) },
                            onLearnMapping = { offerForLearning = offer }
                        )
                    }
                }
            }
        }
    }

    // Edit / Create Offer Dialog
    if (showCreateDialog || editingOffer != null) {
        val target = editingOffer ?: BundleOffer(
            name = "",
            network = "SAFARICOM",
            amount = 50.0,
            bundleQuantity = "750 MB",
            validity = "24 Hours",
            ussdRoute = "*180*5*2*pn*1*2#",
            ussdType = "SIMPLE",
            purchaseRestrictions = "None",
            commissionKsh = 5.0
        )
        OfferEditorDialog(
            initialOffer = target,
            isNew = editingOffer == null,
            onDismiss = {
                showCreateDialog = false
                editingOffer = null
            },
            onSave = { updated ->
                viewModel.saveOffer(updated)
                showCreateDialog = false
                editingOffer = null
            },
            onOpenLearningWizard = { offerToMap ->
                offerForLearning = offerToMap
            }
        )
    }

    // USSD Menu Sequence Learning Wizard Dialog
    if (offerForLearning != null) {
        UssdMenuLearningDialog(
            offer = offerForLearning!!,
            onDismiss = { offerForLearning = null },
            onSaveLearnedSteps = { mappedSteps ->
                val updated = offerForLearning!!.copy(
                    ussdType = "ADVANCED",
                    ussdSteps = mappedSteps,
                    isLearned = true
                )
                viewModel.saveOffer(updated)
                // If editing offer is also open, update it
                if (editingOffer?.id == updated.id) {
                    editingOffer = updated
                }
                offerForLearning = null
            }
        )
    }
}

@Composable
fun OfferCardItem(
    offer: BundleOffer,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLearnMapping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdvanced = offer.ussdType.equals("ADVANCED", ignoreCase = true)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (offer.isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NetworkBadge(network = offer.network)
                    Spacer(modifier = Modifier.width(6.dp))
                    // USSD Type Badge
                    UssdTypeBadge(ussdType = offer.ussdType, isLearned = offer.isLearned)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = offer.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Switch(
                    checked = offer.isActive,
                    onCheckedChange = { onToggleActive() },
                    modifier = Modifier.testTag("offer_toggle_${offer.id}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${offer.bundleQuantity} • ${offer.validity}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary
                    )
                    Text(
                        text = "USSD Route: ${offer.ussdRoute}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isAdvanced) {
                        Text(
                            text = if (offer.isLearned) "Learned Steps: ${offer.ussdSteps}" else "Needs Menu Learning (Tap Map)",
                            fontSize = 11.sp,
                            color = if (offer.isLearned) StatusSuccess else GoldenAccentDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Profit: Ksh ${offer.commissionKsh.toInt()} per bundle",
                        fontSize = 11.sp,
                        color = GoldenAccentDark,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = "Ksh ${offer.amount.toInt()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAdvanced) {
                    OutlinedButton(
                        onClick = onLearnMapping,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (offer.isLearned) "Re-Map Menu" else "Learn Menu", fontSize = 11.sp)
                    }
                }

                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusFailed)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
fun UssdTypeBadge(
    ussdType: String,
    isLearned: Boolean,
    modifier: Modifier = Modifier
) {
    val isAdvanced = ussdType.equals("ADVANCED", ignoreCase = true)
    val bgColor = if (isAdvanced) {
        if (isLearned) Color(0xFFEDE9FE) else Color(0xFFFEF3C7)
    } else {
        Color(0xFFE0F2FE)
    }
    val textColor = if (isAdvanced) {
        if (isLearned) Color(0xFF5B21B6) else Color(0xFF92400E)
    } else {
        Color(0xFF0369A1)
    }
    val label = if (isAdvanced) {
        if (isLearned) "ADVANCED (Learned)" else "ADVANCED (Pending)"
    } else {
        "SIMPLE"
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun OfferEditorDialog(
    initialOffer: BundleOffer,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (BundleOffer) -> Unit,
    onOpenLearningWizard: (BundleOffer) -> Unit
) {
    var name by remember { mutableStateOf(initialOffer.name) }
    var network by remember { mutableStateOf(initialOffer.network) }
    var amountStr by remember { mutableStateOf(initialOffer.amount.toInt().toString()) }
    var bundleQuantity by remember { mutableStateOf(initialOffer.bundleQuantity) }
    var validity by remember { mutableStateOf(initialOffer.validity) }

    // USSD Type: SIMPLE vs ADVANCED
    var ussdType by remember { mutableStateOf(initialOffer.ussdType) }
    var ussdRoute by remember { mutableStateOf(initialOffer.ussdRoute) }
    var ussdSteps by remember { mutableStateOf(initialOffer.ussdSteps) }
    var isLearned by remember { mutableStateOf(initialOffer.isLearned) }

    var commissionStr by remember { mutableStateOf(initialOffer.commissionKsh.toInt().toString()) }
    var purchaseRestrictions by remember { mutableStateOf(initialOffer.purchaseRestrictions) }

    // Validation for phone number placeholder
    val validationError = remember(ussdRoute) {
        UssdExecutionEngine.validateUssdRoute(ussdRoute)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add New Bundle Offer" else "Edit Bundle Offer") },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Offer Name") },
                        placeholder = { Text("e.g. Safaricom 1.5GB 7 Days") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it },
                            label = { Text("Price (Ksh)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = commissionStr,
                            onValueChange = { commissionStr = it },
                            label = { Text("Profit (Ksh)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = bundleQuantity,
                            onValueChange = { bundleQuantity = it },
                            label = { Text("Bundle Quantity") },
                            placeholder = { Text("e.g. 750 MB, 1.5 GB") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = validity,
                            onValueChange = { validity = it },
                            label = { Text("Validity") },
                            placeholder = { Text("24 Hours, 7 Days") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Text("Carrier Network", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = network == "SAFARICOM",
                            onClick = { network = "SAFARICOM" },
                            label = { Text("Safaricom") }
                        )
                        FilterChip(
                            selected = network == "AIRTEL",
                            onClick = { network = "AIRTEL" },
                            label = { Text("Airtel") }
                        )
                    }
                }

                // USSD CATEGORIZATION: SIMPLE VS ADVANCED
                item {
                    Text("USSD Execution Mode", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = ussdType == "SIMPLE",
                            onClick = { ussdType = "SIMPLE" },
                            leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null) },
                            label = { Text("Simple (Whole MMI)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = ussdType == "ADVANCED",
                            onClick = { ussdType = "ADVANCED" },
                            leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                            label = { Text("Advanced (Menu)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = if (ussdType == "SIMPLE")
                            "Simple: The USSD code is executed as a whole string (e.g. *180*5*2*pn*1*2#)."
                        else
                            "Advanced: Navigates carrier interactive menus step-by-step using captured mappings.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // MANDATORY USSD ROUTE WITH 'pn' PLACEHOLDER
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = ussdRoute,
                            onValueChange = { ussdRoute = it },
                            label = { Text("USSD Route (Mandatory 'pn' placeholder)") },
                            placeholder = { Text("e.g. *180*5*2*pn*1*2#") },
                            isError = validationError != null,
                            supportingText = {
                                if (validationError != null) {
                                    Text(validationError, color = StatusFailed)
                                } else {
                                    Text("Placeholder 'pn' will be substituted with customer phone number.", color = StatusSuccess)
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Helper Chips for Inserting 'pn'
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Insert helper:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SuggestionChip(
                                onClick = {
                                    ussdRoute = if (ussdRoute.endsWith("#")) {
                                        ussdRoute.dropLast(1) + "*pn#"
                                    } else {
                                        "$ussdRoute*pn#"
                                    }
                                },
                                label = { Text("+ 'pn'", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            SuggestionChip(
                                onClick = { ussdRoute = "*180*5*2*pn*1*2#" },
                                label = { Text("*180*5*2*pn*1*2#", fontSize = 10.sp) }
                            )
                            SuggestionChip(
                                onClick = { ussdRoute = "*544*50*1*pn#" },
                                label = { Text("*544*50*1*pn#", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                // ADVANCED LEARNING WIZARD BUTTON
                if (ussdType == "ADVANCED") {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Menu Mapping Status", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    if (isLearned) {
                                        Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp)) {
                                            Text("Learned", color = StatusSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    } else {
                                        Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(4.dp)) {
                                            Text("Not Learned", color = GoldenAccentDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }

                                if (ussdSteps.isNotBlank()) {
                                    Text("Steps Sequence: $ussdSteps", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }

                                Button(
                                    onClick = {
                                        val currentDraft = initialOffer.copy(
                                            name = name,
                                            network = network,
                                            amount = amountStr.toDoubleOrNull() ?: 50.0,
                                            bundleQuantity = bundleQuantity,
                                            validity = validity,
                                            ussdRoute = ussdRoute,
                                            ussdType = "ADVANCED"
                                        )
                                        onOpenLearningWizard(currentDraft)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Learn USSD Menu Sequence (Skip Last Step)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = purchaseRestrictions,
                        onValueChange = { purchaseRestrictions = it },
                        label = { Text("Restrictions / Notes") },
                        placeholder = { Text("e.g. Daily limit: None") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 50.0
                    val comm = commissionStr.toDoubleOrNull() ?: 5.0
                    onSave(
                        initialOffer.copy(
                            name = name.ifBlank { "$bundleQuantity ($network)" },
                            network = network,
                            amount = amt,
                            bundleQuantity = bundleQuantity,
                            validity = validity,
                            ussdRoute = ussdRoute.trim(),
                            ussdType = ussdType,
                            ussdSteps = ussdSteps,
                            isLearned = if (ussdType == "SIMPLE") false else isLearned,
                            commissionKsh = comm,
                            purchaseRestrictions = purchaseRestrictions
                        )
                    )
                },
                enabled = validationError == null && ussdRoute.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Save Offer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Interactive USSD Menu Learning Wizard:
 * Captures menus step by step using accessibility service emulation while
 * STRICTLY SKIPPING the final step to avoid airtime deduction!
 */
@Composable
fun UssdMenuLearningDialog(
    offer: BundleOffer,
    onDismiss: () -> Unit,
    onSaveLearnedSteps: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isCapturing by remember { mutableStateOf(false) }
    var capturedSteps by remember { mutableStateOf<List<LearnedStep>>(emptyList()) }
    var mappedSequence by remember { mutableStateOf("") }
    var hasCompleted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("USSD Menu Learning Assistant")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Prominent Safety Guarantee Banner
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusSuccess)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Zero-Airtime-Deduction Guarantee",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF14532D)
                            )
                            Text(
                                text = "The learning engine captures all intermediate menus but SKIPS the final confirmation step so no airtime or offer purchase will ever be initiated.",
                                fontSize = 11.sp,
                                color = Color(0xFF166534)
                            )
                        }
                    }
                }

                Text(
                    text = "Target Offer: ${offer.name} (${offer.network})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Base Route: ${offer.ussdRoute}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (capturedSteps.isEmpty() && !isCapturing) {
                    Text(
                        text = "Tap 'Start Learning' to simulate accessibility menu traversal. The assistant will navigate menus, detect phone input prompts, and automatically halt right before the airtime deduction prompt.",
                        fontSize = 12.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(capturedSteps) { step ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (step.isFinalConfirmationSkipped) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Step ${step.stepNumber}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = EmeraldPrimary
                                        )
                                        if (step.isFinalConfirmationSkipped) {
                                            Surface(color = GoldenAccentDark, shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    text = "SKIPPED (SAFETY)",
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = step.promptText,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                    Text(
                                        text = "Input Captured: ${step.inputProvided}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (step.isFinalConfirmationSkipped) GoldenAccentDark else StatusSuccess
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasCompleted) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Learned Sequence Key:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(mappedSequence, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!hasCompleted) {
                Button(
                    onClick = {
                        isCapturing = true
                        scope.launch {
                            kotlinx.coroutines.delay(800L)
                            val result = UssdExecutionEngine.learnAdvancedUssdMapping(offer)
                            capturedSteps = result.capturedSteps
                            mappedSequence = result.mappedSteps
                            isCapturing = false
                            hasCompleted = true
                        }
                    },
                    enabled = !isCapturing,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldenAccent)
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Traversing menus...")
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Menu Mapping")
                    }
                }
            } else {
                Button(
                    onClick = { onSaveLearnedSteps(mappedSequence) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Apply & Save Mapping")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
