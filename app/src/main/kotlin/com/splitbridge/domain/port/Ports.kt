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
  val approved: Boolean = false,
)

data class SplitAmount(
  val categoryId: String,
  val amountMilliunits: Long,
)

data class CategorizationInput(
  val transactionId: String,
  val date: String,
  val payee: String,
  val memo: String?,
  val amountMilliunits: Long,
)

data class GroupRef(
  val id: Long,
  val name: String,
)

interface YnabPort {
  suspend fun listCategories(budgetId: String): List<CategoryRef>

  suspend fun listRecentCreditCardTransactions(budgetId: String, sinceDate: String?): List<ImportedTransactionRef>

  suspend fun updateTransactionWithSplits(
    budgetId: String,
    transactionId: String,
    splits: List<SplitAmount>,
  )
}

interface SplitwisePort {
  suspend fun currentUserId(): Long?
  suspend fun listGroups(): List<GroupRef>

  suspend fun createSimpleExpense(
    groupId: Long,
    costMilliunits: Long,
    description: String,
    ratio: Float,
  ): Long? // returns expenseId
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
