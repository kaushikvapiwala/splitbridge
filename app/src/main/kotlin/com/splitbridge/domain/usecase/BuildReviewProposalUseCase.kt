package com.splitbridge.domain.usecase

import com.splitbridge.domain.model.ReviewDecision
import com.splitbridge.domain.model.ReviewDecisionPolicy
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.CategorizationInput
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.RuleStorePort
import com.splitbridge.domain.port.YnabPort
import com.splitbridge.domain.port.CategorizerPort

data class BuildReviewProposalRequest(
  val budgetId: String,
  val transaction: ImportedTransactionRef,
)

data class BuildReviewProposalResult(
  val proposal: SplitProposal,
  val decision: ReviewDecision,
  val source: ProposalSource,
)

enum class ProposalSource {
  RULE,
  MODEL,
}

class BuildReviewProposalUseCase(
  private val ynabPort: YnabPort,
  private val categorizerPort: CategorizerPort,
  private val ruleStorePort: RuleStorePort,
) {
  suspend operator fun invoke(request: BuildReviewProposalRequest): BuildReviewProposalResult {
    val categories = ynabPort.listCategories(request.budgetId)
    val knownCategoryIds = categories.map { it.id }.toSet()

    val payee = request.transaction.payee?.trim().orEmpty()
    val ruleProposal = if (payee.isBlank()) null else ruleStorePort.findPayeeRule(payee)

    val (proposal, source) =
      if (ruleProposal != null) {
        ruleProposal to ProposalSource.RULE
      } else {
        categorizerPort
          .suggest(
            input =
              CategorizationInput(
                transactionId = request.transaction.id,
                date = request.transaction.date,
                payee = request.transaction.payee ?: "(unknown)",
                memo = request.transaction.memo,
                amountMilliunits = request.transaction.amountMilliunits,
              ),
            categories = categories,
          ) to ProposalSource.MODEL
      }

    val decision = ReviewDecisionPolicy.decide(proposal, knownCategoryIds = knownCategoryIds)
    return BuildReviewProposalResult(proposal = proposal, decision = decision, source = source)
  }
}
