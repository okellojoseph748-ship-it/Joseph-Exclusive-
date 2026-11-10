package com.example.engine.sms

import com.example.data.model.PaymentChannel
import java.util.regex.Pattern

data class ParsedMpesaPayment(
    val receipt: String,
    val amount: Double,
    val customerPhone: String,
    val customerName: String,
    val paymentChannel: PaymentChannel,
    val tillOrPaybillNumber: String,
    val accountReference: String,
    val dateTimeStr: String,
    val rawMessage: String,
    val isValid: Boolean,
    val network: String = "SAFARICOM"
)

data class ParsedMpesaReversal(
    val receipt: String,
    val amount: Double,
    val customerPhone: String = "",
    val reason: String = "Reversal completed",
    val rawMessage: String = "",
    val isValid: Boolean = false
)

object MpesaSmsParser {

    // Regex for M-Pesa reversal message:
    // e.g. "Reversal of transaction QA12BC34DE has been completed. Ksh50.00 has been debited from your M-PESA account..."
    // e.g. "Transaction QA12BC34DE has been reversed. Ksh 50.00 has been debited..."
    private val REVERSAL_PATTERN = Pattern.compile(
        "(?:Reversal of transaction|Transaction)\\s+([A-Z0-9]{8,12}).*?(?:reversed|completed).*?(?:Ksh|KES)[.\\s]*([0-9,]+(?:\\.[0-9]{2})?)",
        Pattern.CASE_INSENSITIVE
    )

    // Regex for M-Pesa receipt code (e.g. TLX94K28ZQ, QA83KL19MN, SJ58917812)
    private val RECEIPT_PATTERN = Pattern.compile("^([A-Z0-9]{8,12})\\s+Confirmed\\.", Pattern.CASE_INSENSITIVE)

    // Regex for Amount: Ksh50.00 or Ksh 100 or Ksh. 250.00
    private val AMOUNT_PATTERN = Pattern.compile("(?:Ksh|KES)[.\\s]*([0-9,]+(?:\\.[0-9]{2})?)", Pattern.CASE_INSENSITIVE)

    // Regex for Phone Number (Kenyan formats)
    private val PHONE_PATTERN = Pattern.compile("(?:\\+?254|0)?(7[0-9]{8}|1[0-9]{8})")

    // Buy Goods / Till Pattern:
    // e.g. "TLX94K28ZQ Confirmed. You have received Ksh50.00 from JOHN KAMAU 0712345678 on 10/11/26 at 11:30 AM"
    private val TILL_PATTERN = Pattern.compile(
        "([A-Z0-9]{8,12})\\s+Confirmed\\..*?(?:received|paid)\\s+Ksh[.\\s]*([0-9,]+(?:\\.[0-9]{2})?)\\s+from\\s+([A-Za-z\\s'-]+?)\\s+((?:\\+?254|0)?(?:7|1)[0-9]{8})\\s+on\\s+([0-9/]+)\\s+at\\s+([0-9:APMapm\\s]+)",
        Pattern.CASE_INSENSITIVE
    )

    // PayBill Pattern:
    // e.g. "QA83KL19MN Confirmed. Ksh100.00 received from JANE DOE 0722334455 on 10/11/26 at 12:15 PM"
    private val PAYBILL_PATTERN = Pattern.compile(
        "([A-Z0-9]{8,12})\\s+Confirmed\\..*?Ksh[.\\s]*([0-9,]+(?:\\.[0-9]{2})?)\\s+received\\s+from\\s+([A-Za-z\\s'-]+?)\\s+((?:\\+?254|0)?(?:7|1)[0-9]{8})\\s+on\\s+([0-9/]+)\\s+at\\s+([0-9:APMapm\\s]+)",
        Pattern.CASE_INSENSITIVE
    )

