package com.splitbridge.domain.context

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HistoricContextBuilderTest {
  @Test
  fun merchantKey_normalizesStoreNumbersAndPunctuation() {
    assertThat(HistoricContextBuilder.merchantKey("COSTCO WHSE #1441 - SAN JOSE"))
      .isEqualTo("costco whse")
    assertThat(HistoricContextBuilder.merchantKey("Trader Joe's 201"))
      .isEqualTo("trader joes")
  }

  @Test
  fun build_groupsTransactionsByMerchantAndCountsCategories() {
    val context =
      HistoricContextBuilder.build(
        transactions =
          listOf(
            HistoricTransactionRef(
              id = "t1",
              date = "2026-05-01",
              payee = "Costco #1441",
              amountMilliunits = -120_000,
              categoryId = "cat-grocery",
              categoryName = "Groceries",
            ),
            HistoricTransactionRef(
              id = "t2",
              date = "2026-05-07",
              payee = "Costco 1441",
              amountMilliunits = -25_000,
              categoryId = "cat-household",
              categoryName = "Household",
            ),
            HistoricTransactionRef(
              id = "t3",
              date = "2026-05-10",
              payee = "Chevron",
              amountMilliunits = -40_000,
              categoryId = "cat-fuel",
              categoryName = "Fuel",
            ),
          )
      )

    val costco = context.merchants.single { it.merchantKey == "costco" }
    assertThat(costco.transactionCount).isEqualTo(2)
    assertThat(costco.totalAbsMilliunits).isEqualTo(145_000)
    assertThat(costco.lastSeenDate).isEqualTo("2026-05-07")
    assertThat(costco.categories.map { it.categoryName }).containsExactly("Groceries", "Household")
  }

  @Test
  fun renderPromptContext_includesOnlyRequestedMerchantWhenAvailable() {
    val context =
      HistoricContextBuilder.build(
        transactions =
          listOf(
            HistoricTransactionRef(
              id = "t1",
              date = "2026-05-01",
              payee = "Costco #1441",
              amountMilliunits = -120_000,
              categoryId = "cat-grocery",
              categoryName = "Groceries",
            ),
            HistoricTransactionRef(
              id = "t2",
              date = "2026-05-10",
              payee = "Chevron",
              amountMilliunits = -40_000,
              categoryId = "cat-fuel",
              categoryName = "Fuel",
            ),
          )
      )

    val prompt = HistoricContextBuilder.renderPromptContext(context, merchantKey = "costco")

    assertThat(prompt).contains("Merchant: costco")
    assertThat(prompt).contains("Groceries")
    assertThat(prompt).doesNotContain("Chevron")
  }
}
