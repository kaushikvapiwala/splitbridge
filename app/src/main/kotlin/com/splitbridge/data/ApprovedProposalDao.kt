package com.splitbridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ApprovedProposalDao {
  @Query("SELECT * FROM approved_proposals ORDER BY createdAtEpochMs DESC")
  fun allProposals(): Flow<List<ApprovedProposalEntity>>

  @Query("SELECT * FROM approved_proposals WHERE ynabTransactionId = :id")
  suspend fun getById(id: String): ApprovedProposalEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(proposal: ApprovedProposalEntity)

  @Query("DELETE FROM approved_proposals WHERE ynabTransactionId = :id")
  suspend fun deleteById(id: String)
}
