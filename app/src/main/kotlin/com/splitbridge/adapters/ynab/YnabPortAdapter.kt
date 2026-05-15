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

  override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
    repository
      .recentCreditCardTransactions(sinceDate)
      .map { txn ->
        ImportedTransactionRef(
          id = txn.id,
          date = txn.date,
          payee = txn.payeeName,
          memo = txn.memo,
          amountMilliunits = txn.amount,
          categoryId = txn.categoryId,
          categoryName = txn.categoryName,
        )
      }
}
