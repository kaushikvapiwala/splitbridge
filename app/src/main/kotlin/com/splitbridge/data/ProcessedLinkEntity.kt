package com.splitbridge.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "processed_links")
data class ProcessedLinkEntity(
  @PrimaryKey val ynabTransactionId: String,
  val splitwiseExpenseId: Long?,
  val status: String,
  val createdAtEpochMs: Long,
  val note: String?,
)

