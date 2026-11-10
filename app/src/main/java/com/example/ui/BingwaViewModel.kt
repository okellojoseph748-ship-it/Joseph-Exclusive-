package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.BingwaRepository
import com.example.engine.PipelineProgress
import com.example.engine.TransactionPipeline
import com.example.engine.simulation.SimulationEngine
import com.example.engine.sms.ParsedMpesaPayment
import com.example.engine.ussd.UssdExecutionEngine
import com.example.engine.ussd.UssdResult
import com.example.service.AutomationForegroundService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class DashboardUiState(
    val todayTransactions: Int = 0,
    val todaySuccessful: Int = 0,
    val todayFailed: Int = 0,
    val activePending: Int = 0,
    val todayCollections: Double = 0.0,
    val totalBundlesDelivered: Int = 0,
    val estimatedCommission: Double = 0.0,
    val isAutomationEnabled: Boolean = true,
    val isSimulationMode: Boolean = true,
    val mpesaReadingSim: String = "BOTH",
    val ussdExecutionSim: String = "SIM_1"
)

class BingwaViewModel(application: Application) : AndroidViewModel(application) {

    val repository = BingwaRepository(application)
    private val pipeline = TransactionPipeline(application, repository)

    // Reactive Data Sources
    val allOffers: StateFlow<List<BundleOffer>> = repository.allOffers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<MpesaTransaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingQueue: StateFlow<List<MpesaTransaction>> = repository.pendingQueue
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomers: StateFlow<List<Customer>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTemplates: StateFlow<List<SmsTemplate>> = repository.allTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSettings: StateFlow<List<AutomationSetting>> = repository.allSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<AutomationLog>> = repository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReversals: StateFlow<List<ReversalRecord>> = repository.allReversals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalReversedAmount: StateFlow<Double> = repository.totalReversedAmount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Simulation Live Progress State
    private val _pipelineProgress = MutableStateFlow<PipelineProgress?>(null)
    val pipelineProgress: StateFlow<PipelineProgress?> = _pipelineProgress.asStateFlow()

    private val _isProcessingPipeline = MutableStateFlow(false)
    val isProcessingPipeline: StateFlow<Boolean> = _isProcessingPipeline.asStateFlow()

    // Quick Dial State
    private val _quickDialResponse = MutableStateFlow<String?>(null)
    val quickDialResponse: StateFlow<String?> = _quickDialResponse.asStateFlow()

    private val _isDialing = MutableStateFlow(false)
    val isDialing: StateFlow<Boolean> = _isDialing.asStateFlow()

