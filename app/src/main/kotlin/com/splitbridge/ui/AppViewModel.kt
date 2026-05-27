package com.splitbridge.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitbridge.data.ProcessedLinkEntity
import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.model.ReviewAction
import com.splitbridge.domain.model.ReviewDecision
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.usecase.BuildReviewProposalRequest
import com.splitbridge.domain.usecase.BuildReviewProposalResult
import com.splitbridge.domain.usecase.ProposalSource
import com.splitbridge.domain.usecase.RunCoreDiagnosticsRequest
import com.splitbridge.domain.usecase.RunCoreDiagnosticsResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.util.Log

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

  private val _availableGroups = MutableStateFlow<List<com.splitbridge.domain.port.GroupRef>>(emptyList())
  val availableGroups: StateFlow<List<com.splitbridge.domain.port.GroupRef>> = _availableGroups.asStateFlow()

  private val _approvedProposals = MutableStateFlow<List<com.splitbridge.data.ApprovedProposalEntity>>(emptyList())
  val approvedProposals: StateFlow<List<com.splitbridge.data.ApprovedProposalEntity>> = _approvedProposals.asStateFlow()

  private val _isBootstrapping = MutableStateFlow(false)
  val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

  private val _merchantContextCount = MutableStateFlow(0)
  val merchantContextCount: StateFlow<Int> = _merchantContextCount.asStateFlow()

  private val _suggestions = MutableStateFlow<Map<String, ReviewSuggestionUi>>(emptyMap())
  val suggestions: StateFlow<Map<String, ReviewSuggestionUi>> = _suggestions.asStateFlow()

  val autoCategorizeEnabled: StateFlow<Boolean> by lazy {
    deps.autoCategorizeEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
  }

  init {
    bindAuditStream()
    bindApprovedProposals()
    refresh()
    updateContextCount()
  }

  private fun updateContextCount() {
    viewModelScope.launch {
      try {
        _merchantContextCount.value = deps.getMerchantContextCount()
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }
  }

  private fun bindApprovedProposals() {
    viewModelScope.launch {
      deps.approvedProposalsStream.collectLatest {
        _approvedProposals.value = it
        filterTransactions()
      }
    }
  }

  private fun filterTransactions() {
    // Only filter out transactions that are successfully synced or currently pending.
    // If a sync FAILED, keep it in the inbox so the user can see it and retry.
    val filteredIds = _approvedProposals.value
      .filter { it.status == "SYNCED" || it.status == "PENDING" }
      .map { it.ynabTransactionId }
      .toSet()
    
    _transactions.value = _transactions.value.filter { it.id !in filteredIds }
  }

  fun loadGroups() {
    viewModelScope.launch {
      try {
        val groups = deps.listGroups()
        Log.d("AppViewModel", "Fetched ${groups.size} groups from Splitwise")
        _availableGroups.value = groups
      } catch (e: Exception) {
        Log.e("AppViewModel", "Failed to load groups", e)
      }
    }
  }

  fun syncTransaction(
    transactionId: String,
    categoryId: String,
    groupId: Long?,
    ratio: Float,
  ) {
    Log.d("AppViewModel", "Syncing transaction $transactionId with category $categoryId, group $groupId, ratio $ratio")
    val tx = _transactions.value.firstOrNull { it.id == transactionId } ?: return
    
    // Use GlobalScope or a dedicated long-lived scope for syncing 
    // to prevent cancellation when the ViewModel is cleared (e.g. NavController.popBackStack())
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    kotlinx.coroutines.GlobalScope.launch {
      val budgetId = deps.currentBudgetIdProvider().let { if (it.isNullOrBlank()) "last-used" else it }
      if (budgetId.isBlank()) return@launch

      try {
        deps.syncTransaction(
          com.splitbridge.domain.usecase.SyncTransactionRequest(
            budgetId = budgetId,
            transactionId = transactionId,
            date = tx.date,
            payee = tx.payee,
            amountMilliunits = tx.amountMilliunits,
            ynabCategoryId = categoryId,
            splitwiseGroupId = groupId,
            ratio = ratio,
            memo = tx.memo
          )
        )
        Log.d("AppViewModel", "Sync UseCase call complete. Refreshing...")
        performRefresh() // Ensure Inbox is updated after sync
      } catch (e: Exception) {
        Log.e("AppViewModel", "Sync failed", e)
      }
    }
  }

  fun bootstrapHistory() {
    viewModelScope.launch {
      _isBootstrapping.value = true
      try {
        val budgetId = deps.currentBudgetIdProvider().let { if (it.isNullOrBlank()) "last-used" else it }
        deps.bootstrapContext(budgetId)
        Log.d("AppViewModel", "Bootstrap complete. Refreshing Inbox...")
        refresh() // Auto-refresh to apply new context
      } catch (e: Exception) {
        Log.e("AppViewModel", "Bootstrap failed", e)
      } finally {
        _isBootstrapping.value = false
      }
    }
  }

  fun refresh() {
    viewModelScope.launch { performRefresh() }
  }

  private suspend fun performRefresh() {
    Log.d("AppViewModel", "Refresh requested...")
    _isRefreshing.value = true
    try {
      loadGroups()
      val budgetId = deps.currentBudgetIdProvider().let { if (it.isNullOrBlank()) "last-used" else it }
      Log.d("AppViewModel", "Refreshing for budgetId: $budgetId")
      
      _categories.value = deps.ynabPort.listCategories(budgetId)
      Log.d("AppViewModel", "Fetched ${_categories.value.size} categories")
      
      val allTxs = deps.ynabPort.listRecentCreditCardTransactions(budgetId, sinceDate = null)
      Log.d("AppViewModel", "Fetched ${allTxs.size} total transactions from YNAB")
      
      val syncedIds = _approvedProposals.value.map { it.ynabTransactionId }.toSet()
      Log.d("AppViewModel", "Already synced IDs: ${syncedIds.size}")

      // Filter: only show unapproved YNAB transactions that haven't been synced by SplitBridge yet
      _transactions.value = allTxs.filter { it.id !in syncedIds && it.approved == false }
      Log.d("AppViewModel", "Showing ${_transactions.value.size} transactions after filtering (approved=false)")

      if (autoCategorizeEnabled.value) {
        triggerAutoCategorization(_transactions.value)
      }
    } catch (e: Exception) {
      Log.e("AppViewModel", "Refresh failed", e)
    } finally {
      _isRefreshing.value = false
      Log.d("AppViewModel", "Refresh complete. isRefreshing=false")
    }
  }

  private fun triggerAutoCategorization(txs: List<ImportedTransactionRef>) {
    txs.forEach { tx ->
      if (!_suggestions.value.containsKey(tx.id)) {
        viewModelScope.launch {
          val suggestion = buildReviewSuggestion(tx.id)
          if (suggestion != null) {
            _suggestions.value = _suggestions.value + (tx.id to suggestion)
          }
        }
      }
    }
  }

  suspend fun buildReviewSuggestion(transactionId: String): ReviewSuggestionUi? {
    Log.d("AppViewModel", "Building suggestion for $transactionId")
    val tx = _transactions.value.firstOrNull { it.id == transactionId } ?: return null
    val budgetId = deps.currentBudgetIdProvider().let { if (it.isNullOrBlank()) "last-used" else it }

    val result = try {
      deps.buildReviewProposal(
        BuildReviewProposalRequest(
          budgetId = budgetId,
          transaction = tx,
        )
      )
    } catch (e: Exception) {
      Log.e("AppViewModel", "Proposal failed for ${tx.payee}", e)
      return ReviewSuggestionUi(
        text = "AI failed: ${e.message}",
        question = "Error building suggestion. Please select manually.",
        rawSplits = "[]",
        result = BuildReviewProposalResult(
            proposal = SplitProposal(0.0, emptyList(), emptyList(), "Error: ${e.message}"),
            decision = ReviewDecision(ReviewAction.ASK_USER, setOf("ERROR")),
            source = ProposalSource.MODEL
        )
      )
    }
    
    Log.d("AppViewModel", "LLM Proposal result: $result")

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
    val syncTransaction: suspend (com.splitbridge.domain.usecase.SyncTransactionRequest) -> Unit,
    val currentBudgetIdProvider: suspend () -> String?,
    val auditStream: kotlinx.coroutines.flow.Flow<List<ProcessedLinkEntity>>,
    val trainingExampleSaver: suspend (TrainingExampleEntity) -> Unit,
    val clock: () -> Long,
    val listGroups: suspend () -> List<com.splitbridge.domain.port.GroupRef>,
    val approvedProposalsStream: kotlinx.coroutines.flow.Flow<List<com.splitbridge.data.ApprovedProposalEntity>>,
    val bootstrapContext: suspend (String) -> Unit,
    val getMerchantContextCount: suspend () -> Int,
    val autoCategorizeEnabled: kotlinx.coroutines.flow.Flow<Boolean>,
  )

  data class ReviewSuggestionUi(
    val text: String,
    val question: String?,
    val rawSplits: String,
    val result: BuildReviewProposalResult,
  )
}
