package com.splitbridge.ui

import com.google.common.truth.Truth.assertThat
import com.splitbridge.data.ProcessedLinkEntity
import com.splitbridge.data.TrainingExampleEntity
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.ReviewAction
import com.splitbridge.domain.model.ReviewDecision
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.YnabPort
import com.splitbridge.domain.usecase.BuildReviewProposalRequest
import com.splitbridge.domain.usecase.BuildReviewProposalResult
import com.splitbridge.domain.usecase.ProposalSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun refresh_loadsCategoriesAndTransactionsViaPort() = runTest(dispatcher) {
    val ynabPort =
      object : YnabPort {
        var seenBudgetId: String? = null

        override suspend fun listCategories(budgetId: String): List<CategoryRef> {
          seenBudgetId = budgetId
          return listOf(CategoryRef(id = "cat-1", name = "Food"))
        }

        override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
          listOf(
            ImportedTransactionRef(
              id = "txn-1",
              date = "2026-05-11",
              payee = "Cafe",
              memo = null,
              amountMilliunits = 1200,
            )
          )
      }

    val vm =
      AppViewModel(
        AppViewModel.Dependencies(
          ynabPort = ynabPort,
          buildReviewProposal = { error("not used") },
          currentBudgetIdProvider = { "budget-1" },
          auditStream = flowOf(emptyList<ProcessedLinkEntity>()),
          trainingExampleSaver = {},
          clock = { 1000L },
          listGroups = { emptyList() },
          approvedProposalsStream = flowOf(emptyList()),
          bootstrapContext = {},
          getMerchantContextCount = { 0 },
          autoCategorizeEnabled = flowOf(false)
        )
      )
    vm.refresh()
    advanceUntilIdle()

    assertThat(ynabPort.seenBudgetId).isEqualTo("budget-1")
    assertThat(vm.categories.value).containsExactly(CategoryRef("cat-1", "Food"))
    assertThat(vm.transactions.value).hasSize(1)
    assertThat(vm.transactions.value.single().id).isEqualTo("txn-1")
  }

  @Test
  fun buildReviewSuggestion_usesUseCaseResult() = runTest(dispatcher) {
    val ynabPort =
      object : YnabPort {
        override suspend fun listCategories(budgetId: String): List<CategoryRef> =
          listOf(CategoryRef(id = "cat-1", name = "Food"))

        override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
          listOf(
            ImportedTransactionRef(
              id = "txn-1",
              date = "2026-05-11",
              payee = "Cafe",
              memo = null,
              amountMilliunits = 1200,
            )
          )
      }

    val vm =
      AppViewModel(
        AppViewModel.Dependencies(
          ynabPort = ynabPort,
          buildReviewProposal = { _: BuildReviewProposalRequest ->
            BuildReviewProposalResult(
              proposal =
                SplitProposal(
                  confidence = 0.9,
                  splits = listOf(ProposedSplit("cat-1", 1200)),
                  question = null,
                ),
              decision = ReviewDecision(action = ReviewAction.READY_FOR_APPROVAL, reasons = emptySet()),
              source = ProposalSource.MODEL,
            )
          },
          currentBudgetIdProvider = { "budget-1" },
          auditStream = flowOf(emptyList<ProcessedLinkEntity>()),
          trainingExampleSaver = {},
          clock = { 1000L },
          listGroups = { emptyList() },
          approvedProposalsStream = flowOf(emptyList()),
          bootstrapContext = {},
          getMerchantContextCount = { 0 },
          autoCategorizeEnabled = flowOf(false)
        )
      )
    vm.refresh()
    advanceUntilIdle()

    val suggestion = vm.buildReviewSuggestion("txn-1")

    assertThat(suggestion).isNotNull()
    assertThat(suggestion!!.text).contains("Source: MODEL")
    assertThat(suggestion.rawSplits).contains("\"categoryId\":\"cat-1\"")
  }

  @Test
  fun approveTrainingExample_savesTrainingRow() = runTest(dispatcher) {
    val saved = mutableListOf<TrainingExampleEntity>()
    val ynabPort =
      object : YnabPort {
        override suspend fun listCategories(budgetId: String): List<CategoryRef> = emptyList()

        override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
          listOf(
            ImportedTransactionRef(
              id = "txn-2",
              date = "2026-05-11",
              payee = "Market",
              memo = "snacks",
              amountMilliunits = 500,
            )
          )
      }

    val vm =
      AppViewModel(
        AppViewModel.Dependencies(
          ynabPort = ynabPort,
          buildReviewProposal = { error("not used") },
          currentBudgetIdProvider = { "budget-1" },
          auditStream = flowOf(emptyList<ProcessedLinkEntity>()),
          trainingExampleSaver = { saved += it },
          clock = { 7777L },
          listGroups = { emptyList() },
          approvedProposalsStream = flowOf(emptyList()),
          bootstrapContext = {},
          getMerchantContextCount = { 0 },
          autoCategorizeEnabled = flowOf(false)
        )
      )
    vm.refresh()
    advanceUntilIdle()

    vm.approveTrainingExample("txn-2", "[{\"categoryId\":\"cat-1\",\"amountMilliunits\":500}]")
    advanceUntilIdle()

    assertThat(saved).hasSize(1)
    assertThat(saved.single().payee).isEqualTo("Market")
    assertThat(saved.single().createdAtEpochMs).isEqualTo(7777L)
  }
}
