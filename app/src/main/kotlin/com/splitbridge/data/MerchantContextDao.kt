package com.splitbridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MerchantContextDao {
  @Query("SELECT * FROM merchant_context WHERE merchantKey = :key")
  suspend fun getByKey(key: String): MerchantContextEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(merchants: List<MerchantContextEntity>)

  @Query("DELETE FROM merchant_context WHERE lastSeenDate < :olderThanDate")
  suspend fun pruneOldMerchants(olderThanDate: String)

  @Query("SELECT COUNT(*) FROM merchant_context")
  suspend fun count(): Int

  @Query("DELETE FROM merchant_context WHERE merchantKey NOT IN (SELECT merchantKey FROM merchant_context ORDER BY transactionCount DESC LIMIT 500)")
  suspend fun pruneByUsage()
}
