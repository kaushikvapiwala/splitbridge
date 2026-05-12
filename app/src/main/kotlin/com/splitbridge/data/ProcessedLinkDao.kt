package com.splitbridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProcessedLinkDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: ProcessedLinkEntity)

  @Query("SELECT * FROM processed_links ORDER BY createdAtEpochMs DESC LIMIT 200")
  fun latest(): Flow<List<ProcessedLinkEntity>>

  @Query("SELECT * FROM processed_links WHERE ynabTransactionId = :id LIMIT 1")
  suspend fun byYnabId(id: String): ProcessedLinkEntity?
}

