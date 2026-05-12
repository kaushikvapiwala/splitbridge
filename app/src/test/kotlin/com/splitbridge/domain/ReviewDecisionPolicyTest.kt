package com.splitbridge.domain

import com.google.common.truth.Truth.assertThat
import com.splitbridge.domain.model.ProposedSplit
import com.splitbridge.domain.model.ReviewAction
import com.splitbridge.domain.model.ReviewDecisionPolicy
import com.splitbridge.domain.model.SplitProposal
import org.junit.Test

class ReviewDecisionPolicyTest {

  @Test
  fun highConfidenceKnownCategories_isReadyForApproval() {
    val proposal =
      SplitProposal(
        confidence = 0.95,
        splits = listOf(ProposedSplit(categoryId = "cat-food", amountMilliunits = 12000)),
        question = null,
      )

    val decision = ReviewDecisionPolicy.decide(proposal, knownCategoryIds = setOf("cat-food", "cat-rent"))

    assertThat(decision.action).isEqualTo(ReviewAction.READY_FOR_APPROVAL)
    assertThat(decision.reasons).isEmpty()
  }

  @Test
  fun lowConfidence_requiresUserQuestion() {
    val proposal =
      SplitProposal(
        confidence = 0.62,
        splits = listOf(ProposedSplit(categoryId = "cat-food", amountMilliunits = 12000)),
        question = null,
      )

    val decision = ReviewDecisionPolicy.decide(proposal, knownCategoryIds = setOf("cat-food"))

    assertThat(decision.action).isEqualTo(ReviewAction.ASK_USER)
    assertThat(decision.reasons).contains("LOW_CONFIDENCE")
  }

  @Test
  fun unknownCategory_requiresUserQuestion() {
    val proposal =
      SplitProposal(
        confidence = 0.92,
        splits = listOf(ProposedSplit(categoryId = "cat-unknown", amountMilliunits = 12000)),
        question = null,
      )

    val decision = ReviewDecisionPolicy.decide(proposal, knownCategoryIds = setOf("cat-food"))

    assertThat(decision.action).isEqualTo(ReviewAction.ASK_USER)
    assertThat(decision.reasons).contains("UNKNOWN_CATEGORY")
  }

  @Test
  fun modelQuestion_requiresUserQuestion() {
    val proposal =
      SplitProposal(
        confidence = 0.91,
        splits = listOf(ProposedSplit(categoryId = "cat-food", amountMilliunits = 12000)),
        question = "Could this be travel?",
      )

    val decision = ReviewDecisionPolicy.decide(proposal, knownCategoryIds = setOf("cat-food"))

    assertThat(decision.action).isEqualTo(ReviewAction.ASK_USER)
    assertThat(decision.reasons).contains("MODEL_REQUESTED_CLARIFICATION")
  }
}
