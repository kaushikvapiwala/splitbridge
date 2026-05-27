package com.splitbridge.domain.model

data class SplitProposal(
  val confidence: Double,
  val splits: List<ProposedSplit>,
  val alternatives: List<AlternativeCategoryProposal> = emptyList(),
  val question: String?,
)

data class AlternativeCategoryProposal(
  val categoryId: String,
  val reason: String,
)

data class ProposedSplit(
  val categoryId: String,
  val amountMilliunits: Long,
)

enum class ReviewAction {
  READY_FOR_APPROVAL,
  ASK_USER,
}

data class ReviewDecision(
  val action: ReviewAction,
  val reasons: Set<String>,
)

object ReviewDecisionPolicy {
  private const val MIN_CONFIDENCE = 0.80

  fun decide(proposal: SplitProposal, knownCategoryIds: Set<String>): ReviewDecision {
    val reasons = linkedSetOf<String>()

    if (proposal.confidence < MIN_CONFIDENCE) reasons += LOW_CONFIDENCE
    if (!proposal.question.isNullOrBlank()) reasons += MODEL_REQUESTED_CLARIFICATION
    if (proposal.splits.any { it.categoryId !in knownCategoryIds }) reasons += UNKNOWN_CATEGORY

    val action =
      if (reasons.isEmpty()) {
        ReviewAction.READY_FOR_APPROVAL
      } else {
        ReviewAction.ASK_USER
      }

    return ReviewDecision(action = action, reasons = reasons)
  }

  const val LOW_CONFIDENCE = "LOW_CONFIDENCE"
  const val MODEL_REQUESTED_CLARIFICATION = "MODEL_REQUESTED_CLARIFICATION"
  const val UNKNOWN_CATEGORY = "UNKNOWN_CATEGORY"
}
