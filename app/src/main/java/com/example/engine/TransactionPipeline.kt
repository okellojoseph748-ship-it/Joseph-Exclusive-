package com.example.engine

import android.content.Context
import android.telephony.SmsManager
import com.example.data.model.*
import com.example.data.repository.BingwaRepository
import com.example.engine.matching.MatchResult
import com.example.engine.matching.PaymentOfferMatcher
import com.example.engine.sms.MpesaSmsParser
import com.example.engine.sms.ParsedMpesaPayment
import com.example.engine.ussd.UssdExecutionEngine
import com.example.engine.ussd.UssdResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

data class PipelineProgress(
    val step: Int,                       // 1 to 9
    val stepTitle: String,
    val description: String,
    val isComplete: Boolean = false,
    val isFailed: Boolean = false
)

class TransactionPipeline(
    private val context: Context,
    private val repository: BingwaRepository
) {

    /**
     * Executes the complete 9-step automation pipeline.
     */
    suspend fun processIncomingPayment(
        payment: ParsedMpesaPayment,
        isSimulated: Boolean,
        onProgress: ((PipelineProgress) -> Unit)? = null
    ): MpesaTransaction = withContext(Dispatchers.IO) {

        // STEP 1: PAYMENT RECEIVED
        onProgress?.invoke(
            PipelineProgress(1, "Payment Received", "M-Pesa SMS detected with Receipt ${payment.receipt}", isComplete = true)
        )
        repository.log(
            level = "INFO",
            tag = if (isSimulated) "SIMULATION" else "SMS_DETECTION",
            message = "Received payment receipt: ${payment.receipt}",
            details = "Amount: Ksh ${payment.amount}, Sender: ${payment.customerPhone} (${payment.customerName})"
        )

        // Check if automation is paused or disabled
        val isAutomationEnabled = repository.getSetting("AUTOMATION_ENABLED")?.toBooleanStrictOrNull() ?: true
        if (!isAutomationEnabled && !isSimulated) {
            val pausedTx = createInitialTransactionRecord(payment, isSimulated, TransactionStatus.PAUSED, "Automation is paused by merchant.")
            repository.insertTransaction(pausedTx)
            repository.log("WARNING", "PIPELINE", "Transaction ${payment.receipt} queued as PAUSED because automation is switched OFF.")
            return@withContext pausedTx
        }

        // STEP 2: VALIDATION & DUPLICATE CHECK
        onProgress?.invoke(
            PipelineProgress(2, "Validation", "Verifying receipt authenticity and duplicate status...")
        )
        val existing = repository.findByReceipt(payment.receipt)
        if (existing != null) {
            onProgress?.invoke(
                PipelineProgress(2, "Duplicate Detected", "Receipt ${payment.receipt} has already been processed!", isFailed = true)
            )
            repository.log("WARNING", "VALIDATION", "Duplicate transaction rejected: ${payment.receipt}")
            return@withContext existing
        }

        if (!payment.isValid) {
            val failedTx = createInitialTransactionRecord(payment, isSimulated, TransactionStatus.FAILED, "Invalid M-Pesa notification format.")
            repository.insertTransaction(failedTx)
            return@withContext failedTx
        }
        onProgress?.invoke(
            PipelineProgress(2, "Validation", "Receipt ${payment.receipt} verified unique and valid.", isComplete = true)
        )

        // STEP 3: OFFER IDENTIFICATION
        onProgress?.invoke(
            PipelineProgress(3, "Offer Matching", "Comparing Ksh ${payment.amount} against merchant bundle catalogue...")
        )
        val activeOffers = repository.activeOffers.firstOrNull() ?: emptyList()
        val matchResult = PaymentOfferMatcher.match(payment, activeOffers)

        val matchedOffer: BundleOffer?
        val initialStatus: TransactionStatus
        val initialMessage: String

        when (matchResult) {
            is MatchResult.Success -> {
                matchedOffer = matchResult.offer
                initialStatus = TransactionStatus.PROCESSING
                initialMessage = "Matched offer: ${matchedOffer.name}"
                onProgress?.invoke(
                    PipelineProgress(3, "Offer Matched", "Found package: ${matchedOffer.name} (${matchedOffer.bundleQuantity})", isComplete = true)
                )
            }
            is MatchResult.Ambiguous -> {
                matchedOffer = null
                initialStatus = TransactionStatus.REQUIRES_ATTENTION
                initialMessage = matchResult.reason
                onProgress?.invoke(
                    PipelineProgress(3, "Ambiguous Match", matchResult.reason, isFailed = true)
                )
                repository.log("WARNING", "OFFER_MATCH", "Ambiguous payment Ksh ${payment.amount} for ${payment.customerPhone}: ${matchResult.reason}")
                val attentionTx = createInitialTransactionRecord(payment, isSimulated, initialStatus, initialMessage)
                val txId = repository.insertTransaction(attentionTx)
                return@withContext attentionTx.copy(id = txId)
            }
            is MatchResult.NoMatch -> {
                matchedOffer = null
                initialStatus = TransactionStatus.REQUIRES_ATTENTION
                initialMessage = matchResult.reason
                onProgress?.invoke(
                    PipelineProgress(3, "No Matching Offer", matchResult.reason, isFailed = true)
                )
                repository.log("WARNING", "OFFER_MATCH", "No matching bundle for Ksh ${payment.amount}")

                // SMS Engage Bot: Automatically engage customer with unmatched payment notice & active offers
                val botEnabled = repository.getSetting("ENGAGE_BOT_ENABLED")?.toBooleanStrictOrNull() ?: true
                if (botEnabled) {
                    val botTemplate = repository.getSetting("ENGAGE_BOT_UNMATCHED_REPLY")
                        ?: "Dear customer, payment of Ksh {AMOUNT} (Ref {RECEIPT}) received. No direct bundle matched. Text OFFERS to view bundles or call {AGENT_PHONE}."
                    val agentPhone = repository.getSetting("AGENT_PHONE") ?: "0712345678"
                    val botReply = botTemplate
                        .replace("{AMOUNT}", payment.amount.toInt().toString())
                        .replace("{RECEIPT}", payment.receipt)
                        .replace("{CUSTOMER}", payment.customerName.ifBlank { "Customer" })
                        .replace("{AGENT_PHONE}", agentPhone)
                    if (!isSimulated) {
                        sendActualSms(payment.customerPhone, botReply)
                    }
                    repository.log("INFO", "ENGAGE_BOT", "SMS Engage Bot dispatched unmatched alert to ${payment.customerPhone}")
                }

                val noMatchTx = createInitialTransactionRecord(payment, isSimulated, initialStatus, initialMessage)
                val txId = repository.insertTransaction(noMatchTx)
                return@withContext noMatchTx.copy(id = txId)
            }
        }

        // STEP 4: CUSTOMER IDENTIFICATION, AUTO-REGISTRATION & LOYALTY POINTS
        onProgress?.invoke(
            PipelineProgress(4, "Customer Identification", "Normalising customer phone ${payment.customerPhone}...")
        )
        val pointsEarned = (payment.amount / 10).toInt().coerceAtLeast(1)
        val existingCustomer = repository.getCustomerByPhone(payment.customerPhone)
        if (existingCustomer == null) {
            val newCustomer = Customer(
                phone = payment.customerPhone,
                name = payment.customerName.ifBlank { "Customer ${payment.customerPhone.takeLast(4)}" },
                network = payment.network,
                totalPurchases = 1,
                totalSpent = payment.amount,
                loyaltyPoints = pointsEarned,
                firstSeenTimestamp = System.currentTimeMillis(),
                lastTransactionTimestamp = System.currentTimeMillis()
            )
            repository.saveCustomer(newCustomer)
            repository.log("INFO", "CUSTOMER", "Auto-registered customer ${newCustomer.phone} (+${pointsEarned} loyalty points awarded)")
        } else {
            val updated = existingCustomer.copy(
                name = if (existingCustomer.name.startsWith("Customer") && payment.customerName.isNotBlank()) payment.customerName else existingCustomer.name,
                totalPurchases = existingCustomer.totalPurchases + 1,
                totalSpent = existingCustomer.totalSpent + payment.amount,
                loyaltyPoints = existingCustomer.loyaltyPoints + pointsEarned,
                lastTransactionTimestamp = System.currentTimeMillis()
            )
            repository.updateCustomer(updated)
            repository.log("INFO", "CUSTOMER", "Customer ${updated.phone} credited +${pointsEarned} points (Total: ${updated.loyaltyPoints})")
        }
        onProgress?.invoke(
            PipelineProgress(4, "Customer Identified", "Customer record updated (+${pointsEarned} points)", isComplete = true)
        )

        // STEP 5: TRANSACTION QUEUE CREATION
        onProgress?.invoke(
            PipelineProgress(5, "Queueing Delivery", "Queuing job for bundle ${matchedOffer.name}...")
        )

        // Determine USSD execution hardware SIM slot from settings (independent of carrier)
        val executionSimSetting = repository.getSetting("USSD_EXECUTION_SIM") ?: "SIM_1"
        val (executionSimIndex, executionSimLabel) = when (executionSimSetting) {
            "SIM_2" -> Pair(1, "SIM 2")
            "BOTH" -> Pair(0, "SIM 1 (Both Allowed)")
            else -> Pair(0, "SIM 1")
        }

        var transaction = MpesaTransaction(
            mpesaReceipt = payment.receipt,
            customerPhone = payment.customerPhone,
            customerName = payment.customerName,
            amount = payment.amount,
            paymentChannel = payment.paymentChannel,
            tillOrPaybillNumber = payment.tillOrPaybillNumber,
            accountReference = payment.accountReference,
            rawSmsBody = payment.rawMessage,
            timestamp = System.currentTimeMillis(),
            matchedOfferId = matchedOffer.id,
            matchedOfferName = matchedOffer.name,
            matchedBundleQuantity = matchedOffer.bundleQuantity,
            status = TransactionStatus.PROCESSING,
            statusMessage = "Executing USSD delivery route...",
            selectedSim = executionSimLabel,
            isSimulated = isSimulated
        )
        val insertedId = repository.insertTransaction(transaction)
        transaction = transaction.copy(id = insertedId)
        onProgress?.invoke(
            PipelineProgress(5, "Queued", "Transaction record created with ID #$insertedId", isComplete = true)
        )

        // STEP 6: USSD AUTOMATED EXECUTION
        val resolvedUssd = UssdExecutionEngine.buildUssdCode(matchedOffer, payment.customerPhone)
        onProgress?.invoke(
            PipelineProgress(6, "USSD Execution", "Executing route: $resolvedUssd on ${transaction.selectedSim}...")
        )
        transaction = transaction.copy(ussdExecuted = resolvedUssd)

        val ussdResult: UssdResult = if (isSimulated) {
            // Realistic simulated delay
            kotlinx.coroutines.delay(1200L)
            UssdExecutionEngine.simulateUssdExecution(matchedOffer, payment.customerPhone)
        } else {
            UssdExecutionEngine.executeLiveUssd(
                context = context,
                rawUssdCode = resolvedUssd,
                simIndex = executionSimIndex
            )
        }

        // STEP 7: RESPONSE VERIFICATION
        onProgress?.invoke(
            PipelineProgress(7, "Response Verification", "Analyzing carrier confirmation reply...")
        )
        val isSuccess: Boolean
        val carrierResponseText: String

        when (ussdResult) {
            is UssdResult.Success -> {
                carrierResponseText = ussdResult.carrierResponse
                isSuccess = true
                onProgress?.invoke(
                    PipelineProgress(7, "Carrier Verified", "Carrier confirmed delivery: $carrierResponseText", isComplete = true)
                )
            }
            is UssdResult.Failed -> {
                carrierResponseText = ussdResult.carrierResponse ?: ussdResult.error
                isSuccess = false
                onProgress?.invoke(
                    PipelineProgress(7, "Carrier Failure", "Carrier failed: $carrierResponseText", isFailed = true)
                )
            }
            is UssdResult.SignatureMismatch -> {
                carrierResponseText = "Menu signature altered by carrier: ${ussdResult.actualPrompt}"
                isSuccess = false
                onProgress?.invoke(
                    PipelineProgress(7, "Signature Mismatch", carrierResponseText, isFailed = true)
                )
            }
            is UssdResult.StepRequired -> {
                carrierResponseText = "Multi-step USSD prompt: ${ussdResult.prompt}"
                isSuccess = false
                onProgress?.invoke(
                    PipelineProgress(7, "Interactive Step", carrierResponseText, isComplete = false)
                )
            }
        }

        // STEP 8: TRANSACTION RECORDING
        onProgress?.invoke(
            PipelineProgress(8, "Transaction Recording", "Updating ledger with outcome and carrier response...")
        )
        transaction = transaction.copy(
            carrierResponse = carrierResponseText,
            deliveryConfirmed = isSuccess,
            status = if (isSuccess) TransactionStatus.SUCCESSFUL else TransactionStatus.FAILED,
            statusMessage = if (isSuccess) "Bundle delivered successfully via USSD" else "Delivery failed: $carrierResponseText"
        )
        repository.updateTransaction(transaction)
        repository.log(
            level = if (isSuccess) "SUCCESS" else "ERROR",
            tag = "DELIVERY",
            message = "Transaction ${transaction.mpesaReceipt} outcome: ${transaction.status}",
            details = "USSD: $resolvedUssd | Response: $carrierResponseText"
        )
        onProgress?.invoke(
            PipelineProgress(8, "Ledger Updated", "Transaction finalized as ${transaction.status}", isComplete = true)
        )

        // STEP 9: CUSTOMER NOTIFICATION
        if (isSuccess) {
            onProgress?.invoke(
                PipelineProgress(9, "Customer Notification", "Preparing confirmation SMS for ${payment.customerPhone}...")
            )
            val template = repository.getActiveTemplateByType("SUCCESSFUL_DELIVERY")
            val templateStr = template?.templateText ?: "Your {BUNDLE} data bundle has been successfully processed. Thank you for choosing Bingwa Chap Chap! Ref: {RECEIPT}."
            val messageToSend = templateStr
                .replace("{BUNDLE}", matchedOffer.bundleQuantity)
                .replace("{RECEIPT}", payment.receipt)
                .replace("{AMOUNT}", payment.amount.toInt().toString())
                .replace("{PHONE}", payment.customerPhone)
                .replace("{CUSTOMER_NAME}", payment.customerName)

            if (!isSimulated) {
                sendActualSms(payment.customerPhone, messageToSend)
            }
            transaction = transaction.copy(customerSmsSent = true)
            repository.updateTransaction(transaction)
            repository.log("INFO", "CUSTOMER_SMS", "Confirmation SMS sent to ${payment.customerPhone}: \"$messageToSend\"")
            onProgress?.invoke(
                PipelineProgress(9, "SMS Dispatched", "Customer notified: $messageToSend", isComplete = true)
            )
        } else {
            onProgress?.invoke(
                PipelineProgress(9, "Notification Skipped", "Delivery failed; confirmation SMS withheld.", isComplete = true)
            )
        }

        return@withContext transaction
    }

    private fun createInitialTransactionRecord(
        payment: ParsedMpesaPayment,
        isSimulated: Boolean,
        status: TransactionStatus,
        message: String
    ): MpesaTransaction {
        return MpesaTransaction(
            mpesaReceipt = payment.receipt,
            customerPhone = payment.customerPhone,
            customerName = payment.customerName,
            amount = payment.amount,
            paymentChannel = payment.paymentChannel,
            tillOrPaybillNumber = payment.tillOrPaybillNumber,
            accountReference = payment.accountReference,
            rawSmsBody = payment.rawMessage,
            status = status,
            statusMessage = message,
            isSimulated = isSimulated
        )
    }

    private fun sendActualSms(destinationPhone: String, message: String) {
        try {
            val smsManager = SmsManager.getDefault()
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(destinationPhone, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(destinationPhone, null, message, null, null)
            }
        } catch (e: Exception) {
            // Graceful handling if SMS permission is not yet granted
        }
    }
}
