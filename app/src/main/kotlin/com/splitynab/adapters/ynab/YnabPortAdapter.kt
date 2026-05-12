package com.splitynab.adapters.ynab

import com.splitynab.data.ynab.YnabRepository
import com.splitynab.domain.port.CategoryRef
import com.splitynab.domain.port.ImportedTransactionRef
import com.splitynab.domain.port.YnabPort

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
        )
      }
}
