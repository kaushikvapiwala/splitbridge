package com.splitbridge.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "approved_proposals")
data class ApprovedProposalEntity(
  @PrimaryKey val ynabTransactionId: String,
  val budgetId: String,
  val date: String,
  val payee: String?,
  val amountMilliunits: Long,
  val ynabCategoryId: String,
  val splitwiseGroupId: Long?,
  val ratio: Float, // e.g. 0.5 for 50/50
  val status: String, // "PENDING", "SYNCED", "FAILED"
  val createdAtEpochMs: Long,
  val syncedAtEpochMs: Long? = null,
  val errorMessage: String? = null,
)
