package com.example.engine.simulation

import com.example.data.model.PaymentChannel
import com.example.engine.sms.ParsedMpesaPayment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

object SimulationEngine {

    private val SAMPLE_NAMES = listOf(
        "JOHN KAMAU", "FAITH WANJIKU", "BRIAN OTIENO", "MERCY CHEBET",
        "PETER KIPROP", "ALICE NYAMBURA", "DENNIS MUTUA", "ESTHER ATIENO"
    )

    private val SAMPLE_SAFARICOM_PREFIXES = listOf("0712", "0722", "0790", "0742", "0112")
    private val SAMPLE_AIRTEL_PREFIXES = listOf("0733", "0780", "0101")

    fun generateRandomReceipt(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val prefix = "SIM"
        val rest = (1..7).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "$prefix$rest"
    }

    fun generateRandomPhone(network: String = "SAFARICOM"): String {
        val prefixes = if (network.equals("AIRTEL", ignoreCase = true)) SAMPLE_AIRTEL_PREFIXES else SAMPLE_SAFARICOM_PREFIXES
        val prefix = prefixes.random()
        val suffix = Random.nextInt(100000, 999999)
        return "$prefix$suffix"
    }

    fun generateRandomCustomerName(): String {
        return SAMPLE_NAMES.random()
    }

    fun createMockTillPayment(
        amount: Double = 50.0,
        phone: String = generateRandomPhone(),
        name: String = generateRandomCustomerName(),
        tillNumber: String = "543210",
        customReceipt: String? = null
    ): ParsedMpesaPayment {
        val receipt = customReceipt ?: generateRandomReceipt()
        val timeFormat = SimpleDateFormat("dd/MM/yy 'at' h:mm a", Locale.getDefault())
        val dateStr = timeFormat.format(Date())

        val rawSms = "$receipt Confirmed. You have received Ksh${String.format(Locale.US, "%.2f", amount)} from $name $phone on $dateStr. New M-PESA balance is Ksh15,420.00."

        return ParsedMpesaPayment(
            receipt = receipt,
            amount = amount,
            customerPhone = phone,
            customerName = name,
            paymentChannel = PaymentChannel.BUY_GOODS_TILL,
            tillOrPaybillNumber = tillNumber,
            accountReference = "",
            dateTimeStr = dateStr,
            rawMessage = rawSms,
            isValid = true,
            network = if (phone.startsWith("073") || phone.startsWith("078") || phone.startsWith("010")) "AIRTEL" else "SAFARICOM"
        )
    }

    fun createMockPaybillPayment(
        amount: Double = 100.0,
        phone: String = generateRandomPhone(),
        name: String = generateRandomCustomerName(),
        paybillNumber: String = "400200",
        accountReference: String = "DATA",
        customReceipt: String? = null
    ): ParsedMpesaPayment {
        val receipt = customReceipt ?: generateRandomReceipt()
        val timeFormat = SimpleDateFormat("dd/MM/yy 'at' h:mm a", Locale.getDefault())
        val dateStr = timeFormat.format(Date())

        val rawSms = "$receipt Confirmed. Ksh${String.format(Locale.US, "%.2f", amount)} received from $name $phone on $dateStr. Account Number $accountReference. New M-PESA balance is Ksh18,200.00."

        return ParsedMpesaPayment(
            receipt = receipt,
            amount = amount,
            customerPhone = phone,
            customerName = name,
            paymentChannel = PaymentChannel.PAYBILL,
            tillOrPaybillNumber = paybillNumber,
            accountReference = accountReference,
            dateTimeStr = dateStr,
            rawMessage = rawSms,
            isValid = true,
            network = if (phone.startsWith("073") || phone.startsWith("078") || phone.startsWith("010")) "AIRTEL" else "SAFARICOM"
        )
    }
}
