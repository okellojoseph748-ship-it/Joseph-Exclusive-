package com.example.engine.sms

import java.util.regex.Pattern

data class FilterEvaluationResult(
    val isMpesa: Boolean,
    val reason: String,
    val matchedKeywords: List<String> = emptyList(),
    val senderAccepted: Boolean = false
)

object MpesaSmsFilter {

    // Standard Safaricom M-Pesa Sender Identifiers
    private val KNOWN_MPESA_SENDERS = listOf(
        "MPESA", "M-PESA", "MPESASMS", "SAFARICOM", "M_PESA"
    )

    // Primary M-Pesa Receipt Pattern (e.g. TLX94K28ZQ, QA83KL19MN, SJ58917812)
    private val RECEIPT_PREFIX_PATTERN = Pattern.compile("^[A-Z0-9]{8,12}\\s+Confirmed\\.", Pattern.CASE_INSENSITIVE)

    // Key payment phrases present in authentic Safaricom M-Pesa messages
    private val MANDATORY_KEYWORDS = listOf(
        "Confirmed.",
        "M-PESA balance",
        "balance is Ksh"
    )

    // Transaction action keywords
    private val ACTION_KEYWORDS = listOf(
        "You have received",
        "received from",
        "paid to",
        "sent to",
        "Buy Goods",
        "Pay Bill",
        "Paybill",
        "Account Number"
    )

    /**
     * Determines whether an incoming SMS is an authentic M-Pesa payment notification.
     * Evaluates both the originating sender address and message structure.
     */
    fun evaluate(
        senderAddress: String,
        messageBody: String,
        customWhitelist: List<String> = emptyList()
    ): FilterEvaluationResult {
        val trimmedSender = senderAddress.trim().uppercase()
        val trimmedBody = messageBody.trim()

        if (trimmedBody.isBlank()) {
            return FilterEvaluationResult(false, "Message body is empty.")
        }

        // Check sender address
        val senderMatches = KNOWN_MPESA_SENDERS.any { trimmedSender.contains(it) } ||
                customWhitelist.any { it.isNotBlank() && trimmedSender.contains(it.trim().uppercase()) } ||
                trimmedSender.matches(Regex("^[0-9]{5,6}$")) // Kenyan 5-6 digit shortcodes

        // Check receipt code prefix (every real M-Pesa notification begins with the transaction code)
        val hasReceiptPrefix = RECEIPT_PREFIX_PATTERN.matcher(trimmedBody).find()

        // Check for Kenyan Shilling payment amount
        val hasKshAmount = trimmedBody.contains("Ksh", ignoreCase = true) || trimmedBody.contains("KES", ignoreCase = true)

        // Check for M-Pesa keywords
        val matchedMandatory = MANDATORY_KEYWORDS.filter { trimmedBody.contains(it, ignoreCase = true) }
        val matchedActions = ACTION_KEYWORDS.filter { trimmedBody.contains(it, ignoreCase = true) }

        val allMatched = matchedMandatory + matchedActions

        // High confidence filter condition:
        // 1. Must contain "Confirmed." and "Ksh"
        // 2. Must contain an action phrase ("received from" or "You have received" or "Pay Bill" or "Buy Goods")
        // 3. Must have a valid receipt pattern or originate from a whitelisted M-Pesa sender
        val isConfirmed = trimmedBody.contains("Confirmed", ignoreCase = true)
        val hasAction = matchedActions.isNotEmpty()

        if (isConfirmed && hasKshAmount && hasAction && (hasReceiptPrefix || senderMatches)) {
            return FilterEvaluationResult(
                isMpesa = true,
                reason = "Valid M-Pesa payment notification detected.",
                matchedKeywords = allMatched,
                senderAccepted = senderMatches
            )
        }

        val missing = mutableListOf<String>()
        if (!isConfirmed) missing.add("Missing 'Confirmed.'")
        if (!hasKshAmount) missing.add("Missing 'Ksh' amount")
        if (!hasAction) missing.add("Missing action phrase (received/paid)")
        if (!hasReceiptPrefix && !senderMatches) missing.add("Unknown sender ($senderAddress) and missing M-Pesa receipt prefix")

        return FilterEvaluationResult(
            isMpesa = false,
            reason = "Rejected non-M-Pesa SMS: ${missing.joinToString("; ")}",
            matchedKeywords = allMatched,
            senderAccepted = senderMatches
        )
    }

    /**
     * Quick boolean check.
     */
    fun isMpesaNotification(senderAddress: String, messageBody: String): Boolean {
        return evaluate(senderAddress, messageBody).isMpesa
    }
}
