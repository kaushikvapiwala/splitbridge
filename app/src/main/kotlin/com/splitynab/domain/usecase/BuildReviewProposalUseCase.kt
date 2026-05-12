package com.splitynab.domain.usecase

import com.splitynab.domain.model.ReviewDecision
import com.splitynab.domain.model.ReviewDecisionPolicy
import com.splitynab.domain.model.SplitProposal
import com.splitynab.domain.port.CategorizationInput
import com.splitynab.domain.port.ImportedTransactionRef
import com.splitynab.domain.port.RuleStorePort
import com.splitynab.domain.port.YnabPort
import com.splitynab.domain.port.CategorizerPort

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
