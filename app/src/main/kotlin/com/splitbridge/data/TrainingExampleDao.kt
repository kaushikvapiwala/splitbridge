package com.splitbridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface TrainingExampleDao {
  @Insert
  suspend fun insert(example: TrainingExampleEntity)

  @Query(
    "SELECT * FROM training_examples WHERE payee = :payee ORDER BY createdAtEpochMs DESC LIMIT :limit"
  )
  suspend fun latestForPayee(payee: String, limit: Int): List<TrainingExampleEntity>
}

