package com.splitbridge.data.ynab

import com.splitbridge.data.SettingsStore
import kotlinx.coroutines.flow.first

class YnabRepository(private val api: YnabApi, private val settings: SettingsStore) {
  private suspend fun authHeader(): String {
    val token = settings.ynabToken.first().orEmpty()
    return "Bearer $token"
  }

  suspend fun budgets(): List<YnabBudget> = api.getBudgets(authHeader()).data.budgets

  suspend fun categories(budgetId: String): List<YnabCategory> =
    api
      .getCategories(authHeader(), budgetId)
      .data
      .category_groups
      .flatMap { it.categories }
      .filter { !it.hidden && !it.deleted }

  suspend fun recentCreditCardTransactions(sinceDate: String?): List<YnabTransaction> {
    val budgetId = settings.ynabBudgetId.first().orEmpty()
    val accountId = settings.ynabCreditCardAccountId.first()
    return api.getTransactions(authHeader(), budgetId, sinceDate, accountId).data.transactions
  }
}

