package com.splitbridge.domain.port

import com.splitbridge.domain.model.SplitProposal

data class CategoryRef(
  val id: String,
  val name: String,
)

data class ImportedTransactionRef(
  val id: String,
  val date: String,
  val payee: String?,
  val memo: String?,
  val amountMilliunits: Long,
  val categoryId: String? = null,
  val categoryName: String? = null,
)

data class CategorizationInput(
  val transactionId: String,
  val date: String,
  val payee: String,
  val memo: String?,
  val amountMilliunits: Long,
)

interface YnabPort {
  suspend fun listCategories(budgetId: String): List<CategoryRef>

  suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef>
}

interface SplitwisePort {
  suspend fun currentUserId(): Long?
}

interface CategorizerPort {
  suspend fun suggest(input: CategorizationInput, categories: List<CategoryRef>): SplitProposal
}

interface RuleStorePort {
  suspend fun upsertRule(ruleText: String)

  suspend fun findPayeeRule(payee: String): SplitProposal?
}

interface AuditPort {
  suspend fun append(eventType: String, payloadJson: String)
}

interface ClockPort {
  fun nowEpochMillis(): Long
}

interface IdGeneratorPort {
  fun nextId(): String
}
