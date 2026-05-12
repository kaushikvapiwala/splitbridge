package com.splitbridge.adapters

import com.google.common.truth.Truth.assertThat
import com.splitbridge.adapters.ml.CategorizerPortAdapter
import com.splitbridge.adapters.splitwise.SplitwisePortAdapter
import com.splitbridge.adapters.ynab.YnabPortAdapter
import com.splitbridge.data.splitwise.SplitwiseRepository
import com.splitbridge.data.splitwise.SplitwiseUser
import com.splitbridge.data.ynab.YnabCategory
import com.splitbridge.data.ynab.YnabRepository
import com.splitbridge.data.ynab.YnabTransaction
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.SplitSuggestion
import com.splitbridge.domain.SuggestedSplit
import com.splitbridge.domain.TransactionContext
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.CategoryRef
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AdaptersContractTest {

  @Test
  fun ynabPortAdapter_mapsCategoriesAndTransactions() = runTest {
    val repo = mockk<YnabRepository>()
    coEvery { repo.categories("budget-1") } returns listOf(YnabCategory(id = "cat-1", name = "Food"))
    coEvery { repo.recentCreditCardTransactions("2026-05-01") } returns
      listOf(
        YnabTransaction(
          id = "txn-1",
          date = "2026-05-10",
          amount = 1500,
          memo = "Lunch",
          payeeName = "Cafe",
          accountId = "acc-1",
        )
      )

    val adapter = YnabPortAdapter(repo)

    val categories = adapter.listCategories("budget-1")
    val txns = adapter.listRecentCreditCardTransactions("2026-05-01")

    assertThat(categories).containsExactly(CategoryRef(id = "cat-1", name = "Food"))
    assertThat(txns).hasSize(1)
    assertThat(txns.single().id).isEqualTo("txn-1")
    assertThat(txns.single().payee).isEqualTo("Cafe")
    assertThat(txns.single().amountMilliunits).isEqualTo(1500)
  }

  @Test
  fun ynabPortAdapter_propagatesCategoryErrorsWithoutRetry() = runTest {
    val repo = mockk<YnabRepository>()
    val boom = IllegalStateException("ynab categories failed")
    coEvery { repo.categories("budget-1") } throws boom

    val adapter = YnabPortAdapter(repo)
    val thrown = captureThrowable { adapter.listCategories("budget-1") }

    assertThat(thrown).isNotNull()
    assertThat(thrown === boom).isTrue()
    coVerify(exactly = 1) { repo.categories("budget-1") }
  }

  @Test
  fun ynabPortAdapter_propagatesRecentTransactionErrorsWithoutRetry() = runTest {
    val repo = mockk<YnabRepository>()
    val boom = RuntimeException("ynab transactions failed")
    coEvery { repo.recentCreditCardTransactions("2026-05-01") } throws boom

    val adapter = YnabPortAdapter(repo)
    val thrown = captureThrowable { adapter.listRecentCreditCardTransactions("2026-05-01") }

    assertThat(thrown).isNotNull()
    assertThat(thrown === boom).isTrue()
    coVerify(exactly = 1) { repo.recentCreditCardTransactions("2026-05-01") }
  }

  @Test
  fun splitwisePortAdapter_mapsCurrentUserId() = runTest {
    val repo = mockk<SplitwiseRepository>()
    coEvery { repo.currentUser() } returns SplitwiseUser(id = 42L, email = "user@example.com")

    val adapter = SplitwisePortAdapter(repo)

    assertThat(adapter.currentUserId()).isEqualTo(42L)
  }

  @Test
  fun splitwisePortAdapter_propagatesCurrentUserErrorsWithoutRetry() = runTest {
    val repo = mockk<SplitwiseRepository>()
    val boom = IllegalArgumentException("splitwise currentUser failed")
    coEvery { repo.currentUser() } throws boom

    val adapter = SplitwisePortAdapter(repo)
    val thrown = captureThrowable { adapter.currentUserId() }

    assertThat(thrown).isNotNull()
    assertThat(thrown === boom).isTrue()
    coVerify(exactly = 1) { repo.currentUser() }
  }

  @Test
  fun categorizerPortAdapter_mapsInputAndOutput() = runTest {
    val fakeCategorizer =
      object : Categorizer {
        var seenContext: TransactionContext? = null
        var seenCategories: List<YnabCategory> = emptyList()

        override suspend fun suggest(
          context: TransactionContext,
          categories: List<YnabCategory>,
        ): SplitSuggestion {
          seenContext = context
          seenCategories = categories
          return SplitSuggestion(
            confidence = 0.88,
            splits = listOf(SuggestedSplit(categoryId = "cat-1", amountMilliunits = 600)),
            question = null,
          )
        }
      }

    val adapter = CategorizerPortAdapter(fakeCategorizer)
    val result =
      adapter.suggest(
        input =
          CategorizationInput(
            transactionId = "txn-7",
            date = "2026-05-10",
            payee = "Cafe",
            memo = "brunch",
            amountMilliunits = 600,
          ),
        categories = listOf(CategoryRef(id = "cat-1", name = "Food")),
      )

    assertThat(result.confidence).isEqualTo(0.88)
    assertThat(result.splits.single().categoryId).isEqualTo("cat-1")
    assertThat(fakeCategorizer.seenContext?.transactionId).isEqualTo("txn-7")
    assertThat(fakeCategorizer.seenCategories.single().name).isEqualTo("Food")
  }

  @Test
  fun categorizerPortAdapter_propagatesCategorizerErrorsWithoutRetry() = runTest {
    val categorizer = mockk<Categorizer>()
    val boom = UnsupportedOperationException("categorizer unavailable")
    coEvery { categorizer.suggest(any(), any()) } throws boom

    val adapter = CategorizerPortAdapter(categorizer)
    val thrown =
      captureThrowable {
        adapter.suggest(
          input =
            CategorizationInput(
              transactionId = "txn-9",
              date = "2026-05-11",
              payee = "Store",
              memo = null,
              amountMilliunits = 1200,
            ),
          categories = listOf(CategoryRef(id = "cat-1", name = "Groceries")),
        )
      }

    assertThat(thrown).isNotNull()
    assertThat(thrown === boom).isTrue()
    coVerify(exactly = 1) { categorizer.suggest(any(), any()) }
  }

  private suspend fun captureThrowable(block: suspend () -> Unit): Throwable? =
    try {
      block()
      null
    } catch (t: Throwable) {
      t
    }
}
