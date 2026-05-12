package com.splitbridge.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.splitbridge.domain.model.OperationResult
import com.splitbridge.domain.model.RuleUpdateDiff
import com.splitbridge.domain.model.SubmitOperationState
import com.splitbridge.domain.model.SubmitSplit
import com.splitbridge.domain.port.ClockPort
import org.junit.Test

class CreateSubmitPlanUseCaseTest {

  @Test
  fun idempotencyKey_isStableForSameInput() {
    val useCase = CreateSubmitPlanUseCase(clockPort = SubmitPlanFixedClockPort(now = 101L))
    val request = baseRequest()

    val first = useCase(request)
    val second = useCase(request)

    assertThat(first.planId).isEqualTo(second.planId)
    assertThat(first.idempotencyKey).isEqualTo(second.idempotencyKey)
    assertThat(first.operations.map { it.idempotencyKey })
      .containsExactlyElementsIn(second.operations.map { it.idempotencyKey })
      .inOrder()
  }

  @Test
  fun partialSuccess_keepsUnresolvedOperationsForRetry() {
    val useCase = CreateSubmitPlanUseCase(clockPort = SubmitPlanFixedClockPort(now = 101L))
    val request = baseRequest()
    val created = useCase(request)

    val ynabOp = created.requireOperationId("YNAB_SPLIT_UPDATE")
    val splitwiseOp = created.requireOperationId("SPLITWISE_EXPENSE_CREATE")

    val afterYnabPost =
      useCase.applyOperationResult(
        plan = created,
        operationId = ynabOp,
        result = OperationResult.Posted(remoteId = "ynab-remote-1"),
      )
    val afterSplitwiseFailure =
      useCase.applyOperationResult(
        plan = afterYnabPost,
        operationId = splitwiseOp,
        result = OperationResult.FailedRetryable(code = "HTTP_503", message = "timeout"),
      )

    assertThat(afterSplitwiseFailure.operationState(ynabOp)).isEqualTo(SubmitOperationState.POSTED)
    assertThat(afterSplitwiseFailure.operationState(splitwiseOp))
      .isEqualTo(SubmitOperationState.FAILED_RETRYABLE)

    val retryPlan = useCase.prepareRetry(afterSplitwiseFailure)
    assertThat(retryPlan.operationState(splitwiseOp)).isEqualTo(SubmitOperationState.PENDING)
    assertThat(retryPlan.unresolvedOperationIds()).contains(splitwiseOp)
    assertThat(retryPlan.unresolvedOperationIds()).doesNotContain(ynabOp)
  }

  @Test
  fun terminalStates_doNotRegressAfterCompletedOrNeedsUser() {
    val useCase = CreateSubmitPlanUseCase(clockPort = SubmitPlanFixedClockPort(now = 101L))
    val request = baseRequest()
    val created = useCase(request)

    val ynabOp = created.requireOperationId("YNAB_SPLIT_UPDATE")
    val splitwiseOp = created.requireOperationId("SPLITWISE_EXPENSE_CREATE")

    val completedYnab =
      useCase.applyOperationResult(
        plan = created,
        operationId = ynabOp,
        result = OperationResult.Completed,
      )
    val ynabStaysCompleted =
      useCase.applyOperationResult(
        plan = completedYnab,
        operationId = ynabOp,
        result = OperationResult.FailedRetryable(code = "late", message = "should be ignored"),
      )
    assertThat(ynabStaysCompleted.operationState(ynabOp)).isEqualTo(SubmitOperationState.COMPLETED)

    val splitwiseNeedsUser =
      useCase.applyOperationResult(
        plan = completedYnab,
        operationId = splitwiseOp,
        result = OperationResult.FailedNeedsUser(code = "INVALID_CATEGORY", message = "needs fix"),
      )
    val splitwiseStillNeedsUser =
      useCase.applyOperationResult(
        plan = splitwiseNeedsUser,
        operationId = splitwiseOp,
        result = OperationResult.Posted(remoteId = "should-not-apply"),
      )

    assertThat(splitwiseStillNeedsUser.operationState(splitwiseOp))
      .isEqualTo(SubmitOperationState.FAILED_NEEDS_USER)
  }

  @Test
  fun ruleUpdateDiff_isPresentInAuditEvents() {
    val useCase = CreateSubmitPlanUseCase(clockPort = SubmitPlanFixedClockPort(now = 101L))
    val diff = RuleUpdateDiff(before = "cat=old", after = "cat=new")
    val created = useCase(baseRequest(ruleUpdateDiff = diff))

    val ruleOp = created.requireOperationId("RULE_UPDATE")
    val posted =
      useCase.applyOperationResult(
        plan = created,
        operationId = ruleOp,
        result = OperationResult.Posted(remoteId = null),
      )

    val creationEvent = created.auditEvents.first { it.eventType == "SUBMIT_PLAN_CREATED" }
    assertThat(creationEvent.ruleUpdateDiff).isEqualTo(diff)

    val stateEvent = posted.auditEvents.last { it.operationId == ruleOp }
    assertThat(stateEvent.ruleUpdateDiff).isEqualTo(diff)
  }

  private fun baseRequest(ruleUpdateDiff: RuleUpdateDiff? = null) =
    CreateSubmitPlanRequest(
      budgetId = "budget-1",
      ynabTransactionId = "txn-1",
      splitwiseUserId = 42L,
      payee = "Trader Joe's",
      memo = "weekly groceries",
      amountMilliunits = -12345,
      splits =
        listOf(
          SubmitSplit(categoryId = "cat-food", amountMilliunits = -10000),
          SubmitSplit(categoryId = "cat-household", amountMilliunits = -2345),
        ),
      ruleUpdateDiff = ruleUpdateDiff,
      existingOperations = emptyList(),
    )
}

private class SubmitPlanFixedClockPort(private val now: Long) : ClockPort {
  override fun nowEpochMillis(): Long = now
}

private fun com.splitbridge.domain.model.SubmitPlan.requireOperationId(type: String): String =
  operations.first { it.type.name == type }.operationId

private fun com.splitbridge.domain.model.SubmitPlan.operationState(operationId: String): SubmitOperationState =
  operations.first { it.operationId == operationId }.state
