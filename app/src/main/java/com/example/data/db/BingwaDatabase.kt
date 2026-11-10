package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BundleOffer::class,
        MpesaTransaction::class,
        Customer::class,
        AutomationSetting::class,
        SmsTemplate::class,
        AutomationLog::class,
        ReversalRecord::class
    ],
    version = 3,
    exportSchema = false
)
abstract class BingwaDatabase : RoomDatabase() {

    abstract fun bundleOfferDao(): BundleOfferDao
    abstract fun mpesaTransactionDao(): MpesaTransactionDao
    abstract fun customerDao(): CustomerDao
    abstract fun automationDao(): AutomationDao
    abstract fun reversalDao(): ReversalDao

    companion object {
        @Volatile
        private var INSTANCE: BingwaDatabase? = null

        fun getDatabase(context: Context): BingwaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BingwaDatabase::class.java,
                    "bingwa_chapchap.db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateInitialData(database)
                    }
                }
            }

            private suspend fun populateInitialData(database: BingwaDatabase) {
                val offerDao = database.bundleOfferDao()
                val automationDao = database.automationDao()

                // Default Kenyan Telecom Bundle Offers with 'pn' (Phone Number) placeholder
                val defaultOffers = listOf(
                    BundleOffer(
                        name = "Safaricom 250MB 24Hrs",
                        network = "SAFARICOM",
                        amount = 20.0,
                        bundleQuantity = "250 MB",
                        validity = "24 Hours",
                        ussdRoute = "*544*20*1*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Daily limit: None",
                        commissionKsh = 2.0,
                        priority = 10
                    ),
                    BundleOffer(
                        name = "Safaricom 750MB 24Hrs Bingwa",
                        network = "SAFARICOM",
                        amount = 50.0,
                        bundleQuantity = "750 MB",
                        validity = "24 Hours",
                        ussdRoute = "*544*50*1*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Most Popular",
                        commissionKsh = 5.0,
                        priority = 20
                    ),
                    BundleOffer(
                        name = "Safaricom 1.5GB 7 Days",
                        network = "SAFARICOM",
                        amount = 100.0,
                        bundleQuantity = "1.5 GB",
                        validity = "7 Days",
                        ussdRoute = "*180*5*2*pn*1*2#",
                        ussdType = "ADVANCED",
                        ussdSteps = "1;2;2;pn;1",
                        isLearned = true,
                        purchaseRestrictions = "Weekly pack",
                        commissionKsh = 10.0,
                        priority = 15
                    ),
                    BundleOffer(
                        name = "Safaricom 2GB 24Hrs Flash",
                        network = "SAFARICOM",
                        amount = 100.0,
                        bundleQuantity = "2.0 GB",
                        validity = "24 Hours",
                        ussdRoute = "*544*100*1*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "High speed",
                        commissionKsh = 8.0,
                        priority = 12
                    ),
                    BundleOffer(
                        name = "Safaricom 3.5GB 7 Days Pro",
                        network = "SAFARICOM",
                        amount = 250.0,
                        bundleQuantity = "3.5 GB",
                        validity = "7 Days",
                        ussdRoute = "*180*5*3*pn*1*2#",
                        ussdType = "ADVANCED",
                        ussdSteps = "1;2;3;pn;1",
                        isLearned = true,
                        purchaseRestrictions = "Weekly Pro",
                        commissionKsh = 25.0,
                        priority = 8
                    ),
                    BundleOffer(
                        name = "Safaricom 7GB 30 Days Monthly",
                        network = "SAFARICOM",
                        amount = 500.0,
                        bundleQuantity = "7.0 GB",
                        validity = "30 Days",
                        ussdRoute = "*544*500*3*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Monthly bundle",
                        commissionKsh = 50.0,
                        priority = 5
                    ),
                    BundleOffer(
                        name = "Airtel 1GB 24Hrs",
                        network = "AIRTEL",
                        amount = 50.0,
                        bundleQuantity = "1.0 GB",
                        validity = "24 Hours",
                        ussdRoute = "*544*50*1*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Airtel Direct",
                        commissionKsh = 5.0,
                        priority = 18
                    ),
                    BundleOffer(
                        name = "Airtel 2.5GB 7 Days",
                        network = "AIRTEL",
                        amount = 100.0,
                        bundleQuantity = "2.5 GB",
                        validity = "7 Days",
                        ussdRoute = "*544*100*2*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Airtel Weekly",
                        commissionKsh = 10.0,
                        priority = 14
                    ),
                    BundleOffer(
                        name = "Safaricom 50 Mins All Networks",
                        network = "SAFARICOM",
                        amount = 50.0,
                        bundleQuantity = "50 Mins",
                        validity = "24 Hours",
                        ussdRoute = "*456*50*pn#",
                        ussdType = "SIMPLE",
                        purchaseRestrictions = "Voice bundle",
                        commissionKsh = 4.0,
                        priority = 7
                    )
                )
                offerDao.insertOffers(defaultOffers)

                // Default SMS Templates
                val defaultTemplates = listOf(
                    SmsTemplate(
                        type = "SUCCESSFUL_DELIVERY",
                        title = "Successful Bundle Delivery",
                        templateText = "Your {BUNDLE} data bundle has been successfully processed. Thank you for choosing Bingwa Chap Chap! Ref: {RECEIPT}.",
                        isActive = true
                    ),
                    SmsTemplate(
                        type = "FAILED_TRANSACTION",
                        title = "Delivery Failure Alert",
                        templateText = "Dear customer, we received your payment of Ksh {AMOUNT} (Ref {RECEIPT}) but experienced a carrier network delay. Our agent is resolving it manually.",
                        isActive = true
                    ),
                    SmsTemplate(
                        type = "PENDING_MANUAL",
                        title = "Pending Transaction Notice",
                        templateText = "Payment Ksh {AMOUNT} received (Ref {RECEIPT}). Your bundle order is currently queued for immediate delivery.",
                        isActive = true
                    ),
                    SmsTemplate(
                        type = "PROMOTIONAL",
                        title = "Weekend Special Offer",
                        templateText = "BINGWA SPECIAL: Send Ksh 50 to Till {TILL} and get 750MB 24Hrs instantly! Instant automated delivery 24/7.",
                        isActive = true
                    )
                )
                automationDao.insertTemplates(defaultTemplates)

                // Default Settings
                val defaultSettings = listOf(
                    AutomationSetting("AUTOMATION_ENABLED", "true"),
                    AutomationSetting("SIMULATION_MODE", "true"), // Default to safe simulation mode on first run
                    AutomationSetting("TILL_NUMBERS", "543210, 892341"),
                    AutomationSetting("PAYBILL_NUMBERS", "400200, 247247"),
                    // Hardware Dual-SIM Slot Configuration (not based on Safaricom or Airtel)
                    AutomationSetting("MPESA_SMS_READING_SIM", "BOTH"), // SIM_1, SIM_2, BOTH
                    AutomationSetting("USSD_EXECUTION_SIM", "SIM_1"),   // SIM_1, SIM_2, BOTH
                    AutomationSetting("PREFERRED_SIM_SAFARICOM", "SIM 1"),
                    AutomationSetting("PREFERRED_SIM_AIRTEL", "SIM 2"),
                    AutomationSetting("SMS_SENDER_WHITELIST", "MPESA, M-PESA, SAFARICOM"),
                    AutomationSetting("AUTO_SMS_CONFIRMATION", "true"),
                    AutomationSetting("AUTO_RETRY_ENABLED", "true"),
                    AutomationSetting("MAX_RETRY_ATTEMPTS", "3"),
                    AutomationSetting("RETRY_INTERVAL_MINUTES", "2"),
                    AutomationSetting("MERCHANT_NAME", "BINGWA CHAPCHAP AGENT"),
                    AutomationSetting("DARAYA_ENABLED", "false"),

                    // Agent Business Profile
                    AutomationSetting("AGENT_BUSINESS_NAME", "BINGWA CHAPCHAP ENTERPRISES"),
                    AutomationSetting("AGENT_OWNER_NAME", "Joseph Okello"),
                    AutomationSetting("AGENT_PHONE", "0712345678"),
                    AutomationSetting("AGENT_TILL_NUMBER", "543210"),
                    AutomationSetting("AGENT_PAYBILL_NUMBER", "400200"),
                    AutomationSetting("AGENT_PAYBILL_ACCOUNT", "DATA"),
                    AutomationSetting("AGENT_LOCATION", "Nairobi CBD, Kenya"),
                    AutomationSetting("AGENT_SUPPORT_HOTLINE", "0722000000"),

                    // USSD Telephony Settings
                    AutomationSetting("USSD_INPUT_DELAY_MS", "1000"),
                    AutomationSetting("USSD_TIMEOUT_SECONDS", "15"),
                    AutomationSetting("USSD_RETRY_ACTION", "EXPONENTIAL_BACKOFF"),
                    AutomationSetting("USSD_MAX_CONSECUTIVE_ATTEMPTS", "3"),

                    // Smart Retry Settings
                    AutomationSetting("SMART_RETRY_ENABLED", "true"),
                    AutomationSetting("SMART_RETRY_BACKOFF", "true"),
                    AutomationSetting("SMART_RETRY_MAX", "3"),
                    AutomationSetting("SMART_RETRY_INTERVAL", "2"),

                    // Autoreply SMS & SMS Engage Bot
                    AutomationSetting("AUTOREPLY_SMS_ENABLED", "true"),
                    AutomationSetting("ENGAGE_BOT_ENABLED", "true"),
                    AutomationSetting("ENGAGE_BOT_KEYWORDS", "OFFERS, PRICE, DEALS, BINGWA, BUNDLES, TILL, MENU"),
                    AutomationSetting("ENGAGE_BOT_UNMATCHED_REPLY", "Dear customer, payment of Ksh {AMOUNT} (Ref {RECEIPT}) received. No direct bundle matched this amount. Text OFFERS to view our menu or call {AGENT_PHONE}."),
                    AutomationSetting("ENGAGE_BOT_OFFERS_REPLY", "BINGWA CHAPCHAP OFFERS:\n- Ksh 20: 250MB 24Hrs\n- Ksh 50: 750MB 24Hrs\n- Ksh 100: 1.5GB 7Days\nPay to Till: {TILL} or PayBill: {PAYBILL} Acc: DATA for instant delivery!"),
                    AutomationSetting("LOYALTY_POINTS_PER_KSH_10", "1")
                )
                for (setting in defaultSettings) {
                    automationDao.setSetting(setting)
                }

                // Initial welcome log
                automationDao.insertLog(
                    AutomationLog(
                        level = "INFO",
                        tag = "SYSTEM",
                        message = "BINGWA CHAPCHAP Automation Engine initialized successfully.",
                        details = "Loaded 9 standard bundles, 4 SMS templates, and default automation rules."
                    )
                )
            }
        }
    }
}
