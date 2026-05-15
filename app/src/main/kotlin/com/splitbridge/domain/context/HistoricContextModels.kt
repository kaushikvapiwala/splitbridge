package com.splitbridge.domain.context

data class HistoricTransactionRef(
  val id: String,
  val date: String,
  val payee: String?,
  val amountMilliunits: Long,
  val categoryId: String?,
  val categoryName: String?,
)

data class HistoricCategoryUsage(
  val categoryId: String,
  val categoryName: String,
  val count: Int,
  val totalAbsMilliunits: Long,
)

data class MerchantContext(
  val merchantKey: String,
  val transactionCount: Int,
  val totalAbsMilliunits: Long,
  val lastSeenDate: String,
  val examplePayees: List<String>,
  val categories: List<HistoricCategoryUsage>,
)

data class HistoricContext(
  val merchants: List<MerchantContext>,
)