    private val ACCOUNT_PATTERN = Pattern.compile(
        "Account(?:\\s+Number|\\s+No)?[.:\\s]+([A-Za-z0-9_-]+)",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Standardises Kenyan phone numbers to local 10-digit format: 07XXXXXXXX or 01XXXXXXXX
     */
    fun normalizePhoneNumber(rawPhone: String): String {
        val clean = rawPhone.replace("[^0-9+]".toRegex(), "")
        return when {
            clean.startsWith("+254") && clean.length == 13 -> "0" + clean.substring(4)
            clean.startsWith("254") && clean.length == 12 -> "0" + clean.substring(3)
            clean.startsWith("0") && clean.length == 10 -> clean
            clean.length == 9 && (clean.startsWith("7") || clean.startsWith("1")) -> "0$clean"
            else -> clean
        }
    }

    /**
     * Converts local 07XXXXXXXX to international +2547XXXXXXXX
     */
    fun toInternationalFormat(normalizedPhone: String): String {
        return if (normalizedPhone.startsWith("0") && normalizedPhone.length == 10) {
            "+254" + normalizedPhone.substring(1)
        } else if (normalizedPhone.startsWith("+254")) {
            normalizedPhone
        } else if (normalizedPhone.startsWith("254")) {
            "+$normalizedPhone"
        } else {
            normalizedPhone
        }
    }

    /**
     * Detects network carrier based on Kenyan telecom phone prefixes:
     * Safaricom: 070, 071, 072, 0740-0743, 0745, 0746, 0748, 0757-0759, 0768, 0769, 079, 0110-0115
     * Airtel: 073, 0750-0756, 078, 0100-0102
     * Telkom: 077
     */
    fun detectNetwork(phone: String): String {
        val norm = normalizePhoneNumber(phone)
        if (norm.length >= 4) {
            val p3 = norm.substring(0, 3)
            val p4 = norm.substring(0, 4)

            if (p3 in listOf("070", "071", "072", "079")) return "SAFARICOM"
            if (p3 in listOf("073", "078")) return "AIRTEL"
            if (p3 == "077") return "TELKOM"

            // 01X series
            if (p3 == "011") return "SAFARICOM"
            if (p3 == "010") return "AIRTEL"

            // 074X series
            if (p4 in listOf("0740", "0741", "0742", "0743", "0745", "0746", "0748", "0757", "0758", "0759", "0768", "0769")) {
                return "SAFARICOM"
            }
            if (p4 in listOf("0750", "0751", "0752", "0753", "0754", "0755", "0756")) {
                return "AIRTEL"
            }
        }
        return "SAFARICOM" // Default predominant carrier in Kenya
    }

    /**
     * Parses an incoming SMS message.
     */
    fun parse(smsBody: String, senderAddress: String = "MPESA"): ParsedMpesaPayment? {
        val trimmed = smsBody.trim()

        // Fast check for M-Pesa notification keywords
        if (!trimmed.contains("Confirmed", ignoreCase = true) && !trimmed.contains("received", ignoreCase = true)) {
            return null
        }

        // Try PayBill pattern first
        val paybillMatcher = PAYBILL_PATTERN.matcher(trimmed)
        if (paybillMatcher.find()) {
            val receipt = paybillMatcher.group(1)?.uppercase() ?: ""
            val amountStr = paybillMatcher.group(2)?.replace(",", "") ?: "0"
            val senderName = paybillMatcher.group(3)?.trim() ?: ""
            val phoneRaw = paybillMatcher.group(4) ?: ""
            val date = paybillMatcher.group(5) ?: ""
            val time = paybillMatcher.group(6)?.trim() ?: ""
            val accountMatcher = ACCOUNT_PATTERN.matcher(trimmed)
            val accountRef = if (accountMatcher.find()) accountMatcher.group(1)?.trim() ?: "" else ""

            val amount = amountStr.toDoubleOrNull() ?: 0.0
            val normPhone = normalizePhoneNumber(phoneRaw)

            return ParsedMpesaPayment(
                receipt = receipt,
                amount = amount,
                customerPhone = normPhone,
                customerName = cleanName(senderName),
                paymentChannel = PaymentChannel.PAYBILL,
                tillOrPaybillNumber = "",
                accountReference = accountRef,
                dateTimeStr = "$date $time",
                rawMessage = trimmed,
                isValid = receipt.isNotEmpty() && amount > 0 && normPhone.length >= 10,
                network = detectNetwork(normPhone)
            )
        }

        // Try Till / Buy Goods pattern
        val tillMatcher = TILL_PATTERN.matcher(trimmed)
        if (tillMatcher.find()) {
            val receipt = tillMatcher.group(1)?.uppercase() ?: ""
            val amountStr = tillMatcher.group(2)?.replace(",", "") ?: "0"
            val senderName = tillMatcher.group(3)?.trim() ?: ""
            val phoneRaw = tillMatcher.group(4) ?: ""
            val date = tillMatcher.group(5) ?: ""
            val time = tillMatcher.group(6)?.trim() ?: ""

            val amount = amountStr.toDoubleOrNull() ?: 0.0
            val normPhone = normalizePhoneNumber(phoneRaw)

            return ParsedMpesaPayment(
                receipt = receipt,
                amount = amount,
                customerPhone = normPhone,
                customerName = cleanName(senderName),
                paymentChannel = PaymentChannel.BUY_GOODS_TILL,
                tillOrPaybillNumber = "",
                accountReference = "",
                dateTimeStr = "$date $time",
                rawMessage = trimmed,
                isValid = receipt.isNotEmpty() && amount > 0 && normPhone.length >= 10,
                network = detectNetwork(normPhone)
            )
        }

        // Fallback robust multi-regex extraction
        val receiptMatcher = RECEIPT_PATTERN.matcher(trimmed)
        val amountMatcher = AMOUNT_PATTERN.matcher(trimmed)
        val phoneMatcher = PHONE_PATTERN.matcher(trimmed)

        val receipt = if (receiptMatcher.find()) receiptMatcher.group(1)?.uppercase() ?: "" else ""
        val amount = if (amountMatcher.find()) {
            amountMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
        } else 0.0
        val rawPhone = if (phoneMatcher.find()) phoneMatcher.group(0) ?: "" else ""
        val normPhone = normalizePhoneNumber(rawPhone)

        val channel = when {
            trimmed.contains("Pay Bill", ignoreCase = true) || trimmed.contains("PayBill", ignoreCase = true) || trimmed.contains("Account", ignoreCase = true) -> PaymentChannel.PAYBILL
            trimmed.contains("Buy Goods", ignoreCase = true) || trimmed.contains("Till", ignoreCase = true) -> PaymentChannel.BUY_GOODS_TILL
            else -> PaymentChannel.BUY_GOODS_TILL
        }

        if (receipt.isNotEmpty() && amount > 0 && normPhone.length >= 10) {
            return ParsedMpesaPayment(
                receipt = receipt,
                amount = amount,
                customerPhone = normPhone,
                customerName = extractNameFallback(trimmed),
                paymentChannel = channel,
                tillOrPaybillNumber = "",
                accountReference = "",
                dateTimeStr = "Recent",
                rawMessage = trimmed,
                isValid = true,
                network = detectNetwork(normPhone)
            )
        }

        return null
    }

    private fun cleanName(name: String): String {
        return name.replace(Regex("(from|on|at|new|balance|Ksh|07[0-9]+|01[0-9]+)", RegexOption.IGNORE_CASE), "")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    private fun extractNameFallback(body: String): String {
        val fromIndex = body.indexOf("from ", ignoreCase = true)
        if (fromIndex != -1) {
            val sub = body.substring(fromIndex + 5)
            val parts = sub.split(" ")
            val nameParts = mutableListOf<String>()
            for (p in parts) {
                if (p.matches(Regex("^[0-9+].*")) || p.equals("on", ignoreCase = true)) break
                if (p.isNotBlank()) nameParts.add(p)
            }
            if (nameParts.isNotEmpty()) {
                return nameParts.take(3).joinToString(" ")
            }
        }
        return "CUSTOMER"
    }

    /**
     * Parses an incoming M-Pesa reversal SMS notification.
     * e.g. "Reversal of transaction QA12BC34DE has been completed. Ksh50.00 has been debited from your M-PESA account..."
     */
    fun parseReversal(smsBody: String): ParsedMpesaReversal? {
        val trimmed = smsBody.trim()
        if (!trimmed.contains("reversal", ignoreCase = true) && !trimmed.contains("reversed", ignoreCase = true)) {
            return null
        }

        val matcher = REVERSAL_PATTERN.matcher(trimmed)
        if (matcher.find()) {
            val receipt = matcher.group(1)?.uppercase() ?: ""
            val amountStr = matcher.group(2)?.replace(",", "") ?: "0"
            val amount = amountStr.toDoubleOrNull() ?: 0.0

            if (receipt.isNotBlank() && amount > 0) {
                return ParsedMpesaReversal(
                    receipt = receipt,
                    amount = amount,
                    reason = "M-Pesa Reversal completed by Safaricom",
                    rawMessage = trimmed,
                    isValid = true
                )
            }
        }

        // Fallback: look for receipt code and Ksh amount if "reversed" is present
        val receiptMatcher = Pattern.compile("([A-Z0-9]{8,12})").matcher(trimmed)
        val amountMatcher = AMOUNT_PATTERN.matcher(trimmed)
        if (receiptMatcher.find() && amountMatcher.find()) {
            val receipt = receiptMatcher.group(1) ?: ""
            val amount = amountMatcher.group(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
            if (receipt.length >= 8 && amount > 0) {
                return ParsedMpesaReversal(
                    receipt = receipt,
                    amount = amount,
                    reason = "M-Pesa reversal notice",
                    rawMessage = trimmed,
                    isValid = true
                )
            }
        }

        return null
    }
}