    // Dashboard UI State Combine
    val dashboardState: StateFlow<DashboardUiState> = combine(
        allTransactions,
        allSettings
    ) { transactions, settings ->
        val autoEnabled = settings.find { it.key == "AUTOMATION_ENABLED" }?.value?.toBooleanStrictOrNull() ?: true
        val simMode = settings.find { it.key == "SIMULATION_MODE" }?.value?.toBooleanStrictOrNull() ?: true

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis

        val todayTxs = transactions.filter { it.timestamp >= startOfDay }
        val successfulTxs = todayTxs.filter { it.status == TransactionStatus.SUCCESSFUL }
        val failedTxs = todayTxs.filter { it.status == TransactionStatus.FAILED }
        val pendingCount = transactions.count { it.status in listOf(TransactionStatus.PENDING, TransactionStatus.PROCESSING, TransactionStatus.REQUIRES_ATTENTION) }
        val collections = successfulTxs.sumOf { it.amount }
        val mpesaSim = settings.find { it.key == "MPESA_SMS_READING_SIM" }?.value ?: "BOTH"
        val ussdSim = settings.find { it.key == "USSD_EXECUTION_SIM" }?.value ?: "SIM_1"

        DashboardUiState(
            todayTransactions = todayTxs.size,
            todaySuccessful = successfulTxs.size,
            todayFailed = failedTxs.size,
            activePending = pendingCount,
            todayCollections = collections,
            totalBundlesDelivered = delivered,
            estimatedCommission = commission,
            isAutomationEnabled = autoEnabled,
            isSimulationMode = simMode,
            mpesaReadingSim = mpesaSim,
            ussdExecutionSim = ussdSim
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    init {
        // Start foreground service if automation is enabled
        viewModelScope.launch {
            val autoEnabled = repository.getSetting("AUTOMATION_ENABLED")?.toBooleanStrictOrNull() ?: true
            if (autoEnabled) {
                AutomationForegroundService.start(getApplication())
            }
        }
    }

    // Settings Controls
    fun toggleAutomation(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSetting("AUTOMATION_ENABLED", enabled.toString())
            if (enabled) {
                AutomationForegroundService.start(getApplication())
                repository.log("INFO", "SYSTEM", "Merchant enabled automated bundle distribution.")
            } else {
                AutomationForegroundService.stop(getApplication())
                repository.log("WARNING", "SYSTEM", "Merchant disabled automated bundle distribution.")
            }
        }
    }

    fun toggleSimulationMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSetting("SIMULATION_MODE", enabled.toString())
            repository.log(
                "INFO",
                "SYSTEM",
                if (enabled) "Switched to safe SIMULATION MODE. Real money will not be spent."
                else "Switched to LIVE AUTOMATION MODE. Transactions will execute real USSD routes."
            )
        }
    }

    fun updateSetting(key: String, value: String) {
        viewModelScope.launch {
            repository.setSetting(key, value)
        }
    }

    // Simulation Execution
    fun runSimulationPayment(payment: ParsedMpesaPayment) {
        viewModelScope.launch {
            _isProcessingPipeline.value = true
            try {
                pipeline.processIncomingPayment(payment, isSimulated = true) { progress ->
                    _pipelineProgress.value = progress
                }
            } finally {
                _isProcessingPipeline.value = false
            }
        }
    }

    fun runPresetSimulation(presetType: String) {
        viewModelScope.launch {
            val payment = when (presetType) {
                "SAF_50_TILL" -> SimulationEngine.createMockTillPayment(amount = 50.0)
                "SAF_100_PAYBILL" -> SimulationEngine.createMockPaybillPayment(amount = 100.0, accountReference = "DATA")
                "SAF_20_TILL" -> SimulationEngine.createMockTillPayment(amount = 20.0)
                "AIRTEL_50" -> SimulationEngine.createMockTillPayment(
                    amount = 50.0,
                    phone = SimulationEngine.generateRandomPhone("AIRTEL")
                )
                "AMBIGUOUS_100" -> SimulationEngine.createMockTillPayment(amount = 100.0) // Ksh 100 has multiple offers (1.5GB 7Days vs 2GB 24Hrs)
                else -> SimulationEngine.createMockTillPayment(amount = 50.0)
            }
            runSimulationPayment(payment)
        }
    }

    fun clearSimulatedData() {
        viewModelScope.launch {
            repository.clearSimulatedTransactions()
            repository.log("INFO", "SIMULATION", "Merchant cleared all simulated test transactions.")
        }
    }

    // Offer Management
    fun saveOffer(offer: BundleOffer) {
        viewModelScope.launch {
            if (offer.id == 0L) {
                repository.saveOffer(offer)
                repository.log("INFO", "OFFER", "Created new bundle offer: ${offer.name} (${offer.bundleQuantity} for Ksh ${offer.amount})")
            } else {
                repository.updateOffer(offer)
                repository.log("INFO", "OFFER", "Updated bundle offer: ${offer.name}")
            }
        }
    }

    fun toggleOfferActive(offer: BundleOffer) {
        viewModelScope.launch {
            repository.updateOffer(offer.copy(isActive = !offer.isActive))
        }
    }

    fun deleteOffer(offer: BundleOffer) {
        viewModelScope.launch {
            repository.deleteOffer(offer)
            repository.log("WARNING", "OFFER", "Deleted bundle offer: ${offer.name}")
        }
    }

    // Transaction Actions
    fun retryTransaction(transaction: MpesaTransaction) {
        viewModelScope.launch {
            repository.log("INFO", "RETRY_SYSTEM", "Manual retry initiated for receipt: ${transaction.mpesaReceipt}")
            val mockPayment = ParsedMpesaPayment(
                receipt = transaction.mpesaReceipt,
                amount = transaction.amount,
                customerPhone = transaction.customerPhone,
                customerName = transaction.customerName,
                paymentChannel = transaction.paymentChannel,
                tillOrPaybillNumber = transaction.tillOrPaybillNumber,
                accountReference = transaction.accountReference,
                dateTimeStr = "Manual Retry",
                rawMessage = transaction.rawSmsBody,
                isValid = true,
                network = if (transaction.customerPhone.startsWith("073") || transaction.customerPhone.startsWith("078")) "AIRTEL" else "SAFARICOM"
            )
            pipeline.processIncomingPayment(mockPayment, isSimulated = transaction.isSimulated)
        }
    }

    fun manuallyAssignOffer(transaction: MpesaTransaction, offer: BundleOffer) {
        viewModelScope.launch {
            val resolvedUssd = UssdExecutionEngine.buildUssdCode(offer, transaction.customerPhone)
            val updated = transaction.copy(
                matchedOfferId = offer.id,
                matchedOfferName = offer.name,
                matchedBundleQuantity = offer.bundleQuantity,
                ussdExecuted = resolvedUssd,
                status = TransactionStatus.PROCESSING,
                statusMessage = "Merchant manually assigned ${offer.name}. Executing..."
            )
            repository.updateTransaction(updated)
            repository.log("INFO", "PIPELINE", "Merchant manually assigned ${offer.name} to transaction ${transaction.mpesaReceipt}")

            val result = if (transaction.isSimulated) {
                UssdExecutionEngine.simulateUssdExecution(offer, transaction.customerPhone)
            } else {
                UssdExecutionEngine.executeLiveUssd(
                    getApplication(),
                    resolvedUssd,
                    if (offer.network.equals("AIRTEL", ignoreCase = true)) 1 else 0
                )
            }

            val isSuccess = result is UssdResult.Success
            val resp = when (result) {
                is UssdResult.Success -> result.carrierResponse
                is UssdResult.Failed -> result.carrierResponse ?: result.error
                else -> "Completed manual assignment"
            }

            repository.updateTransaction(
                updated.copy(
                    carrierResponse = resp,
                    deliveryConfirmed = isSuccess,
                    status = if (isSuccess) TransactionStatus.SUCCESSFUL else TransactionStatus.FAILED,
                    statusMessage = if (isSuccess) "Manually assigned bundle delivered successfully" else "Delivery failed: $resp"
                )
            )
        }
    }

    fun markTransactionRefunded(transaction: MpesaTransaction) {
        viewModelScope.launch {
            repository.updateTransactionStatus(transaction.id, TransactionStatus.REFUNDED, "Merchant refunded payment to customer.")
            repository.log("INFO", "TRANSACTION", "Marked transaction ${transaction.mpesaReceipt} as REFUNDED.")
        }
    }

    // Quick Dial
    fun executeQuickDial(code: String, simIndex: Int, isSimulated: Boolean) {
        viewModelScope.launch {
            _isDialing.value = true
            _quickDialResponse.value = null
            try {
                if (isSimulated) {
                    kotlinx.coroutines.delay(1000L)
                    _quickDialResponse.value = "Simulated Carrier Response for $code:\n1. Check Balance\n2. Buy Data Bundles\n3. Bingwa Sokoni\n0. Back"
                } else {
                    val result = UssdExecutionEngine.executeLiveUssd(getApplication(), code, simIndex)
                    when (result) {
                        is UssdResult.Success -> _quickDialResponse.value = result.carrierResponse
                        is UssdResult.Failed -> _quickDialResponse.value = "Failed: ${result.carrierResponse ?: result.error}"
                        else -> _quickDialResponse.value = "USSD prompt received"
                    }
                }
            } finally {
                _isDialing.value = false
            }
        }
    }

    // Templates & SMS
    fun saveTemplate(template: SmsTemplate) {
        viewModelScope.launch {
            repository.updateTemplate(template)
            repository.log("INFO", "SETTINGS", "Updated SMS template: ${template.title}")
        }
    }

    // Customer
    fun updateCustomer(customer: Customer) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    // Reversal Actions
    fun recordReversal(reversal: ReversalRecord) {
        viewModelScope.launch {
            repository.recordReversal(reversal)
            repository.log("WARNING", "REVERSAL", "Recorded M-Pesa reversal: ${reversal.mpesaReceipt} (Ksh ${reversal.amount})")
        }
    }

    fun updateReversal(reversal: ReversalRecord) {
        viewModelScope.launch {
            repository.updateReversal(reversal)
            repository.log("INFO", "REVERSAL", "Updated reversal status for ${reversal.mpesaReceipt}: ${reversal.status}")
        }
    }

    fun deleteReversal(reversal: ReversalRecord) {
        viewModelScope.launch {
            repository.deleteReversal(reversal)
        }
    }

    fun simulateIncomingReversal(receipt: String, amount: Double, phone: String, reason: String) {
        viewModelScope.launch {
            val originalTx = repository.findByReceipt(receipt)
            val wasDelivered = originalTx?.deliveryConfirmed ?: true
            var deductedPoints = 0

            if (phone.isNotBlank()) {
                val customer = repository.getCustomerByPhone(phone)
                if (customer != null && customer.loyaltyPoints > 0) {
                    deductedPoints = (amount / 10).toInt().coerceAtMost(customer.loyaltyPoints)
                    repository.updateCustomer(customer.copy(loyaltyPoints = customer.loyaltyPoints - deductedPoints))
                }
            }

            val reversal = ReversalRecord(
                mpesaReceipt = receipt,
                customerPhone = phone,
                customerName = originalTx?.customerName ?: "Customer",
                amount = amount,
                reason = reason,
                status = "REVERSED",
                bundleDelivered = wasDelivered,
                pointsDeducted = deductedPoints,
                isSimulated = true
            )
            repository.recordReversal(reversal)

            if (originalTx != null) {
                repository.updateTransaction(
                    originalTx.copy(
                        status = TransactionStatus.REFUNDED,
                        statusMessage = "Simulated M-Pesa reversal: Ksh $amount debited back."
                    )
                )
            }
            repository.log("WARNING", "REVERSAL_SIM", "Simulated incoming reversal for $receipt (Ksh $amount). Clawed back $deductedPoints points.")
        }
    }

    // Smart Retry Queue Action
    fun retryAllEligibleTransactions() {
        viewModelScope.launch {
            val eligible = repository.getEligibleRetryTransactions()
            repository.log("INFO", "SMART_RETRY", "Batch retrying ${eligible.size} failed transactions...")
            for (tx in eligible) {
                retryTransaction(tx)
                kotlinx.coroutines.delay(500L)
            }
        }
    }

    // SMS Engage Bot Inquiry Simulator
    fun simulateCustomerBotInquiry(
        query: String,
        phone: String = "0712345678",
        onReplyGenerated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val normPhone = com.example.engine.sms.MpesaSmsParser.normalizePhoneNumber(phone)
            val customer = repository.getCustomerByPhone(normPhone)
            val points = customer?.loyaltyPoints ?: 15

            val till = repository.getSetting("AGENT_TILL_NUMBER") ?: "543210"
            val paybill = repository.getSetting("AGENT_PAYBILL_NUMBER") ?: "400200"
            val account = repository.getSetting("AGENT_PAYBILL_ACCOUNT") ?: "DATA"
            val agentPhone = repository.getSetting("AGENT_PHONE") ?: "0712345678"

            val template = repository.getSetting("ENGAGE_BOT_OFFERS_REPLY")
                ?: "BINGWA CHAPCHAP OFFERS:\n- Ksh 20: 250MB 24Hrs\n- Ksh 50: 750MB 24Hrs\n- Ksh 100: 1.5GB 7Days\nPay to Till: {TILL} or PayBill: {PAYBILL} Acc: {ACCOUNT} for instant delivery! Points: {POINTS}"

            val reply = template
                .replace("{TILL}", till)
                .replace("{PAYBILL}", paybill)
                .replace("{ACCOUNT}", account)
                .replace("{AGENT_PHONE}", agentPhone)
                .replace("{POINTS}", points.toString())

            repository.log("INFO", "ENGAGE_BOT", "Test SMS received from $normPhone: \"$query\" -> Bot replied with offers & Till $till")
            onReplyGenerated(reply)
        }
    }
}
