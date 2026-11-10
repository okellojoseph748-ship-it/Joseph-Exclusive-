package com.example.data.repository

import android.content.Context
import com.example.data.db.BingwaDatabase
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class BingwaRepository(context: Context) {
    private val database = BingwaDatabase.getDatabase(context)
    private val offerDao = database.bundleOfferDao()
    private val transactionDao = database.mpesaTransactionDao()
    private val customerDao = database.customerDao()
    private val automationDao = database.automationDao()
    private val reversalDao = database.reversalDao()

    // Bundle Offers
    val allOffers: Flow<List<BundleOffer>> = offerDao.getAllOffers()
    val activeOffers: Flow<List<BundleOffer>> = offerDao.getActiveOffers()

    suspend fun getOfferById(id: Long) = offerDao.getOfferById(id)
    suspend fun saveOffer(offer: BundleOffer) = offerDao.insertOffer(offer)
    suspend fun updateOffer(offer: BundleOffer) = offerDao.updateOffer(offer)
    suspend fun deleteOffer(offer: BundleOffer) = offerDao.deleteOffer(offer)
    suspend fun findMatchingOffers(amount: Double, network: String?) = offerDao.findMatchingOffers(amount, network)

    // Transactions
    val allTransactions: Flow<List<MpesaTransaction>> = transactionDao.getAllTransactions()
    val pendingQueue: Flow<List<MpesaTransaction>> = transactionDao.getPendingQueue()

    fun getTransactionsBySimulation(isSimulated: Boolean): Flow<List<MpesaTransaction>> =
        transactionDao.getTransactionsBySimulation(isSimulated)

    fun getTransactionsForCustomer(phone: String): Flow<List<MpesaTransaction>> =
        transactionDao.getTransactionsForCustomer(phone)

    suspend fun getTransactionById(id: Long) = transactionDao.getTransactionById(id)
    suspend fun findByReceipt(receipt: String) = transactionDao.findByReceipt(receipt)
    suspend fun insertTransaction(transaction: MpesaTransaction) = transactionDao.insertTransaction(transaction)
    suspend fun updateTransaction(transaction: MpesaTransaction) = transactionDao.updateTransaction(transaction)
    suspend fun updateTransactionStatus(id: Long, status: TransactionStatus, message: String) =
        transactionDao.updateStatus(id, status, message)
    suspend fun getEligibleRetryTransactions() = transactionDao.getEligibleRetryTransactions()
    suspend fun clearSimulatedTransactions() = transactionDao.clearSimulatedTransactions()

    // Real-time Dashboard Stats
    private fun getTodayStartTimestamp(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    val todayCount: Flow<Int> = transactionDao.getTodayCount(getTodayStartTimestamp())
    val todaySuccessfulCount: Flow<Int> = transactionDao.getTodaySuccessfulCount(getTodayStartTimestamp())
    val todayFailedCount: Flow<Int> = transactionDao.getTodayFailedCount(getTodayStartTimestamp())
    val activePendingCount: Flow<Int> = transactionDao.getActivePendingCount()
    val todayCollections: Flow<Double> = transactionDao.getTodayCollections(getTodayStartTimestamp())

    // Customers
    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers()
    val customerCount: Flow<Int> = customerDao.getCustomerCount()

    fun searchCustomers(query: String): Flow<List<Customer>> = customerDao.searchCustomers(query)
    suspend fun getCustomerByPhone(phone: String) = customerDao.getCustomerByPhone(phone)
    suspend fun saveCustomer(customer: Customer) = customerDao.insertCustomer(customer)
    suspend fun updateCustomer(customer: Customer) = customerDao.updateCustomer(customer)
    suspend fun deleteCustomer(customer: Customer) = customerDao.deleteCustomer(customer)

    // Settings
    val allSettings: Flow<List<AutomationSetting>> = automationDao.getAllSettings()
    suspend fun getSetting(key: String): String? = automationDao.getSetting(key)
    suspend fun setSetting(key: String, value: String) = automationDao.setSetting(AutomationSetting(key, value))

    // Templates
    val allTemplates: Flow<List<SmsTemplate>> = automationDao.getAllTemplates()
    suspend fun getActiveTemplateByType(type: String) = automationDao.getActiveTemplateByType(type)
    suspend fun saveTemplate(template: SmsTemplate) = automationDao.insertTemplate(template)
    suspend fun updateTemplate(template: SmsTemplate) = automationDao.updateTemplate(template)

    // Logs
    val recentLogs: Flow<List<AutomationLog>> = automationDao.getRecentLogs()
    suspend fun log(level: String, tag: String, message: String, details: String? = null) {
        automationDao.insertLog(AutomationLog(level = level, tag = tag, message = message, details = details))
    }
    suspend fun clearLogs() = automationDao.clearLogs()

    // Reversals & Disputes
    val allReversals: Flow<List<ReversalRecord>> = reversalDao.getAllReversals()
    val totalReversedAmount: Flow<Double> = reversalDao.getTotalReversedAmount()
    suspend fun recordReversal(reversal: ReversalRecord) = reversalDao.insertReversal(reversal)
    suspend fun updateReversal(reversal: ReversalRecord) = reversalDao.updateReversal(reversal)
    suspend fun deleteReversal(reversal: ReversalRecord) = reversalDao.deleteReversal(reversal)
}
