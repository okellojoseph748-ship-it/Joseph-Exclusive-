package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.BingwaRepository
import com.example.engine.TransactionPipeline
import com.example.engine.sms.MpesaSmsFilter
import com.example.engine.sms.MpesaSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MpesaSmsReceiver : BroadcastReceiver() {

    companion object {
        const val PAYMENT_CHANNEL_ID = "bingwa_payment_notifications"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION &&
            action != "android.provider.Telephony.SMS_DELIVER") {
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Concatenate multi-part SMS messages
        val fullBody = StringBuilder()
        var sender = ""
        for (sms in messages) {
            fullBody.append(sms.displayMessageBody)
            if (sender.isBlank()) {
                sender = sms.displayOriginatingAddress ?: ""
            }
        }

        val bodyText = fullBody.toString()
        val pendingResult = goAsync()

        // Extract incoming SIM slot from intent extras (standard across dual-SIM Android OEMs)
        val slotFromExtra = intent.getIntExtra("slot", -1)
        val simSlotFromExtra = intent.getIntExtra("simSlot", -1)
        val phoneFromExtra = intent.getIntExtra("phone", -1)
        val slotIndexExtra = intent.getIntExtra("android.telephony.extra.SLOT_INDEX", -1)

        val incomingSimSlot = when {
            slotFromExtra in 0..1 -> slotFromExtra
            simSlotFromExtra in 0..1 -> simSlotFromExtra
            phoneFromExtra in 0..1 -> phoneFromExtra
            slotIndexExtra in 0..1 -> slotIndexExtra
            else -> -1
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = BingwaRepository(context.applicationContext)

                // Check merchant's configured M-Pesa SMS Reading SIM slot (SIM 1, SIM 2, or BOTH)
                val allowedSimReading = repository.getSetting("MPESA_SMS_READING_SIM") ?: "BOTH"
                if (incomingSimSlot != -1) {
                    if (allowedSimReading == "SIM_1" && incomingSimSlot != 0) {
                        repository.log(
                            level = "INFO",
                            tag = "SMS_SIM_FILTER",
                            message = "Ignored incoming SMS on SIM 2 (Slot $incomingSimSlot): Merchant configured M-Pesa reading for SIM 1 only."
                        )
                        return@launch
                    }
                    if (allowedSimReading == "SIM_2" && incomingSimSlot != 1) {
                        repository.log(
                            level = "INFO",
                            tag = "SMS_SIM_FILTER",
                            message = "Ignored incoming SMS on SIM 1 (Slot $incomingSimSlot): Merchant configured M-Pesa reading for SIM 2 only."
                        )
                        return@launch
                    }
                }

                val whitelistStr = repository.getSetting("SMS_SENDER_WHITELIST") ?: "MPESA, M-PESA, SAFARICOM"
                val whitelist = whitelistStr.split(",").map { it.trim().uppercase() }

                // Step 1: Filter check for M-Pesa notifications
                val filterResult = MpesaSmsFilter.evaluate(
                    senderAddress = sender,
                    messageBody = bodyText,
                    customWhitelist = whitelist
                )

                if (filterResult.isMpesa) {
                    // Step 2: Parse transaction details
                    val parsed = MpesaSmsParser.parse(bodyText, sender)
                    if (parsed != null && parsed.isValid) {
                        repository.log(
                            level = "INFO",
                            tag = "SMS_DETECTION",
                            message = "Valid M-Pesa SMS detected from $sender",
                            details = "Receipt: ${parsed.receipt}, Amount: Ksh ${parsed.amount}, Customer: ${parsed.customerPhone}"
                        )

                        // Notify merchant immediately of detected payment
                        notifyPaymentDetected(context.applicationContext, parsed.receipt, parsed.amount, parsed.customerPhone)

                        // Step 3: Trigger the 9-step automated delivery pipeline
                        val pipeline = TransactionPipeline(context.applicationContext, repository)
                        pipeline.processIncomingPayment(parsed, isSimulated = false)
                    } else {
                        repository.log(
                            level = "WARNING",
                            tag = "SMS_DETECTION",
                            message = "M-Pesa SMS matched filter but parser failed to extract complete details.",
                            details = "Sender: $sender | Body: ${bodyText.take(150)}"
                        )
                    }
                } else {
                    // Check if it's an M-Pesa Reversal Notification
                    val reversal = MpesaSmsParser.parseReversal(bodyText)
                    if (reversal != null && reversal.isValid) {
                        handleReversalNotification(context.applicationContext, repository, reversal, bodyText)
                    } else {
                        // Check if it's an inbound customer inquiry for the SMS Engage Bot
                        val handledByBot = handleCustomerInquiryBot(context.applicationContext, repository, sender, bodyText)
                        if (!handledByBot) {
                            // Ignored non-M-Pesa message
                            repository.log(
                                level = "INFO",
                                tag = "SMS_FILTER",
                                message = "Ignored SMS from $sender: ${filterResult.reason}",
                                details = "Snippet: ${bodyText.take(80)}"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                // Prevent crash in receiver coroutine
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleReversalNotification(
        context: Context,
        repository: BingwaRepository,
        reversal: com.example.engine.sms.ParsedMpesaReversal,
        rawSms: String
    ) {
        val originalTx = repository.findByReceipt(reversal.receipt)
        val customerPhone = originalTx?.customerPhone ?: ""
        val customerName = originalTx?.customerName ?: ""
        val wasDelivered = originalTx?.deliveryConfirmed ?: false

        var pointsDeducted = 0
        if (customerPhone.isNotBlank()) {
            val customer = repository.getCustomerByPhone(customerPhone)
            if (customer != null && customer.loyaltyPoints > 0) {
                pointsDeducted = (reversal.amount / 10).toInt().coerceAtMost(customer.loyaltyPoints)
                repository.updateCustomer(customer.copy(loyaltyPoints = customer.loyaltyPoints - pointsDeducted))
            }
        }

        val reversalRecord = com.example.data.model.ReversalRecord(
            mpesaReceipt = reversal.receipt,
            customerPhone = customerPhone,
            customerName = customerName,
            amount = reversal.amount,
            reason = reversal.reason,
            status = "REVERSED",
            bundleDelivered = wasDelivered,
            pointsDeducted = pointsDeducted
        )
        repository.recordReversal(reversalRecord)

        // Mark original transaction as REFUNDED if found
        if (originalTx != null) {
            repository.updateTransaction(
                originalTx.copy(
                    status = com.example.data.model.TransactionStatus.REFUNDED,
                    statusMessage = "M-Pesa reversal received. Amount Ksh ${reversal.amount} debited back."
                )
            )
        }

        repository.log(
            level = "WARNING",
            tag = "REVERSAL",
            message = "M-Pesa Reversal processed for Receipt ${reversal.receipt}: Ksh ${reversal.amount}",
            details = "Bundle already delivered: $wasDelivered | Customer: $customerPhone"
        )

        notifyReversalDetected(context, reversal.receipt, reversal.amount, wasDelivered)
    }

    private suspend fun handleCustomerInquiryBot(
        context: Context,
        repository: BingwaRepository,
        sender: String,
        bodyText: String
    ): Boolean {
        val botEnabled = repository.getSetting("ENGAGE_BOT_ENABLED")?.toBooleanStrictOrNull() ?: true
        if (!botEnabled) return false

        val normalizedPhone = MpesaSmsParser.normalizePhoneNumber(sender)
        // Check if sender is a valid mobile phone
        if (normalizedPhone.length < 10) return false

        val rawKeywords = repository.getSetting("ENGAGE_BOT_KEYWORDS") ?: "OFFERS, PRICE, DEALS, BINGWA, BUNDLES, TILL, MENU, POINTS"
        val keywords = rawKeywords.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }

        val bodyUpper = bodyText.uppercase()
        val matchedKeyword = keywords.find { bodyUpper.contains(it) } ?: return false

        val customer = repository.getCustomerByPhone(normalizedPhone)
        val points = customer?.loyaltyPoints ?: 0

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

        try {
            val smsManager = android.telephony.SmsManager.getDefault()
            val parts = smsManager.divideMessage(reply)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(normalizedPhone, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(normalizedPhone, null, reply, null, null)
            }
        } catch (e: Exception) {
            // SMS send failed (permissions or airplane mode)
        }

        repository.log(
            level = "INFO",
            tag = "ENGAGE_BOT",
            message = "SMS Engage Bot responded to inquiry from $normalizedPhone (Keyword: $matchedKeyword)",
            details = "Dispatched offers & Till $till to customer."
        )

        return true
    }

    private fun notifyReversalDetected(context: Context, receipt: String, amount: Double, wasDelivered: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("REV_" + receipt).hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val warningText = if (wasDelivered) "ALERT: Bundle was already delivered to customer!" else "Transaction reversed before bundle was sent."

        val notification = NotificationCompat.Builder(context, PAYMENT_CHANNEL_ID)
            .setContentTitle("M-Pesa Reversal: Ksh ${amount.toInt()} ($receipt)")
            .setContentText(warningText)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(("REV_" + receipt).hashCode(), notification)
    }

    private fun notifyPaymentDetected(context: Context, receipt: String, amount: Double, phone: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PAYMENT_CHANNEL_ID,
                "M-Pesa Incoming Payments",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new M-Pesa payment is detected and automated USSD delivery is triggered"
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            receipt.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, PAYMENT_CHANNEL_ID)
            .setContentTitle("M-Pesa Received: Ksh ${amount.toInt()}")
            .setContentText("Receipt: $receipt from $phone. Delivering bundle via USSD...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(receipt.hashCode(), notification)
    }
}
