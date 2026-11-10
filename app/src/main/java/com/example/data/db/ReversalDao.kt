package com.example.data.db

import androidx.room.*
import com.example.data.model.ReversalRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface ReversalDao {
    @Query("SELECT * FROM reversals ORDER BY reversalTime DESC")
    fun getAllReversals(): Flow<List<ReversalRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReversal(reversal: ReversalRecord): Long

    @Update
    suspend fun updateReversal(reversal: ReversalRecord)

    @Delete
    suspend fun deleteReversal(reversal: ReversalRecord)

    @Query("SELECT COUNT(*) FROM reversals")
    fun getReversalCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM reversals")
    fun getTotalReversedAmount(): Flow<Double>
}
