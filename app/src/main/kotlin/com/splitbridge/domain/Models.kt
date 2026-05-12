package com.splitbridge.domain

import kotlinx.serialization.Serializable

@Serializable
data class SplitSuggestion(
  val confidence: Double,
  val splits: List<SuggestedSplit>,
  val question: String? = null,
)

@Serializable data class SuggestedSplit(val categoryId: String, val amountMilliunits: Long)

data class TransactionContext(
  val transactionId: String,
  val date: String,
  val payee: String,
  val memo: String?,
  val amountMilliunits: Long,
)

