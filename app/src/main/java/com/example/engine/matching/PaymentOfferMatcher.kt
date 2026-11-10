package com.example.engine.matching

import com.example.data.model.BundleOffer
import com.example.engine.sms.ParsedMpesaPayment

sealed class MatchResult {
    data class Success(val offer: BundleOffer) : MatchResult()
    data class Ambiguous(val candidates: List<BundleOffer>, val reason: String) : MatchResult()
    data class NoMatch(val reason: String) : MatchResult()
}

object PaymentOfferMatcher {

    fun match(payment: ParsedMpesaPayment, activeOffers: List<BundleOffer>): MatchResult {
        if (!payment.isValid) {
            return MatchResult.NoMatch("Invalid M-Pesa payment format or missing phone/amount.")
        }

        // Filter offers matching amount
        val amountMatches = activeOffers.filter { it.amount == payment.amount }
        if (amountMatches.isEmpty()) {
            return MatchResult.NoMatch("No active bundle offer configured for Ksh ${payment.amount}.")
        }

        // Further filter by customer's network (SAFARICOM vs AIRTEL)
        val networkMatches = amountMatches.filter {
            it.network.equals(payment.network, ignoreCase = true)
        }

        val pool = if (networkMatches.isNotEmpty()) networkMatches else amountMatches

        // If only one candidate found in the pool, we have a clear match!
        if (pool.size == 1) {
            return MatchResult.Success(pool.first())
        }

        // Multiple candidates for this amount: Check account reference if provided via PayBill
        if (payment.accountReference.isNotBlank()) {
            val ref = payment.accountReference.lowercase().trim()
            val refMatches = pool.filter { offer ->
                offer.name.lowercase().contains(ref) ||
                offer.bundleQuantity.lowercase().contains(ref) ||
                offer.validity.lowercase().contains(ref)
            }
            if (refMatches.size == 1) {
                return MatchResult.Success(refMatches.first())
            }
        }

        // If prioritized differently, check if highest priority is unique
        val highestPriority = pool.maxOf { it.priority }
        val topPriorityOffers = pool.filter { it.priority == highestPriority }
        if (topPriorityOffers.size == 1) {
            return MatchResult.Success(topPriorityOffers.first())
        }

        // Ambiguous match: Must never execute automatically
        return MatchResult.Ambiguous(
            candidates = pool,
            reason = "Found ${pool.size} different bundles for Ksh ${payment.amount} (${pool.joinToString { it.name }}). Manual assignment required to avoid purchasing incorrect package."
        )
    }
}
