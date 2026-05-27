package com.splitbridge.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "merchant_context")
data class MerchantContextEntity(
  @PrimaryKey val merchantKey: String,
  val transactionCount: Int,
  val lastCategoryId: String?,
  val lastCategoryName: String?,
  val lastSeenDate: String,
  val totalAbsMilliunits: Long,
)
