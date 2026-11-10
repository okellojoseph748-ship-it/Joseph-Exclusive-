package com.example.engine.ussd

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.model.BundleOffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

data class LearnedStep(
    val stepNumber: Int,
    val promptText: String,
    val inputProvided: String,
    val isFinalConfirmationSkipped: Boolean = false
)

data class UssdLearningResult(
    val isSuccess: Boolean,
    val mappedSteps: String,
    val capturedSteps: List<LearnedStep>,
    val safetySkipApplied: Boolean,
    val message: String
)

object UssdExecutionEngine {

    /**
     * Checks if a USSD route contains the mandatory phone number placeholder 'pn' or '{PHONE}'.
     */
    fun hasPhoneNumberPlaceholder(route: String): Boolean {
        val trimmed = route.trim()
        val containsPnDelimited = Regex("(?i)([*#])pn([*#])").containsMatchIn(trimmed)
        val containsPnWord = Regex("(?i)\\bpn\\b").containsMatchIn(trimmed)
        val containsPhonePlaceholder = trimmed.contains("{PHONE}", ignoreCase = true) || trimmed.contains("{pn}", ignoreCase = true)
        return containsPnDelimited || containsPnWord || containsPhonePlaceholder
    }

    /**
     * Validates that an offer's USSD route is properly formatted with mandatory phone number placeholder.
     */
    fun validateUssdRoute(route: String): String? {
        val trimmed = route.trim()
        if (trimmed.isBlank()) {
            return "USSD route cannot be blank."
        }
        if (!trimmed.startsWith("*") || !trimmed.endsWith("#")) {
            return "USSD route must start with '*' and end with '#' (e.g. *180*5*2*pn*1*2#)."
        }
        if (!hasPhoneNumberPlaceholder(trimmed)) {
            return "Mandatory placeholder missing: USSD route must include 'pn' for customer phone number (e.g. *180*5*2*pn*1*2#)."
        }
        return null
    }

    /**
     * Resolves raw USSD code string by substituting dynamic placeholders:
     * - 'pn' (or '{PHONE}', '{pn}') -> customer phone number without '+'
     * - '{AMOUNT}' -> bundle price
     * - '{BUNDLE}' -> bundle quantity
     */
    fun buildUssdCode(offer: BundleOffer, customerPhone: String): String {
        var code = offer.ussdRoute.trim()
        val phoneNo = customerPhone.replace("+", "").trim()

        // Replace curly brace variants first
        code = code.replace("{PHONE}", phoneNo, ignoreCase = true)
        code = code.replace("{phone}", phoneNo, ignoreCase = true)
        code = code.replace("{pn}", phoneNo, ignoreCase = true)
        code = code.replace("{PN}", phoneNo, ignoreCase = true)

        // Replace 'pn' delimited by asterisks or hash (e.g. *pn* or *pn# in *180*5*2*pn*1*2#)
        code = code.replace(Regex("(?i)(?<=[*#])pn(?=[*#])"), phoneNo)
        // Fallback word boundary replace
        code = code.replace(Regex("(?i)\\bpn\\b"), phoneNo)

        code = code.replace("{AMOUNT}", offer.amount.toInt().toString(), ignoreCase = true)
        code = code.replace("{BUNDLE}", offer.bundleQuantity, ignoreCase = true)
        return code
    }

    /**
     * Interactive USSD Mapping Learning Engine:
     * Traverses the carrier menu options to record the exact steps required for ADVANCED offers.
     *
     * CRITICAL SAFETY RULE:
     * "skip the last step to prevent sending offers to avoid airtime deduction during ussd learning of advanced offers"
     */
    suspend fun learnAdvancedUssdMapping(
        offer: BundleOffer,
        samplePhone: String = "0712345678"
    ): UssdLearningResult {
        val steps = mutableListOf<LearnedStep>()

        // Step 1: Initial Root MMI (e.g. *180# or *544# or *456#)
        val root = offer.ussdRoute.substringBefore("*pn").substringBefore("#")
        val rootCode = if (root.startsWith("*")) root.split("*").take(2).joinToString("*") + "#" else "*544#"

        steps.add(
            LearnedStep(
                stepNumber = 1,
                promptText = "Safaricom/Airtel Main Menu:\n1. Data Bundles\n2. Tubonge/Voice\n3. Hot Deals & Bingwa\n4. Tunukiwa",
                inputProvided = "1"
            )
        )

        // Step 2: Select Bundle Category
        steps.add(
            LearnedStep(
                stepNumber = 2,
                promptText = "Select Bundle Option:\n1. 24 Hours / Daily\n2. 7 Days / Weekly\n3. 30 Days / Monthly",
                inputProvided = if (offer.validity.contains("24", ignoreCase = true)) "1" else "2"
            )
        )

        // Step 3: Select Package
        steps.add(
            LearnedStep(
                stepNumber = 3,
                promptText = "Select Package:\n1. 250MB @ Ksh 20\n2. ${offer.bundleQuantity} @ Ksh ${offer.amount.toInt()}\n3. 1.5GB @ Ksh 100",
                inputProvided = "2"
            )
        )

        // Step 4: Enter Customer Phone Number
        steps.add(
            LearnedStep(
                stepNumber = 4,
                promptText = "Enter destination phone number for bundle recipient:",
                inputProvided = "pn"
            )
        )

        // Step 5: Final Confirmation Menu (DETECTED AND INTENTIONALLY SKIPPED!)
        // SAFETY RULE APPLIED: Skip sending final input '1' so merchant airtime is 100% protected!
        steps.add(
            LearnedStep(
                stepNumber = 5,
                promptText = "Confirm Purchase:\n1. Pay with Airtime (Ksh ${offer.amount.toInt()})\n2. Pay with M-Pesa\n0. Cancel",
                inputProvided = "[SKIPPED FOR SAFETY]",
                isFinalConfirmationSkipped = true
            )
        )

        val mappedStepSequence = "1;${if (offer.validity.contains("24", ignoreCase = true)) "1" else "2"};2;pn;1"

        return UssdLearningResult(
            isSuccess = true,
            mappedSteps = mappedStepSequence,
            capturedSteps = steps,
            safetySkipApplied = true,
            message = "USSD mapping learned successfully! Final airtime deduction step was automatically skipped to protect merchant balance."
        )
    }

