package com.splitynab.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.splitynab.core.ServiceLocator
import com.splitynab.data.ProcessedLinkEntity
import com.splitynab.data.ynab.YnabCategory
import com.splitynab.data.ynab.YnabTransaction
import com.splitynab.domain.TransactionContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
  private val services = ServiceLocator

  private val _transactions = MutableStateFlow<List<YnabTransaction>>(emptyList())
  val transactions: StateFlow<List<YnabTransaction>> = _transactions.asStateFlow()

  private val _categories = MutableStateFlow<List<YnabCategory>>(emptyList())
  val categories: StateFlow<List<YnabCategory>> = _categories.asStateFlow()

  private val _audit = MutableStateFlow<List<ProcessedLinkEntity>>(emptyList())
  val audit: StateFlow<List<ProcessedLinkEntity>> = _audit.asStateFlow()

  init {
    services.init(app)
    viewModelScope.launch {
      services.db.processedLinkDao().latest().collectLatest { _audit.value = it }
    }
  }

  fun refresh() {
    viewModelScope.launch {
      val budgetId = services.settingsStore.ynabBudgetId.firstOrNull().orEmpty()
      if (budgetId.isNotBlank()) _categories.value = services.ynabRepository.categories(budgetId)
      _transactions.value = services.ynabRepository.recentCreditCardTransactions(sinceDate = null)
    }
  }

  fun reviewContext(tx: YnabTransaction): TransactionContext =
    TransactionContext(
      transactionId = tx.id,
      date = tx.date,
      payee = tx.payeeName ?: "(unknown)",
      memo = tx.memo,
      amountMilliunits = tx.amount,
    )
}

