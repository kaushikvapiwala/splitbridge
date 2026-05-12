package com.splitynab.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.splitynab.core.ServiceLocator
import com.splitynab.data.TrainingExampleEntity
import com.splitynab.data.ProcessedLinkEntity
import com.splitynab.domain.port.CategoryRef
import com.splitynab.domain.port.ImportedTransactionRef
import com.splitynab.domain.usecase.BuildReviewProposalRequest
import com.splitynab.domain.usecase.BuildReviewProposalResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
  private val deps: Dependencies = dependencyFactory?.invoke(app) ?: defaultDependencies(app)

  private var depsInitialized = false

  private val _transactions = MutableStateFlow<List<ImportedTransactionRef>>(emptyList())
  val transactions: StateFlow<List<ImportedTransactionRef>> = _transactions.asStateFlow()

  private val _categories = MutableStateFlow<List<CategoryRef>>(emptyList())
  val categories: StateFlow<List<CategoryRef>> = _categories.asStateFlow()

  private val _audit = MutableStateFlow<List<ProcessedLinkEntity>>(emptyList())
  val audit: StateFlow<List<ProcessedLinkEntity>> = _audit.asStateFlow()

  init {
    bindAuditStream()
  }

  fun refresh() {
    viewModelScope.launch {
      val budgetId = deps.currentBudgetIdProvider().orEmpty()
      if (budgetId.isNotBlank()) {
        _categories.value = deps.ynabPort.listCategories(budgetId)
      } else {
        _categories.value = emptyList()
      }
      _transactions.value = deps.ynabPort.listRecentCreditCardTransactions(sinceDate = null)
    }
  }

  suspend fun buildReviewSuggestion(transactionId: String): ReviewSuggestionUi? {
    val tx = _transactions.value.firstOrNull { it.id == transactionId } ?: return null
    val budgetId = deps.currentBudgetIdProvider().orEmpty()
    if (budgetId.isBlank()) return null

    val result =
      deps.buildReviewProposal(
        BuildReviewProposalRequest(
          budgetId = budgetId,
          transaction = tx,
        )
      )

    val rawSplits =
      result.proposal.splits.joinToString(prefix = "[", postfix = "]") {
        """{"categoryId":"${it.categoryId}","amountMilliunits":${it.amountMilliunits}}"""
      }

    val text =
      buildString {
        appendLine("Confidence: ${"%.2f".format(result.proposal.confidence)}")
        appendLine("Source: ${result.source}")
        appendLine("Decision: ${result.decision.action}")
        result.proposal.splits.forEach { s -> appendLine("- ${s.categoryId}: ${s.amountMilliunits}") }
      }

    return ReviewSuggestionUi(
      text = text,
      question = result.proposal.question,
      rawSplits = rawSplits,
      result = result,
    )
  }

  fun approveTrainingExample(transactionId: String, rawSplits: String) {
    val tx = _transactions.value.firstOrNull { it.id == transactionId } ?: return
    viewModelScope.launch {
      deps.trainingExampleSaver(
        TrainingExampleEntity(
          payee = tx.payee ?: "(unknown)",
          memo = tx.memo,
          amountMilliunits = tx.amountMilliunits,
          jsonSplits = rawSplits,
          createdAtEpochMs = deps.clock(),
        )
      )
    }
  }

  private fun bindAuditStream() {
    if (depsInitialized) return
    depsInitialized = true
    viewModelScope.launch { deps.auditStream.collectLatest { _audit.value = it } }
  }

  private fun defaultDependencies(app: Application): Dependencies {
    ServiceLocator.init(app)
    return Dependencies(
      ynabPort = ServiceLocator.ynabPort,
      buildReviewProposal = { request -> ServiceLocator.buildReviewProposalUseCase(request) },
      currentBudgetIdProvider = { ServiceLocator.settingsStore.ynabBudgetId.firstOrNull() },
      auditStream = ServiceLocator.db.processedLinkDao().latest(),
      trainingExampleSaver = { example -> ServiceLocator.db.trainingExampleDao().insert(example) },
      clock = { System.currentTimeMillis() },
    )
  }

  data class Dependencies(
    val ynabPort: com.splitynab.domain.port.YnabPort,
    val buildReviewProposal: suspend (BuildReviewProposalRequest) -> BuildReviewProposalResult,
    val currentBudgetIdProvider: suspend () -> String?,
    val auditStream: kotlinx.coroutines.flow.Flow<List<ProcessedLinkEntity>>,
    val trainingExampleSaver: suspend (TrainingExampleEntity) -> Unit,
    val clock: () -> Long,
  )

  data class ReviewSuggestionUi(
    val text: String,
    val question: String?,
    val rawSplits: String,
    val result: BuildReviewProposalResult,
  )

  companion object {
    @Volatile var dependencyFactory: ((Application) -> Dependencies)? = null
  }
}
