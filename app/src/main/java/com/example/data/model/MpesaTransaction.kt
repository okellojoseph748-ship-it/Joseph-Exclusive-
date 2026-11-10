package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionStatus {
    SUCCESSFUL,
    FAILED,
    PROCESSING,
    PENDING,
    PAUSED,
    REQUIRES_ATTENTION,
    REFUNDED
}

enum class PaymentChannel {
    BUY_GOODS_TILL,
    PAYBILL,
    P2P_SEND_MONEY
}

@Entity(
    tableName = "mpesa_transactions",
    indices = [
        Index(value = ["mpesaReceipt"], unique = true),
        Index(value = ["customerPhone"]),
        Index(value = ["status"]),
        Index(value = ["timestamp"])
    ]
)
data class MpesaTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val mpesaReceipt: String,              // Primary unique identifier (e.g. TLX94K28ZQ)
    val customerPhone: String,             // Normalised: e.g. 0712345678 or +254712345678
    val customerName: String = "",         // e.g. JOHN KAMAU
    val amount: Double,                    // e.g. 50.00
    val paymentChannel: PaymentChannel = PaymentChannel.BUY_GOODS_TILL,
    val tillOrPaybillNumber: String = "",  // e.g. 543210
    val accountReference: String = "",     // e.g. DATA / BINGWA
    val rawSmsBody: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val matchedOfferId: Long? = null,
    val matchedOfferName: String? = null,
    val matchedBundleQuantity: String? = null,
    val status: TransactionStatus = TransactionStatus.PENDING,
    val statusMessage: String = "Transaction received",
    val selectedSim: String = "SIM 1 (Safaricom)",
    val ussdExecuted: String = "",
    val carrierResponse: String? = null,
    val deliveryConfirmed: Boolean = false,
    val customerSmsSent: Boolean = false,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val isSimulated: Boolean = false       // Crucial: clearly marks test / simulation mode
)
