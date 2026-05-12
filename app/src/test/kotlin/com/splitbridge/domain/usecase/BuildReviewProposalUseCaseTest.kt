package com.splitbridge.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.ReviewAction
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.AuditPort
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.RuleStorePort
import com.splitbridge.domain.port.YnabPort
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BuildReviewProposalUseCaseTest {

  @Test
  fun knownMerchantRule_skipsModelAndIsReady() = runTest {
    val ynab = FakeYnabPort(categories = listOf(CategoryRef("cat-food", "Food")))
    val ruleStore =
      FakeRuleStorePort(
        payeeRules =
          mapOf(
            "Trader Joe's" to
              SplitProposal(
                confidence = 1.0,
                splits = listOf(ProposedSplit("cat-food", 5100)),
                question = null,
              )
          )
      )
    val categorizer = FakeCategorizerPort()
    val useCase = BuildReviewProposalUseCase(ynab, categorizer, ruleStore)

    val result =
      useCase(
        BuildReviewProposalRequest(
          budgetId = "b1",
          transaction = sampleTransaction(payee = "Trader Joe's", amountMilliunits = 5100),
        )
      )

    assertThat(result.source).isEqualTo(ProposalSource.RULE)
    assertThat(result.decision.action).isEqualTo(ReviewAction.READY_FOR_APPROVAL)
    assertThat(categorizer.callCount).isEqualTo(0)
  }

  @Test
  fun unknownMerchant_usesModelSuggestion() = runTest {
    val ynab = FakeYnabPort(categories = listOf(CategoryRef("cat-food", "Food")))
    val ruleStore = FakeRuleStorePort()
    val categorizer =
      FakeCategorizerPort(
        next =
          SplitProposal(
            confidence = 0.9,
            splits = listOf(ProposedSplit("cat-food", 5100)),
            question = null,
          )
      )
    val useCase = BuildReviewProposalUseCase(ynab, categorizer, ruleStore)

    val result =
      useCase(
        BuildReviewProposalRequest(
          budgetId = "b1",
          transaction = sampleTransaction(payee = "New Coffee", amountMilliunits = 5100),
        )
      )

    assertThat(result.source).isEqualTo(ProposalSource.MODEL)
    assertThat(result.decision.action).isEqualTo(ReviewAction.READY_FOR_APPROVAL)
    assertThat(categorizer.callCount).isEqualTo(1)
  }

  @Test
  fun lowConfidenceModelSuggestion_requiresUser() = runTest {
    val ynab = FakeYnabPort(categories = listOf(CategoryRef("cat-food", "Food")))
    val ruleStore = FakeRuleStorePort()
    val categorizer =
      FakeCategorizerPort(
        next =
          SplitProposal(
            confidence = 0.51,
            splits = listOf(ProposedSplit("cat-food", 5100)),
            question = null,
          )
      )
    val useCase = BuildReviewProposalUseCase(ynab, categorizer, ruleStore)

    val result =
      useCase(
        BuildReviewProposalRequest(
          budgetId = "b1",
          transaction = sampleTransaction(payee = "New Coffee", amountMilliunits = 5100),
        )
      )

    assertThat(result.decision.action).isEqualTo(ReviewAction.ASK_USER)
    assertThat(result.decision.reasons).contains("LOW_CONFIDENCE")
  }

  @Test
  fun modelCannotUseUnknownCategory_requiresUser() = runTest {
    val ynab = FakeYnabPort(categories = listOf(CategoryRef("cat-food", "Food")))
    val ruleStore = FakeRuleStorePort()
    val categorizer =
      FakeCategorizerPort(
        next =
          SplitProposal(
            confidence = 0.95,
            splits = listOf(ProposedSplit("cat-unknown", 5100)),
            question = null,
          )
      )
    val useCase = BuildReviewProposalUseCase(ynab, categorizer, ruleStore)

    val result =
      useCase(
        BuildReviewProposalRequest(
          budgetId = "b1",
          transaction = sampleTransaction(payee = "Mystery Merchant", amountMilliunits = 5100),
        )
      )

    assertThat(result.decision.action).isEqualTo(ReviewAction.ASK_USER)
    assertThat(result.decision.reasons).contains("UNKNOWN_CATEGORY")
  }

  private fun sampleTransaction(payee: String, amountMilliunits: Long) =
    ImportedTransactionRef(
      id = "txn-1",
      date = "2026-05-11",
      payee = payee,
      memo = null,
      amountMilliunits = amountMilliunits,
    )
}

private class FakeYnabPort(private val categories: List<CategoryRef>) : YnabPort {
  override suspend fun listCategories(budgetId: String): List<CategoryRef> = categories

  override suspend fun listRecentCreditCardTransactions(sinceDate: String?) = emptyList<ImportedTransactionRef>()
}

private class FakeCategorizerPort(
  private val next: SplitProposal =
    SplitProposal(
      confidence = 0.9,
      splits = listOf(ProposedSplit("cat-food", 5100)),
      question = null,
    )
) : CategorizerPort {
  var callCount: Int = 0
    private set

  override suspend fun suggest(input: CategorizationInput, categories: List<CategoryRef>): SplitProposal {
    callCount += 1
    return next
  }
}

private class FakeRuleStorePort(
  private val payeeRules: Map<String, SplitProposal> = emptyMap()
) : RuleStorePort {
  override suspend fun upsertRule(ruleText: String) = Unit

  override suspend fun findPayeeRule(payee: String): SplitProposal? = payeeRules[payee]
}

private class NoopAuditPort : AuditPort {
  override suspend fun append(eventType: String, payloadJson: String) = Unit
}
