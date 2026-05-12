package com.splitynab.adapters

import com.google.common.truth.Truth.assertThat
import com.splitynab.adapters.ml.CategorizerPortAdapter
import com.splitynab.adapters.splitwise.SplitwisePortAdapter
import com.splitynab.adapters.ynab.YnabPortAdapter
import com.splitynab.data.splitwise.SplitwiseRepository
import com.splitynab.data.splitwise.SplitwiseUser
import com.splitynab.data.ynab.YnabCategory
import com.splitynab.data.ynab.YnabRepository
import com.splitynab.data.ynab.YnabTransaction
import com.splitynab.domain.Categorizer
import com.splitynab.domain.SplitSuggestion
import com.splitynab.domain.SuggestedSplit
import com.splitynab.domain.TransactionContext
import com.splitynab.domain.port.CategorizationInput
import com.splitynab.domain.port.CategoryRef
import io.mockk.coEvery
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
  fun splitwisePortAdapter_mapsCurrentUserId() = runTest {
    val repo = mockk<SplitwiseRepository>()
    coEvery { repo.currentUser() } returns SplitwiseUser(id = 42L, email = "user@example.com")

    val adapter = SplitwisePortAdapter(repo)

    assertThat(adapter.currentUserId()).isEqualTo(42L)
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
}
