package com.example.data.db

import androidx.room.*
import com.example.data.model.BundleOffer
import kotlinx.coroutines.flow.Flow

@Dao
interface BundleOfferDao {
    @Query("SELECT * FROM bundle_offers ORDER BY priority DESC, amount ASC")
    fun getAllOffers(): Flow<List<BundleOffer>>

    @Query("SELECT * FROM bundle_offers WHERE isActive = 1 ORDER BY amount ASC")
    fun getActiveOffers(): Flow<List<BundleOffer>>

    @Query("SELECT * FROM bundle_offers WHERE isActive = 1 AND amount = :amount AND (:network IS NULL OR network = :network) ORDER BY priority DESC")
    suspend fun findMatchingOffers(amount: Double, network: String?): List<BundleOffer>

    @Query("SELECT * FROM bundle_offers WHERE id = :id")
    suspend fun getOfferById(id: Long): BundleOffer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOffer(offer: BundleOffer): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOffers(offers: List<BundleOffer>)

    @Update
    suspend fun updateOffer(offer: BundleOffer)

    @Delete
    suspend fun deleteOffer(offer: BundleOffer)

    @Query("DELETE FROM bundle_offers WHERE id = :id")
    suspend fun deleteOfferById(id: Long)

    @Query("SELECT COUNT(*) FROM bundle_offers")
    suspend fun getOfferCount(): Int
}
