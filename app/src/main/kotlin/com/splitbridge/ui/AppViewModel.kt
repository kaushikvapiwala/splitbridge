package com.splitbridge.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitbridge.data.ProcessedLinkEntity
import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.usecase.BuildReviewProposalRequest
import com.splitbridge.domain.usecase.BuildReviewProposalResult
import com.splitbridge.domain.usecase.RunCoreDiagnosticsRequest
import com.splitbridge.domain.usecase.RunCoreDiagnosticsResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel
  @Inject
  constructor(
    private val deps: Dependencies,
  ) : ViewModel() {
  private var depsInitialized = false

  private val _transactions = MutableStateFlow<List<ImportedTransactionRef>>(emptyList())
  val transactions: StateFlow<List<ImportedTransactionRef>> = _transactions.asStateFlow()

  private val _categories = MutableStateFlow<List<CategoryRef>>(emptyList())
  val categories: StateFlow<List<CategoryRef>> = _categories.asStateFlow()

  private val _audit = MutableStateFlow<List<ProcessedLinkEntity>>(emptyList())
  val audit: StateFlow<List<ProcessedLinkEntity>> = _audit.asStateFlow()

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  private val _isRunningDiagnostics = MutableStateFlow(false)
  val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()

  private val _diagnostics = MutableStateFlow<RunCoreDiagnosticsResult?>(null)
  val diagnostics: StateFlow<RunCoreDiagnosticsResult?> = _diagnostics.asStateFlow()

  init {
    bindAuditStream()
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      _isRefreshing.value = true
      try {
        val budgetId = deps.currentBudgetIdProvider().orEmpty()
        if (budgetId.isNotBlank()) {
          _categories.value = deps.ynabPort.listCategories(budgetId)
          _transactions.value = deps.ynabPort.listRecentCreditCardTransactions(sinceDate = null)
        } else {
          _categories.value = emptyList()
          _transactions.value = emptyList()
        }
      } catch (e: Exception) {
        // Log error and potentially show a Snackbar/Toast in UI
        e.printStackTrace()
      } finally {
        _isRefreshing.value = false
      }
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

  fun runCoreDiagnostics(sinceDate: String? = "2025-01-01") {
    val runner = deps.runCoreDiagnostics ?: return
    viewModelScope.launch {
      _isRunningDiagnostics.value = true
      try {
        val budgetId = deps.currentBudgetIdProvider().orEmpty()
        if (budgetId.isBlank()) {
          _diagnostics.value = null
        } else {
          _diagnostics.value =
            runner(
              RunCoreDiagnosticsRequest(
                budgetId = budgetId,
                sinceDate = sinceDate,
              )
            )
        }
      } finally {
        _isRunningDiagnostics.value = false
      }
    }
  }

  private fun bindAuditStream() {
    if (depsInitialized) return
    depsInitialized = true
    viewModelScope.launch { deps.auditStream.collectLatest { _audit.value = it } }
  }

  data class Dependencies(
    val ynabPort: com.splitbridge.domain.port.YnabPort,
    val buildReviewProposal: suspend (BuildReviewProposalRequest) -> BuildReviewProposalResult,
    val runCoreDiagnostics: (suspend (RunCoreDiagnosticsRequest) -> RunCoreDiagnosticsResult)? = null,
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
}
