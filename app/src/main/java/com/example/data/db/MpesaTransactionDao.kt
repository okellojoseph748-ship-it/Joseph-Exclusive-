package com.example.data.db

import androidx.room.*
import com.example.data.model.MpesaTransaction
import com.example.data.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MpesaTransactionDao {
    @Query("SELECT * FROM mpesa_transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<MpesaTransaction>>

    @Query("SELECT * FROM mpesa_transactions WHERE isSimulated = :isSimulated ORDER BY timestamp DESC")
    fun getTransactionsBySimulation(isSimulated: Boolean): Flow<List<MpesaTransaction>>

    @Query("SELECT * FROM mpesa_transactions WHERE status = :status ORDER BY timestamp DESC")
    fun getTransactionsByStatus(status: TransactionStatus): Flow<List<MpesaTransaction>>

    @Query("SELECT * FROM mpesa_transactions WHERE status IN ('PENDING', 'PROCESSING') ORDER BY timestamp ASC")
    fun getPendingQueue(): Flow<List<MpesaTransaction>>

    @Query("SELECT * FROM mpesa_transactions WHERE status = 'FAILED' AND retryCount < maxRetries ORDER BY timestamp ASC")
    suspend fun getEligibleRetryTransactions(): List<MpesaTransaction>

    @Query("SELECT * FROM mpesa_transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): MpesaTransaction?

    @Query("SELECT * FROM mpesa_transactions WHERE mpesaReceipt = :receipt LIMIT 1")
    suspend fun findByReceipt(receipt: String): MpesaTransaction?

    @Query("SELECT * FROM mpesa_transactions WHERE customerPhone = :phone ORDER BY timestamp DESC")
    fun getTransactionsForCustomer(phone: String): Flow<List<MpesaTransaction>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(transaction: MpesaTransaction): Long

    @Update
    suspend fun updateTransaction(transaction: MpesaTransaction)

    @Query("UPDATE mpesa_transactions SET status = :newStatus, statusMessage = :message WHERE id = :id")
    suspend fun updateStatus(id: Long, newStatus: TransactionStatus, message: String)

    @Query("SELECT COUNT(*) FROM mpesa_transactions WHERE timestamp >= :sinceTimestamp")
    fun getTodayCount(sinceTimestamp: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM mpesa_transactions WHERE status = 'SUCCESSFUL' AND timestamp >= :sinceTimestamp")
    fun getTodaySuccessfulCount(sinceTimestamp: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM mpesa_transactions WHERE status = 'FAILED' AND timestamp >= :sinceTimestamp")
    fun getTodayFailedCount(sinceTimestamp: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM mpesa_transactions WHERE status IN ('PENDING', 'PROCESSING')")
    fun getActivePendingCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM mpesa_transactions WHERE status = 'SUCCESSFUL' AND timestamp >= :sinceTimestamp")
    fun getTodayCollections(sinceTimestamp: Long): Flow<Double>

    @Delete
    suspend fun deleteTransaction(transaction: MpesaTransaction)

    @Query("DELETE FROM mpesa_transactions WHERE isSimulated = 1")
    suspend fun clearSimulatedTransactions()
}
