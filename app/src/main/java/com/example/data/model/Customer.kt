package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey
    val phone: String,                     // Standardised phone: 07XXXXXXXX
    val name: String = "",
    val network: String = "SAFARICOM",     // SAFARICOM, AIRTEL, TELKOM
    val totalPurchases: Int = 0,
    val totalSpent: Double = 0.0,
    val loyaltyPoints: Int = 0,            // 1 point per 10 Ksh spent, redeemable
    val firstSeenTimestamp: Long = System.currentTimeMillis(),
    val lastTransactionTimestamp: Long = System.currentTimeMillis(),
    val status: String = "ACTIVE",         // ACTIVE, VIP, FLAGGED
    val notes: String = ""
)
