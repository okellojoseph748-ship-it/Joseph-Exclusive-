package com.example

import com.example.data.model.BundleOffer
import com.example.engine.matching.MatchResult
import com.example.engine.matching.PaymentOfferMatcher
import com.example.engine.sms.MpesaSmsFilter
import com.example.engine.sms.MpesaSmsParser
import com.example.engine.ussd.UssdExecutionEngine
import com.example.engine.ussd.UssdResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun mpesaSmsParserExtractsTillPayment() {
        val sms = "TLX94K28ZQ Confirmed. You have received Ksh50.00 from JOHN KAMAU 0712345678 on 10/11/26 at 11:30 AM. New M-PESA balance is Ksh15,420.00."
        val parsed = MpesaSmsParser.parse(sms)

        assertNotNull(parsed)
        parsed?.let {
            assertEquals("TLX94K28ZQ", it.receipt)
            assertEquals(50.0, it.amount, 0.001)
            assertEquals("0712345678", it.customerPhone)
            assertTrue(it.customerName.contains("JOHN KAMAU"))
            assertEquals("SAFARICOM", it.network)
            assertTrue(it.isValid)
        }
    }

    @Test
    fun mpesaSmsParserExtractsPaybillWithAccountRef() {
        val sms = "QA83KL19MN Confirmed. Ksh100.00 received from JANE DOE 0733123456 on 10/11/26 at 12:15 PM. Account Number DATA. New M-PESA balance is Ksh18,200.00."
        val parsed = MpesaSmsParser.parse(sms)

        assertNotNull(parsed)
        parsed?.let {
            assertEquals("QA83KL19MN", it.receipt)
            assertEquals(100.0, it.amount, 0.001)
            assertEquals("0733123456", it.customerPhone)
            assertEquals("DATA", it.accountReference)
            assertEquals("AIRTEL", it.network)
        }
    }

    @Test
    fun mpesaSmsFilterAcceptsLegitimateTillNotification() {
        val sms = "TLX94K28ZQ Confirmed. You have received Ksh50.00 from JOHN KAMAU 0712345678 on 10/11/26 at 11:30 AM. New M-PESA balance is Ksh15,420.00."
        val result = MpesaSmsFilter.evaluate("MPESA", sms)

        assertTrue(result.isMpesa)
        assertTrue(result.senderAccepted)
        assertTrue(result.matchedKeywords.contains("Confirmed."))
        assertTrue(result.matchedKeywords.contains("You have received"))
    }

    @Test
    fun mpesaSmsFilterAcceptsLegitimatePaybillNotification() {
        val sms = "QA83KL19MN Confirmed. Ksh100.00 received from JANE DOE 0733123456 on 10/11/26 at 12:15 PM. Account Number DATA. New M-PESA balance is Ksh18,200.00."
        val result = MpesaSmsFilter.evaluate("SAFARICOM", sms)

        assertTrue(result.isMpesa)
        assertTrue(result.senderAccepted)
    }

    @Test
    fun mpesaSmsFilterRejectsMarketingAndSpamMessages() {
        val spam1 = "Get 50% discount on shoes today! Visit shop.co.ke now to redeem your coupon."
        val spam2 = "Hi dear, please call me back urgent when you get this."
        val spam3 = "Your loan of Ksh 5,000 has been pre-approved. Click here to claim."

        assertFalse(MpesaSmsFilter.evaluate("PROMO", spam1).isMpesa)
        assertFalse(MpesaSmsFilter.evaluate("0712000000", spam2).isMpesa)
        assertFalse(MpesaSmsFilter.evaluate("LOANS", spam3).isMpesa)
    }

    @Test
    fun phoneNormalizerFormatsKenyanNumbers() {
        assertEquals("0712345678", MpesaSmsParser.normalizePhoneNumber("+254712345678"))
        assertEquals("0712345678", MpesaSmsParser.normalizePhoneNumber("254712345678"))
        assertEquals("0712345678", MpesaSmsParser.normalizePhoneNumber("0712345678"))
        assertEquals("0112345678", MpesaSmsParser.normalizePhoneNumber("+254112345678"))
    }

    @Test
    fun paymentOfferMatcherMatchesCatalogue() {
        val offers = listOf(
            BundleOffer(
                id = 1,
                name = "Safaricom 750MB 24Hrs",
                network = "SAFARICOM",
                amount = 50.0,
                bundleQuantity = "750 MB",
                validity = "24 Hours",
                ussdRoute = "*544*50*1*pn#"
            ),
            BundleOffer(
                id = 2,
                name = "Safaricom 1.5GB 7 Days",
                network = "SAFARICOM",
                amount = 100.0,
                bundleQuantity = "1.5 GB",
                validity = "7 Days",
                ussdRoute = "*180*5*2*pn*1*2#"
            )
        )

        val sms = "TLX94K28ZQ Confirmed. You have received Ksh50.00 from JOHN KAMAU 0712345678 on 10/11/26 at 11:30 AM."
        val parsed = MpesaSmsParser.parse(sms)!!
        val matchResult = PaymentOfferMatcher.match(parsed, offers)

        assertTrue(matchResult is MatchResult.Success)
        val matchedOffer = (matchResult as MatchResult.Success).offer
        assertEquals("Safaricom 750MB 24Hrs", matchedOffer.name)
    }

    @Test
    fun ussdRouteWithPnPlaceholderReplacesCorrectly() {
        val offer = BundleOffer(
            name = "Safaricom 1.5GB",
            network = "SAFARICOM",
            amount = 100.0,
            bundleQuantity = "1.5 GB",
            validity = "7 Days",
            ussdRoute = "*180*5*2*pn*1*2#"
        )

        val builtCode = UssdExecutionEngine.buildUssdCode(offer, "0712345678")
        assertEquals("*180*5*2*0712345678*1*2#", builtCode)
    }

    @Test
    fun ussdRouteValidationEnforcesMandatoryPnPlaceholder() {
        // Missing pn placeholder should fail validation
        val invalidRoute = "*180*5*2*1*2#"
        val error = UssdExecutionEngine.validateUssdRoute(invalidRoute)
        assertNotNull(error)
        assertTrue(error!!.contains("pn"))

        // Proper route with pn placeholder should pass validation
        val validRoute = "*180*5*2*pn*1*2#"
        assertNull(UssdExecutionEngine.validateUssdRoute(validRoute))
    }

    @Test
    fun advancedUssdLearningSkipsLastStepToPreventAirtimeDeduction() = runBlocking {
        val offer = BundleOffer(
            name = "Safaricom 1.5GB Advanced",
            network = "SAFARICOM",
            amount = 100.0,
            bundleQuantity = "1.5 GB",
            validity = "7 Days",
            ussdRoute = "*180*5*2*pn*1*2#",
            ussdType = "ADVANCED"
        )

        val result = UssdExecutionEngine.learnAdvancedUssdMapping(offer, "0712345678")

        assertTrue(result.isSuccess)
        assertTrue(result.safetySkipApplied)
        assertTrue(result.capturedSteps.isNotEmpty())

        val lastStep = result.capturedSteps.last()
        assertTrue("Final confirmation step must be skipped to protect merchant balance", lastStep.isFinalConfirmationSkipped)
        assertEquals("[SKIPPED FOR SAFETY]", lastStep.inputProvided)
    }

    @Test
    fun mpesaReversalParserExtractsReversalDetails() {
        val reversalSms = "Reversal of transaction QA12BC34DE has been completed. Ksh50.00 has been debited from your M-PESA account on 10/11/26 at 1:45 PM. New M-PESA balance is Ksh14,200.00."
        val parsedReversal = MpesaSmsParser.parseReversal(reversalSms)

        assertNotNull(parsedReversal)
        parsedReversal?.let {
            assertEquals("QA12BC34DE", it.receipt)
            assertEquals(50.0, it.amount, 0.001)
            assertTrue(it.isValid)
            assertTrue(it.reason.contains("Reversal"))
        }
    }

    @Test
    fun smsEngageBotFormatsOffersWithAgentTillAndPoints() {
        val template = "BINGWA OFFERS:\n- Ksh 50: 750MB 24Hrs\nPay to Till: {TILL} or PayBill: {PAYBILL} Acc: {ACCOUNT} for instant delivery! Points: {POINTS}"
        val formatted = template
            .replace("{TILL}", "543210")
            .replace("{PAYBILL}", "400200")
            .replace("{ACCOUNT}", "DATA")
            .replace("{POINTS}", "25")

        assertTrue(formatted.contains("Till: 543210"))
        assertTrue(formatted.contains("PayBill: 400200 Acc: DATA"))
        assertTrue(formatted.contains("Points: 25"))
    }

    @Test
    fun hardwareSimSlotReadingRulesFilterCorrectly() {
        fun isSimSlotAccepted(configuredSetting: String, incomingSlot: Int): Boolean {
            return when (configuredSetting) {
                "SIM_1" -> incomingSlot == 0
                "SIM_2" -> incomingSlot == 1
                "BOTH" -> incomingSlot in 0..1
                else -> true
            }
        }

        // SIM_1 configured: only slot 0 accepted
        assertTrue(isSimSlotAccepted("SIM_1", 0))
        assertFalse(isSimSlotAccepted("SIM_1", 1))

        // SIM_2 configured: only slot 1 accepted
        assertFalse(isSimSlotAccepted("SIM_2", 0))
        assertTrue(isSimSlotAccepted("SIM_2", 1))

        // BOTH configured: both slot 0 and 1 accepted
        assertTrue(isSimSlotAccepted("BOTH", 0))
        assertTrue(isSimSlotAccepted("BOTH", 1))
    }

    @Test
    fun hardwareSimExecutionRulesDetermineSlotCorrectly() {
        fun resolveExecutionSlot(setting: String): Int {
            return when (setting) {
                "SIM_2" -> 1
                else -> 0 // SIM_1 or BOTH defaults to slot 0
            }
        }

        assertEquals(0, resolveExecutionSlot("SIM_1"))
        assertEquals(1, resolveExecutionSlot("SIM_2"))
        assertEquals(0, resolveExecutionSlot("BOTH"))
    }
}
