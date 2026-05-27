package com.splitbridge.data.ynab

import com.splitbridge.auth.OAuthManager
import com.splitbridge.auth.OAuthProvider
import com.splitbridge.data.SettingsStore
import kotlinx.coroutines.flow.first

class YnabRepository(
  private val api: YnabApi,
  private val settings: SettingsStore,
  private val oauthManager: OAuthManager
) {
  private suspend fun authHeader(): String {
    val token = oauthManager.getValidAccessToken(OAuthProvider.YNAB) ?: settings.ynabToken.first().orEmpty()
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

  suspend fun recentCreditCardTransactions(budgetId: String, sinceDate: String?): List<YnabTransaction> {
    val accountId = settings.ynabCreditCardAccountId.first().let { if (it.isNullOrBlank()) null else it }
    com.splitbridge.core.AppLog.d("YnabRepository", "Fetching transactions for budget: $budgetId, account: $accountId, sinceDate: $sinceDate")
    val resp = api.getTransactions(authHeader(), budgetId, sinceDate, accountId)
    com.splitbridge.core.AppLog.d("YnabRepository", "Received ${resp.data.transactions.size} transactions from API")
    return resp.data.transactions
  }

  suspend fun updateTransaction(
    budgetId: String,
    transactionId: String,
    categoryId: String? = null,
    approved: Boolean? = null,
    cleared: String? = null,
    subtransactions: List<YnabSubtransaction>? = null,
  ): YnabTransaction {
    val body = YnabUpdateTransactionWrapper(
      transaction = YnabSaveTransaction(
        categoryId = categoryId,
        approved = approved,
        cleared = cleared,
        subtransactions = subtransactions
      )
    )
    com.splitbridge.core.AppLog.d("YnabRepository", "Updating transaction $transactionId in budget $budgetId. Approved: $approved")
    val resp = api.updateTransaction(authHeader(), budgetId, transactionId, body)
    com.splitbridge.core.AppLog.d("YnabRepository", "Update successful for $transactionId")
    return resp.data.transaction
  }
}

