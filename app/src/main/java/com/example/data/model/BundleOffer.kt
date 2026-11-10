package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bundle_offers")
data class BundleOffer(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val network: String,               // SAFARICOM, AIRTEL, TELKOM
    val amount: Double,                // e.g. 50.0
    val bundleQuantity: String,        // e.g. "750 MB", "1.5 GB", "50 Mins"
    val validity: String,              // e.g. "24 Hours", "7 Days", "30 Days"
    val ussdRoute: String,             // e.g. "*180*5*2*pn*1*2#" where 'pn' stands for customer phone number
    val ussdType: String = "SIMPLE",   // SIMPLE (executed as whole) or ADVANCED (multi-step menu navigation)
    val ussdSteps: String = "",        // Semicolon-delimited menu steps (e.g. "1;2;pn;1") for advanced routes
    val isLearned: Boolean = false,    // True if menu mapping was captured via AccessibilityService
    val purchaseRestrictions: String = "No limits",
    val isActive: Boolean = true,
    val isRepeatable: Boolean = true,
    val dailyLimitPerCustomer: Int = 0, // 0 = unlimited
    val commissionKsh: Double = 5.0,    // Merchant profit per bundle
    val priority: Int = 0
)