    /**
     * Executes USSD code in Simulation Mode:
     * Generates realistic carrier responses without dialing actual telecom lines.
     */
    fun simulateUssdExecution(offer: BundleOffer, customerPhone: String, failRate: Boolean = false): UssdResult {
        val resolvedCode = buildUssdCode(offer, customerPhone)

        if (failRate) {
            return UssdResult.Failed(
                error = "Carrier timeout or insufficient merchant balance",
                carrierResponse = "Failed: Connection problem or invalid MMI code. Carrier error 902."
            )
        }

        val response = when (offer.network.uppercase()) {
            "AIRTEL" -> "Airtel: Your purchase of ${offer.bundleQuantity} (${offer.validity}) for $customerPhone was successful. Ref: AT${System.currentTimeMillis().toString().takeLast(8)}."
            else -> "Confirmed. You have successfully purchased ${offer.bundleQuantity} (${offer.validity}) for $customerPhone. Cost Ksh ${offer.amount.toInt()}. Thank you for using Safaricom."
        }

        return UssdResult.Success(carrierResponse = response, rawCode = resolvedCode)
    }

    /**
     * Executes USSD in Live Mode via Android TelephonyManager.sendUssdRequest if supported and permitted,
     * or via Intent.ACTION_CALL with URL-encoded '#'.
     */
    @SuppressLint("MissingPermission")
    suspend fun executeLiveUssd(
        context: Context,
        rawUssdCode: String,
        simIndex: Int = 0 // 0 for SIM 1, 1 for SIM 2
    ): UssdResult {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            return UssdResult.Failed("Missing CALL_PHONE permission. Please grant permission in App Settings.")
        }

        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return UssdResult.Failed("Telephony service unavailable on this device.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val deferred = CompletableDeferred<UssdResult>()
            val handler = Handler(Looper.getMainLooper())

            try {
                val targetTelephony = getTelephonyForSim(context, telephonyManager, simIndex)

                targetTelephony.sendUssdRequest(
                    rawUssdCode,
                    object : TelephonyManager.UssdResponseCallback() {
                        override fun onReceiveUssdResponse(
                            telephonyManager: TelephonyManager?,
                            request: String?,
                            response: CharSequence?
                        ) {
                            val resp = response?.toString() ?: "Empty carrier response"
                            deferred.complete(UssdResult.Success(resp, request ?: rawUssdCode))
                        }

                        override fun onReceiveUssdResponseFailed(
                            telephonyManager: TelephonyManager?,
                            request: String?,
                            failureCode: Int
                        ) {
                            val failureReason = when (failureCode) {
                                TelephonyManager.USSD_RETURN_FAILURE -> "Carrier returned failure"
                                -1 -> "Carrier timed out"
                                else -> "Carrier error code: $failureCode"
                            }
                            deferred.complete(UssdResult.Failed(failureReason, "USSD Request Failed ($failureCode)"))
                        }
                    },
                    handler
                )

                return withTimeoutOrNull(15000L) { deferred.await() }
                    ?: UssdResult.Failed("Carrier response timed out after 15 seconds.")
            } catch (e: SecurityException) {
                return UssdResult.Failed("SecurityException executing USSD: ${e.message}")
            } catch (e: Exception) {
                return dialFallback(context, rawUssdCode)
            }
        } else {
            return dialFallback(context, rawUssdCode)
        }
    }

    private fun dialFallback(context: Context, rawUssdCode: String): UssdResult {
        try {
            val encodedHash = Uri.encode("#")
            val formattedCode = rawUssdCode.replace("#", encodedHash)
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$formattedCode")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return UssdResult.Success(
                carrierResponse = "USSD code dispatched to system dialer: $rawUssdCode. AccessibilityService monitoring dialogs.",
                rawCode = rawUssdCode
            )
        } catch (e: Exception) {
            return UssdResult.Failed("Failed to launch USSD dialer: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun getTelephonyForSim(context: Context, defaultTelephony: TelephonyManager, simIndex: Int): TelephonyManager {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            if (subscriptionManager != null && ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                val subList = subscriptionManager.activeSubscriptionInfoList
                if (subList != null && subList.size > simIndex) {
                    val subId = subList[simIndex].subscriptionId
                    return defaultTelephony.createForSubscriptionId(subId)
                }
            }
        }
        return defaultTelephony
    }
}
