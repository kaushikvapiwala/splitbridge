package com.splitbridge.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.SplitwisePort
import com.splitbridge.domain.port.YnabPort
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RunCoreDiagnosticsUseCaseTest {
  @Test
  fun run_returnsApiCountsContextAndModelProbe() = runTest {
    val useCase =
      RunCoreDiagnosticsUseCase(
        ynabPort =
          DiagnosticsFakeYnabPort(
            categories = listOf(CategoryRef("cat-food", "Food")),
            transactions =
              listOf(
                ImportedTransactionRef(
                  id = "txn-1",
                  date = "2026-05-15",
                  payee = "Cafe",
                  memo = null,
                  amountMilliunits = -1200,
                  categoryId = "cat-food",
                  categoryName = "Food",
                )
              ),
          ),
        splitwisePort = FakeSplitwisePort(userId = 42L),
        categorizerPort =
          DiagnosticsFakeCategorizerPort(
            SplitProposal(
              confidence = 0.91,
              splits = listOf(ProposedSplit("cat-food", -1200)),
              question = null,
            )
          ),
      )

    val result = useCase(RunCoreDiagnosticsRequest(budgetId = "budget-1", sinceDate = "2026-01-01"))

    assertThat(result.ynab.status).isEqualTo(DiagnosticStatus.SUCCESS)
    assertThat(result.ynab.message).contains("1 categories")
    assertThat(result.splitwise.status).isEqualTo(DiagnosticStatus.SUCCESS)
    assertThat(result.contextSummary).contains("Merchant: cafe")
    assertThat(result.modelProbe.status).isEqualTo(DiagnosticStatus.SUCCESS)
    assertThat(result.modelProbe.message).contains("0.91")
  }

  @Test
  fun run_reportsFailuresWithoutThrowing() = runTest {
    val useCase =
      RunCoreDiagnosticsUseCase(
        ynabPort = DiagnosticsThrowingYnabPort,
        splitwisePort = DiagnosticsThrowingSplitwisePort,
        categorizerPort = DiagnosticsFakeCategorizerPort(SplitProposal(0.0, emptyList(), "No transaction.")),
      )

    val result = useCase(RunCoreDiagnosticsRequest(budgetId = "budget-1", sinceDate = null))

    assertThat(result.ynab.status).isEqualTo(DiagnosticStatus.FAILURE)
    assertThat(result.ynab.message).contains("YNAB offline")
    assertThat(result.splitwise.status).isEqualTo(DiagnosticStatus.FAILURE)
    assertThat(result.splitwise.message).contains("Splitwise offline")
    assertThat(result.modelProbe.status).isEqualTo(DiagnosticStatus.SKIPPED)
  }
}

private class DiagnosticsFakeYnabPort(
  private val categories: List<CategoryRef>,
  private val transactions: List<ImportedTransactionRef>,
) : YnabPort {
  override suspend fun listCategories(budgetId: String): List<CategoryRef> = categories

  override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
    transactions
}

private object DiagnosticsThrowingYnabPort : YnabPort {
  override suspend fun listCategories(budgetId: String): List<CategoryRef> = error("YNAB offline")

  override suspend fun listRecentCreditCardTransactions(sinceDate: String?): List<ImportedTransactionRef> =
    error("YNAB offline")
}

private class FakeSplitwisePort(private val userId: Long?) : SplitwisePort {
  override suspend fun currentUserId(): Long? = userId
}

private object DiagnosticsThrowingSplitwisePort : SplitwisePort {
  override suspend fun currentUserId(): Long? = error("Splitwise offline")
}

private class DiagnosticsFakeCategorizerPort(private val proposal: SplitProposal) : CategorizerPort {
  override suspend fun suggest(input: CategorizationInput, categories: List<CategoryRef>): SplitProposal =
    proposal
}
