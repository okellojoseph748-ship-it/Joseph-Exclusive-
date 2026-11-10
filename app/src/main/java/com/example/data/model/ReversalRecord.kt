package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reversals")
data class ReversalRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val mpesaReceipt: String,
    val customerPhone: String,
    val customerName: String = "",
    val amount: Double,
    val reversalTime: Long = System.currentTimeMillis(),
    val reason: String = "Customer requested reversal",
    val status: String = "REVERSED",       // REVERSED, DISPUTED, SETTLED
    val bundleDelivered: Boolean = true,   // If bundle was already delivered before reversal
    val pointsDeducted: Int = 0,
    val isSimulated: Boolean = false
)
