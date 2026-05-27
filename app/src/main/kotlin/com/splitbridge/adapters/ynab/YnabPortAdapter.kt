package com.splitbridge.adapters.ynab

import com.splitbridge.data.ynab.YnabRepository
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.YnabPort

/**
 * Thin boundary adapter from domain ports to the YNAB repository.
 *
 * Policy: map data models to domain boundary models and propagate repository failures unchanged.
 * Retries are intentionally owned by higher orchestration layers.
 */
class YnabPortAdapter(
  private val repository: YnabRepository,
) : YnabPort {
  override suspend fun listCategories(budgetId: String): List<CategoryRef> =
    repository.categories(budgetId).map { CategoryRef(id = it.id, name = it.name) }

  override suspend fun listRecentCreditCardTransactions(budgetId: String, sinceDate: String?): List<ImportedTransactionRef> =
    repository
      .recentCreditCardTransactions(budgetId, sinceDate)
      .map { txn ->
        ImportedTransactionRef(
          id = txn.id,
          date = txn.date,
          payee = txn.payeeName,
          memo = txn.memo,
          amountMilliunits = txn.amount,
          categoryId = txn.categoryId,
          categoryName = txn.categoryName,
          approved = txn.approved ?: false,
        )
      }

  override suspend fun updateTransactionWithSplits(
    budgetId: String,
    transactionId: String,
    splits: List<com.splitbridge.domain.port.SplitAmount>,
  ) {
    val ynabSplits = splits.map {
      com.splitbridge.data.ynab.YnabSubtransaction(
        amount = it.amountMilliunits,
        categoryId = it.categoryId
      )
    }

    // If there is only one split, we can just set the category_id directly on the parent.
    // YNAB sometimes handles this better than a single subtransaction.
    val singleCategoryId = if (ynabSplits.size == 1) ynabSplits.first().categoryId else null
    val subtransactions = if (ynabSplits.size > 1) ynabSplits else null

    repository.updateTransaction(
      budgetId = budgetId,
      transactionId = transactionId,
      categoryId = singleCategoryId,
      subtransactions = subtransactions,
      approved = true, // Force approval on sync
      cleared = "cleared" // Mark as cleared
    )
  }
}
